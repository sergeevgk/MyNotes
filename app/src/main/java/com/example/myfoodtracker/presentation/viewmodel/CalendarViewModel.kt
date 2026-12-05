package com.example.myfoodtracker.presentation.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.map
import com.example.myfoodtracker.domain.model.StatusDotCategory
import com.example.myfoodtracker.domain.usecase.GetCalendarMonthUseCase
import com.example.myfoodtracker.domain.usecase.HasCalendarHistoryUseCase
import com.example.myfoodtracker.presentation.ui.calendar.CalendarMonthHelper
import com.example.myfoodtracker.presentation.ui.calendar.CalendarPagerAdapter
import com.example.myfoodtracker.presentation.ui.calendar.model.CalendarDay
import com.example.myfoodtracker.presentation.ui.calendar.model.CalendarMonth
import com.example.myfoodtracker.presentation.ui.calendar.model.PeriodPillUiModel
import com.example.myfoodtracker.presentation.ui.calendar.model.StatusDotType
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/**
 * Holds the active displayed month and day selection state for [CalendarFragment].
 */
class CalendarViewModel(
    private val getCalendarMonthUseCase: GetCalendarMonthUseCase,
    private val hasCalendarHistoryUseCase: HasCalendarHistoryUseCase,
    val anchorYearMonth: YearMonth = YearMonth.now(),
    private val todayProvider: () -> LocalDate = { LocalDate.now() }
) : ViewModel() {

    private val minYearMonth: YearMonth =
        anchorYearMonth.minusMonths(CalendarPagerAdapter.START_POSITION.toLong())
    private val maxYearMonth: YearMonth =
        anchorYearMonth.plusMonths((CalendarPagerAdapter.TOTAL_PAGES - 1 - CalendarPagerAdapter.START_POSITION).toLong())

    private var currentLocale: Locale = Locale.getDefault()
    private var cachedToday: LocalDate = todayProvider()
    private val monthCache = LinkedHashMap<YearMonth, CalendarMonth>()

    private val _displayedYearMonth = MutableLiveData(anchorYearMonth)
    val displayedYearMonth: LiveData<YearMonth> = _displayedYearMonth

    private val _selectedDate = MutableLiveData<LocalDate?>()
    val selectedDate: LiveData<LocalDate?> = _selectedDate

    val uiState: LiveData<CalendarUiState> = _displayedYearMonth.map { yearMonth ->
        val monthData = getMonthData(yearMonth)
        val weekdayContentDescriptions = CalendarMonthHelper.getWeekdayContentDescriptions(currentLocale)
        CalendarUiState(
            currentYearMonth = yearMonth,
            monthHeaderTitle = monthData.headerTitle,
            weekdayHeaders = monthData.weekdayHeaders,
            weekdayContentDescriptions = weekdayContentDescriptions,
            monthData = monthData,
            canNavigatePrev = yearMonth.isAfter(minYearMonth),
            canNavigateNext = yearMonth.isBefore(maxYearMonth),
            hasAnyHistory = hasCalendarHistoryUseCase()
        )
    }

    fun getMonthData(yearMonth: YearMonth): CalendarMonth {
        val today = todayProvider()
        if (today != cachedToday) {
            cachedToday = today
            monthCache.clear()
        }
        monthCache[yearMonth]?.let { return it }

        val built = buildCalendarMonth(yearMonth, currentLocale, today)
        if (monthCache.size >= MAX_CACHED_MONTHS) {
            val eldestKey = monthCache.keys.firstOrNull()
            if (eldestKey != null) {
                monthCache.remove(eldestKey)
            }
        }
        monthCache[yearMonth] = built
        return built
    }

    fun getMonthDays(yearMonth: YearMonth): List<CalendarDay> =
        getMonthData(yearMonth).days

    fun refreshMonthData() {
        cachedToday = todayProvider()
        monthCache.clear()
        _displayedYearMonth.value = _displayedYearMonth.value ?: anchorYearMonth
    }

    fun refreshLocale(locale: Locale = Locale.getDefault()) {
        if (currentLocale != locale) {
            currentLocale = locale
            monthCache.clear()
            _displayedYearMonth.value = _displayedYearMonth.value ?: anchorYearMonth
        }
    }

    fun navigateToPreviousMonth() {
        val current = _displayedYearMonth.value ?: anchorYearMonth
        if (current.isAfter(minYearMonth)) {
            _displayedYearMonth.value = current.minusMonths(1)
        }
    }

    fun navigateToNextMonth() {
        val current = _displayedYearMonth.value ?: anchorYearMonth
        if (current.isBefore(maxYearMonth)) {
            _displayedYearMonth.value = current.plusMonths(1)
        }
    }

    fun setYearMonth(yearMonth: YearMonth) {
        val clamped = clampYearMonth(yearMonth)
        if (_displayedYearMonth.value != clamped) {
            _displayedYearMonth.value = clamped
        }
    }

    fun selectDay(day: CalendarDay) {
        _selectedDate.value = day.date
    }

    private fun buildCalendarMonth(
        yearMonth: YearMonth,
        locale: Locale,
        today: LocalDate
    ): CalendarMonth {
        val baseDays = CalendarMonthHelper.buildMonthDays(yearMonth, locale, today)
        val headerTitle = CalendarMonthHelper.formatMonthHeader(yearMonth, locale)
        val weekdayHeaders = CalendarMonthHelper.getWeekdayHeaders(locale)
        if (baseDays.isEmpty()) {
            return CalendarMonth(
                yearMonth = yearMonth,
                headerTitle = headerTitle,
                weekdayHeaders = weekdayHeaders,
                days = emptyList()
            )
        }

        val summaries = getCalendarMonthUseCase(
            gridStartDate = baseDays.first().date,
            gridEndDate = baseDays.last().date
        )

        val enrichedDays = baseDays.map { day ->
            val summary = summaries[day.date] ?: return@map day
            val periodPill = if (summary.isPeriodActive) {
                PeriodPillUiModel(
                    isStart = summary.isPeriodStart,
                    isEnd = summary.isPeriodEnd,
                    isConfirmed = summary.isPeriodConfirmed
                )
            } else {
                null
            }
            day.copy(
                periodPill = periodPill,
                periodFlow = summary.periodFlow,
                statusDots = summary.statusDots.map { it.toUiDotType() },
                hasWellness = summary.hasWellness,
                hasMood = summary.hasMood,
                hasSymptoms = summary.hasSymptoms,
                hasFreeformNote = summary.hasFreeformNote
            )
        }

        return CalendarMonth(
            yearMonth = yearMonth,
            headerTitle = headerTitle,
            weekdayHeaders = weekdayHeaders,
            days = enrichedDays
        )
    }

    private fun StatusDotCategory.toUiDotType(): StatusDotType = when (this) {
        StatusDotCategory.SYMPTOM -> StatusDotType.SYMPTOM
        StatusDotCategory.MOOD -> StatusDotType.MOOD
        StatusDotCategory.WELLNESS -> StatusDotType.WELLNESS
        StatusDotCategory.NOTE -> StatusDotType.NOTE
    }

    private fun clampYearMonth(yearMonth: YearMonth): YearMonth = when {
        yearMonth.isBefore(minYearMonth) -> minYearMonth
        yearMonth.isAfter(maxYearMonth) -> maxYearMonth
        else -> yearMonth
    }

    private companion object {
        const val MAX_CACHED_MONTHS = 6
    }
}
