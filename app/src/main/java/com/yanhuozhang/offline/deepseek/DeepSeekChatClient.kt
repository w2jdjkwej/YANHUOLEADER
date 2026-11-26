package com.yanhuozhang.offline.deepseek

import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

sealed interface DeepSeekCallResult {
    data class Success(val body: String) : DeepSeekCallResult

    /** [statusCode] 为 null 表示没拿到 HTTP 响应（超时、断网等）。[reason] 可以直接展示给用户。 */
    data class Failure(val statusCode: Int?, val reason: String) : DeepSeekCallResult
}

/**
 * DeepSeek chat/completions 的一次 HTTP 往返，自动分类、消费月报和截图识别共用。
 *
 * 只负责发送请求、把常见失败翻译成中文提示；请求体怎么拼、回答怎么解析由各功能自己决定。
 * 协程被取消时会主动断开连接，阻塞中的读写随之立即结束。
 */
class DeepSeekChatClient(
    private val endpoint: String = API_URL,
) {
    private class HttpResponse(val statusCode: Int, val body: String)

    /**
     * @param purpose 出现在失败提示里的功能名，例如“截图识别”会得到“DeepSeek 截图识别超时……”。
     */
    suspend fun post(
        apiKey: String,
        requestBody: String,
        purpose: String,
        readTimeoutMillis: Int,
        connectTimeoutMillis: Int = DEFAULT_CONNECT_TIMEOUT_MILLIS,
    ): DeepSeekCallResult {
        return try {
            val response = exchange(apiKey, requestBody, readTimeoutMillis, connectTimeoutMillis)
            if (response.statusCode in 200..299) {
                DeepSeekCallResult.Success(response.body)
            } else {
                DeepSeekCallResult.Failure(
                    statusCode = response.statusCode,
                    reason = httpFailureReason(response.statusCode, response.body, purpose),
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            // 取消时会主动断开连接，阻塞的读写随之抛出 IOException；这种情况按取消处理。
            currentCoroutineContext().ensureActive()
            DeepSeekCallResult.Failure(statusCode = null, reason = networkFailureReason(error, purpose))
        }
    }

    private suspend fun exchange(
        apiKey: String,
        requestBody: String,
        readTimeoutMillis: Int,
        connectTimeoutMillis: Int,
    ): HttpResponse = coroutineScope {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = connectTimeoutMillis
            readTimeout = readTimeoutMillis
            doOutput = true
            setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
            setRequestProperty("Content-Type", "application/json")
        }
        // 阻塞的 socket 读写不响应协程取消：取消时主动断开连接，让它立刻结束。
        // 正常结束时这里同样会被取消，顺带关闭连接。
        val disconnectOnCancel = launch(Dispatchers.IO) {
            try {
                awaitCancellation()
            } finally {
                connection.disconnect()
            }
        }
        try {
            withContext(Dispatchers.IO) {
                val bytes = requestBody.toByteArray(Charsets.UTF_8)
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { output -> output.write(bytes) }
                val statusCode = connection.responseCode
                val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
                val text = stream?.bufferedReader(Charsets.UTF_8)?.use { reader -> reader.readText() }.orEmpty()
                HttpResponse(statusCode, text)
            }
        } finally {
            disconnectOnCancel.cancel()
        }
    }

    companion object {
        private const val API_URL = "https://api.deepseek.com/chat/completions"
        private const val DEFAULT_CONNECT_TIMEOUT_MILLIS = 5_000
        private const val MAX_API_MESSAGE_LENGTH = 120
        private val json = Json { ignoreUnknownKeys = true }

        internal fun httpFailureReason(statusCode: Int, body: String, purpose: String): String {
            return when (statusCode) {
                401 -> "DeepSeek API Key 无效，请在设置中检查"
                402 -> "DeepSeek 账户余额不足"
                429 -> "DeepSeek 请求过于频繁，请稍后重试"
                in 500..599 -> "DeepSeek 服务暂时不可用（HTTP $statusCode），请稍后重试"
                else -> "DeepSeek ${purpose}失败（HTTP $statusCode）" +
                    apiErrorMessage(body)?.let { message -> "：$message" }.orEmpty()
            }
        }

        internal fun networkFailureReason(error: Exception, purpose: String): String {
            return when (error) {
                is SocketTimeoutException -> "DeepSeek ${purpose}超时，请稍后重试"
                is UnknownHostException -> "网络不可用，无法连接 DeepSeek"
                else -> error.message?.takeIf { message -> message.isNotBlank() }
                    ?: "DeepSeek ${purpose}请求异常"
            }
        }

        private fun apiErrorMessage(body: String): String? {
            return try {
                json.parseToJsonElement(body).jsonObject["error"]
                    ?.jsonObject
                    ?.get("message")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?.take(MAX_API_MESSAGE_LENGTH)
            } catch (_: Exception) {
                null
            }
        }
    }
}
