package com.yanhuozhang.offline.data

import androidx.room.withTransaction
import com.yanhuozhang.offline.core.AccountingType
import com.yanhuozhang.offline.core.EventSource
import com.yanhuozhang.offline.core.LedgerTime
import com.yanhuozhang.offline.core.MatchCandidate
import com.yanhuozhang.offline.core.MatchDecision
import com.yanhuozhang.offline.core.MoneyParser
import com.yanhuozhang.offline.core.ObservationKind
import com.yanhuozhang.offline.core.ParsedObservation
import com.yanhuozhang.offline.core.PaymentChannel
import com.yanhuozhang.offline.core.RawObservation
import com.yanhuozhang.offline.core.SourceFingerprint
import com.yanhuozhang.offline.core.StatisticsEffect
import com.yanhuozhang.offline.core.TransactionDirection
import com.yanhuozhang.offline.core.TransactionMatcher
import com.yanhuozhang.offline.core.WechatNotificationParser
import com.yanhuozhang.offline.core.WechatPageEvent
import com.yanhuozhang.offline.core.WechatSmsParser
import com.yanhuozhang.offline.core.toParsedObservation
import java.time.ZoneId

sealed interface IngestionOutcome {
    data class Created(
        val recordId: Long,
        val needsRemoteClassification: Boolean = false,
    ) : IngestionOutcome

    data class Attached(
        val recordId: Long,
        val needsRemoteClassification: Boolean = false,
    ) : IngestionOutcome

    data class Pending(val eventId: Long, val reason: String) : IngestionOutcome
    data object Duplicate : IngestionOutcome
    data object Ignored : IngestionOutcome
    data object Unsupported : IngestionOutcome
}

/**
 * 自动入账：把微信通知、支付结果短信、银行短信和微信界面上读到的交易写进账本。
 *
 * 通知和短信是文本，先按来源解析；微信支付页和红包在读取界面节点时已经拆好字段（[WechatPageEvent]）。
 * 之后统一查重、跨来源合并到已有账单、新建账单，或者生成待确认事件。
 * 手动记账、编辑和处理待确认在 [LedgerRepository]。
 */
class ObservationIngestor(
    private val database: AppDatabase,
    private val zoneId: ZoneId = LedgerTime.zone,
) {
    /** 微信通知、支付结果短信和银行短信：先按来源解析文本。 */
    suspend fun ingest(raw: RawObservation): IngestionOutcome {
        val parsed = parseText(raw) ?: return IngestionOutcome.Unsupported
        return ingest(parsed, SourceFingerprint.create(raw))
    }

    /** 微信支付成功页截图识别结果：按跨来源匹配规则入账或补全。 */
    suspend fun ingest(event: WechatPageEvent): IngestionOutcome {
        return ingest(event.toParsedObservation(), SourceFingerprint.create(event))
    }

    /**
     * 通知驱动的截图 OCR 补全：直接将识别到的商家回填到指定账单，避免同金额多笔交易时产生歧义。
     * 只在目标账单仍有效、金额一致且交易对象为空时回填，绝不覆盖已有交易对象。
     */
    suspend fun enrichRecordCounterparty(
        recordId: Long,
        sourceEventId: String,
        amountCents: Long,
        counterparty: String,
        observedAtMillis: Long,
    ): IngestionOutcome {
        val trimmed = counterparty.trim()
        if (trimmed.isEmpty()) {
            return IngestionOutcome.Unsupported
        }
        val event = WechatPageEvent.Payment(
            sourceEventId = sourceEventId,
            amountCents = amountCents,
            counterparty = trimmed,
            observedAtMillis = observedAtMillis,
        )
        val parsed = event.toParsedObservation()
        val fingerprint = SourceFingerprint.create(event)
        return database.withTransaction {
            if (database.ignoredFingerprintDao().exists(fingerprint)) {
                return@withTransaction IngestionOutcome.Ignored
            }
            if (database.eventDao().fingerprintExists(fingerprint)) {
                return@withTransaction IngestionOutcome.Duplicate
            }
            val record = database.ledgerDao().findById(recordId)
                ?: return@withTransaction IngestionOutcome.Unsupported
            if (record.status != LedgerStatus.ACTIVE || record.amountCents != amountCents) {
                return@withTransaction IngestionOutcome.Unsupported
            }
            if (!record.counterparty.isNullOrBlank()) {
                return@withTransaction IngestionOutcome.Duplicate
            }
            DatabaseSeeder.seedDefaultCategories(database.categoryDao())
            attachEvent(parsed, fingerprint, recordId)
        }
    }

    /** 为待确认的微信支付事件补全空白商家名，方便用户在待确认页识别是哪一笔消费。 */
    suspend fun enrichPendingEventCounterparty(
        eventId: Long,
        counterparty: String,
    ): Boolean {
        val trimmed = counterparty.trim()
        if (trimmed.isEmpty()) {
            return false
        }
        return database.withTransaction {
            val event = database.eventDao().findById(eventId) ?: return@withTransaction false
            if (event.status != EventStatus.PENDING || !event.counterparty.isNullOrBlank()) {
                return@withTransaction false
            }
            database.eventDao().update(event.copy(counterparty = trimmed))
            true
        }
    }

    private suspend fun ingest(parsed: ParsedObservation, fingerprint: String): IngestionOutcome {
        return database.withTransaction {
            if (database.ignoredFingerprintDao().exists(fingerprint)) {
                return@withTransaction IngestionOutcome.Ignored
            }
            if (database.eventDao().fingerprintExists(fingerprint)) {
                return@withTransaction IngestionOutcome.Duplicate
            }

            // 首次启动时预设分类由 YanHuoApplication 在后台写入，通知或无障碍服务可能先收到交易。
            // 在同一事务里补齐，保证“未分类”一定存在；已有分类时这里只是一次计数查询。
            DatabaseSeeder.seedDefaultCategories(database.categoryDao())
            val candidates = findCandidates(parsed)
            when (val decision = TransactionMatcher.match(parsed, false, candidates)) {
                MatchDecision.DuplicateEvent -> IngestionOutcome.Duplicate
                MatchDecision.CreateRecord -> createRecordAndEvent(parsed, fingerprint)
                is MatchDecision.AttachToRecord -> attachEvent(parsed, fingerprint, decision.recordId)
                is MatchDecision.NeedConfirmation -> createPendingEvent(parsed, fingerprint, decision.reason)
            }
        }
    }

    private fun parseText(raw: RawObservation): ParsedObservation? {
        return when (raw.source) {
            EventSource.WECHAT_NOTIFICATION -> WechatNotificationParser.parseOrNull(raw)
            EventSource.WECHAT_SMS -> WechatSmsParser.parseOrNull(raw, zoneId)
            EventSource.BANK_SMS -> parseBankSms(raw)
            // 支付页和红包走 ingest(WechatPageEvent)；手动记账不经过自动入账。
            EventSource.WECHAT_PAYMENT_PAGE,
            EventSource.MANUAL,
            -> null
        }
    }

    private fun parseBankSms(raw: RawObservation): ParsedObservation {
        val isOutgoing = listOf("支出", "消费", "扣款").any(raw.content::contains)
        return ParsedObservation(
            source = raw.source,
            sourceEventId = raw.sourceEventId,
            rawText = raw.content,
            amountCents = MoneyParser.parseCents(raw.content),
            direction = if (isOutgoing) TransactionDirection.OUT else null,
            kind = ObservationKind.UNKNOWN,
            transactionTimeMillis = null,
            observedAtMillis = raw.observedAtMillis,
            canAutoRecord = false,
        )
    }

    private suspend fun findCandidates(parsed: ParsedObservation): List<MatchCandidate> {
        val amountCents = parsed.amountCents ?: return emptyList()
        val direction = parsed.direction ?: return emptyList()
        val transactionTimeMillis = parsed.transactionTimeMillis ?: return emptyList()

        val records = database.ledgerDao().findMatchCandidates(
            amountCents = amountCents,
            direction = direction,
            paymentChannel = PaymentChannel.WECHAT,
            startTimeMillis = transactionTimeMillis - TransactionMatcher.MATCH_WINDOW_MILLIS,
            endTimeMillis = transactionTimeMillis + TransactionMatcher.MATCH_WINDOW_MILLIS,
        )
        val recordIds = records.map { record -> record.id }
        val eventsByRecordId = if (recordIds.isEmpty()) {
            emptyMap()
        } else {
            database.eventDao().findByRecordIds(recordIds)
                .filter { event -> event.recordId != null }
                .groupBy { event -> requireNotNull(event.recordId) }
        }

        return records.map { record ->
            val events = eventsByRecordId[record.id].orEmpty()
            MatchCandidate(
                recordId = record.id,
                amountCents = record.amountCents,
                direction = record.direction,
                transactionTimeMillis = record.transactionTimeMillis,
                paymentChannel = record.paymentChannel,
                observedSources = events.map { event -> event.source }.toSet(),
                counterparty = record.counterparty,
                incompletePaymentPageEventIds = events.asSequence()
                    .filter { event -> event.source == EventSource.WECHAT_PAYMENT_PAGE }
                    .filter { event -> event.counterparty.isNullOrBlank() }
                    .map { event -> event.sourceEventId }
                    .toSet(),
            )
        }
    }

    private suspend fun createRecordAndEvent(
        parsed: ParsedObservation,
        fingerprint: String,
    ): IngestionOutcome.Created {
        val amountCents = requireNotNull(parsed.amountCents)
        val transactionTimeMillis = requireNotNull(parsed.transactionTimeMillis)
        val personalRule = PersonalRuleMatcher.findMatch(
            rules = database.ruleDao().getActive(),
            observation = parsed,
            paymentChannel = PaymentChannel.WECHAT,
        )
        val localCategory = if (personalRule == null) {
            database.categoryDao().findLocalCategory(parsed.counterparty, parsed.rawText)
        } else {
            null
        }
        val categoryId = personalRule?.categoryId
            ?: localCategory?.id
            ?: database.categoryDao().findUncategorizedExpense()?.id
        val needsRemoteClassification = personalRule == null && localCategory == null
        val recordId = database.ledgerDao().insert(
            LedgerRecordEntity(
                amountCents = amountCents,
                direction = TransactionDirection.OUT,
                accountingType = personalRule?.accountingType ?: AccountingType.EXPENSE,
                statisticsEffect = personalRule?.statisticsEffect ?: StatisticsEffect.ADD_EXPENSE,
                categoryId = categoryId,
                paymentChannel = PaymentChannel.WECHAT,
                counterparty = parsed.counterparty,
                transactionTimeMillis = transactionTimeMillis,
                relatedRecordId = null,
                note = "",
                status = LedgerStatus.ACTIVE,
                createdAtMillis = parsed.observedAtMillis,
                updatedAtMillis = parsed.observedAtMillis,
            ),
        )
        insertEvent(parsed, fingerprint, recordId, EventStatus.LINKED)
        return IngestionOutcome.Created(recordId, needsRemoteClassification)
    }

    private suspend fun attachEvent(
        parsed: ParsedObservation,
        fingerprint: String,
        recordId: Long,
    ): IngestionOutcome.Attached {
        insertEvent(parsed, fingerprint, recordId, EventStatus.LINKED)
        parsed.counterparty?.let { counterparty ->
            database.ledgerDao().fillCounterpartyIfBlank(
                recordId = recordId,
                counterparty = counterparty,
                updatedAtMillis = parsed.observedAtMillis,
            )
        }
        val record = database.ledgerDao().findById(recordId)
        val uncategorizedId = database.categoryDao().findUncategorizedExpense()?.id
        val isUnclassified = record != null && record.categoryId == uncategorizedId
        val personalRule = if (isUnclassified) {
            PersonalRuleMatcher.findMatch(
                rules = database.ruleDao().getActive(),
                observation = parsed,
                paymentChannel = requireNotNull(record).paymentChannel,
            )
        } else {
            null
        }
        val localCategory = if (isUnclassified && personalRule == null) {
            database.categoryDao().findLocalCategory(parsed.counterparty, parsed.rawText)
        } else {
            null
        }
        val matchedCategoryId = personalRule?.categoryId ?: localCategory?.id
        if (record != null && matchedCategoryId != null) {
            database.ledgerDao().updateClassification(
                recordId = record.id,
                categoryId = matchedCategoryId,
                accountingType = personalRule?.accountingType ?: AccountingType.EXPENSE,
                statisticsEffect = personalRule?.statisticsEffect ?: StatisticsEffect.ADD_EXPENSE,
                updatedAtMillis = parsed.observedAtMillis,
            )
        }
        return IngestionOutcome.Attached(
            recordId = recordId,
            needsRemoteClassification = isUnclassified && matchedCategoryId == null,
        )
    }

    private suspend fun createPendingEvent(
        parsed: ParsedObservation,
        fingerprint: String,
        reason: String,
    ): IngestionOutcome.Pending {
        val eventId = insertEvent(parsed, fingerprint, null, EventStatus.PENDING)
        return IngestionOutcome.Pending(eventId, reason)
    }

    private suspend fun insertEvent(
        parsed: ParsedObservation,
        fingerprint: String,
        recordId: Long?,
        status: EventStatus,
    ): Long {
        return database.eventDao().insert(
            TransactionEventEntity(
                recordId = recordId,
                source = parsed.source,
                sourceEventId = parsed.sourceEventId,
                sourceFingerprint = fingerprint,
                rawText = parsed.rawText,
                counterparty = parsed.counterparty,
                amountCents = parsed.amountCents,
                direction = parsed.direction,
                kind = parsed.kind,
                transactionTimeMillis = parsed.transactionTimeMillis,
                observedAtMillis = parsed.observedAtMillis,
                status = status,
                createdAtMillis = parsed.observedAtMillis,
            ),
        )
    }
}
