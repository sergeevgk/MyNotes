package com.example.mynotes.presentation.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.map
import com.example.mynotes.domain.model.CalendarDaySummary
import com.example.mynotes.domain.model.StatusDotTone
import com.example.mynotes.domain.usecase.GetCalendarMonthUseCase
import com.example.mynotes.domain.usecase.HasCalendarHistoryUseCase
import com.example.mynotes.presentation.ui.calendar.CalendarMonthHelper
import com.example.mynotes.presentation.ui.calendar.CalendarPagerAdapter
import com.example.mynotes.presentation.ui.calendar.model.CalendarDay
import com.example.mynotes.presentation.ui.calendar.model.CalendarMonth
import com.example.mynotes.presentation.ui.calendar.model.PeriodPillUiModel
import com.example.mynotes.presentation.ui.calendar.model.StatusDotType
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

    private data class CalendarRequest(
        val yearMonth: YearMonth,
        val selectedDate: LocalDate,
        val version: Int = 0
    )

    private val minYearMonth: YearMonth =
        anchorYearMonth.minusMonths(CalendarPagerAdapter.START_POSITION.toLong())
    private val maxYearMonth: YearMonth =
        anchorYearMonth.plusMonths((CalendarPagerAdapter.TOTAL_PAGES - 1 - CalendarPagerAdapter.START_POSITION).toLong())

    private var currentLocale: Locale = Locale.getDefault()
    private var cachedToday: LocalDate = todayProvider()
    private var selectedDate: LocalDate = cachedToday
    private val monthCache = LinkedHashMap<YearMonth, CalendarMonth>()
    private val extraDaySummaries = LinkedHashMap<LocalDate, CalendarDay>()

    private val _displayedYearMonth = MutableLiveData(anchorYearMonth)
    val displayedYearMonth: LiveData<YearMonth> = _displayedYearMonth

    private val _request = MutableLiveData(CalendarRequest(anchorYearMonth, selectedDate))

    val uiState: LiveData<CalendarUiState> = _request.map { req ->
        val monthData = getMonthData(req.yearMonth)
        val weekdayContentDescriptions = CalendarMonthHelper.getWeekdayContentDescriptions(currentLocale)
        val selectedSummary = resolveSelectedDay(req.selectedDate, monthData)
        CalendarUiState(
            currentYearMonth = req.yearMonth,
            monthHeaderTitle = monthData.headerTitle,
            weekdayHeaders = monthData.weekdayHeaders,
            weekdayContentDescriptions = weekdayContentDescriptions,
            monthData = monthData,
            selectedDate = req.selectedDate,
            selectedDaySummary = selectedSummary,
            canNavigatePrev = req.yearMonth.isAfter(minYearMonth),
            canNavigateNext = req.yearMonth.isBefore(maxYearMonth),
            hasAnyHistory = hasCalendarHistoryUseCase()
        )
    }

    fun getMonthData(yearMonth: YearMonth): CalendarMonth {
        val today = todayProvider()
        if (today != cachedToday) {
            cachedToday = today
            monthCache.clear()
            extraDaySummaries.clear()
        }
        val cached = monthCache[yearMonth] ?: buildCalendarMonth(yearMonth, currentLocale, today).also { built ->
            if (monthCache.size >= MAX_CACHED_MONTHS) {
                val eldestKey = monthCache.keys.firstOrNull()
                if (eldestKey != null) {
                    monthCache.remove(eldestKey)
                }
            }
            monthCache[yearMonth] = built
        }
        return cached.withSelectedDate(selectedDate)
    }

    fun getMonthDays(yearMonth: YearMonth): List<CalendarDay> =
        getMonthData(yearMonth).days

    fun onDayTapped(date: LocalDate): DayTapAction {
        val currentMonth = _displayedYearMonth.value ?: anchorYearMonth
        val tappedDay = getMonthData(currentMonth).days.firstOrNull { it.date == date }
            ?: getMonthData(YearMonth.from(date)).days.firstOrNull { it.date == date }

        if (tappedDay == null || !tappedDay.hasLoggedData) {
            return DayTapAction.OPEN_SHEET
        }

        if (date == selectedDate) {
            return DayTapAction.OPEN_SHEET
        }

        selectedDate = date
        val current = _request.value ?: CalendarRequest(currentMonth, selectedDate)
        _request.value = current.copy(selectedDate = date)
        return DayTapAction.SELECT_INLINE
    }

    fun onDailyEntrySaved(date: LocalDate) {
        selectedDate = date
        cachedToday = todayProvider()
        monthCache.clear()
        extraDaySummaries.clear()
        val current = _request.value ?: CalendarRequest(anchorYearMonth, selectedDate)
        _request.value = current.copy(
            selectedDate = date,
            version = current.version + 1
        )
    }

    fun refreshMonthData() {
        cachedToday = todayProvider()
        monthCache.clear()
        extraDaySummaries.clear()
        val current = _request.value ?: CalendarRequest(anchorYearMonth, selectedDate)
        _request.value = current.copy(version = current.version + 1)
    }

    fun refreshLocale(locale: Locale = Locale.getDefault()) {
        if (currentLocale != locale) {
            currentLocale = locale
            monthCache.clear()
            extraDaySummaries.clear()
            val current = _request.value ?: CalendarRequest(anchorYearMonth, selectedDate)
            _request.value = current.copy(version = current.version + 1)
        }
    }

    fun navigateToPreviousMonth() {
        val current = _displayedYearMonth.value ?: anchorYearMonth
        if (current.isAfter(minYearMonth)) {
            setYearMonth(current.minusMonths(1))
        }
    }

    fun navigateToNextMonth() {
        val current = _displayedYearMonth.value ?: anchorYearMonth
        if (current.isBefore(maxYearMonth)) {
            setYearMonth(current.plusMonths(1))
        }
    }

    fun setYearMonth(yearMonth: YearMonth) {
        if (_displayedYearMonth.value != yearMonth) {
            _displayedYearMonth.value = yearMonth
            val current = _request.value ?: CalendarRequest(yearMonth, selectedDate)
            _request.value = current.copy(yearMonth = yearMonth)
        }
    }

    private fun resolveSelectedDay(targetDate: LocalDate, currentMonthData: CalendarMonth): CalendarDay {
        currentMonthData.days.firstOrNull { it.date == targetDate }?.let { return it }
        monthCache[YearMonth.from(targetDate)]?.days?.firstOrNull { it.date == targetDate }?.let {
            return it.copy(isSelected = true)
        }
        extraDaySummaries[targetDate]?.let { return it.copy(isSelected = true) }
        return CalendarDay(
            date = targetDate,
            dayNumber = targetDate.dayOfMonth.toString(),
            isCurrentMonth = YearMonth.from(targetDate) == currentMonthData.yearMonth,
            isToday = targetDate == cachedToday,
            isSelected = true,
            contentDescription = targetDate.toString()
        )
    }

    private fun buildCalendarMonth(
        yearMonth: YearMonth,
        locale: Locale,
        today: LocalDate
    ): CalendarMonth {
        val baseDays = CalendarMonthHelper.buildMonthDays(yearMonth, locale, today)
        val headerTitle = CalendarMonthHelper.formatMonthHeader(yearMonth, locale)
        val weekdayHeaders = CalendarMonthHelper.getWeekdayHeaders(locale)

        val summaries = getCalendarMonthUseCase(
            gridStartDate = baseDays.first().date,
            gridEndDate = baseDays.last().date,
            includeDates = setOf(selectedDate)
        )

        val enrichedDays = baseDays.map { day ->
            val summary = summaries[day.date] ?: return@map day
            day.applySummary(summary)
        }

        if (baseDays.none { it.date == selectedDate }) {
            summaries[selectedDate]?.let { extraSummary ->
                val baseExtra = CalendarDay(
                    date = selectedDate,
                    dayNumber = selectedDate.dayOfMonth.toString(),
                    isCurrentMonth = false,
                    isToday = selectedDate == today,
                    isSelected = true,
                    contentDescription = selectedDate.toString()
                )
                extraDaySummaries[selectedDate] = baseExtra.applySummary(extraSummary)
            }
        }

        return CalendarMonth(
            yearMonth = yearMonth,
            headerTitle = headerTitle,
            weekdayHeaders = weekdayHeaders,
            days = enrichedDays
        )
    }

    private fun CalendarMonth.withSelectedDate(targetDate: LocalDate): CalendarMonth =
        copy(days = days.map { day ->
            val shouldSelect = day.date == targetDate
            if (day.isSelected == shouldSelect) day else day.copy(isSelected = shouldSelect)
        })

    private fun CalendarDay.applySummary(summary: CalendarDaySummary): CalendarDay {
        val periodPill = if (summary.isPeriodActive) {
            PeriodPillUiModel(
                isStart = summary.isPeriodStart,
                isEnd = summary.isPeriodEnd,
                isConfirmed = summary.isPeriodConfirmed
            )
        } else {
            null
        }
        return copy(
            periodPill = periodPill,
            periodFlow = summary.periodFlow,
            hasLoggedData = summary.hasLoggedData,
            cycleDay = summary.cycleDay,
            statusDots = summary.statusDots.map { it.toUiDotType() },
            mood = summary.mood,
            energyLevel = summary.energyLevel,
            sleepQuality = summary.sleepQuality,
            symptoms = summary.symptoms,
            freeformNote = summary.freeformNote,
            hasWellness = summary.hasWellness,
            hasMood = summary.hasMood,
            hasSymptoms = summary.hasSymptoms,
            hasFreeformNote = summary.hasFreeformNote
        )
    }

    private fun StatusDotTone.toUiDotType(): StatusDotType = when (this) {
        StatusDotTone.GREEN -> StatusDotType.GREEN
        StatusDotTone.YELLOW -> StatusDotType.YELLOW
        StatusDotTone.ORANGE -> StatusDotType.ORANGE
        StatusDotTone.RED -> StatusDotType.RED
    }

    private companion object {
        const val MAX_CACHED_MONTHS = 6
    }
}
