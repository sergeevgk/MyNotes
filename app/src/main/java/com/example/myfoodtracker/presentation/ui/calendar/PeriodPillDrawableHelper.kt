package com.example.myfoodtracker.presentation.ui.calendar

import android.content.Context
import android.graphics.drawable.GradientDrawable
import androidx.core.content.ContextCompat
import com.example.myfoodtracker.R
import com.example.myfoodtracker.presentation.ui.calendar.model.PeriodPillUiModel

/**
 * Builds [GradientDrawable] instances for confirmed period pill bars with LTR/RTL-aware
 * rounded outer endpoints and 0px inner corners.
 */
object PeriodPillDrawableHelper {

    private const val OUTER_RADIUS_DP = 10f

    fun getPillDrawable(
        context: Context,
        pill: PeriodPillUiModel,
        isRtl: Boolean
    ): GradientDrawable {
        val outerRadiusPx = OUTER_RADIUS_DP * context.resources.displayMetrics.density
        val radii = computeCornerRadii(
            isStart = pill.isStart,
            isEnd = pill.isEnd,
            isRtl = isRtl,
            outerRadiusPx = outerRadiusPx
        )
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(ContextCompat.getColor(context, R.color.period_confirmed))
            cornerRadii = radii
        }
    }

    internal fun computeCornerRadii(
        isStart: Boolean,
        isEnd: Boolean,
        isRtl: Boolean,
        outerRadiusPx: Float
    ): FloatArray {
        val leftRadius = if (isRtl) {
            if (isEnd) outerRadiusPx else 0f
        } else {
            if (isStart) outerRadiusPx else 0f
        }
        val rightRadius = if (isRtl) {
            if (isStart) outerRadiusPx else 0f
        } else {
            if (isEnd) outerRadiusPx else 0f
        }
        return floatArrayOf(
            leftRadius, leftRadius,
            rightRadius, rightRadius,
            rightRadius, rightRadius,
            leftRadius, leftRadius
        )
    }
}
