package com.example.miniwms

import com.example.miniwms.ui.inventory.HistoryDate
import com.example.miniwms.ui.inventory.HistoryPeriod
import com.example.miniwms.ui.inventory.historyTimestampInJapan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryPeriodTest {
    @Test
    fun sameDayUsesTokyoMidnightThroughNextMidnight() {
        val day = HistoryDate(2026, 12, 23)
        val period = HistoryPeriod(day, day)

        assertTrue(period.isValid)
        assertEquals("2026-12-22T15:00:00Z", period.fromUtc())
        assertEquals("2026-12-23T15:00:00Z", period.toUtcExclusive())
    }

    @Test
    fun endOnlyIncludesLastDayOfYearAndStartOnlyHasNoEnd() {
        val day = HistoryDate(2026, 12, 31)
        val endOnly = HistoryPeriod(null, day)
        val startOnly = HistoryPeriod(day, null)

        assertTrue(endOnly.isValid)
        assertNull(endOnly.fromUtc())
        assertEquals("2026-12-31T15:00:00Z", endOnly.toUtcExclusive())
        assertTrue(startOnly.isValid)
        assertEquals("2026-12-30T15:00:00Z", startOnly.fromUtc())
        assertNull(startOnly.toUtcExclusive())
    }

    @Test
    fun endBeforeStartIsInvalid() {
        assertFalse(HistoryPeriod(HistoryDate(2026, 12, 23), HistoryDate(2026, 12, 22)).isValid)
    }

    @Test
    fun historyRowsDisplayTheSameTimeZoneAsTheDateFilter() {
        assertEquals("2026/12/23 00:00:00", historyTimestampInJapan("2026-12-22T15:00:00+00:00"))
    }
}
