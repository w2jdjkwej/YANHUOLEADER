package com.yanhuozhang.offline.core

import kotlin.math.abs

/** OCR 识别出的一行文字，坐标是裁剪图内的像素坐标。 */
data class OcrTextLine(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

sealed interface OcrMerchantExtraction {
    data class Found(val merchant: String, val matchedByAnchor: Boolean) : OcrMerchantExtraction

    /** 截图画面不像微信支付成功页或支付凭证（例如后台免密扣款时恰好停在聊天页）。 */
    data object NotPaymentPage : OcrMerchantExtraction

    /** OCR 读到了金额，但没有一个与通知金额一致，说明截到的不是这笔支付，整张图都不可信。 */
    data class AmountMismatch(val recognizedAmountsCents: List<Long>) : OcrMerchantExtraction

    /** 没读到金额就无法交叉校验，也无法按位置找商家，宁可放弃也不猜。 */
    data object AmountNotFound : OcrMerchantExtraction

    data object MerchantNotFound : OcrMerchantExtraction
}

object WechatOcrMerchantExtractor {
    private data class RecognizedAmount(
        val line: OcrTextLine,
        val cents: Long,
        val hasCurrencySymbol: Boolean,
    )

    // OCR 常把 ¥ 识别成 Y，把小数点识别成逗号；千分位逗号需要和小数逗号区分开。
    private val amountLinePattern = Regex(
        "^(?:(?:实付|实付金额|付款金额|支付金额|金额)[:：]?)?([¥￥Yy])?(\\d{1,3}(?:,\\d{3})+|\\d+)(?:[.,](\\d{1,2}))?$",
    )
    private val currencySymbolOnlyPattern = Regex("^[¥￥Yy]$")
    private val clockPattern = Regex("^\\d{1,2}[:：]\\d{2}$")

    // 这些锚点本身就说明后面是收款方，可以直接跟商家名。
    private val strongAnchors = listOf("您已付款给", "你已付款给", "已付款给", "付款给", "支付给")

    // 这些词也可能出现在“商家优惠”之类的文案里，只有单独成行或后面跟冒号时才当作锚点。
    private val labelAnchors = listOf(
        "交易对象", "收款方名称", "收款方", "收款商户", "商户全称", "商户名称", "商户名", "商户", "商家",
    )

    private val paymentContextKeywords = listOf(
        "支付成功", "付款成功", "支付完成", "交易成功",
        "微信支付", "付款金额", "支付金额", "实付",
        "收款方", "收款商户", "商户全称", "商户名称", "交易对象",
        "付款给", "支付给", "返回商家",
    )

    private val successMarkers = listOf("支付成功", "付款成功", "支付完成", "交易成功")

    private val excludedExactText = setOf(
        "完成", "返回商家", "去打卡", "领取", "微信支付", "微信支付凭证",
        "付款金额", "支付金额", "实付", "实付金额", "订单金额", "原价",
        "交易状态", "付款方式", "支付方式", "支付时间", "交易时间",
        "零钱", "零钱通", "查看更多", "我知道了", "确定", "关闭", "详情", "查看详情",
    )

    private val cleanPrefixes = listOf(
        "交易对象：", "交易对象:", "收款方名称：", "收款方名称:",
        "收款方：", "收款方:", "收款商户：", "收款商户:",
        "商户全称：", "商户全称:", "商户名称：", "商户名称:",
        "商户名：", "商户名:", "商户：", "商户:", "商家：", "商家:",
        "您已付款给", "你已付款给", "已付款给", "付款给", "支付给",
    )

    private const val MINIMUM_CENTER_DISTANCE = 320
    private const val MINIMUM_ABOVE_GAP = 240
    private const val MAXIMUM_GAP_IN_AMOUNT_HEIGHTS = 3

    fun extract(lines: List<OcrTextLine>, expectedAmountCents: Long): OcrMerchantExtraction {
        val visibleLines = lines.map { line -> line.copy(text = line.text.trim()) }
            .filter { line -> line.text.isNotEmpty() }
        val amountLines = visibleLines.mapNotNull { line -> parseAmountLine(line) }
        if (amountLines.isEmpty()) {
            return if (hasPaymentKeyword(visibleLines)) {
                OcrMerchantExtraction.AmountNotFound
            } else {
                OcrMerchantExtraction.NotPaymentPage
            }
        }
        // 原价划线和实付可能同时出现，只要有一行与通知金额一致就算校验通过。
        val matchedAmount = amountLines.filter { recognized -> recognized.cents == expectedAmountCents }
            .minByOrNull { recognized -> recognized.line.top }
            ?: return OcrMerchantExtraction.AmountMismatch(
                amountLines.map { recognized -> recognized.cents }.distinct(),
            )

        if (!hasPaymentContext(visibleLines, matchedAmount)) {
            return OcrMerchantExtraction.NotPaymentPage
        }

        merchantFromAnchor(visibleLines)?.let { merchant ->
            return OcrMerchantExtraction.Found(merchant, matchedByAnchor = true)
        }
        merchantAboveAmount(visibleLines, matchedAmount.line)?.let { merchant ->
            return OcrMerchantExtraction.Found(merchant, matchedByAnchor = false)
        }
        return OcrMerchantExtraction.MerchantNotFound
    }

    private fun hasPaymentContext(
        lines: List<OcrTextLine>,
        matchedAmount: RecognizedAmount,
    ): Boolean {
        if (matchedAmount.hasCurrencySymbol || hasPaymentKeyword(lines)) {
            return true
        }
        // OCR 有时会把“¥”和数字拆成同一行左右相邻的两块。
        val amountLine = matchedAmount.line
        val amountHeight = maxOf(amountLine.bottom - amountLine.top, 1)
        return lines.any { line ->
            line !== amountLine &&
                currencySymbolOnlyPattern.matches(line.text.filterNot { it.isWhitespace() }) &&
                line.right <= amountLine.left + amountHeight / 2 &&
                amountLine.left - line.right <= amountHeight * 2 &&
                abs(centerY(line) - centerY(amountLine)) <= amountHeight / 2
        }
    }

    private fun hasPaymentKeyword(lines: List<OcrTextLine>): Boolean {
        return lines.any { line ->
            val compact = line.text.filterNot { character -> character.isWhitespace() }
            paymentContextKeywords.any { keyword -> compact.contains(keyword) }
        }
    }

    private fun merchantFromAnchor(lines: List<OcrTextLine>): String? {
        for (line in lines.sortedBy { candidate -> candidate.top }) {
            val compactText = line.text.filterNot { character -> character.isWhitespace() }
            val strongAnchor = strongAnchors.firstOrNull { anchor -> compactText.startsWith(anchor) }
            val labelAnchor = labelAnchors.firstOrNull { anchor ->
                compactText == anchor ||
                    compactText.startsWith("$anchor:") ||
                    compactText.startsWith("$anchor：")
            }
            val anchor = strongAnchor ?: labelAnchor ?: continue
            val remainder = line.text.trim()
                .removePrefixIgnoringSpaces(anchor)
                .trim()
                .trimStart(':', '：')
                .trim()
            val merchant = if (remainder.isNotEmpty()) {
                candidateOrNull(remainder)
            } else {
                valueLineForLabel(line, lines)?.let { valueLine -> candidateOrNull(valueLine.text) }
            }
            if (merchant != null) {
                return merchant
            }
        }
        return null
    }

    /** 标签和值分开成两行时，优先取同一行右侧的值，其次取正下方最近的一行。 */
    private fun valueLineForLabel(label: OcrTextLine, lines: List<OcrTextLine>): OcrTextLine? {
        val labelHeight = maxOf(label.bottom - label.top, 1)
        val sameRow = lines.asSequence()
            .filter { line -> line !== label && line.left >= label.right }
            .filter { line -> abs(centerY(line) - centerY(label)) <= labelHeight / 2 }
            .minByOrNull { line -> line.left - label.right }
        if (sameRow != null) {
            return sameRow
        }
        return lines.asSequence()
            .filter { line -> line !== label && line.top >= label.bottom - labelHeight / 4 }
            .filter { line -> line.right > label.left && line.left < label.right + labelHeight * 4 }
            .minByOrNull { line -> line.top - label.bottom }
    }

    private fun merchantAboveAmount(lines: List<OcrTextLine>, amountLine: OcrTextLine): String? {
        val amountHeight = maxOf(amountLine.bottom - amountLine.top, 1)
        val amountCenter = centerX(amountLine)
        val maximumCenterDistance = maxOf(amountLine.right - amountLine.left, MINIMUM_CENTER_DISTANCE)
        // 商家行和金额行的边界常有几像素重叠，留出四分之一行高的容差。
        val overlapTolerance = amountHeight / 4
        val maximumGap = maxOf(amountHeight * MAXIMUM_GAP_IN_AMOUNT_HEIGHTS, MINIMUM_ABOVE_GAP)
        return lines.asSequence()
            .filter { line -> line !== amountLine }
            .filter { line -> line.top < amountLine.top && line.bottom <= amountLine.top + overlapTolerance }
            .filter { line -> amountLine.top - line.bottom <= maximumGap }
            .filter { line -> abs(centerX(line) - amountCenter) <= maximumCenterDistance }
            .sortedBy { line -> amountLine.top - line.bottom }
            .mapNotNull { line -> candidateOrNull(line.text) }
            .firstOrNull()
    }

    private fun candidateOrNull(text: String): String? {
        val trimmed = text.trim()
        val compactText = trimmed.filterNot { character -> character.isWhitespace() }
        if (amountOf(trimmed) != null ||
            currencySymbolOnlyPattern.matches(compactText) ||
            clockPattern.matches(compactText)
        ) {
            return null
        }
        return cleanCounterpartyText(trimmed)
    }

    internal fun cleanCounterpartyText(value: String): String? {
        var candidate = value.trim().trim('，', '。', ':', '：')
        for (prefix in cleanPrefixes) {
            if (candidate.startsWith(prefix)) {
                candidate = candidate.removePrefix(prefix).trim()
                break
            }
        }
        if (candidate.length !in 1..40 || !isCounterpartyCandidate(candidate)) {
            return null
        }
        return candidate
    }

    private fun isCounterpartyCandidate(text: String): Boolean {
        val compact = text.filterNot { character -> character.isWhitespace() }
        if (successMarkers.any { marker -> compact.contains(marker) } ||
            compact in excludedExactText ||
            amountOf(text) != null
        ) {
            return false
        }
        if (compact.contains("行动") ||
            compact.startsWith("你光盘") ||
            compact.contains("满减") ||
            compact.contains("优惠券") ||
            compact.contains("代金券") ||
            compact.startsWith("已优惠") ||
            compact.startsWith("共优惠") ||
            compact.startsWith("已立减") ||
            compact.startsWith("本单已为你立减")
        ) {
            return false
        }
        return true
    }

    private fun parseAmountLine(line: OcrTextLine): RecognizedAmount? {
        val compactText = line.text.filterNot { character -> character.isWhitespace() }
        val match = amountLinePattern.matchEntire(compactText) ?: return null
        val currencySymbol = match.groupValues[1]
        val integerPart = match.groupValues[2].replace(",", "")
        val decimalPart = match.groupValues[3]
        val amountText = if (decimalPart.isEmpty()) integerPart else "$integerPart.$decimalPart"
        val cents = MoneyParser.parseUserInputCents(amountText) ?: return null
        return RecognizedAmount(
            line = line,
            cents = cents,
            hasCurrencySymbol = currencySymbol.isNotEmpty(),
        )
    }

    internal fun amountOf(text: String): Long? {
        return parseAmountLine(OcrTextLine(text, 0, 0, 0, 0))?.cents
    }

    private fun String.removePrefixIgnoringSpaces(prefix: String): String {
        var consumed = 0
        var index = 0
        while (index < length && consumed < prefix.length) {
            val character = this[index]
            if (character.isWhitespace()) {
                index += 1
                continue
            }
            if (character != prefix[consumed]) {
                return this
            }
            consumed += 1
            index += 1
        }
        return if (consumed == prefix.length) substring(index) else this
    }

    private fun centerX(line: OcrTextLine): Int = (line.left + line.right) / 2

    private fun centerY(line: OcrTextLine): Int = (line.top + line.bottom) / 2
}
