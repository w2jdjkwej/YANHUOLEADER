package com.yanhuozhang.offline.system

import com.yanhuozhang.offline.settings.MerchantOcrSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 由无障碍服务提供的轻量截屏能力：不读取微信 UI 节点树，只负责判断是否在微信前台、截屏 OCR 和写诊断日志。
 */
internal interface WechatPaymentCaptureHost {
    fun isWechatInForeground(): Boolean
    suspend fun readMerchantFromScreen(request: MerchantOcrRequest): MerchantOcrResult
    fun recordDiagnostic(message: String, paymentPage: Boolean = false)
}

internal data class MerchantCaptureRequest(
    val sourceEventId: String,
    val amountCents: Long,
    val observedAtMillis: Long,
    val settings: MerchantOcrSettings,
)

/**
 * 微信支付通知驱动的商家截图识别协调器。
 *
 * 收到“微信支付：已支付￥XX.XX”通知后，若无障碍服务已连接且微信在前台，
 * 在短窗口内最多截屏 3 次并用本地 ML Kit OCR 与通知金额交叉校验，提取商家名。
 * 整个过程不读取微信无障碍节点树，避免随微信改版失效。
 */
class WechatMerchantCaptureCoordinator internal constructor(
    private val debugLogWriter: (sourceEventId: String, message: String) -> Unit = { _, _ -> },
    private val sleep: suspend (Long) -> Unit = { millis -> delay(millis) },
    private val initialDelayMillis: Long = INITIAL_CAPTURE_DELAY_MILLIS,
    private val retryDelayMillis: Long = RETRY_CAPTURE_DELAY_MILLIS,
    private val maxAttempts: Int = MAXIMUM_CAPTURE_ATTEMPTS,
    private val attemptTimeoutMillis: Long = ATTEMPT_TIMEOUT_MILLIS,
) {
    @Volatile
    private var host: WechatPaymentCaptureHost? = null

    internal fun attachHost(captureHost: WechatPaymentCaptureHost) {
        host = captureHost
    }

    internal fun detachHost(captureHost: WechatPaymentCaptureHost) {
        if (host === captureHost) {
            host = null
        }
    }

    fun canAttemptCapture(settings: MerchantOcrSettings): Boolean {
        if (!settings.enabled) {
            return false
        }
        val currentHost = host ?: return false
        return currentHost.isWechatInForeground()
    }

    internal suspend fun recordSkipped(
        request: MerchantCaptureRequest,
        reason: String,
    ) {
        val message = "跳过截图识别：金额=${request.amountCents}分，$reason"
        host?.recordDiagnostic(message, paymentPage = true)
        writeDebugLog(request, message)
    }

    internal suspend fun captureMerchant(request: MerchantCaptureRequest): String? {
        if (!request.settings.enabled) {
            recordSkipped(request, "设置已关闭截图识别")
            return null
        }
        val currentHost = host
        if (currentHost == null) {
            recordSkipped(request, "无障碍截屏服务未连接")
            return null
        }
        if (!currentHost.isWechatInForeground()) {
            recordSkipped(request, "当前息屏或不在微信前台")
            return null
        }

        val startMessage = "收到支付通知，准备截屏识别商家：金额=${request.amountCents}分"
        currentHost.recordDiagnostic(startMessage, paymentPage = true)
        writeDebugLog(request, startMessage)

        for (attempt in 1..maxAttempts) {
            val waitMillis = if (attempt == 1) initialDelayMillis else retryDelayMillis
            if (waitMillis > 0L) {
                sleep(waitMillis)
            }
            if (!currentHost.isWechatInForeground()) {
                val leftMessage = "第${attempt}次截屏前已离开微信前台，停止识别"
                currentHost.recordDiagnostic(leftMessage, paymentPage = true)
                writeDebugLog(request, leftMessage)
                return null
            }

            val ocrRequest = MerchantOcrRequest(
                sourceEventId = request.sourceEventId,
                amountCents = request.amountCents,
                observedAtMillis = request.observedAtMillis + attempt,
                settings = request.settings,
            )
            val result = try {
                withTimeoutOrNull(attemptTimeoutMillis) {
                    currentHost.readMerchantFromScreen(ocrRequest)
                } ?: MerchantOcrResult(null, "单次截屏识别超时", retryable = true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: RuntimeException) {
                MerchantOcrResult(
                    merchant = null,
                    summary = "截屏识别异常：${failure::class.java.simpleName} ${failure.message.orEmpty()}",
                    retryable = false,
                )
            }

            val attemptMessage = "第${attempt}次截图识别：金额=${request.amountCents}分，${result.summary}"
            currentHost.recordDiagnostic(attemptMessage, paymentPage = true)
            writeDebugLog(request, attemptMessage)

            if (result.merchant != null) {
                return result.merchant
            }
            if (!result.retryable) {
                return null
            }
        }
        return null
    }

    internal suspend fun recordOutcome(
        request: MerchantCaptureRequest,
        message: String,
    ) {
        host?.recordDiagnostic(message, paymentPage = true)
        writeDebugLog(request, message)
    }

    private suspend fun writeDebugLog(
        request: MerchantCaptureRequest,
        message: String,
    ) {
        if (!request.settings.debugEnabled) {
            return
        }
        withContext(Dispatchers.IO) {
            debugLogWriter(request.sourceEventId, message)
        }
    }

    companion object {
        // 通知与支付成功页渲染往往几乎同时到达，稍微等待一帧避免截到密码框收起的过渡动画。
        internal const val INITIAL_CAPTURE_DELAY_MILLIS = 250L

        // Android 限制无障碍连续截屏最小间隔约 1 秒，重试间隔留出余量。
        internal const val RETRY_CAPTURE_DELAY_MILLIS = 1_100L
        internal const val MAXIMUM_CAPTURE_ATTEMPTS = 3
        internal const val ATTEMPT_TIMEOUT_MILLIS = 4_000L
    }
}
