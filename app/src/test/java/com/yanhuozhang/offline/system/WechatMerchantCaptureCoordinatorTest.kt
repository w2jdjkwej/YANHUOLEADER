package com.yanhuozhang.offline.system

import com.yanhuozhang.offline.settings.MerchantOcrSettings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WechatMerchantCaptureCoordinatorTest {
    private class FakeCaptureHost(
        var inForeground: Boolean = true,
        private val results: ArrayDeque<MerchantOcrResult> = ArrayDeque(),
    ) : WechatPaymentCaptureHost {
        var readCalls = 0
        val diagnostics = mutableListOf<String>()

        override fun isWechatInForeground(): Boolean = inForeground

        override suspend fun readMerchantFromScreen(request: MerchantOcrRequest): MerchantOcrResult {
            readCalls += 1
            return if (results.isEmpty()) {
                MerchantOcrResult(null, "无结果", retryable = false)
            } else {
                results.removeFirst()
            }
        }

        override fun recordDiagnostic(message: String, paymentPage: Boolean) {
            diagnostics += message
        }
    }

    @Test
    fun `returns merchant on first attempt without extra retries`() = runBlocking {
        val delays = mutableListOf<Long>()
        val host = FakeCaptureHost(
            results = ArrayDeque(listOf(MerchantOcrResult("京东", "识别到商家=京东", retryable = false))),
        )
        val coordinator = WechatMerchantCaptureCoordinator(
            sleep = { millis -> delays += millis },
        ).apply { attachHost(host) }

        val merchant = coordinator.captureMerchant(request())

        assertEquals("京东", merchant)
        assertEquals(1, host.readCalls)
        assertEquals(listOf(WechatMerchantCaptureCoordinator.INITIAL_CAPTURE_DELAY_MILLIS), delays)
    }

    @Test
    fun `retries when first screenshot hits secure window and succeeds on second attempt`() = runBlocking {
        val delays = mutableListOf<Long>()
        val host = FakeCaptureHost(
            results = ArrayDeque(
                listOf(
                    MerchantOcrResult(null, "截图为黑屏，可能是安全窗口", retryable = true),
                    MerchantOcrResult("瑞幸咖啡", "识别到商家=瑞幸咖啡", retryable = false),
                ),
            ),
        )
        val coordinator = WechatMerchantCaptureCoordinator(
            sleep = { millis -> delays += millis },
        ).apply { attachHost(host) }

        val merchant = coordinator.captureMerchant(request())

        assertEquals("瑞幸咖啡", merchant)
        assertEquals(2, host.readCalls)
        assertEquals(
            listOf(
                WechatMerchantCaptureCoordinator.INITIAL_CAPTURE_DELAY_MILLIS,
                WechatMerchantCaptureCoordinator.RETRY_CAPTURE_DELAY_MILLIS,
            ),
            delays,
        )
    }

    @Test
    fun `stops immediately when user leaves wechat before retry`() = runBlocking {
        val host = FakeCaptureHost(
            results = ArrayDeque(
                listOf(
                    MerchantOcrResult(null, "当前画面不是支付成功页", retryable = true),
                    MerchantOcrResult("不应读取", "识别到商家=不应读取", retryable = false),
                ),
            ),
        )
        var sleepCount = 0
        val coordinator = WechatMerchantCaptureCoordinator(
            sleep = {
                sleepCount += 1
                if (sleepCount == 2) {
                    host.inForeground = false
                }
            },
        ).apply { attachHost(host) }

        val merchant = coordinator.captureMerchant(request())

        assertNull(merchant)
        assertEquals(1, host.readCalls)
        assertTrue(host.diagnostics.any { line -> line.contains("已离开微信前台") })
    }

    @Test
    fun `does not retry non-retryable screenshot permission failure`() = runBlocking {
        val host = FakeCaptureHost(
            results = ArrayDeque(
                listOf(
                    MerchantOcrResult(null, "截图失败：无截图权限", retryable = false),
                    MerchantOcrResult("京东", "识别到商家=京东", retryable = false),
                ),
            ),
        )
        val coordinator = WechatMerchantCaptureCoordinator(sleep = {}).apply { attachHost(host) }

        val merchant = coordinator.captureMerchant(request())

        assertNull(merchant)
        assertEquals(1, host.readCalls)
    }

    @Test
    fun `skips screenshot when disabled, disconnected, or not in foreground`() = runBlocking {
        val debugLogs = mutableListOf<String>()
        val coordinator = WechatMerchantCaptureCoordinator(
            debugLogWriter = { _, message -> debugLogs += message },
            sleep = {},
        )

        assertFalse(coordinator.canAttemptCapture(MerchantOcrSettings(enabled = true)))
        assertNull(coordinator.captureMerchant(request(debugEnabled = true)))

        val host = FakeCaptureHost(inForeground = false)
        coordinator.attachHost(host)
        assertFalse(coordinator.canAttemptCapture(MerchantOcrSettings(enabled = true)))
        assertNull(coordinator.captureMerchant(request(debugEnabled = true)))

        host.inForeground = true
        assertFalse(coordinator.canAttemptCapture(MerchantOcrSettings(enabled = false)))
        assertNull(coordinator.captureMerchant(request(enabled = false, debugEnabled = true)))

        assertEquals(0, host.readCalls)
        assertEquals(3, debugLogs.size)
    }

    private fun request(
        enabled: Boolean = true,
        debugEnabled: Boolean = false,
    ): MerchantCaptureRequest {
        return MerchantCaptureRequest(
            sourceEventId = "ocr-notification-1",
            amountCents = 990L,
            observedAtMillis = 1_000_000L,
            settings = MerchantOcrSettings(enabled = enabled, debugEnabled = debugEnabled),
        )
    }
}
