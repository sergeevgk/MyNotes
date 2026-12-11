package com.example.mynotes.presentation.ui.calendar

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.mynotes.R
import com.example.mynotes.databinding.ItemCalendarDayBinding
import com.example.mynotes.presentation.ui.calendar.model.CalendarDay

/**
 * Adapter for rendering individual day cells inside a 7-column monthly calendar grid.
 */
class CalendarDayAdapter(
    private val onDayClicked: (CalendarDay) -> Unit
) : ListAdapter<CalendarDay, CalendarDayAdapter.ViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemCalendarDayBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding, onDayClicked)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ViewHolder(
        private val binding: ItemCalendarDayBinding,
        private val onDayClicked: (CalendarDay) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private val dotViews = listOf(binding.dot1, binding.dot2, binding.dot3)

        fun bind(day: CalendarDay) {
            val context = binding.root.context
            binding.tvDayNumber.text = day.dayNumber
            binding.tvDayNumber.setTypeface(null, if (day.isToday) Typeface.BOLD else Typeface.NORMAL)
            binding.tvDayNumber.setTextColor(
                ContextCompat.getColor(
                    context,
                    if (day.isCurrentMonth) R.color.ink_primary else R.color.ink_disabled
                )
            )

            when {
                day.isSelected -> binding.root.setBackgroundResource(R.drawable.bg_calendar_day_selected)
                day.isToday && day.isCurrentMonth -> binding.root.setBackgroundResource(R.drawable.bg_calendar_day_today)
                !day.isCurrentMonth -> binding.root.setBackgroundResource(R.drawable.bg_calendar_day_inactive)
                else -> binding.root.background = null
            }

            val periodPill = day.periodPill
            if (periodPill != null) {
                val isRtl = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
                binding.viewPeriodPill.visibility = View.VISIBLE
                binding.viewPeriodPill.background = PeriodPillDrawableHelper.getPillDrawable(
                    context = context,
                    pill = periodPill,
                    isRtl = isRtl
                )
            } else {
                binding.viewPeriodPill.visibility = View.INVISIBLE
                binding.viewPeriodPill.background = null
            }

            for (index in dotViews.indices) {
                val dotView = dotViews[index]
                if (index < day.statusDots.size) {
                    dotView.visibility = View.VISIBLE
                    dotView.backgroundTintList = ColorStateList.valueOf(
                        ContextCompat.getColor(context, day.statusDots[index].colorRes)
                    )
                } else {
                    dotView.visibility = View.GONE
                }
            }

            binding.root.contentDescription = CalendarAccessibilityFormatter.formatDayDescription(context, day)
            binding.root.setOnClickListener { onDayClicked(day) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<CalendarDay>() {
        override fun areItemsTheSame(oldItem: CalendarDay, newItem: CalendarDay): Boolean =
            oldItem.date == newItem.date

        override fun areContentsTheSame(oldItem: CalendarDay, newItem: CalendarDay): Boolean =
            oldItem == newItem
    }
}
