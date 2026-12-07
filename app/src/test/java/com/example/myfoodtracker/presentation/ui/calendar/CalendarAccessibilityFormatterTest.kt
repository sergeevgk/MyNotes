package com.example.myfoodtracker.presentation.ui.calendar

import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.presentation.ui.calendar.model.CalendarDay
import com.example.myfoodtracker.presentation.ui.calendar.model.PeriodPillUiModel
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class CalendarAccessibilityFormatterTest {

    private val englishLabels = CalendarAccessibilityFormatter.Labels(
        todayTemplate = { date -> "$date, Today" },
        periodActive = "Period active",
        periodProjected = "Projected period day",
        periodActiveFlowTemplate = { flow -> "Period active, $flow flow" },
        notesLoggedTemplate = { items -> "$items logged" },
        categoryWellness = "wellness",
        categoryMood = "mood",
        categorySymptom = "symptom",
        categoryNotesTemplate = { joined -> "$joined notes" },
        journalNote = "Journal note",
        listTwoTemplate = { a, b -> "$a and $b" },
        listThreeTemplate = { a, b, c -> "$a, $b, and $c" },
        flowLabels = mapOf(
            FlowIntensity.SPOTTING to "Spotting",
            FlowIntensity.LIGHT to "Light",
            FlowIntensity.MEDIUM to "Medium",
            FlowIntensity.HEAVY to "Heavy"
        )
    )

    @Test
    fun `formats today with period flow and multiple logged categories`() {
        val day = CalendarDay(
            date = LocalDate.of(2026, 11, 3),
            dayNumber = "3",
            isCurrentMonth = true,
            isToday = true,
            contentDescription = "Tuesday, November 3, 2026",
            periodPill = PeriodPillUiModel(isStart = true, isEnd = false),
            periodFlow = FlowIntensity.MEDIUM,
            hasWellness = true,
            hasSymptoms = true
        )

        val result = CalendarAccessibilityFormatter.formatDayDescription(day, englishLabels, Locale.US)

        assertEquals(
            "Tuesday, November 3, 2026, Today. Period active, Medium flow. Wellness and symptom notes logged.",
            result
        )
    }

    @Test
    fun `formats bridged period gap day with journal note`() {
        val day = CalendarDay(
            date = LocalDate.of(2026, 11, 2),
            dayNumber = "2",
            isCurrentMonth = true,
            isToday = false,
            contentDescription = "Monday, November 2, 2026",
            periodPill = PeriodPillUiModel(isStart = false, isEnd = false),
            periodFlow = null,
            hasFreeformNote = true
        )

        val result = CalendarAccessibilityFormatter.formatDayDescription(day, englishLabels, Locale.US)

        assertEquals(
            "Monday, November 2, 2026. Period active. Journal note logged.",
            result
        )
    }

    @Test
    fun `formats plain day with no period or notes using base description only`() {
        val day = CalendarDay(
            date = LocalDate.of(2026, 11, 15),
            dayNumber = "15",
            isCurrentMonth = true,
            isToday = false,
            contentDescription = "Sunday, November 15, 2026"
        )

        val result = CalendarAccessibilityFormatter.formatDayDescription(day, englishLabels, Locale.US)

        assertEquals("Sunday, November 15, 2026", result)
    }

    @Test
    fun `uses localized labels when non-English resources are supplied`() {
        val germanLabels = CalendarAccessibilityFormatter.Labels(
            todayTemplate = { date -> "$date, Heute" },
            periodActive = "Periode aktiv",
            periodProjected = "Prognostizierter Periodentag",
            periodActiveFlowTemplate = { flow -> "Periode aktiv, $flow" },
            notesLoggedTemplate = { items -> "$items protokolliert" },
            categoryWellness = "Wohlbefinden",
            categoryMood = "Stimmung",
            categorySymptom = "Symptome",
            categoryNotesTemplate = { joined -> "$joined-Notizen" },
            journalNote = "Tagebucheintrag",
            listTwoTemplate = { a, b -> "$a und $b" },
            listThreeTemplate = { a, b, c -> "$a, $b und $c" },
            flowLabels = mapOf(
                FlowIntensity.SPOTTING to "Schmierblutung",
                FlowIntensity.LIGHT to "Leicht",
                FlowIntensity.MEDIUM to "Mittel",
                FlowIntensity.HEAVY to "Stark"
            )
        )
        val day = CalendarDay(
            date = LocalDate.of(2026, 11, 3),
            dayNumber = "3",
            isCurrentMonth = true,
            isToday = true,
            contentDescription = "Dienstag, 3. November 2026",
            periodPill = PeriodPillUiModel(isStart = true, isEnd = true),
            periodFlow = FlowIntensity.HEAVY,
            hasFreeformNote = true
        )

        val result = CalendarAccessibilityFormatter.formatDayDescription(day, germanLabels, Locale.GERMANY)

        assertEquals(
            "Dienstag, 3. November 2026, Heute. Periode aktiv, Stark. Tagebucheintrag protokolliert.",
            result
        )
    }

    @Test
    fun `projected period day announces projected label instead of period active`() {
        val day = CalendarDay(
            date = LocalDate.of(2026, 12, 1),
            dayNumber = "1",
            isCurrentMonth = true,
            isToday = false,
            contentDescription = "Tuesday, December 1, 2026",
            periodPill = PeriodPillUiModel(isStart = true, isEnd = false, isConfirmed = false),
            periodFlow = null
        )

        val result = CalendarAccessibilityFormatter.formatDayDescription(day, englishLabels, Locale.US)

        assertEquals("Tuesday, December 1, 2026. Projected period day.", result)
    }

    @Test
    fun `projected period day with logged journal note combines both extras`() {
        val day = CalendarDay(
            date = LocalDate.of(2026, 12, 2),
            dayNumber = "2",
            isCurrentMonth = true,
            isToday = false,
            contentDescription = "Wednesday, December 2, 2026",
            periodPill = PeriodPillUiModel(isStart = false, isEnd = false, isConfirmed = false),
            periodFlow = null,
            hasFreeformNote = true
        )

        val result = CalendarAccessibilityFormatter.formatDayDescription(day, englishLabels, Locale.US)

        assertEquals(
            "Wednesday, December 2, 2026. Projected period day. Journal note logged.",
            result
        )
    }

    @Test
    fun `projected period day never announces flow labels even when flow is set`() {
        val day = CalendarDay(
            date = LocalDate.of(2026, 12, 3),
            dayNumber = "3",
            isCurrentMonth = true,
            isToday = false,
            contentDescription = "Thursday, December 3, 2026",
            periodPill = PeriodPillUiModel(isStart = false, isEnd = true, isConfirmed = false),
            periodFlow = FlowIntensity.HEAVY
        )

        val result = CalendarAccessibilityFormatter.formatDayDescription(day, englishLabels, Locale.US)

        assertEquals("Thursday, December 3, 2026. Projected period day.", result)
    }
}
