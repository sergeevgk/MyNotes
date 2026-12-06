package com.example.myfoodtracker.presentation.ui.calendar

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class PeriodPillDrawableHelperTest {

    private val radius = 20f

    @Test
    fun `LTR start-only pill rounds left corners and leaves right corners flat`() {
        val radii = PeriodPillDrawableHelper.computeCornerRadii(
            isStart = true,
            isEnd = false,
            isRtl = false,
            outerRadiusPx = radius
        )

        assertArrayEquals(floatArrayOf(radius, radius, 0f, 0f, 0f, 0f, radius, radius), radii, 0.01f)
    }

    @Test
    fun `LTR end-only pill rounds right corners and leaves left corners flat`() {
        val radii = PeriodPillDrawableHelper.computeCornerRadii(
            isStart = false,
            isEnd = true,
            isRtl = false,
            outerRadiusPx = radius
        )

        assertArrayEquals(floatArrayOf(0f, 0f, radius, radius, radius, radius, 0f, 0f), radii, 0.01f)
    }

    @Test
    fun `RTL start-only pill mirrors to round right corners and leave left corners flat`() {
        val radii = PeriodPillDrawableHelper.computeCornerRadii(
            isStart = true,
            isEnd = false,
            isRtl = true,
            outerRadiusPx = radius
        )

        assertArrayEquals(floatArrayOf(0f, 0f, radius, radius, radius, radius, 0f, 0f), radii, 0.01f)
    }

    @Test
    fun `RTL end-only pill mirrors to round left corners and leave right corners flat`() {
        val radii = PeriodPillDrawableHelper.computeCornerRadii(
            isStart = false,
            isEnd = true,
            isRtl = true,
            outerRadiusPx = radius
        )

        assertArrayEquals(floatArrayOf(radius, radius, 0f, 0f, 0f, 0f, radius, radius), radii, 0.01f)
    }

    @Test
    fun `middle day pill has all corners flat in both LTR and RTL`() {
        val expected = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
        assertArrayEquals(
            expected,
            PeriodPillDrawableHelper.computeCornerRadii(isStart = false, isEnd = false, isRtl = false, outerRadiusPx = radius),
            0.01f
        )
        assertArrayEquals(
            expected,
            PeriodPillDrawableHelper.computeCornerRadii(isStart = false, isEnd = false, isRtl = true, outerRadiusPx = radius),
            0.01f
        )
    }

    @Test
    fun `single-day pill rounds all corners in both LTR and RTL`() {
        val expected = floatArrayOf(radius, radius, radius, radius, radius, radius, radius, radius)
        assertArrayEquals(
            expected,
            PeriodPillDrawableHelper.computeCornerRadii(isStart = true, isEnd = true, isRtl = false, outerRadiusPx = radius),
            0.01f
        )
        assertArrayEquals(
            expected,
            PeriodPillDrawableHelper.computeCornerRadii(isStart = true, isEnd = true, isRtl = true, outerRadiusPx = radius),
            0.01f
        )
    }

    private val stroke = 3

    @Test
    fun `stroke insets single-day pill keeps both edges in LTR and RTL`() {
        assertEquals(
            0 to 0,
            PeriodPillDrawableHelper.computeStrokeEdgeInsets(true, true, isRtl = false, strokeWidthPx = stroke)
        )
        assertEquals(
            0 to 0,
            PeriodPillDrawableHelper.computeStrokeEdgeInsets(true, true, isRtl = true, strokeWidthPx = stroke)
        )
    }

    @Test
    fun `stroke insets start-only pill hides right edge in LTR and left edge in RTL`() {
        assertEquals(
            0 to -stroke,
            PeriodPillDrawableHelper.computeStrokeEdgeInsets(true, false, isRtl = false, strokeWidthPx = stroke)
        )
        assertEquals(
            -stroke to 0,
            PeriodPillDrawableHelper.computeStrokeEdgeInsets(true, false, isRtl = true, strokeWidthPx = stroke)
        )
    }

    @Test
    fun `stroke insets middle pill hides both edges in LTR and RTL`() {
        assertEquals(
            -stroke to -stroke,
            PeriodPillDrawableHelper.computeStrokeEdgeInsets(false, false, isRtl = false, strokeWidthPx = stroke)
        )
        assertEquals(
            -stroke to -stroke,
            PeriodPillDrawableHelper.computeStrokeEdgeInsets(false, false, isRtl = true, strokeWidthPx = stroke)
        )
    }

    @Test
    fun `stroke insets end-only pill hides left edge in LTR and right edge in RTL`() {
        assertEquals(
            -stroke to 0,
            PeriodPillDrawableHelper.computeStrokeEdgeInsets(false, true, isRtl = false, strokeWidthPx = stroke)
        )
        assertEquals(
            0 to -stroke,
            PeriodPillDrawableHelper.computeStrokeEdgeInsets(false, true, isRtl = true, strokeWidthPx = stroke)
        )
    }
}
