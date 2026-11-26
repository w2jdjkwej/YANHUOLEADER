package com.yanhuozhang.offline.deepseek

import com.yanhuozhang.offline.settings.DeepSeekModel
import com.yanhuozhang.offline.settings.DeepSeekThinkingMode
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class DeepSeekChatClientTest {
    @Test
    fun `common http failures get the same friendly message for every feature`() {
        assertEquals(
            "DeepSeek API Key 无效，请在设置中检查",
            DeepSeekChatClient.httpFailureReason(401, "", "分类"),
        )
        assertEquals("DeepSeek 账户余额不足", DeepSeekChatClient.httpFailureReason(402, "", "月度分析"))
        assertEquals(
            "DeepSeek 请求过于频繁，请稍后重试",
            DeepSeekChatClient.httpFailureReason(429, "", "截图识别"),
        )
        assertEquals(
            "DeepSeek 服务暂时不可用（HTTP 503），请稍后重试",
            DeepSeekChatClient.httpFailureReason(503, "", "分类"),
        )
    }

    @Test
    fun `other http failures name the feature and append the api message`() {
        val body = """{"error":{"message":"Invalid request"}}"""

        assertEquals(
            "DeepSeek 截图识别失败（HTTP 400）：Invalid request",
            DeepSeekChatClient.httpFailureReason(400, body, "截图识别"),
        )
        assertEquals(
            "DeepSeek 月度分析失败（HTTP 422）",
            DeepSeekChatClient.httpFailureReason(422, "not json", "月度分析"),
        )
    }

    @Test
    fun `network failures are described by feature`() {
        assertEquals(
            "DeepSeek 分类超时，请稍后重试",
            DeepSeekChatClient.networkFailureReason(SocketTimeoutException(), "分类"),
        )
        assertEquals(
            "网络不可用，无法连接 DeepSeek",
            DeepSeekChatClient.networkFailureReason(UnknownHostException(), "分类"),
        )
        assertEquals(
            "DeepSeek 截图识别请求异常",
            DeepSeekChatClient.networkFailureReason(IOException(), "截图识别"),
        )
    }

    @Test
    fun `chat request puts feature parameters before response format`() {
        val request = DeepSeekPayloads.chatRequest(
            model = DeepSeekModel.FLASH,
            thinkingMode = DeepSeekThinkingMode.DISABLED,
            jsonOutput = true,
            messages = buildJsonArray { add(DeepSeekPayloads.textMessage("user", "hi")) },
        ) {
            put("temperature", 0.1)
        }

        assertEquals(
            """{"model":"deepseek-flash","thinking":{"type":"disabled"},"temperature":0.1,""" +
                """"response_format":{"type":"json_object"},"messages":[{"role":"user","content":"hi"}]}""",
            request,
        )
    }

    @Test
    fun `json output can be left out`() {
        val request = Json.parseToJsonElement(
            DeepSeekPayloads.chatRequest(
                model = DeepSeekModel.FLASH,
                thinkingMode = DeepSeekThinkingMode.ENABLED,
                jsonOutput = false,
                messages = buildJsonArray { },
            ),
        ).jsonObject

        assertFalse("response_format" in request)
    }

    @Test
    fun `first choice exposes content and finish reason`() {
        val choice = DeepSeekPayloads.firstChoice(
            """{"choices":[{"finish_reason":"stop","message":{"content":"{\"a\":1}"}}]}""",
        )

        assertEquals("""{"a":1}""", choice?.messageContent())
        assertEquals("stop", choice?.finishReason())
        assertNull(DeepSeekPayloads.firstChoice("""{"choices":[]}"""))
    }

    @Test
    fun `json object is extracted from fenced or chatty answers`() {
        assertEquals(
            """{"a":1}""",
            DeepSeekPayloads.extractJsonObject("```json\n{\"a\":1}\n```"),
        )
        assertEquals(
            """{"a":{"b":2}}""",
            DeepSeekPayloads.extractJsonObject("结果如下：{\"a\":{\"b\":2}} 以上"),
        )
        assertNull(DeepSeekPayloads.extractJsonObject("没有 JSON"))
        assertEquals(
            "1",
            Json.parseToJsonElement(DeepSeekPayloads.extractJsonObject("{\"a\":1}")!!)
                .jsonObject.getValue("a").jsonPrimitive.content,
        )
    }
}
