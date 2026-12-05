package com.example.myfoodtracker.presentation.ui.calendar

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class DailyEntryDateFormatterTest {

    @Test
    fun `formatHeaderDate formats US locale date cleanly`() {
        val formatted = DailyEntryDateFormatter.formatHeaderDate(
            date = LocalDate.of(2026, 11, 3),
            locale = Locale.US
        )
        assertEquals("Tuesday, Nov 3, 2026", formatted)
    }

    @Test
    fun `formatHeaderDate capitalizes first character for non-English locales`() {
        val formatted = DailyEntryDateFormatter.formatHeaderDate(
            date = LocalDate.of(2026, 11, 3),
            locale = Locale.FRANCE
        )
        assertEquals(true, formatted.first().isUpperCase())
    }
}
