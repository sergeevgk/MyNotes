package com.example.myfoodtracker.presentation.ui.calendar

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.viewpager2.widget.ViewPager2
import com.example.myfoodtracker.R
import com.example.myfoodtracker.databinding.FragmentCalendarBinding
import com.example.myfoodtracker.domain.repository.SessionRepository
import com.example.myfoodtracker.presentation.viewmodel.CalendarViewModel
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/**
 * Default landing destination for the Calendar / Notes tab.
 * Displays a 7-column monthly calendar grid with swipe pagination and chevron navigation.
 */
class CalendarFragment : Fragment() {

    private var _binding: FragmentCalendarBinding? = null
    private val binding get() = _binding!!

    private val sessionRepository: SessionRepository by inject()
    private val calendarViewModel: CalendarViewModel by viewModel()

    private var pagerAdapter: CalendarPagerAdapter? = null
    private var pageChangeCallback: ViewPager2.OnPageChangeCallback? = null
    private var lastRenderedMonthData: com.example.myfoodtracker.presentation.ui.calendar.model.CalendarMonth? = null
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
        ) { _, _ ->
            calendarViewModel.refreshMonthData()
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
            calendarViewModel.selectDay(day)
            if (!childFragmentManager.isStateSaved &&
                childFragmentManager.findFragmentByTag(DailyEntryBottomSheet.TAG) == null
            ) {
                DailyEntryBottomSheet.newInstance(day.date)
                    .showNow(childFragmentManager, DailyEntryBottomSheet.TAG)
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

    override fun onDestroyView() {
        pageChangeCallback?.let { binding.vpCalendarPager.unregisterOnPageChangeCallback(it) }
        pageChangeCallback = null
        binding.vpCalendarPager.adapter = null
        pagerAdapter = null
        lastRenderedMonthData = null
        super.onDestroyView()
        _binding = null
    }
}
