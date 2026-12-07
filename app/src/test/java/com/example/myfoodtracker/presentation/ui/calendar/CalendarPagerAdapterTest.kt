package com.example.myfoodtracker.presentation.ui.calendar

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

class CalendarPagerAdapterTest {

    private val baseMonth = YearMonth.of(2026, 11)

    @Test
    fun `yearMonthForPosition maps center, past, and future positions accurately`() {
        assertEquals(baseMonth, CalendarPagerAdapter.yearMonthForPosition(baseMonth, CalendarPagerAdapter.START_POSITION))
        assertEquals(YearMonth.of(2026, 10), CalendarPagerAdapter.yearMonthForPosition(baseMonth, CalendarPagerAdapter.START_POSITION - 1))
        assertEquals(YearMonth.of(2026, 12), CalendarPagerAdapter.yearMonthForPosition(baseMonth, CalendarPagerAdapter.START_POSITION + 1))
    }

    @Test
    fun `positionForYearMonth maps round-trip and clamps out-of-range dates without overflow`() {
        assertEquals(CalendarPagerAdapter.START_POSITION, CalendarPagerAdapter.positionForYearMonth(baseMonth, baseMonth))
        assertEquals(CalendarPagerAdapter.START_POSITION + 14, CalendarPagerAdapter.positionForYearMonth(baseMonth, baseMonth.plusMonths(14)))
        assertEquals(0, CalendarPagerAdapter.positionForYearMonth(baseMonth, YearMonth.of(1000, 1)))
        assertEquals(CalendarPagerAdapter.TOTAL_PAGES - 1, CalendarPagerAdapter.positionForYearMonth(baseMonth, YearMonth.of(3000, 12)))
        assertEquals(CalendarPagerAdapter.TOTAL_PAGES - 1, CalendarPagerAdapter.positionForYearMonth(baseMonth, YearMonth.of(999_999_999, 12)))
        assertEquals(0, CalendarPagerAdapter.positionForYearMonth(baseMonth, YearMonth.of(-999_999_999, 1)))
    }
}
