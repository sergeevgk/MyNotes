package com.example.mynotes.presentation.ui.calendar

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.viewpager2.widget.ViewPager2
import com.example.mynotes.R
import com.example.mynotes.databinding.FragmentCalendarBinding
import com.example.mynotes.domain.model.DailyEntryOptions
import com.example.mynotes.domain.model.FlowIntensity
import com.example.mynotes.domain.repository.SessionRepository
import com.example.mynotes.presentation.ui.calendar.model.CalendarDay
import com.example.mynotes.presentation.viewmodel.CalendarViewModel
import com.example.mynotes.presentation.viewmodel.DayTapAction
import com.google.android.material.chip.Chip
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.time.LocalDate

/**
 * Default landing destination for the Calendar / Notes tab.
 * Displays a compact 7-column monthly calendar grid with swipe pagination, chevron navigation,
 * and an inline day summary panel for the selected date.
 */
class CalendarFragment : Fragment() {

    private var _binding: FragmentCalendarBinding? = null
    private val binding get() = _binding!!

    private val sessionRepository: SessionRepository by inject()
    private val calendarViewModel: CalendarViewModel by viewModel()

    private var pagerAdapter: CalendarPagerAdapter? = null
    private var pageChangeCallback: ViewPager2.OnPageChangeCallback? = null
    private var lastRenderedMonthData: com.example.mynotes.presentation.ui.calendar.model.CalendarMonth? = null
    private var hasCompletedInitialResume: Boolean = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCalendarBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (sessionRepository.getActiveProfile() == null) {
            findNavController().navigate(R.id.action_calendarFragment_to_passcodeAuthFragment)
            return
        }

        hasCompletedInitialResume = false
        calendarViewModel.refreshLocale()
        // Invalidate the ViewModel month cache before the pager renders: the
        // ViewModel survives Calendar → Settings → Calendar tab switches, so
        // baseline/anomaly changes made in Settings must not be shadowed by a
        // stale cached projection (story 4.2 AC #7).
        calendarViewModel.refreshMonthData()
        childFragmentManager.setFragmentResultListener(
            DailyEntryBottomSheet.REQUEST_KEY_SAVED,
            viewLifecycleOwner
        ) { _, bundle ->
            val savedDate = bundle.getString(DailyEntryBottomSheet.EXTRA_SAVED_DATE)
                ?.let { raw -> runCatching { LocalDate.parse(raw) }.getOrNull() }
            if (savedDate != null) {
                calendarViewModel.onDailyEntrySaved(savedDate)
            } else {
                calendarViewModel.refreshMonthData()
            }
            binding.root.announceForAccessibility(getString(R.string.daily_entry_saved))
        }
        setupPager()
        setupNavigationControls()
        observeUiState()
    }

    override fun onResume() {
        super.onResume()
        if (hasCompletedInitialResume) {
            calendarViewModel.refreshLocale()
            calendarViewModel.refreshMonthData()
        } else {
            hasCompletedInitialResume = true
        }
    }

    private fun setupPager() {
        val adapter = CalendarPagerAdapter(
            baseYearMonth = calendarViewModel.anchorYearMonth,
            getMonthDays = calendarViewModel::getMonthDays
        ) { day ->
            when (calendarViewModel.onDayTapped(day.date)) {
                DayTapAction.SELECT_INLINE -> Unit
                DayTapAction.OPEN_SHEET -> {
                    DailyEntryBottomSheet.newInstance(day.date)
                        .show(childFragmentManager, DailyEntryBottomSheet.TAG)
                }
            }
        }
        pagerAdapter = adapter
        binding.vpCalendarPager.adapter = adapter

        val initialMonth = calendarViewModel.displayedYearMonth.value ?: calendarViewModel.anchorYearMonth
        binding.vpCalendarPager.setCurrentItem(adapter.positionForYearMonth(initialMonth), false)

        val callback = object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                calendarViewModel.setYearMonth(adapter.yearMonthForPosition(position))
            }
        }
        pageChangeCallback = callback
        binding.vpCalendarPager.registerOnPageChangeCallback(callback)
    }

    private fun setupNavigationControls() {
        binding.btnPrevMonth.setOnClickListener {
            calendarViewModel.navigateToPreviousMonth()
        }

        binding.btnNextMonth.setOnClickListener {
            calendarViewModel.navigateToNextMonth()
        }
    }

    private fun observeUiState() {
        val weekdayViews = listOf(
            binding.tvWeekday0,
            binding.tvWeekday1,
            binding.tvWeekday2,
            binding.tvWeekday3,
            binding.tvWeekday4,
            binding.tvWeekday5,
            binding.tvWeekday6
        )

        calendarViewModel.uiState.observe(viewLifecycleOwner) { state ->
            binding.tvMonthHeader.text = state.monthHeaderTitle
            state.weekdayHeaders.forEachIndexed { index, label ->
                if (index < weekdayViews.size) {
                    weekdayViews[index].text = label
                    weekdayViews[index].contentDescription =
                        state.weekdayContentDescriptions.getOrNull(index)
                }
            }

            binding.btnPrevMonth.isEnabled = state.canNavigatePrev
            binding.btnPrevMonth.alpha = if (state.canNavigatePrev) 1f else 0.38f
            binding.btnNextMonth.isEnabled = state.canNavigateNext
            binding.btnNextMonth.alpha = if (state.canNavigateNext) 1f else 0.38f
            binding.cardEmptyPrompt.visibility = if (state.hasAnyHistory) View.GONE else View.VISIBLE

            bindSelectedDaySummary(state.selectedDaySummary)

            val adapter = pagerAdapter ?: return@observe
            val targetPosition = adapter.positionForYearMonth(state.currentYearMonth)
            if (binding.vpCalendarPager.currentItem != targetPosition) {
                binding.vpCalendarPager.setCurrentItem(targetPosition, true)
            } else if (lastRenderedMonthData != null && lastRenderedMonthData != state.monthData) {
                val startPos = (targetPosition - 1).coerceAtLeast(0)
                val endPos = (targetPosition + 1).coerceAtMost(adapter.itemCount - 1)
                adapter.notifyItemRangeChanged(startPos, endPos - startPos + 1)
            }
            lastRenderedMonthData = state.monthData
        }
    }

    private fun bindSelectedDaySummary(day: CalendarDay) {
        binding.tvSummaryDate.text = DailyEntryDateFormatter.formatHeaderDate(day.date)

        val cycleDay = day.cycleDay
        if (cycleDay != null) {
            binding.tvSummaryCycleDay.text = getString(R.string.cycle_day_format, cycleDay)
            binding.tvSummaryCycleDay.visibility = View.VISIBLE
        } else {
            binding.tvSummaryCycleDay.visibility = View.GONE
        }

        val chipGroup = binding.chipGroupSummaryBadges
        chipGroup.removeAllViews()

        day.periodFlow?.let { flow ->
            val flowLabel = getString(FLOW_LABELS[flow] ?: R.string.flow_medium)
            chipGroup.addView(
                createSummaryBadge(
                    label = getString(R.string.calendar_summary_period_flow_format, flowLabel),
                    bgColorRes = R.color.period_predicted,
                    strokeColorRes = R.color.period_confirmed
                )
            )
        }

        day.mood?.let { moodKey ->
            val label = MOOD_LABELS[moodKey.lowercase()]?.let { getString(it) } ?: moodKey
            chipGroup.addView(
                createSummaryBadge(
                    label = label,
                    bgColorRes = R.color.chip_mood_selected_bg,
                    strokeColorRes = R.color.dot_mood
                )
            )
        }

        day.energyLevel?.let { energyKey ->
            val label = ENERGY_LABELS[energyKey.lowercase()]?.let { getString(it) } ?: energyKey
            chipGroup.addView(
                createSummaryBadge(
                    label = label,
                    bgColorRes = R.color.chip_wellness_selected_bg,
                    strokeColorRes = R.color.dot_wellness
                )
            )
        }

        day.sleepQuality?.let { sleepKey ->
            val label = SLEEP_LABELS[sleepKey.lowercase()]?.let { getString(it) } ?: sleepKey
            chipGroup.addView(
                createSummaryBadge(
                    label = label,
                    bgColorRes = R.color.chip_wellness_selected_bg,
                    strokeColorRes = R.color.dot_wellness
                )
            )
        }

        day.symptoms.forEach { symptomKey ->
            val normalized = symptomKey.lowercase()
            val label = SYMPTOM_LABELS[normalized]?.let { getString(it) } ?: symptomKey
            val isFeelGood = normalized == DailyEntryOptions.SYMPTOM_FEEL_GOOD
            chipGroup.addView(
                createSummaryBadge(
                    label = label,
                    bgColorRes = if (isFeelGood) R.color.chip_wellness_selected_bg else R.color.chip_symptom_selected_bg,
                    strokeColorRes = if (isFeelGood) R.color.dot_wellness else R.color.dot_symptom
                )
            )
        }

        chipGroup.visibility = if (chipGroup.childCount > 0) View.VISIBLE else View.GONE

        val note = day.freeformNote?.trim()
        if (!note.isNullOrEmpty()) {
            binding.tvSummaryNote.text = note
            binding.tvSummaryNote.visibility = View.VISIBLE
        } else {
            binding.tvSummaryNote.visibility = View.GONE
        }

        binding.tvSummaryEmptyHint.visibility = if (day.hasLoggedData) View.GONE else View.VISIBLE
    }

    private fun createSummaryBadge(
        label: String,
        @ColorRes bgColorRes: Int,
        @ColorRes strokeColorRes: Int
    ): Chip {
        val context = requireContext()
        val density = resources.displayMetrics.density
        return Chip(context).apply {
            text = label
            isClickable = false
            isCheckable = false
            isFocusable = false
            setEnsureMinTouchTargetSize(false)
            chipMinHeight = 28f * density
            chipStartPadding = 8f * density
            chipEndPadding = 8f * density
            textStartPadding = 2f * density
            textEndPadding = 2f * density
            chipStrokeWidth = 1f * density
            shapeAppearanceModel = shapeAppearanceModel.toBuilder()
                .setAllCornerSizes(resources.getDimension(R.dimen.radius_card_small))
                .build()
            chipBackgroundColor = ColorStateList.valueOf(ContextCompat.getColor(context, bgColorRes))
            chipStrokeColor = ColorStateList.valueOf(ContextCompat.getColor(context, strokeColorRes))
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelMedium)
            setTextColor(ContextCompat.getColor(context, R.color.ink_primary))
        }
    }

    override fun onDestroyView() {
        pageChangeCallback?.let { binding.vpCalendarPager.unregisterOnPageChangeCallback(it) }
        pageChangeCallback = null
        binding.vpCalendarPager.adapter = null
        pagerAdapter = null
        lastRenderedMonthData = null
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        val FLOW_LABELS = mapOf(
            FlowIntensity.SPOTTING to R.string.flow_spotting,
            FlowIntensity.LIGHT to R.string.flow_light,
            FlowIntensity.MEDIUM to R.string.flow_medium,
            FlowIntensity.HEAVY to R.string.flow_heavy
        )

        val MOOD_LABELS = mapOf(
            DailyEntryOptions.MOOD_PLEASANT to R.string.mood_pleasant,
            DailyEntryOptions.MOOD_NEUTRAL to R.string.mood_neutral,
            DailyEntryOptions.MOOD_SWINGING to R.string.mood_swinging,
            DailyEntryOptions.MOOD_UNPLEASANT to R.string.mood_unpleasant
        )

        val ENERGY_LABELS = mapOf(
            DailyEntryOptions.ENERGY_HIGH to R.string.energy_high,
            DailyEntryOptions.ENERGY_LOW to R.string.energy_low
        )

        val SLEEP_LABELS = mapOf(
            DailyEntryOptions.SLEEP_WELL_RESTED to R.string.sleep_well_rested,
            DailyEntryOptions.SLEEP_TIRED to R.string.sleep_tired
        )

        val SYMPTOM_LABELS = mapOf(
            DailyEntryOptions.SYMPTOM_CRAMPS to R.string.symptom_cramps,
            DailyEntryOptions.SYMPTOM_HEADACHE to R.string.symptom_headache,
            DailyEntryOptions.SYMPTOM_BLOATING to R.string.symptom_bloating,
            DailyEntryOptions.SYMPTOM_BACKACHE to R.string.symptom_backache,
            DailyEntryOptions.SYMPTOM_TENDER_BREASTS to R.string.symptom_tender_breasts,
            DailyEntryOptions.SYMPTOM_ACNE to R.string.symptom_acne,
            DailyEntryOptions.SYMPTOM_FATIGUE to R.string.symptom_fatigue,
            DailyEntryOptions.SYMPTOM_INSOMNIA to R.string.symptom_insomnia,
            DailyEntryOptions.SYMPTOM_SPOTTING to R.string.symptom_spotting,
            DailyEntryOptions.SYMPTOM_FEEL_GOOD to R.string.symptom_feel_good,
            DailyEntryOptions.SYMPTOM_NAUSEA to R.string.symptom_nausea,
            DailyEntryOptions.SYMPTOM_CONSTIPATION to R.string.symptom_constipation,
            DailyEntryOptions.SYMPTOM_DIARRHEA to R.string.symptom_diarrhea,
            DailyEntryOptions.SYMPTOM_GAS to R.string.symptom_gas,
            DailyEntryOptions.SYMPTOM_STOMACH_PAIN to R.string.symptom_stomach_pain,
            DailyEntryOptions.SYMPTOM_REFLUX to R.string.symptom_reflux
        )
    }
}
