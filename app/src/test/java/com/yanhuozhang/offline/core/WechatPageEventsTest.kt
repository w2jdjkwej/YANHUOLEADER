package com.yanhuozhang.offline.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WechatPageEventsTest {
    @Test
    fun `payment description keeps the text format of earlier versions`() {
        val event = WechatPageEvent.Payment("page-1-1250", 1250, "京东", 1_000)

        assertEquals("支付成功\n京东\n￥12.50", event.description)
        assertEquals(
            "支付成功\n\n￥0.05",
            WechatPageEvent.Payment("page-1-5", 5, null, 1_000).description,
        )
    }

    @Test
    fun `fingerprints match the stitched observations of earlier versions`() {
        // 已存的事件和忽略指纹都是按旧格式算的；这里锁死兼容性，升级后去重和“删除后不再入账”照常生效。
        val payment = WechatPageEvent.Payment("page-1000-1250", 1250, "京东", 1_000)
        val legacyPayment = RawObservation(
            source = EventSource.WECHAT_PAYMENT_PAGE,
            sourceEventId = "page-1000-1250",
            title = "京东",
            content = "支付成功\n京东\n￥12.50",
            observedAtMillis = 1_000,
        )
        assertEquals(SourceFingerprint.create(legacyPayment), SourceFingerprint.create(payment))
    }

    @Test
    fun `payment with merchant can be recorded automatically`() {
        val parsed = WechatPageEvent.Payment("page-1", 2500, " 10元快剪 ", 1_000).toParsedObservation()

        assertEquals(EventSource.WECHAT_PAYMENT_PAGE, parsed.source)
        assertEquals(2500L, parsed.amountCents)
        assertEquals("10元快剪", parsed.counterparty)
        assertEquals(ObservationKind.PAYMENT, parsed.kind)
        assertEquals(TransactionDirection.OUT, parsed.direction)
        assertEquals(1_000L, parsed.transactionTimeMillis)
        assertTrue(parsed.canAutoRecord)
    }

    @Test
    fun `payment without merchant needs confirmation`() {
        val parsed = WechatPageEvent.Payment("page-1", 2500, "", 1_000).toParsedObservation()

        assertNull(parsed.counterparty)
        assertFalse(parsed.canAutoRecord)
    }
}
