package com.yanhuozhang.offline.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.yanhuozhang.offline.core.EventSource
import com.yanhuozhang.offline.core.ObservationKind
import com.yanhuozhang.offline.core.RawObservation
import com.yanhuozhang.offline.core.TransactionDirection
import com.yanhuozhang.offline.core.WechatPageEvent
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ObservationIngestorTest {
    private lateinit var database: AppDatabase
    private lateinit var ingestor: ObservationIngestor
    private lateinit var repository: LedgerRepository

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        DatabaseSeeder.seedDefaultCategories(database.categoryDao())
        ingestor = ObservationIngestor(database, ZoneId.of("Asia/Shanghai"))
        repository = LedgerRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `replayed notification creates one ledger record`() = runBlocking {
        val raw = paymentNotification("key-1", 1_000_000, "已支付￥14.80")

        val first = ingestor.ingest(raw)
        val second = ingestor.ingest(raw)

        assertTrue(first is IngestionOutcome.Created)
        assertEquals(IngestionOutcome.Duplicate, second)
        assertEquals(1, database.ledgerDao().getAll().size)
        assertEquals(1, database.eventDao().getAll().size)
    }

    @Test
    fun `notification and result sms merge into one record with two events`() = runBlocking {
        val notification = paymentNotification("notification-1", 1_000_000, "已支付￥8.70")
        val sms = RawObservation(
            source = EventSource.WECHAT_SMS,
            sourceEventId = "sms-1",
            title = null,
            content = "【微信支付】你手机号绑定的微信于1970-01-01 08:16:42付款成功8.70元。由于付款时手机网络不畅，本次支付结果使用短信提醒。",
            observedAtMillis = 1_003_000,
        )

        val first = ingestor.ingest(notification)
        val second = ingestor.ingest(sms)

        assertTrue(first is IngestionOutcome.Created)
        assertTrue(second is IngestionOutcome.Attached)
        val records = database.ledgerDao().getAll()
        assertEquals(1, records.size)
        assertEquals(2, database.eventDao().findByRecordId(records.first().id).size)
    }

    @Test
    fun `two same source payments close together stay pending`() = runBlocking {
        ingestor.ingest(paymentNotification("key-1", 1_000_000, "已支付￥6.00"))

        val outcome = ingestor.ingest(paymentNotification("key-2", 1_060_000, "已支付￥6.00"))

        assertTrue(outcome is IngestionOutcome.Pending)
        assertEquals(1, database.ledgerDao().getAll().size)
        assertEquals(EventStatus.PENDING, database.eventDao().getAll().last().status)
    }

    @Test
    fun `payment page creates record with counterparty before notification`() = runBlocking {
        val pageOutcome = ingestor.ingest(paymentPage("吉林大学", 1000, 1_000_000))
        val notificationOutcome = ingestor.ingest(
            paymentNotification("notification-10", 1_001_000, "已支付￥10.00"),
        )

        assertTrue(pageOutcome is IngestionOutcome.Created)
        assertTrue(notificationOutcome is IngestionOutcome.Attached)
        val records = database.ledgerDao().getAll()
        assertEquals(1, records.size)
        assertEquals("吉林大学", records.single().counterparty)
        assertEquals(2, database.eventDao().findByRecordId(records.single().id).size)
    }

    @Test
    fun `merchant name containing an amount does not change the page amount`() = runBlocking {
        // 旧版把支付页拼成“支付成功\n10元快剪\n￥25.00”再解析，取到的是商家名里的 10 元。
        val outcome = ingestor.ingest(paymentPage("10元快剪", 2500, 1_000_000)) as IngestionOutcome.Created

        val record = requireNotNull(database.ledgerDao().findById(outcome.recordId))
        assertEquals(2500L, record.amountCents)
        assertEquals("10元快剪", record.counterparty)
        assertEquals(2500L, database.eventDao().getAll().single().amountCents)
    }

    @Test
    fun `page event stores the same original text as before`() = runBlocking {
        ingestor.ingest(paymentPage("吉林大学", 1000, 1_000_000))

        assertEquals("支付成功\n吉林大学\n￥10.00", database.eventDao().getAll().single().rawText)
    }

    @Test
    fun `replayed page event is recognized as duplicate`() = runBlocking {
        val event = paymentPage("吉林大学", 1000, 1_000_000)

        ingestor.ingest(event)
        val replay = ingestor.ingest(event)

        assertEquals(IngestionOutcome.Duplicate, replay)
        assertEquals(1, database.eventDao().getAll().size)
    }

    @Test
    fun `local restaurant keyword classifies without remote fallback`() = runBlocking {
        val outcome = ingestor.ingest(
            paymentPage("满座儿餐饮服务（北京）有限公司", 2350, 1_000_000),
        ) as IngestionOutcome.Created

        val dining = database.categoryDao().getAll().first { category -> category.name == "餐饮" }
        assertEquals(dining.id, database.ledgerDao().findById(outcome.recordId)?.categoryId)
        assertEquals(false, outcome.needsRemoteClassification)
    }

    @Test
    fun `unknown counterparty requests remote classification`() = runBlocking {
        val outcome = ingestor.ingest(
            paymentPage("静至安然（**兵）", 460, 1_000_000),
        ) as IngestionOutcome.Created

        val uncategorized = requireNotNull(database.categoryDao().findUncategorizedExpense())
        assertEquals(uncategorized.id, database.ledgerDao().findById(outcome.recordId)?.categoryId)
        assertTrue(outcome.needsRemoteClassification)
    }

    @Test
    fun `payment page enriches notification record instead of creating another`() = runBlocking {
        ingestor.ingest(paymentNotification("notification-11", 1_000_000, "已支付￥10.00"))

        val pageOutcome = ingestor.ingest(paymentPage("吉林大学", 1000, 1_001_000))

        assertTrue(pageOutcome is IngestionOutcome.Attached)
        val records = database.ledgerDao().getAll()
        assertEquals(1, records.size)
        assertEquals("吉林大学", records.single().counterparty)
        assertEquals("吉林大学", database.eventDao().getAll().last().counterparty)
    }

    @Test
    fun `page attach after unclassified notification classifies the record locally`() = runBlocking {
        val notificationOutcome = ingestor.ingest(
            paymentNotification("notification-12", 1_000_000, "已支付￥23.50"),
        ) as IngestionOutcome.Created
        assertTrue(notificationOutcome.needsRemoteClassification)
        assertTrue(repository.isUnclassifiedRecord(notificationOutcome.recordId))

        val pageOutcome = ingestor.ingest(
            paymentPage("满座儿餐饮服务（北京）有限公司", 2350, 1_003_000),
        )

        val attached = pageOutcome as IngestionOutcome.Attached
        assertTrue(!attached.needsRemoteClassification)
        assertTrue(!repository.isUnclassifiedRecord(notificationOutcome.recordId))
        val dining = database.categoryDao().getAll().first { category -> category.name == "餐饮" }
        assertEquals(
            dining.id,
            database.ledgerDao().findById(notificationOutcome.recordId)?.categoryId,
        )
    }

    @Test
    fun `merchant appearing after blank payment page enriches and classifies the same record`() = runBlocking {
        val notificationOutcome = ingestor.ingest(
            paymentNotification("notification-13", 1_000_000, "已支付￥52.90"),
        ) as IngestionOutcome.Created
        val blankPageOutcome = ingestor.ingest(
            paymentPage(null, 5290, 1_001_000, sourceEventId = "page-session-13"),
        )

        val merchantPageOutcome = ingestor.ingest(
            paymentPage("京东", 5290, 1_001_500, sourceEventId = "page-session-13"),
        )

        assertTrue(blankPageOutcome is IngestionOutcome.Attached)
        assertTrue(merchantPageOutcome is IngestionOutcome.Attached)
        val record = database.ledgerDao().findById(notificationOutcome.recordId)
        val shopping = database.categoryDao().getAll().first { category -> category.name == "购物" }
        assertEquals("京东", record?.counterparty)
        assertEquals(shopping.id, record?.categoryId)
        assertEquals(1, database.ledgerDao().getAll().size)
        val events = database.eventDao().findByRecordId(notificationOutcome.recordId)
        assertEquals(3, events.size)
        assertTrue(events.all { event -> event.status == EventStatus.LINKED })
    }

    @Test
    fun `payment page without counterparty stays pending`() = runBlocking {
        val outcome = ingestor.ingest(paymentPage(null, 1000, 1_000_000))

        assertTrue(outcome is IngestionOutcome.Pending)
        assertTrue(database.ledgerDao().getAll().isEmpty())
        assertEquals(EventStatus.PENDING, database.eventDao().getAll().single().status)
    }

    @Test
    fun `blank counterparty is treated as missing`() = runBlocking {
        val outcome = ingestor.ingest(paymentPage("  ", 1000, 1_000_000))

        assertTrue(outcome is IngestionOutcome.Pending)
        assertNull(database.eventDao().getAll().single().counterparty)
    }

    @Test
    fun `direct counterparty enrichment fills target record and classifies locally`() = runBlocking {
        val created = ingestor.ingest(
            paymentNotification("notification-enrich-1", 1_000_000, "已支付￥18.50"),
        ) as IngestionOutcome.Created

        val outcome = ingestor.enrichRecordCounterparty(
            recordId = created.recordId,
            sourceEventId = "ocr-notification-enrich-1",
            amountCents = 1_850,
            counterparty = "沙县小吃",
            observedAtMillis = 1_001_000,
        )

        val attached = outcome as IngestionOutcome.Attached
        assertTrue(!attached.needsRemoteClassification)
        val record = database.ledgerDao().findById(created.recordId)
        val dining = database.categoryDao().getAll().first { category -> category.name == "餐饮" }
        assertEquals("沙县小吃", record?.counterparty)
        assertEquals(dining.id, record?.categoryId)
        assertEquals(2, database.eventDao().findByRecordId(created.recordId).size)
    }

    @Test
    fun `direct counterparty enrichment does not overwrite existing merchant`() = runBlocking {
        val created = ingestor.ingest(
            paymentPage("原商家", 1_850, 1_000_000),
        ) as IngestionOutcome.Created

        val outcome = ingestor.enrichRecordCounterparty(
            recordId = created.recordId,
            sourceEventId = "ocr-overwrite-attempt",
            amountCents = 1_850,
            counterparty = "新商家",
            observedAtMillis = 1_001_000,
        )

        assertEquals(IngestionOutcome.Duplicate, outcome)
        assertEquals("原商家", database.ledgerDao().findById(created.recordId)?.counterparty)
    }

    @Test
    fun `pending event counterparty enrichment fills blank counterparty`() = runBlocking {
        ingestor.ingest(paymentNotification("key-p1", 1_000_000, "已支付￥6.00"))
        val pending = ingestor.ingest(
            paymentNotification("key-p2", 1_060_000, "已支付￥6.00"),
        ) as IngestionOutcome.Pending

        val updated = ingestor.enrichPendingEventCounterparty(pending.eventId, "蜜雪冰城")

        assertTrue(updated)
        assertEquals("蜜雪冰城", database.eventDao().findById(pending.eventId)?.counterparty)
    }

    @Test
    fun `payment page text observation is no longer parsed`() = runBlocking {
        val outcome = ingestor.ingest(
            RawObservation(
                source = EventSource.WECHAT_PAYMENT_PAGE,
                sourceEventId = "legacy-text",
                title = "吉林大学",
                content = "支付成功\n吉林大学\n￥10.00",
                observedAtMillis = 1_000_000,
            ),
        )

        assertEquals(IngestionOutcome.Unsupported, outcome)
        assertTrue(database.eventDao().getAll().isEmpty())
    }

    private fun paymentNotification(
        sourceEventId: String,
        observedAtMillis: Long,
        content: String,
    ): RawObservation {
        return RawObservation(
            source = EventSource.WECHAT_NOTIFICATION,
            sourceEventId = sourceEventId,
            title = "微信支付",
            content = content,
            observedAtMillis = observedAtMillis,
        )
    }

    private fun paymentPage(
        counterparty: String?,
        amountCents: Long,
        observedAtMillis: Long,
        sourceEventId: String = "page-$observedAtMillis-$amountCents-${counterparty.orEmpty()}",
    ): WechatPageEvent.Payment {
        return WechatPageEvent.Payment(
            sourceEventId = sourceEventId,
            amountCents = amountCents,
            counterparty = counterparty,
            observedAtMillis = observedAtMillis,
        )
    }
}
