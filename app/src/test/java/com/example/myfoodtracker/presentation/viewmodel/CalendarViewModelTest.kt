package com.example.myfoodtracker.presentation.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.Observer
import com.example.myfoodtracker.domain.model.DailyEntry
import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.domain.model.PeriodLog
import com.example.myfoodtracker.domain.repository.DailyEntryRepository
import com.example.myfoodtracker.domain.repository.PeriodRepository
import com.example.myfoodtracker.domain.repository.CyclePreferencesStore
import com.example.myfoodtracker.domain.usecase.GetCalendarMonthUseCase
import com.example.myfoodtracker.domain.usecase.HasCalendarHistoryUseCase
import com.example.myfoodtracker.domain.usecase.PredictCyclesUseCase
import com.example.myfoodtracker.presentation.ui.calendar.CalendarMonthHelper
import com.example.myfoodtracker.presentation.ui.calendar.CalendarPagerAdapter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
    fun `setYearMonth clamps to pager boundaries and updates navigation flags`() {
        val anchor = YearMonth.of(2026, 11)
        val viewModel = createViewModel(anchor)
        var observedState: CalendarUiState? = null
        val observer = Observer<CalendarUiState> { observedState = it }
        viewModel.uiState.observeForever(observer)
        try {
            val minMonth = anchor.minusMonths(CalendarPagerAdapter.START_POSITION.toLong())
            viewModel.setYearMonth(minMonth.minusMonths(10))
            assertEquals(minMonth, observedState!!.currentYearMonth)
            assertFalse(observedState!!.canNavigatePrev)
            assertTrue(observedState!!.canNavigateNext)

            val maxMonth = anchor.plusMonths((CalendarPagerAdapter.TOTAL_PAGES - 1 - CalendarPagerAdapter.START_POSITION).toLong())
            viewModel.setYearMonth(maxMonth.plusMonths(10))
            assertEquals(maxMonth, observedState!!.currentYearMonth)
            assertTrue(observedState!!.canNavigatePrev)
            assertFalse(observedState!!.canNavigateNext)
        } finally {
            viewModel.uiState.removeObserver(observer)
        }
    }

    @Test
    fun `selectDay records selectedDate`() {
        val viewModel = createViewModel(YearMonth.of(2026, 11))
        val date = LocalDate.of(2026, 11, 15)
        val day = CalendarMonthHelper.buildMonthDays(YearMonth.of(2026, 11)).first { it.date == date }

        viewModel.selectDay(day)

        assertEquals(date, viewModel.selectedDate.value)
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

        override fun upsertLog(log: PeriodLog): Long {
            logs.removeAll { it.date == log.date }
            logs.add(log)
            return log.id
        }

        override fun deleteLogByDate(date: LocalDate) {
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

        override fun upsertEntry(entry: DailyEntry) {
            entries.removeAll { it.date == entry.date }
            entries.add(entry)
        }

        override fun deleteEntryByDate(date: LocalDate) {
            entries.removeAll { it.date == date }
        }

        override fun hasAnyEntries(): Boolean = entries.isNotEmpty()

        override fun saveDailyRecord(date: LocalDate, entry: DailyEntry?, periodLog: PeriodLog?) {
            if (entry != null) upsertEntry(entry) else deleteEntryByDate(date)
        }
    }
}
