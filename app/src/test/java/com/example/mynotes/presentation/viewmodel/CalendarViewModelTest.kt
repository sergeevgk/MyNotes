package com.example.mynotes.presentation.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.Observer
import com.example.mynotes.domain.model.DailyEntry
import com.example.mynotes.domain.model.DailyEntryOptions
import com.example.mynotes.domain.model.FlowIntensity
import com.example.mynotes.domain.model.PeriodLog
import com.example.mynotes.domain.repository.DailyEntryRepository
import com.example.mynotes.domain.repository.PeriodRepository
import com.example.mynotes.domain.repository.CyclePreferencesStore
import com.example.mynotes.domain.usecase.GetCalendarMonthUseCase
import com.example.mynotes.domain.usecase.HasCalendarHistoryUseCase
import com.example.mynotes.domain.usecase.PredictCyclesUseCase
import com.example.mynotes.presentation.ui.calendar.CalendarMonthHelper
import com.example.mynotes.presentation.ui.calendar.model.StatusDotType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

class CalendarViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private lateinit var originalLocale: Locale
    private lateinit var periodRepository: FakePeriodRepository
    private lateinit var dailyEntryRepository: FakeDailyEntryRepository
    private lateinit var cyclePreferencesStore: FakeCyclePreferencesStore
    private lateinit var getCalendarMonthUseCase: GetCalendarMonthUseCase
    private lateinit var hasCalendarHistoryUseCase: HasCalendarHistoryUseCase

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
        periodRepository = FakePeriodRepository()
        dailyEntryRepository = FakeDailyEntryRepository()
        cyclePreferencesStore = FakeCyclePreferencesStore()
        getCalendarMonthUseCase = GetCalendarMonthUseCase(
            periodRepository = periodRepository,
            dailyEntryRepository = dailyEntryRepository,
            predictCyclesUseCase = PredictCyclesUseCase(periodRepository, cyclePreferencesStore)
        )
        hasCalendarHistoryUseCase = HasCalendarHistoryUseCase(periodRepository, dailyEntryRepository)
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    private fun createViewModel(anchor: YearMonth): CalendarViewModel =
        CalendarViewModel(
            getCalendarMonthUseCase = getCalendarMonthUseCase,
            hasCalendarHistoryUseCase = hasCalendarHistoryUseCase,
            anchorYearMonth = anchor
        )

    @Test
    fun `initial state is anchor YearMonth`() {
        val anchor = YearMonth.of(2026, 11)
        val viewModel = createViewModel(anchor)

        assertEquals(anchor, viewModel.displayedYearMonth.value)

        var observedState: CalendarUiState? = null
        val observer = Observer<CalendarUiState> { observedState = it }
        viewModel.uiState.observeForever(observer)
        try {
            assertNotNull(observedState)
            assertEquals(anchor, observedState!!.currentYearMonth)
            assertEquals("November 2026", observedState!!.monthHeaderTitle)
            assertEquals(7, observedState!!.weekdayHeaders.size)
            assertEquals(7, observedState!!.weekdayContentDescriptions.size)
            assertTrue(observedState!!.monthData.days.isNotEmpty())
            assertTrue(observedState!!.canNavigatePrev)
            assertTrue(observedState!!.canNavigateNext)
        } finally {
            viewModel.uiState.removeObserver(observer)
        }
    }

    @Test
    fun `navigateToPreviousMonth and navigateToNextMonth update displayedYearMonth and uiState`() {
        val startMonth = YearMonth.of(2026, 11)
        val viewModel = createViewModel(startMonth)

        var observedState: CalendarUiState? = null
        val observer = Observer<CalendarUiState> { observedState = it }
        viewModel.uiState.observeForever(observer)
        try {
            viewModel.navigateToPreviousMonth()
            assertEquals(YearMonth.of(2026, 10), observedState!!.currentYearMonth)
            assertEquals("October 2026", observedState!!.monthHeaderTitle)

            viewModel.navigateToNextMonth()
            assertEquals(startMonth, observedState!!.currentYearMonth)

            viewModel.navigateToNextMonth()
            assertEquals(YearMonth.of(2026, 12), observedState!!.currentYearMonth)
            assertEquals("December 2026", observedState!!.monthHeaderTitle)
        } finally {
            viewModel.uiState.removeObserver(observer)
        }
    }

    @Test
    fun `setYearMonth preserves state across observer re-subscription`() {
        val viewModel = createViewModel(YearMonth.of(2026, 11))
        val targetMonth = YearMonth.of(2025, 4)
        viewModel.setYearMonth(targetMonth)

        var reobservedState: CalendarUiState? = null
        val observer = Observer<CalendarUiState> { reobservedState = it }
        viewModel.uiState.observeForever(observer)
        try {
            assertEquals(targetMonth, reobservedState!!.currentYearMonth)
            assertEquals("April 2025", reobservedState!!.monthHeaderTitle)
            assertEquals(targetMonth, reobservedState!!.monthData.yearMonth)
        } finally {
            viewModel.uiState.removeObserver(observer)
        }
    }

    @Test
    fun `refreshLocale updates weekday headers and month title when locale changes`() {
        val viewModel = createViewModel(YearMonth.of(2026, 11))
        var observedState: CalendarUiState? = null
        val observer = Observer<CalendarUiState> { observedState = it }
        viewModel.uiState.observeForever(observer)
        try {
            assertEquals(listOf("S", "M", "T", "W", "T", "F", "S"), observedState!!.weekdayHeaders)

            viewModel.refreshLocale(Locale.GERMANY)
            assertEquals(CalendarMonthHelper.getWeekdayHeaders(Locale.GERMANY), observedState!!.weekdayHeaders)
            assertEquals(CalendarMonthHelper.formatMonthHeader(YearMonth.of(2026, 11), Locale.GERMANY), observedState!!.monthHeaderTitle)
        } finally {
            viewModel.uiState.removeObserver(observer)
        }
    }

    @Test
    fun `refreshMonthData reloads period pills and status dots into uiState`() {
        val anchor = YearMonth.of(2026, 11)
        val viewModel = createViewModel(anchor)
        var observedState: CalendarUiState? = null
        val observer = Observer<CalendarUiState> { observedState = it }
        viewModel.uiState.observeForever(observer)
        try {
            val targetDate = LocalDate.of(2026, 11, 10)
            assertEquals(null, observedState!!.monthData.days.first { it.date == targetDate }.periodPill)

            periodRepository.upsertLog(PeriodLog(date = targetDate, flowIntensity = FlowIntensity.MEDIUM))
            viewModel.refreshMonthData()

            assertNotNull(observedState!!.monthData.days.first { it.date == targetDate }.periodPill)
            assertNotNull(viewModel.getMonthDays(anchor).first { it.date == targetDate }.periodPill)
        } finally {
            viewModel.uiState.removeObserver(observer)
        }
    }

    @Test
    fun `getMonthDays reuses cached month data without duplicate repository queries`() {
        val anchor = YearMonth.of(2026, 11)
        val viewModel = createViewModel(anchor)
        val observer = Observer<CalendarUiState> { }
        viewModel.uiState.observeForever(observer)
        try {
            assertEquals(1, periodRepository.allLogsQueryCount)
            assertEquals(1, dailyEntryRepository.rangeQueryCount)

            viewModel.getMonthDays(anchor)
            assertEquals(1, periodRepository.allLogsQueryCount)
            assertEquals(1, dailyEntryRepository.rangeQueryCount)
        } finally {
            viewModel.uiState.removeObserver(observer)
        }
    }

    @Test
    fun `logging confirmed period in month 1 and refreshing projects unconfirmed pills in month 2`() {
        val anchor = YearMonth.of(2026, 11)
        val viewModel = createViewModel(anchor)
        val observer = Observer<CalendarUiState> { }
        viewModel.uiState.observeForever(observer)
        try {
            // Confirmed period 11/10..11/11; baseline 28d projects the next span at 12/8..12/12.
            periodRepository.upsertLog(PeriodLog(date = LocalDate.of(2026, 11, 10), flowIntensity = FlowIntensity.MEDIUM))
            periodRepository.upsertLog(PeriodLog(date = LocalDate.of(2026, 11, 11), flowIntensity = FlowIntensity.MEDIUM))
            viewModel.refreshMonthData()

            val december = viewModel.getMonthDays(YearMonth.of(2026, 12))
            val projectedStart = december.first { it.date == LocalDate.of(2026, 12, 8) }
            val projectedEnd = december.first { it.date == LocalDate.of(2026, 12, 12) }

            assertNotNull(projectedStart.periodPill)
            assertFalse(projectedStart.periodPill!!.isConfirmed)
            assertTrue(projectedStart.periodPill!!.isStart)
            assertTrue(projectedStart.periodPill!!.isEnd == false)

            assertNotNull(projectedEnd.periodPill)
            assertFalse(projectedEnd.periodPill!!.isConfirmed)
            assertTrue(projectedEnd.periodPill!!.isEnd)
        } finally {
            viewModel.uiState.removeObserver(observer)
        }
    }

    @Test
    fun `midnight date rollover invalidates cache and updates isToday`() {
        var currentToday = LocalDate.of(2026, 11, 10)
        val anchor = YearMonth.of(2026, 11)
        val viewModel = CalendarViewModel(
            getCalendarMonthUseCase = getCalendarMonthUseCase,
            hasCalendarHistoryUseCase = hasCalendarHistoryUseCase,
            anchorYearMonth = anchor,
            todayProvider = { currentToday }
        )

        val beforeMidnight = viewModel.getMonthDays(anchor)
        assertTrue(beforeMidnight.first { it.date == LocalDate.of(2026, 11, 10) }.isToday)
        assertFalse(beforeMidnight.first { it.date == LocalDate.of(2026, 11, 11) }.isToday)

        currentToday = LocalDate.of(2026, 11, 11)
        val afterMidnight = viewModel.getMonthDays(anchor)
        assertFalse(afterMidnight.first { it.date == LocalDate.of(2026, 11, 10) }.isToday)
        assertTrue(afterMidnight.first { it.date == LocalDate.of(2026, 11, 11) }.isToday)
    }

    @Test
    fun `hasAnyHistory flips from false to true after saving and refreshMonthData`() {
        val viewModel = createViewModel(YearMonth.of(2026, 11))
        var observedState: CalendarUiState? = null
        val observer = Observer<CalendarUiState> { observedState = it }
        viewModel.uiState.observeForever(observer)
        try {
            assertFalse(observedState!!.hasAnyHistory)

            dailyEntryRepository.upsertEntry(
                DailyEntry(date = LocalDate.of(2026, 11, 3), mood = "pleasant")
            )
            viewModel.refreshMonthData()

            assertTrue(observedState!!.hasAnyHistory)
        } finally {
            viewModel.uiState.removeObserver(observer)
        }
    }

    @Test
    fun `refreshMonthData invalidates cache after baseline cycle preferences change`() {
        val anchor = YearMonth.of(2026, 11)
        periodRepository.upsertLog(PeriodLog(date = LocalDate.of(2026, 11, 1), flowIntensity = FlowIntensity.MEDIUM))
        periodRepository.upsertLog(PeriodLog(date = LocalDate.of(2026, 11, 2), flowIntensity = FlowIntensity.MEDIUM))

        val viewModel = createViewModel(anchor)
        val observer = Observer<CalendarUiState> { }
        viewModel.uiState.observeForever(observer)
        try {
            // Default 28d cycle / 5d period projects Nov 29..Dec 3.
            val beforeNov = viewModel.getMonthDays(anchor)
            assertNotNull(beforeNov.first { it.date == LocalDate.of(2026, 11, 29) }.periodPill)
            assertEquals(null, beforeNov.first { it.date == LocalDate.of(2026, 11, 21) }.periodPill)

            // Update baseline in CyclePreferencesStore to 20d cycle / 3d period and invalidate cache.
            cyclePreferencesStore.setBaselineCycleLength(20)
            cyclePreferencesStore.setBaselinePeriodDuration(3)
            viewModel.refreshMonthData()

            val afterNov = viewModel.getMonthDays(anchor)
            val newStart = afterNov.first { it.date == LocalDate.of(2026, 11, 21) }.periodPill
            val newEnd = afterNov.first { it.date == LocalDate.of(2026, 11, 23) }.periodPill
            assertNotNull(newStart)
            assertFalse(newStart!!.isConfirmed)
            assertTrue(newStart.isStart)
            assertNotNull(newEnd)
            assertTrue(newEnd!!.isEnd)
            assertEquals(null, afterNov.first { it.date == LocalDate.of(2026, 11, 29) }.periodPill)
        } finally {
            viewModel.uiState.removeObserver(observer)
        }
    }

    @Test
    fun `refreshMonthData invalidates cache after anomaly inclusion override toggles`() {
        // 2 normal cycles (28d, 28d) + 1 anomaly cycle (15d) -> cold-start 28d until anomaly is included,
        // then 3 valid cycles average round((28 + 28 + 15) / 3.0) = 24d.
        val starts = listOf(
            LocalDate.of(2026, 7, 1),
            LocalDate.of(2026, 7, 29),
            LocalDate.of(2026, 8, 26),
            LocalDate.of(2026, 9, 10) // 15d anomaly cycle starting Aug 26
        )
        starts.forEach { start ->
            periodRepository.upsertLog(PeriodLog(date = start, flowIntensity = FlowIntensity.MEDIUM))
        }

        val anchor = YearMonth.of(2026, 10)
        val viewModel = createViewModel(anchor)
        val observer = Observer<CalendarUiState> { }
        viewModel.uiState.observeForever(observer)
        try {
            // Excluded anomaly -> cold-start 28d from Sep 10 = Oct 8.
            val beforeOct = viewModel.getMonthDays(anchor)
            assertNotNull(beforeOct.first { it.date == LocalDate.of(2026, 10, 8) }.periodPill)
            assertEquals(null, beforeOct.first { it.date == LocalDate.of(2026, 10, 4) }.periodPill)

            // Include the Aug 26 anomaly cycle -> adaptive 24d from Sep 10 = Oct 4.
            cyclePreferencesStore.setAnomalyIncluded(LocalDate.of(2026, 8, 26), true)
            viewModel.refreshMonthData()

            val afterOct = viewModel.getMonthDays(anchor)
            val adaptiveStart = afterOct.first { it.date == LocalDate.of(2026, 10, 4) }.periodPill
            assertNotNull(adaptiveStart)
            assertFalse(adaptiveStart!!.isConfirmed)
            assertTrue(adaptiveStart.isStart)
            assertEquals(null, afterOct.first { it.date == LocalDate.of(2026, 10, 8) }.periodPill)
        } finally {
            viewModel.uiState.removeObserver(observer)
        }
    }

    @Test
    fun `cold open pre-selects today with cycleDay and inline summary fields`() {
        val today = LocalDate.of(2026, 11, 11)
        val periodStart = today.minusDays(9) // Nov 2 -> Cycle Day 10
        periodRepository.upsertLog(PeriodLog(date = periodStart, flowIntensity = FlowIntensity.MEDIUM))
        dailyEntryRepository.upsertEntry(
            DailyEntry(
                date = today,
                mood = DailyEntryOptions.MOOD_PLEASANT,
                energyLevel = DailyEntryOptions.ENERGY_HIGH,
                symptoms = listOf(DailyEntryOptions.SYMPTOM_FEEL_GOOD),
                freeformNote = "Feeling steady"
            )
        )

        val viewModel = CalendarViewModel(
            getCalendarMonthUseCase = getCalendarMonthUseCase,
            hasCalendarHistoryUseCase = hasCalendarHistoryUseCase,
            anchorYearMonth = YearMonth.of(2026, 11),
            todayProvider = { today }
        )

        var observedState: CalendarUiState? = null
        val observer = Observer<CalendarUiState> { observedState = it }
        viewModel.uiState.observeForever(observer)
        try {
            val state = observedState!!
            assertEquals(today, state.selectedDate)
            assertEquals(today, state.selectedDaySummary.date)
            assertTrue(state.selectedDaySummary.isSelected)
            assertEquals(10, state.selectedDaySummary.cycleDay)
            assertEquals(DailyEntryOptions.MOOD_PLEASANT, state.selectedDaySummary.mood)
            assertEquals("Feeling steady", state.selectedDaySummary.freeformNote)
            assertEquals(
                listOf(StatusDotType.GREEN, StatusDotType.GREEN, StatusDotType.GREEN),
                state.selectedDaySummary.statusDots
            )
            assertTrue(state.monthData.days.first { it.date == today }.isSelected)
        } finally {
            viewModel.uiState.removeObserver(observer)
        }
    }

    @Test
    fun `cold open with no prior period omits cycleDay on empty today`() {
        val today = LocalDate.of(2026, 11, 11)
        val viewModel = CalendarViewModel(
            getCalendarMonthUseCase = getCalendarMonthUseCase,
            hasCalendarHistoryUseCase = hasCalendarHistoryUseCase,
            anchorYearMonth = YearMonth.of(2026, 11),
            todayProvider = { today }
        )

        var observedState: CalendarUiState? = null
        val observer = Observer<CalendarUiState> { observedState = it }
        viewModel.uiState.observeForever(observer)
        try {
            val state = observedState!!
            assertEquals(today, state.selectedDate)
            assertNull(state.selectedDaySummary.cycleDay)
            assertFalse(state.selectedDaySummary.hasLoggedData)
        } finally {
            viewModel.uiState.removeObserver(observer)
        }
    }

    @Test
    fun `tapping unselected logged day selects inline with zero extra queries and tapping again opens sheet`() {
        val today = LocalDate.of(2026, 11, 11)
        val loggedDay = LocalDate.of(2026, 11, 5)
        dailyEntryRepository.upsertEntry(
            DailyEntry(
                date = loggedDay,
                mood = DailyEntryOptions.MOOD_SWINGING,
                freeformNote = "Busy afternoon"
            )
        )

        val viewModel = CalendarViewModel(
            getCalendarMonthUseCase = getCalendarMonthUseCase,
            hasCalendarHistoryUseCase = hasCalendarHistoryUseCase,
            anchorYearMonth = YearMonth.of(2026, 11),
            todayProvider = { today }
        )

        var observedState: CalendarUiState? = null
        val observer = Observer<CalendarUiState> { observedState = it }
        viewModel.uiState.observeForever(observer)
        try {
            assertEquals(1, periodRepository.allLogsQueryCount)
            assertEquals(1, dailyEntryRepository.rangeQueryCount)

            // First tap on unselected logged day -> SELECT_INLINE, 0 extra queries
            val firstTap = viewModel.onDayTapped(loggedDay)
            assertEquals(DayTapAction.SELECT_INLINE, firstTap)
            assertEquals(1, periodRepository.allLogsQueryCount)
            assertEquals(1, dailyEntryRepository.rangeQueryCount)
            assertEquals(loggedDay, observedState!!.selectedDate)
            assertEquals("Busy afternoon", observedState!!.selectedDaySummary.freeformNote)
            assertTrue(observedState!!.monthData.days.first { it.date == loggedDay }.isSelected)
            assertFalse(observedState!!.monthData.days.first { it.date == today }.isSelected)

            // Second tap on already-selected logged day -> OPEN_SHEET
            val secondTap = viewModel.onDayTapped(loggedDay)
            assertEquals(DayTapAction.OPEN_SHEET, secondTap)
        } finally {
            viewModel.uiState.removeObserver(observer)
        }
    }

    @Test
    fun `tapping empty predicted-only or bridged gap day opens sheet immediately on first tap`() {
        val today = LocalDate.of(2026, 11, 11)
        // Confirmed logs on Nov 1 and Nov 3 -> Nov 2 is bridged gap, Nov 29 is predicted-only, Nov 15 is empty.
        periodRepository.upsertLog(PeriodLog(date = LocalDate.of(2026, 11, 1), flowIntensity = FlowIntensity.MEDIUM))
        periodRepository.upsertLog(PeriodLog(date = LocalDate.of(2026, 11, 3), flowIntensity = FlowIntensity.MEDIUM))

        val viewModel = CalendarViewModel(
            getCalendarMonthUseCase = getCalendarMonthUseCase,
            hasCalendarHistoryUseCase = hasCalendarHistoryUseCase,
            anchorYearMonth = YearMonth.of(2026, 11),
            todayProvider = { today }
        )

        val observer = Observer<CalendarUiState> { }
        viewModel.uiState.observeForever(observer)
        try {
            assertEquals(DayTapAction.OPEN_SHEET, viewModel.onDayTapped(LocalDate.of(2026, 11, 15)))
            assertEquals(DayTapAction.OPEN_SHEET, viewModel.onDayTapped(LocalDate.of(2026, 11, 29)))
            assertEquals(DayTapAction.OPEN_SHEET, viewModel.onDayTapped(LocalDate.of(2026, 11, 2)))
            // Confirmed logged day still selects inline first.
            assertEquals(DayTapAction.SELECT_INLINE, viewModel.onDayTapped(LocalDate.of(2026, 11, 1)))
        } finally {
            viewModel.uiState.removeObserver(observer)
        }
    }

    @Test
    fun `onDailyEntrySaved selects saved date and refreshes inline summary`() {
        val today = LocalDate.of(2026, 11, 11)
        val savedDate = LocalDate.of(2026, 11, 18)
        val viewModel = CalendarViewModel(
            getCalendarMonthUseCase = getCalendarMonthUseCase,
            hasCalendarHistoryUseCase = hasCalendarHistoryUseCase,
            anchorYearMonth = YearMonth.of(2026, 11),
            todayProvider = { today }
        )

        var observedState: CalendarUiState? = null
        val observer = Observer<CalendarUiState> { observedState = it }
        viewModel.uiState.observeForever(observer)
        try {
            dailyEntryRepository.upsertEntry(
                DailyEntry(
                    date = savedDate,
                    mood = DailyEntryOptions.MOOD_UNPLEASANT,
                    energyLevel = DailyEntryOptions.ENERGY_LOW,
                    symptoms = listOf(DailyEntryOptions.SYMPTOM_CRAMPS, DailyEntryOptions.SYMPTOM_HEADACHE, DailyEntryOptions.SYMPTOM_NAUSEA),
                    freeformNote = "Rough day"
                )
            )
            viewModel.onDailyEntrySaved(savedDate)

            val state = observedState!!
            assertEquals(savedDate, state.selectedDate)
            assertEquals("Rough day", state.selectedDaySummary.freeformNote)
            assertEquals(
                listOf(StatusDotType.RED, StatusDotType.RED, StatusDotType.RED),
                state.selectedDaySummary.statusDots
            )
            assertTrue(state.monthData.days.first { it.date == savedDate }.isSelected)
        } finally {
            viewModel.uiState.removeObserver(observer)
        }
    }

    private class FakePeriodRepository : PeriodRepository {
        private val logs = mutableListOf<PeriodLog>()
        var rangeQueryCount: Int = 0
        var allLogsQueryCount: Int = 0

        override fun getLogsByDateRange(startDate: LocalDate, endDate: LocalDate): List<PeriodLog> {
            rangeQueryCount++
            return logs.filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }
        }

        override fun getAllLogs(): List<PeriodLog> {
            allLogsQueryCount++
            return logs.toList()
        }

        override fun getLogByDate(date: LocalDate): PeriodLog? = logs.firstOrNull { it.date == date }

        fun upsertLog(log: PeriodLog): Long {
            logs.removeAll { it.date == log.date }
            logs.add(log)
            return log.id
        }

        fun deleteLogByDate(date: LocalDate) {
            logs.removeAll { it.date == date }
        }

        override fun hasAnyLogs(): Boolean = logs.isNotEmpty()
    }

    private class FakeCyclePreferencesStore : CyclePreferencesStore {
        var storedBaselineCycleLength: Int = 28
        var storedBaselinePeriodDuration: Int = 5
        var storedIncludedAnomalyStartDates: Set<LocalDate> = emptySet()

        override fun getBaselineCycleLength(): Int = storedBaselineCycleLength

        override fun setBaselineCycleLength(days: Int) {
            storedBaselineCycleLength = days
        }

        override fun getBaselinePeriodDuration(): Int = storedBaselinePeriodDuration

        override fun setBaselinePeriodDuration(days: Int) {
            storedBaselinePeriodDuration = days
        }

        override fun getIncludedAnomalyStartDates(): Set<LocalDate> = storedIncludedAnomalyStartDates

        override fun setAnomalyIncluded(cycleStartDate: LocalDate, included: Boolean) {
            storedIncludedAnomalyStartDates = if (included) {
                storedIncludedAnomalyStartDates + cycleStartDate
            } else {
                storedIncludedAnomalyStartDates - cycleStartDate
            }
        }

        override fun pruneStaleAnomalyOverrides(validCycleStartDates: Set<LocalDate>) {
            storedIncludedAnomalyStartDates = storedIncludedAnomalyStartDates intersect validCycleStartDates
        }
    }

    private class FakeDailyEntryRepository : DailyEntryRepository {
        private val entries = mutableListOf<DailyEntry>()
        var rangeQueryCount: Int = 0

        override fun getEntriesByDateRange(startDate: LocalDate, endDate: LocalDate): List<DailyEntry> {
            rangeQueryCount++
            return entries.filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }
        }

        override fun getEntryByDate(date: LocalDate): DailyEntry? = entries.firstOrNull { it.date == date }

        fun upsertEntry(entry: DailyEntry) {
            entries.removeAll { it.date == entry.date }
            entries.add(entry)
        }

        fun deleteEntryByDate(date: LocalDate) {
            entries.removeAll { it.date == date }
        }

        override fun hasAnyEntries(): Boolean = entries.isNotEmpty()

        override fun saveDailyRecord(date: LocalDate, entry: DailyEntry?, periodLog: PeriodLog?) {
            if (entry != null) upsertEntry(entry) else deleteEntryByDate(date)
        }

        override fun applyHistoricalImport(
            entriesToUpsert: List<DailyEntry>,
            periodLogsToWrite: List<PeriodLog>,
            overwriteExistingPeriodLogs: Boolean
        ) {}
    }
}
