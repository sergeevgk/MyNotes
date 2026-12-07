package com.example.myfoodtracker.presentation.ui.calendar

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import androidx.core.content.ContextCompat
import com.example.myfoodtracker.R
import com.example.myfoodtracker.presentation.ui.calendar.model.PeriodPillUiModel
import kotlin.math.roundToInt

/**
 * Builds drawables for period pill bars: solid confirmed spans and dashed pastel projected
 * spans, with LTR/RTL-aware rounded outer endpoints and 0px inner corners. Adjacent cells of
 * a projected span are connected by hiding the dashed stroke on shared inner edges so no
 * vertical dashed seams appear between days.
 */
object PeriodPillDrawableHelper {

    private const val OUTER_RADIUS_DP = 10f
    private const val PREDICTED_STROKE_WIDTH_DP = 1f
    private const val PREDICTED_DASH_WIDTH_DP = 4f
    private const val PREDICTED_DASH_GAP_DP = 3f

    fun getPillDrawable(
        context: Context,
        pill: PeriodPillUiModel,
        isRtl: Boolean
    ): Drawable {
        val density = context.resources.displayMetrics.density
        val outerRadiusPx = OUTER_RADIUS_DP * density
        val radii = computeCornerRadii(
            isStart = pill.isStart,
            isEnd = pill.isEnd,
            isRtl = isRtl,
            outerRadiusPx = outerRadiusPx
        )
        val fill = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadii = radii
        }

        if (pill.isConfirmed) {
            fill.setColor(ContextCompat.getColor(context, R.color.period_confirmed))
            return fill
        }

        val strokeWidthPx = (PREDICTED_STROKE_WIDTH_DP * density).roundToInt().coerceAtLeast(1)
        fill.setColor(ContextCompat.getColor(context, R.color.period_predicted))
        fill.setStroke(
            strokeWidthPx,
            ContextCompat.getColor(context, R.color.period_predicted_border),
            PREDICTED_DASH_WIDTH_DP * density,
            PREDICTED_DASH_GAP_DP * density
        )

        val (leftInsetPx, rightInsetPx) =
            computeStrokeEdgeInsets(isStart = pill.isStart, isEnd = pill.isEnd, isRtl = isRtl, strokeWidthPx = strokeWidthPx)
        // Negative horizontal insets on connected inner edges hide the dashed stroke where the
        // neighbouring projected day continues, so multi-day spans have no vertical seams.
        // Explicitly zero padding so negative insets never leak onto recycled pill Views.
        return LayerDrawable(arrayOf(fill)).apply {
            setLayerInset(0, leftInsetPx, 0, rightInsetPx, 0)
            setPadding(0, 0, 0, 0)
        }
    }

    /**
     * Pure-Kotlin inset computation for unit testing: returns (leftInsetPx, rightInsetPx)
     * that hide the dashed stroke on connected inner horizontal edge(s).
     */
    internal fun computeStrokeEdgeInsets(
        isStart: Boolean,
        isEnd: Boolean,
        isRtl: Boolean,
        strokeWidthPx: Int
    ): Pair<Int, Int> {
        val connectedLeft = if (isRtl) !isEnd else !isStart
        val connectedRight = if (isRtl) !isStart else !isEnd
        val leftInset = if (connectedLeft) -strokeWidthPx else 0
        val rightInset = if (connectedRight) -strokeWidthPx else 0
        return leftInset to rightInset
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
