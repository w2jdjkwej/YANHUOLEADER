package com.yanhuozhang.offline.system

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.yanhuozhang.offline.YanHuoApplication
import com.yanhuozhang.offline.core.WechatNotificationParser
import com.yanhuozhang.offline.data.IngestionOutcome
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class WechatNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(statusBarNotification: StatusBarNotification) {
        val extras = statusBarNotification.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = (
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)
            )?.toString().orEmpty()
        val raw = NotificationObservationFactory.create(
            NotificationPayload(
                packageName = statusBarNotification.packageName,
                notificationKey = statusBarNotification.key,
                title = title,
                text = text,
                postedAtMillis = statusBarNotification.postTime,
            ),
        ) ?: return

        val application = applicationContext as YanHuoApplication
        val container = application.container
        container.applicationScope.launch {
            val parsedPayment = WechatNotificationParser.parseOrNull(raw)
                ?.takeIf { parsed -> parsed.canAutoRecord && parsed.amountCents != null }
            val merchantOcrSettings = container.settingsRepository.settings.first().merchantOcr
            val shouldAttemptMerchantOcr = parsedPayment != null &&
                container.merchantCaptureCoordinator.canAttemptCapture(merchantOcrSettings)

            val outcome = container.automaticClassificationCoordinator.ingest(
                raw = raw,
                deferClassification = shouldAttemptMerchantOcr,
            )
            if (outcome is IngestionOutcome.Pending) {
                container.notificationManager.showPending(outcome.eventId, outcome.reason)
            }

            val amountCents = parsedPayment?.amountCents ?: return@launch
            if (outcome is IngestionOutcome.Duplicate ||
                outcome is IngestionOutcome.Ignored ||
                outcome is IngestionOutcome.Unsupported
            ) {
                return@launch
            }

            val captureRequest = MerchantCaptureRequest(
                sourceEventId = "ocr-${raw.sourceEventId}",
                amountCents = amountCents,
                observedAtMillis = raw.observedAtMillis,
                settings = merchantOcrSettings,
            )
            if (!shouldAttemptMerchantOcr) {
                val reason = if (!merchantOcrSettings.enabled) {
                    "设置已关闭截图识别"
                } else {
                    "无障碍截屏服务未连接或不在微信前台"
                }
                container.merchantCaptureCoordinator.recordSkipped(captureRequest, reason)
                return@launch
            }

            val merchant = container.merchantCaptureCoordinator.captureMerchant(captureRequest)
            when (outcome) {
                is IngestionOutcome.Created -> {
                    enrichRecordOrClassify(
                        container = container,
                        recordId = outcome.recordId,
                        fallbackOutcome = outcome,
                        captureRequest = captureRequest,
                        merchant = merchant,
                    )
                }
                is IngestionOutcome.Attached -> {
                    enrichRecordOrClassify(
                        container = container,
                        recordId = outcome.recordId,
                        fallbackOutcome = outcome,
                        captureRequest = captureRequest,
                        merchant = merchant,
                    )
                }
                is IngestionOutcome.Pending -> {
                    if (merchant != null) {
                        val updated = container.automaticClassificationCoordinator
                            .enrichPendingEventCounterparty(outcome.eventId, merchant)
                        container.merchantCaptureCoordinator.recordOutcome(
                            captureRequest,
                            "待确认事件补全商家：event=${outcome.eventId}，商家=$merchant，已写入=$updated",
                        )
                    }
                }
                else -> Unit
            }
        }
    }

    private suspend fun enrichRecordOrClassify(
        container: com.yanhuozhang.offline.AppContainer,
        recordId: Long,
        fallbackOutcome: IngestionOutcome,
        captureRequest: MerchantCaptureRequest,
        merchant: String?,
    ) {
        if (merchant != null) {
            val enrichOutcome = container.automaticClassificationCoordinator.enrichRecordCounterparty(
                recordId = recordId,
                sourceEventId = captureRequest.sourceEventId,
                amountCents = captureRequest.amountCents,
                counterparty = merchant,
                observedAtMillis = System.currentTimeMillis(),
            )
            container.merchantCaptureCoordinator.recordOutcome(
                captureRequest,
                "回填结果：record=$recordId，金额=${captureRequest.amountCents}分，" +
                    "商家=$merchant，结果=${enrichOutcome::class.java.simpleName}",
            )
            if (enrichOutcome !is IngestionOutcome.Attached) {
                container.automaticClassificationCoordinator.scheduleClassificationIfNeeded(fallbackOutcome)
            }
        } else {
            container.merchantCaptureCoordinator.recordOutcome(
                captureRequest,
                "未识别到商家，按原账单继续分类：record=$recordId，金额=${captureRequest.amountCents}分",
            )
            container.automaticClassificationCoordinator.scheduleClassificationIfNeeded(fallbackOutcome)
        }
    }
}
