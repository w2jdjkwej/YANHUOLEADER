package com.yanhuozhang.offline.core

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 账本统一使用的时区。
 *
 * 微信通知、支付结果短信和支付截图上的时间都是北京时间。账单的日期分组、月份边界、统计、
 * 月报和界面上的交易时间都按这个时区计算，不跟随手机系统时区，避免同一笔账在不同页面
 * 落到不同的日期或月份。每日提醒、调试日志这类“墙上时钟”仍按系统时区。
 */
object LedgerTime {
    val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    fun now(): ZonedDateTime = ZonedDateTime.now(zone)

    fun today(): LocalDate = LocalDate.now(zone)

    fun currentMonth(): YearMonth = YearMonth.now(zone)
}
