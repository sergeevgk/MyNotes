package com.example.myfoodtracker.presentation.ui.calendar

import android.graphics.Rect
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.myfoodtracker.R
import com.example.myfoodtracker.databinding.ItemCalendarMonthPageBinding
import com.example.myfoodtracker.presentation.ui.calendar.model.CalendarDay
import java.time.YearMonth

/**
 * Virtual infinite pager adapter for monthly calendar grids in ViewPager2.
 */
class CalendarPagerAdapter(
    private val baseYearMonth: YearMonth = YearMonth.now(),
    private val getMonthDays: (YearMonth) -> List<CalendarDay>,
    private val onDayClicked: (CalendarDay) -> Unit
) : RecyclerView.Adapter<CalendarPagerAdapter.MonthPageViewHolder>() {

    private val sharedViewPool: RecyclerView.RecycledViewPool by lazy(LazyThreadSafetyMode.NONE) {
        RecyclerView.RecycledViewPool().apply {
            setMaxRecycledViews(0, 84)
        }
    }

    override fun getItemCount(): Int = TOTAL_PAGES

    fun yearMonthForPosition(position: Int): YearMonth =
        yearMonthForPosition(baseYearMonth, position)

    fun positionForYearMonth(yearMonth: YearMonth): Int =
        positionForYearMonth(baseYearMonth, yearMonth)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MonthPageViewHolder {
        val binding = ItemCalendarMonthPageBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return MonthPageViewHolder(binding, sharedViewPool, getMonthDays, onDayClicked)
    }

    override fun onBindViewHolder(holder: MonthPageViewHolder, position: Int) {
        holder.bind(yearMonthForPosition(position))
    }

    class MonthPageViewHolder(
        binding: ItemCalendarMonthPageBinding,
        sharedViewPool: RecyclerView.RecycledViewPool,
        private val getMonthDays: (YearMonth) -> List<CalendarDay>,
        onDayClicked: (CalendarDay) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private val dayAdapter = CalendarDayAdapter(onDayClicked)

        init {
            val recyclerView = binding.rvMonthGrid
            recyclerView.layoutManager = GridLayoutManager(recyclerView.context, COLUMNS)
            recyclerView.setRecycledViewPool(sharedViewPool)
            recyclerView.adapter = dayAdapter
            recyclerView.isNestedScrollingEnabled = false
            val gapPx = recyclerView.resources.getDimensionPixelSize(R.dimen.calendar_cell_gap)
            recyclerView.addItemDecoration(GridSpacingItemDecoration(COLUMNS, gapPx))
        }

        fun bind(yearMonth: YearMonth) {
            dayAdapter.submitList(getMonthDays(yearMonth))
        }
    }

    private class GridSpacingItemDecoration(
        private val spanCount: Int,
        private val spacingPx: Int
    ) : RecyclerView.ItemDecoration() {

        override fun getItemOffsets(
            outRect: Rect,
            view: View,
            parent: RecyclerView,
            state: RecyclerView.State
        ) {
            val position = parent.getChildAdapterPosition(view)
            if (position == RecyclerView.NO_POSITION) return

            // Keep 0px horizontal spacing between columns so contiguous period pill bars connect flush.
            outRect.left = 0
            outRect.right = 0
            if (position >= spanCount) {
                outRect.top = spacingPx
            }
        }
    }

    companion object {
        const val START_POSITION = 1200
        const val TOTAL_PAGES = 2401
        private const val COLUMNS = 7

        fun yearMonthForPosition(baseYearMonth: YearMonth, position: Int): YearMonth =
            baseYearMonth.plusMonths((position - START_POSITION).toLong())

        fun positionForYearMonth(baseYearMonth: YearMonth, yearMonth: YearMonth): Int {
            val monthDiff = (yearMonth.year.toLong() - baseYearMonth.year.toLong()) * 12L +
                (yearMonth.monthValue - baseYearMonth.monthValue).toLong()
            return (START_POSITION.toLong() + monthDiff)
                .coerceIn(0L, (TOTAL_PAGES - 1).toLong())
                .toInt()
        }
    }
}
