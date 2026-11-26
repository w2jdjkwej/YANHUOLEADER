package com.yanhuozhang.offline.system

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import com.yanhuozhang.offline.YanHuoApplication
import com.yanhuozhang.offline.settings.MerchantOcrSettings
import java.io.FileDescriptor
import java.io.PrintWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 极简无障碍服务：不再读取或遍历微信界面节点，只保留三项稳定职责：
 * 1. 连接后转为前台服务，防止 HyperOS 在微信启动时冻结本进程；
 * 2. 轻量判断当前是否亮屏且微信位于前台（仅检查窗口包名，不遍历节点树）；
 * 3. 响应微信支付通知触发的截屏请求，用本地 ML Kit OCR 提取商家名。
 */
class WechatPaymentAccessibilityService : AccessibilityService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val diagnosticLock = Any()
    private val diagnosticHistory = ArrayDeque<String>()
    private var lastPaymentDiagnostic = "尚未触发微信支付截图识别"
    private var merchantScreenshotReader: MerchantScreenshotReader? = null
    private var merchantOcrSettings = MerchantOcrSettings()
    private var settingsCollection: Job? = null

    @Volatile
    private var lastWechatEventUptimeMillis = 0L

    private val captureHost = object : WechatPaymentCaptureHost {
        override fun isWechatInForeground(): Boolean = this@WechatPaymentAccessibilityService.isWechatInForeground()

        override suspend fun readMerchantFromScreen(request: MerchantOcrRequest): MerchantOcrResult =
            this@WechatPaymentAccessibilityService.readMerchantFromScreen(request)

        override fun recordDiagnostic(message: String, paymentPage: Boolean) =
            this@WechatPaymentAccessibilityService.recordDiagnostic(message, paymentPage)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val application = applicationContext as YanHuoApplication
        enterForeground(application)
        settingsCollection?.cancel()
        settingsCollection = serviceScope.launch {
            application.container.settingsRepository.settings.collect { settings ->
                merchantOcrSettings = settings.merchantOcr
            }
        }
        application.container.merchantCaptureCoordinator.attachHost(captureHost)
        recordDiagnostic("微信支付截图识别服务已连接（已停用无障碍节点读取）")
    }

    /**
     * HyperOS 的冻结机制会在微信启动时冻结后台应用（包括本服务所在进程），导致通知或截屏延迟。
     * 前台服务的进程不会被冻结；进入失败时只记录诊断，服务照常运行。
     */
    private fun enterForeground(application: YanHuoApplication) {
        try {
            startForeground(
                SystemNotificationManager.PAYMENT_READER_NOTIFICATION_ID,
                application.container.notificationManager.paymentReaderNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
            recordDiagnostic("已转为前台服务，避免后台冻结")
        } catch (failure: RuntimeException) {
            recordDiagnostic("转为前台服务失败：${failure::class.java.simpleName} ${failure.message.orEmpty()}")
            Log.w(TAG, "无法转为前台服务", failure)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) {
            return
        }
        if (event.packageName?.toString() == WECHAT_PACKAGE) {
            lastWechatEventUptimeMillis = SystemClock.uptimeMillis()
        }
    }

    private fun isWechatInForeground(): Boolean {
        val powerManager = getSystemService(PowerManager::class.java)
        if (powerManager != null && !powerManager.isInteractive) {
            return false
        }
        val topAppPackage = resolveTopApplicationPackage()
        if (topAppPackage != null) {
            return topAppPackage == WECHAT_PACKAGE
        }
        val activePackage = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
        if (activePackage != null) {
            return activePackage == WECHAT_PACKAGE
        }
        val lastEvent = lastWechatEventUptimeMillis
        return lastEvent > 0L && SystemClock.uptimeMillis() - lastEvent <= RECENT_WECHAT_EVENT_GRACE_MILLIS
    }

    /**
     * 仅检查窗口列表中最高层应用窗口的包名，不调用任何子节点遍历。
     * 微信支付通知弹出横幅时，顶层系统窗口可能是 SystemUI，而应用窗口仍然是微信，因此只看 TYPE_APPLICATION。
     */
    private fun resolveTopApplicationPackage(): String? {
        return runCatching {
            val topAppWindow = windows.orEmpty()
                .filter { window -> window.type == AccessibilityWindowInfo.TYPE_APPLICATION }
                .maxWithOrNull(
                    compareBy<AccessibilityWindowInfo> { window -> window.isActive }
                        .thenBy { window -> window.isFocused }
                        .thenBy { window -> window.layer },
                )
            topAppWindow?.root?.packageName?.toString()
        }.getOrNull()
    }

    private suspend fun readMerchantFromScreen(request: MerchantOcrRequest): MerchantOcrResult {
        val application = applicationContext as YanHuoApplication
        val reader = merchantScreenshotReader
            ?: MerchantScreenshotReader(this, application.container.merchantOcrDebugStore)
                .also { created -> merchantScreenshotReader = created }
        return reader.read(request)
    }

    private fun recordDiagnostic(message: String, paymentPage: Boolean = false) {
        val entry = "${System.currentTimeMillis()}: ${message.take(1_200)}"
        synchronized(diagnosticLock) {
            if (diagnosticHistory.size >= MAXIMUM_DIAGNOSTIC_COUNT) {
                diagnosticHistory.removeFirst()
            }
            diagnosticHistory.addLast(entry)
            if (paymentPage) {
                lastPaymentDiagnostic = entry
            }
        }
        Log.i(TAG, message)
    }

    override fun dump(fd: FileDescriptor?, writer: PrintWriter?, args: Array<out String>?) {
        writer ?: return
        val snapshot: List<String>
        val lastPayment: String
        synchronized(diagnosticLock) {
            snapshot = diagnosticHistory.toList()
            lastPayment = lastPaymentDiagnostic
        }
        writer.println("Payment screenshot reader diagnostics")
        writer.println("Mode: notification-driven screenshot OCR (no accessibility node traversal)")
        writer.println("Last payment: $lastPayment")
        writer.println("WeChat foreground: ${isWechatInForeground()}")
        writer.println(
            "Merchant OCR: enabled=${merchantOcrSettings.enabled}, debug=${merchantOcrSettings.debugEnabled}, " +
                "crop=${merchantOcrSettings.cropTopPercent}%-${merchantOcrSettings.cropBottomPercent}%",
        )
        for (entry in snapshot) {
            writer.println(entry)
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        detachFromCoordinator()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        detachFromCoordinator()
        serviceScope.cancel()
        merchantScreenshotReader?.close()
        merchantScreenshotReader = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun detachFromCoordinator() {
        val application = applicationContext as? YanHuoApplication ?: return
        application.container.merchantCaptureCoordinator.detachHost(captureHost)
    }

    companion object {
        private const val TAG = "YanHuoPaymentPage"
        private const val WECHAT_PACKAGE = "com.tencent.mm"
        private const val RECENT_WECHAT_EVENT_GRACE_MILLIS = 5_000L
        private const val MAXIMUM_DIAGNOSTIC_COUNT = 64
    }
}
