package com.yanhuozhang.offline.core

/**
 * 微信支付成功页截图识别到的交易事件。
 *
 * [description] 只用于存档、显示和来源指纹，格式与 2.6.0 及以前保持逐字一致，
 * 确保已有数据的去重和“删除后不再重新入账”照常生效。
 */
sealed interface WechatPageEvent {
    val sourceEventId: String
    val amountCents: Long
    val observedAtMillis: Long

    /** 支付成功页识别结果。[counterparty] 为 null 表示未识别到商家。 */
    data class Payment(
        override val sourceEventId: String,
        override val amountCents: Long,
        val counterparty: String?,
        override val observedAtMillis: Long,
    ) : WechatPageEvent
}

val WechatPageEvent.description: String
    get() = when (this) {
        is WechatPageEvent.Payment -> "支付成功\n${counterparty.orEmpty()}\n￥${formatYuan(amountCents)}"
    }

fun WechatPageEvent.toParsedObservation(): ParsedObservation {
    return when (this) {
        is WechatPageEvent.Payment -> {
            val merchant = counterparty?.trim()?.takeIf { value -> value.isNotEmpty() }
            ParsedObservation(
                source = EventSource.WECHAT_PAYMENT_PAGE,
                sourceEventId = sourceEventId,
                rawText = description,
                amountCents = amountCents,
                direction = TransactionDirection.OUT,
                kind = ObservationKind.PAYMENT,
                transactionTimeMillis = observedAtMillis,
                observedAtMillis = observedAtMillis,
                canAutoRecord = merchant != null,
                counterparty = merchant,
            )
        }
    }
}

private fun formatYuan(amountCents: Long): String {
    val yuan = amountCents / 100
    val fen = (amountCents % 100).toString().padStart(2, '0')
    return "$yuan.$fen"
}
