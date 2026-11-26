package com.yanhuozhang.offline.deepseek

import com.yanhuozhang.offline.settings.DeepSeekModel
import com.yanhuozhang.offline.settings.DeepSeekThinkingMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** 三个 DeepSeek 功能共用的请求骨架和回答拆解。 */
internal object DeepSeekPayloads {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * 拼出 chat/completions 请求体：模型、思考模式、可选的 JSON Output 和消息列表；
     * [extra] 补充 temperature、max_tokens 这类各功能自己的参数。
     */
    fun chatRequest(
        model: DeepSeekModel,
        thinkingMode: DeepSeekThinkingMode,
        jsonOutput: Boolean,
        messages: JsonArray,
        extra: JsonObjectBuilder.() -> Unit = {},
    ): String {
        return buildJsonObject {
            put("model", model.apiValue)
            put(
                "thinking",
                buildJsonObject {
                    put("type", thinkingMode.apiValue)
                },
            )
            extra()
            if (jsonOutput) {
                put(
                    "response_format",
                    buildJsonObject {
                        put("type", "json_object")
                    },
                )
            }
            put("messages", messages)
        }.toString()
    }

    fun textMessage(role: String, content: String): JsonObject {
        return buildJsonObject {
            put("role", role)
            put("content", content)
        }
    }

    /**
     * 回答里的第一个 choice；没有 choice 时返回 null。
     * 响应体不是合法 JSON 时抛出异常，由调用方按“返回内容无法解析”处理。
     */
    fun firstChoice(responseBody: String): JsonObject? {
        val response = json.parseToJsonElement(responseBody).jsonObject
        return response["choices"]?.jsonArray?.firstOrNull()?.jsonObject
    }

    /** 从回答正文里取出 JSON 对象，兼容模型用 ```json 代码块包起来或前后带说明文字的情况。 */
    fun extractJsonObject(contentText: String): String? {
        var normalized = contentText.trim()
        if (normalized.startsWith("```")) {
            normalized = normalized.substringAfter('\n', "")
            normalized = normalized.substringBeforeLast("```").trim()
        }
        val firstBrace = normalized.indexOf('{')
        val lastBrace = normalized.lastIndexOf('}')
        if (firstBrace < 0 || lastBrace <= firstBrace) {
            return null
        }
        return normalized.substring(firstBrace, lastBrace + 1)
    }
}

/** choice 里 message.content 的文本。 */
internal fun JsonObject.messageContent(): String? {
    return this["message"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
}

internal fun JsonObject.finishReason(): String? {
    return this["finish_reason"]?.jsonPrimitive?.contentOrNull
}
