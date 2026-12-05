package com.example.myfoodtracker.presentation.ui.calendar

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object DailyEntryDateFormatter {
    fun formatHeaderDate(date: LocalDate, locale: Locale = Locale.getDefault()): String {
        val formatted = date.format(DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", locale))
        return formatted.replaceFirstChar { char ->
            if (char.isLowerCase()) char.titlecase(locale) else char.toString()
        }
    }
}
