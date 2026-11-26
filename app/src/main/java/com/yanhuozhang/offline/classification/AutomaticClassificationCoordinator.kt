package com.yanhuozhang.offline.classification

import com.yanhuozhang.offline.core.RawObservation
import com.yanhuozhang.offline.core.WechatPageEvent
import com.yanhuozhang.offline.data.IngestionOutcome
import com.yanhuozhang.offline.data.LedgerRepository
import com.yanhuozhang.offline.data.ObservationIngestor
import com.yanhuozhang.offline.settings.SettingsRepository
import com.yanhuozhang.offline.system.SystemNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 自动入账之后的分类：本地规则没分出来的账单交给 DeepSeek，失败时发通知提醒手动分类。
 * 通知、短信和支付页截图识别都从这里入账或补全。
 */
class AutomaticClassificationCoordinator(
    private val ingestor: ObservationIngestor,
    private val repository: LedgerRepository,
    private val settingsRepository: SettingsRepository,
    private val classifier: DeepSeekCategoryClassifier,
    private val notificationManager: SystemNotificationManager,
    private val applicationScope: CoroutineScope,
) {
    private val runningRecordIds = mutableSetOf<Long>()
    private val rerunRecordIds = mutableSetOf<Long>()

    suspend fun ingest(
        raw: RawObservation,
        deferClassification: Boolean = false,
    ): IngestionOutcome {
        val outcome = ingestor.ingest(raw)
        return if (deferClassification) outcome else afterIngest(outcome)
    }

    suspend fun ingest(event: WechatPageEvent): IngestionOutcome {
        return afterIngest(ingestor.ingest(event))
    }

    suspend fun enrichRecordCounterparty(
        recordId: Long,
        sourceEventId: String,
        amountCents: Long,
        counterparty: String,
        observedAtMillis: Long,
    ): IngestionOutcome {
        val outcome = ingestor.enrichRecordCounterparty(
            recordId = recordId,
            sourceEventId = sourceEventId,
            amountCents = amountCents,
            counterparty = counterparty,
            observedAtMillis = observedAtMillis,
        )
        return afterIngest(outcome)
    }

    suspend fun enrichPendingEventCounterparty(
        eventId: Long,
        counterparty: String,
    ): Boolean {
        return ingestor.enrichPendingEventCounterparty(eventId, counterparty)
    }

    /** 通知入账阶段延后了分类（等待截图 OCR），若最终未补全到商家，调用此处继续原有分类流程。 */
    fun scheduleClassificationIfNeeded(outcome: IngestionOutcome) {
        afterIngest(outcome)
    }

    private fun afterIngest(outcome: IngestionOutcome): IngestionOutcome {
        if (outcome is IngestionOutcome.Attached && !outcome.needsRemoteClassification) {
            notificationManager.cancelClassificationRequired(outcome.recordId)
        }
        val recordId = when (outcome) {
            is IngestionOutcome.Created ->
                outcome.recordId.takeIf { outcome.needsRemoteClassification }
            is IngestionOutcome.Attached ->
                outcome.recordId.takeIf { outcome.needsRemoteClassification }
            else -> null
        }
        if (recordId != null && requestClassificationRun(recordId)) {
            launchClassification(recordId)
        }
        return outcome
    }

    private fun launchClassification(recordId: Long) {
        applicationScope.launch {
            try {
                while (true) {
                    classifyRecord(recordId)
                    val shouldRerun = synchronized(runningRecordIds) {
                        if (rerunRecordIds.remove(recordId)) {
                            true
                        } else {
                            runningRecordIds.remove(recordId)
                            false
                        }
                    }
                    if (!shouldRerun) {
                        break
                    }
                }
            } catch (error: Throwable) {
                synchronized(runningRecordIds) {
                    rerunRecordIds.remove(recordId)
                    runningRecordIds.remove(recordId)
                }
                throw error
            }
        }
    }

    private suspend fun classifyRecord(recordId: Long) {
        val context = repository.getRemoteClassificationContext(recordId) ?: return
        val settings = settingsRepository.settings.first()
        if (!settings.deepSeekReady) {
            if (repository.isUnclassifiedRecord(recordId)) {
                notificationManager.showClassificationRequired(
                    recordId,
                    "本地规则无法判断，且 DeepSeek 尚未启用，请手动选择分类",
                )
            } else {
                notificationManager.cancelClassificationRequired(recordId)
            }
            return
        }
        when (
            val result = classifier.classify(
                context = context,
                apiKey = settings.deepSeekApiKey,
                model = settings.deepSeekModel,
                thinkingMode = settings.deepSeekThinkingMode,
            )
        ) {
            is RemoteCategoryResult.Classified -> {
                val applied = repository.applyRemoteCategoryIfUnclassified(
                    recordId = recordId,
                    categoryId = result.categoryId,
                    nowMillis = System.currentTimeMillis(),
                )
                if (applied) {
                    notificationManager.cancelClassificationRequired(recordId)
                }
            }
            is RemoteCategoryResult.NeedsManualReview -> {
                if (repository.isUnclassifiedRecord(recordId)) {
                    notificationManager.showClassificationRequired(recordId, result.reason)
                } else {
                    notificationManager.cancelClassificationRequired(recordId)
                }
            }
        }
    }

    private fun requestClassificationRun(recordId: Long): Boolean {
        return synchronized(runningRecordIds) {
            if (runningRecordIds.add(recordId)) {
                true
            } else {
                rerunRecordIds.add(recordId)
                false
            }
        }
    }
}
