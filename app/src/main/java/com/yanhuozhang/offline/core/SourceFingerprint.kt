package com.yanhuozhang.offline.core

import java.security.MessageDigest

object SourceFingerprint {
    fun create(raw: RawObservation): String {
        return create(raw.source, raw.sourceEventId, raw.observedAtMillis, raw.title, raw.content)
    }

    /** 与旧版把页面事件拼成 RawObservation 后算出的指纹完全一致。 */
    fun create(event: WechatPageEvent): String {
        val title = (event as? WechatPageEvent.Payment)?.counterparty
        return create(
            EventSource.WECHAT_PAYMENT_PAGE,
            event.sourceEventId,
            event.observedAtMillis,
            title,
            event.description,
        )
    }

    private fun create(
        source: EventSource,
        sourceEventId: String,
        observedAtMillis: Long,
        title: String?,
        content: String,
    ): String {
        val input = listOf(
            source.name,
            sourceEventId,
            observedAtMillis.toString(),
            normalize(title.orEmpty()),
            normalize(content),
        ).joinToString("|")

        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }

    private fun normalize(text: String): String {
        return text.lowercase().filterNot { character -> character.isWhitespace() }
    }
}
