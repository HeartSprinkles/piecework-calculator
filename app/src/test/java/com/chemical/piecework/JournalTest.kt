package com.chemical.piecework

import java.time.YearMonth
import java.time.ZoneId
import org.junit.Test
import org.junit.Assert.assertEquals

class JournalTest {
    @Test fun localMonthUsesHalfOpenIntervalAndExcludesVoids() {
        val zone = ZoneId.of("Asia/Shanghai")
        val feb = YearMonth.of(2024, 2)
        val start = feb.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = feb.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        fun row(t: Long, cents: Long) = Receipt(t.toString(), "A", "B", t, cents, "")
        val all = listOf(row(start - 1, 1), row(start, 222), row(end - 1, -9), row(end, 1), row(start + 1, 999).copy(voided = true))
        assertEquals("2.13", all.monthly(feb, zone).totalYuan())
    }
}
