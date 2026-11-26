package com.yanhuozhang.offline.recognition

import com.yanhuozhang.offline.data.CategoryEntity
import com.yanhuozhang.offline.deepseek.DeepSeekCallResult
import com.yanhuozhang.offline.deepseek.DeepSeekChatClient
import com.yanhuozhang.offline.deepseek.DeepSeekPayloads
import com.yanhuozhang.offline.settings.DeepSeekModel
import com.yanhuozhang.offline.settings.DeepSeekThinkingMode
import java.time.ZoneId
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

fun interface ScreenshotRecognizer {
    suspend fun recognize(
        image: EncodedScreenshot,
        categories: List<CategoryEntity>,
        apiKey: String,
        nowMillis: Long,
        zoneId: ZoneId,
    ): ScreenshotRecognitionResult
}

/**
 * 把截图直接发给 DeepSeek 视觉模型识别。
 *
 * 不跟随设置里的模型和思考选项：只有 Flash 支持图片输入，思考模式固定开启；
 * 也不设 max_tokens，思考过程和回答都不受长度限制。
 */
class DeepSeekScreenshotRecognizer(
    private val chatClient: DeepSeekChatClient = DeepSeekChatClient(),
) : ScreenshotRecognizer {
    override suspend fun recognize(
        image: EncodedScreenshot,
        categories: List<CategoryEntity>,
        apiKey: String,
        nowMillis: Long,
        zoneId: ZoneId,
    ): ScreenshotRecognitionResult {
        if (apiKey.isBlank()) {
            return ScreenshotRecognitionResult.Failed("请先在设置中启用 DeepSeek 并填写 API Key")
        }
        var response = post(apiKey, buildRequest(image, categories, nowMillis, zoneId, jsonMode = true))
        if (response is DeepSeekCallResult.Failure && response.statusCode == 400) {
            // 文档没写明“思考模式 + 图片 + JSON Output”能否同时使用；被拒绝时去掉 JSON Output 再试一次，
            // 解析时会从回答里提取 JSON。
            response = post(apiKey, buildRequest(image, categories, nowMillis, zoneId, jsonMode = false))
        }
        return when (response) {
            is DeepSeekCallResult.Failure -> ScreenshotRecognitionResult.Failed(response.reason)
            is DeepSeekCallResult.Success ->
                ScreenshotResponseParser.parseResponse(response.body, categories, nowMillis, zoneId)
        }
    }

    private suspend fun post(apiKey: String, body: String): DeepSeekCallResult {
        return chatClient.post(
            apiKey = apiKey,
            requestBody = body,
            purpose = "截图识别",
            readTimeoutMillis = READ_TIMEOUT_MILLIS,
            connectTimeoutMillis = CONNECT_TIMEOUT_MILLIS,
        )
    }

    internal fun buildRequest(
        image: EncodedScreenshot,
        categories: List<CategoryEntity>,
        nowMillis: Long,
        zoneId: ZoneId,
        jsonMode: Boolean,
    ): String {
        val userText = ScreenshotRecognitionPrompt.buildUserText(categories, nowMillis, zoneId)
        return DeepSeekPayloads.chatRequest(
            model = DeepSeekModel.FLASH,
            thinkingMode = DeepSeekThinkingMode.ENABLED,
            jsonOutput = jsonMode,
            messages = buildJsonArray {
                add(DeepSeekPayloads.textMessage("system", ScreenshotRecognitionPrompt.systemPrompt))
                // 图片只能放在 user 消息里。
                add(
                    buildJsonObject {
                        put("role", "user")
                        put(
                            "content",
                            buildJsonArray {
                                add(
                                    buildJsonObject {
                                        put("type", "text")
                                        put("text", userText)
                                    },
                                )
                                add(
                                    buildJsonObject {
                                        put("type", "image_url")
                                        put(
                                            "image_url",
                                            buildJsonObject {
                                                put("url", image.toDataUrl())
                                            },
                                        )
                                    },
                                )
                            },
                        )
                    },
                )
            },
        )
    }

    companion object {
        private const val CONNECT_TIMEOUT_MILLIS = 10_000
        private const val READ_TIMEOUT_MILLIS = 180_000
    }
}
