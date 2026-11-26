package com.yanhuozhang.offline.analysis

import com.yanhuozhang.offline.deepseek.DeepSeekCallResult
import com.yanhuozhang.offline.deepseek.DeepSeekChatClient
import com.yanhuozhang.offline.deepseek.DeepSeekPayloads
import com.yanhuozhang.offline.deepseek.finishReason
import com.yanhuozhang.offline.deepseek.messageContent
import com.yanhuozhang.offline.settings.DeepSeekModel
import com.yanhuozhang.offline.settings.DeepSeekThinkingMode
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put

sealed interface MonthlyAnalysisApiResult {
    data class Success(val content: MonthlyAiAnalysis) : MonthlyAnalysisApiResult
    data class Failure(val reason: String) : MonthlyAnalysisApiResult
}

fun interface MonthlyAnalysisClient {
    suspend fun analyze(
        snapshot: MonthlyExpenseSnapshot,
        apiKey: String,
        model: DeepSeekModel,
        thinkingMode: DeepSeekThinkingMode,
    ): MonthlyAnalysisApiResult
}

class DeepSeekMonthlyAnalysisClient(
    private val chatClient: DeepSeekChatClient = DeepSeekChatClient(),
) : MonthlyAnalysisClient {
    override suspend fun analyze(
        snapshot: MonthlyExpenseSnapshot,
        apiKey: String,
        model: DeepSeekModel,
        thinkingMode: DeepSeekThinkingMode,
    ): MonthlyAnalysisApiResult {
        if (apiKey.isBlank()) {
            return MonthlyAnalysisApiResult.Failure("未配置 DeepSeek API Key")
        }
        val response = chatClient.post(
            apiKey = apiKey,
            requestBody = buildRequest(snapshot, model, thinkingMode),
            purpose = "月度分析",
            readTimeoutMillis = if (thinkingMode == DeepSeekThinkingMode.ENABLED) {
                THINKING_READ_TIMEOUT_MILLIS
            } else {
                STANDARD_READ_TIMEOUT_MILLIS
            },
        )
        return when (response) {
            is DeepSeekCallResult.Failure -> MonthlyAnalysisApiResult.Failure(response.reason)
            is DeepSeekCallResult.Success ->
                parseResponse(response.body, snapshot.payload.summary.grossExpenseCents)
        }
    }

    internal fun buildRequest(
        snapshot: MonthlyExpenseSnapshot,
        model: DeepSeekModel,
        thinkingMode: DeepSeekThinkingMode,
    ): String {
        return DeepSeekPayloads.chatRequest(
            model = model,
            thinkingMode = thinkingMode,
            jsonOutput = true,
            messages = buildJsonArray {
                add(DeepSeekPayloads.textMessage("system", MonthlyAnalysisPromptBuilder.systemPrompt))
                add(
                    DeepSeekPayloads.textMessage(
                        "user",
                        MonthlyAnalysisPromptBuilder.buildUserContent(snapshot.payload),
                    ),
                )
            },
        ) {
            put("temperature", 0.2)
        }
    }

    internal fun parseResponse(
        responseText: String,
        grossExpenseCents: Long = Long.MAX_VALUE,
    ): MonthlyAnalysisApiResult {
        return try {
            val choice = DeepSeekPayloads.firstChoice(responseText)
                ?: return MonthlyAnalysisApiResult.Failure("DeepSeek 未返回月度分析")
            if (choice.finishReason() == "length") {
                return MonthlyAnalysisApiResult.Failure(
                    "DeepSeek 月度分析达到输出上限，内容被截断，请重试或关闭思考模式",
                )
            }
            val contentText = choice.messageContent()
                ?: return MonthlyAnalysisApiResult.Failure("DeepSeek 未返回月度分析")
            if (contentText.isBlank()) {
                return MonthlyAnalysisApiResult.Failure("DeepSeek 月度分析正文为空，请重试")
            }
            val jsonText = DeepSeekPayloads.extractJsonObject(contentText)
                ?: return MonthlyAnalysisApiResult.Failure("DeepSeek 月度分析返回内容无法解析")
            val decoded = MonthlyAnalysisJson.format.decodeFromString(
                MonthlyAiAnalysis.serializer(),
                jsonText,
            )
            sanitize(decoded, grossExpenseCents)
        } catch (_: SerializationException) {
            MonthlyAnalysisApiResult.Failure("DeepSeek 月度分析返回内容无法解析")
        } catch (_: IllegalArgumentException) {
            MonthlyAnalysisApiResult.Failure("DeepSeek 月度分析返回内容无法解析")
        } catch (_: Exception) {
            MonthlyAnalysisApiResult.Failure("DeepSeek 月度分析返回内容无法解析")
        }
    }

    private fun sanitize(
        decoded: MonthlyAiAnalysis,
        grossExpenseCents: Long,
    ): MonthlyAnalysisApiResult {
        val findings = decoded.keyFindings
            .map { item ->
                AiKeyFinding(
                    title = sanitizeText(item.title, MAX_TITLE_LENGTH).orEmpty(),
                    description = sanitizeText(item.description, MAX_DESCRIPTION_LENGTH).orEmpty(),
                    evidence = sanitizeText(item.evidence, MAX_EVIDENCE_LENGTH).orEmpty(),
                    importance = item.importance.lowercase().takeIf { value ->
                        value == "high" || value == "medium" || value == "low"
                    } ?: "medium",
                )
            }
            .filter { item -> item.title.isNotBlank() || item.description.isNotBlank() }
            .distinct()
            .take(MAX_KEY_FINDINGS)
        val headline = sanitizeText(decoded.headline, MAX_TITLE_LENGTH)
        val overallAssessment = sanitizeText(decoded.overallAssessment, MAX_DESCRIPTION_LENGTH)
        if (headline == null && overallAssessment == null && findings.isEmpty()) {
            return MonthlyAnalysisApiResult.Failure("月度分析核心内容为空")
        }

        val potentialSavings = decoded.potentialSavings?.let { savings ->
            val explanation = sanitizeText(savings.explanation, MAX_DESCRIPTION_LENGTH)
            if (savings.minCents < 0L ||
                savings.maxCents < savings.minCents ||
                savings.maxCents > grossExpenseCents ||
                explanation == null
            ) {
                return MonthlyAnalysisApiResult.Failure("DeepSeek 返回的可优化金额无效")
            }
            AiPotentialSavings(
                minCents = savings.minCents,
                maxCents = savings.maxCents,
                explanation = explanation,
            )
        }

        val sanitized = MonthlyAiAnalysis(
            headline = headline ?: "本月消费分析",
            overallAssessment = overallAssessment.orEmpty(),
            keyFindings = findings,
            categoryInsights = decoded.categoryInsights
                .map { item ->
                    AiCategoryInsight(
                        category = sanitizeText(item.category, MAX_TITLE_LENGTH).orEmpty(),
                        insight = sanitizeText(item.insight, MAX_DESCRIPTION_LENGTH).orEmpty(),
                    )
                }
                .filter { item -> item.category.isNotBlank() && item.insight.isNotBlank() }
                .distinct()
                .take(MAX_CATEGORY_INSIGHTS),
            behaviorInsights = sanitizeInsights(decoded.behaviorInsights),
            abnormalExpenses = sanitizeInsights(decoded.abnormalExpenses),
            recurringPayments = sanitizeInsights(decoded.recurringPayments),
            trendAnalysis = sanitizeText(decoded.trendAnalysis, MAX_DESCRIPTION_LENGTH),
            dailyExpenseAssessment = sanitizeText(
                decoded.dailyExpenseAssessment,
                MAX_DESCRIPTION_LENGTH,
            ),
            potentialSavings = potentialSavings,
            nextMonthSuggestions = sanitizeTextList(
                decoded.nextMonthSuggestions,
                MAX_SUGGESTIONS,
            ),
            positiveObservations = sanitizeTextList(
                decoded.positiveObservations,
                MAX_LIST_ITEMS,
            ),
            dataLimitations = sanitizeTextList(decoded.dataLimitations, MAX_LIST_ITEMS),
        )
        return MonthlyAnalysisApiResult.Success(sanitized)
    }

    private fun sanitizeInsights(items: List<AiInsight>): List<AiInsight> {
        return items.map { item ->
            AiInsight(
                title = sanitizeText(item.title, MAX_TITLE_LENGTH).orEmpty(),
                description = sanitizeText(item.description, MAX_DESCRIPTION_LENGTH).orEmpty(),
                evidence = sanitizeText(item.evidence, MAX_EVIDENCE_LENGTH).orEmpty(),
            )
        }.filter { item -> item.title.isNotBlank() || item.description.isNotBlank() }
            .distinct()
            .take(MAX_LIST_ITEMS)
    }

    private fun sanitizeTextList(items: List<String>, limit: Int): List<String> {
        return items.mapNotNull { item -> sanitizeText(item, MAX_DESCRIPTION_LENGTH) }
            .distinct()
            .take(limit)
    }

    private fun sanitizeText(text: String?, maxLength: Int): String? {
        val normalized = text
            ?.replace(Regex("""\s+"""), " ")
            ?.trim()
            ?.take(maxLength)
            .orEmpty()
        return normalized.ifBlank { null }
    }

    companion object {
        private const val STANDARD_READ_TIMEOUT_MILLIS = 60_000
        private const val THINKING_READ_TIMEOUT_MILLIS = 180_000
        private const val MAX_KEY_FINDINGS = 3
        private const val MAX_SUGGESTIONS = 3
        private const val MAX_CATEGORY_INSIGHTS = 20
        private const val MAX_LIST_ITEMS = 20
        private const val MAX_TITLE_LENGTH = 120
        private const val MAX_DESCRIPTION_LENGTH = 600
        private const val MAX_EVIDENCE_LENGTH = 300
    }
}
