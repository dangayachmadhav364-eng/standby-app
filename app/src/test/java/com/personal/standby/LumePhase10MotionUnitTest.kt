package com.personal.standby

import com.personal.standby.ui.theme.LumeMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LumePhase10MotionUnitTest {

    @Test
    fun pagerFocusFactorPeaksAtCenterAndClampsAtOnePageAway() {
        assertEquals(1f, LumeMotion.pagerFocusFactor(0f), 1e-5f)
        assertEquals(0.5f, LumeMotion.pagerFocusFactor(0.5f), 1e-5f)
        assertEquals(0.5f, LumeMotion.pagerFocusFactor(-0.5f), 1e-5f)
        assertEquals(0f, LumeMotion.pagerFocusFactor(1.0f), 1e-5f)
        assertEquals(0f, LumeMotion.pagerFocusFactor(-2.3f), 1e-5f)
        assertEquals(1f, LumeMotion.pagerFocusFactor(Float.NaN), 1e-5f)
    }

    @Test
    fun pagerScaleAndAlphaInterpolateSmoothlyWithinBounds() {
        assertEquals(1f, LumeMotion.pagerScale(0f, minScale = 0.94f), 1e-5f)
        assertEquals(0.94f, LumeMotion.pagerScale(1f, minScale = 0.94f), 1e-5f)
        assertEquals(0.97f, LumeMotion.pagerScale(-0.5f, minScale = 0.94f), 1e-5f)

        assertEquals(1f, LumeMotion.pagerAlpha(0f, minAlpha = 0.35f), 1e-5f)
        assertEquals(0.35f, LumeMotion.pagerAlpha(1.2f, minAlpha = 0.35f), 1e-5f)
    }

    @Test
    fun dotActiveFractionTracksContinuousPagerPosition() {
        assertEquals(1f, LumeMotion.dotActiveFraction(index = 1, continuousPosition = 1.0f), 1e-5f)
        assertEquals(0.4f, LumeMotion.dotActiveFraction(index = 1, continuousPosition = 1.6f), 1e-5f)
        assertEquals(0.6f, LumeMotion.dotActiveFraction(index = 2, continuousPosition = 1.6f), 1e-5f)
        assertEquals(0f, LumeMotion.dotActiveFraction(index = 0, continuousPosition = 1.6f), 1e-5f)
        assertEquals(0f, LumeMotion.dotActiveFraction(index = 0, continuousPosition = Float.POSITIVE_INFINITY), 1e-5f)
    }

    @Test
    fun clampPressScalePreventsExtremeOrNonFiniteValues() {
        assertEquals(0.94f, LumeMotion.clampPressScale(0.94f), 1e-5f)
        assertEquals(0.80f, LumeMotion.clampPressScale(0.50f), 1e-5f)
        assertEquals(1.0f, LumeMotion.clampPressScale(1.20f), 1e-5f)
        assertEquals(1.0f, LumeMotion.clampPressScale(Float.NaN), 1e-5f)
        assertTrue(LumeMotion.clampPressScale(0.90f) in 0.80f..1.0f)
    }
}
