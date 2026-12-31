package com.personal.standby

import com.personal.standby.media.SleepSoundType
import com.personal.standby.widget.AnalogDialStyle
import com.personal.standby.widget.BatteryGaugePolicy
import com.personal.standby.widget.BatteryThermalTier
import com.personal.standby.widget.QuickDockSoundPolicy
import com.personal.standby.widget.WidgetBudgetMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LumePhase14HomeWidgetUnitTest {

    @Test
    fun analogDialStyleCyclesThroughAllFiveStylesAndWraps() {
        val start = AnalogDialStyle.CLASSIC
        val s1 = start.next()
        val s2 = s1.next()
        val s3 = s2.next()
        val s4 = s3.next()
        val s5 = s4.next()

        assertEquals(AnalogDialStyle.MINIMAL, s1)
        assertEquals(AnalogDialStyle.CHRONOGRAPH, s2)
        assertEquals(AnalogDialStyle.RAILWAY, s3)
        assertEquals(AnalogDialStyle.ROMAN, s4)
        assertEquals(AnalogDialStyle.CLASSIC, s5)
        assertEquals(5, AnalogDialStyle.entries.size)
    }

    @Test
    fun analogDialStyleFromStorageHandlesFallbackAndNormalization() {
        assertEquals(AnalogDialStyle.CLASSIC, AnalogDialStyle.fromStorage(null))
        assertEquals(AnalogDialStyle.CLASSIC, AnalogDialStyle.fromStorage(""))
        assertEquals(AnalogDialStyle.CLASSIC, AnalogDialStyle.fromStorage("unknown_style"))
        assertEquals(AnalogDialStyle.CHRONOGRAPH, AnalogDialStyle.fromStorage(" chronograph "))
        assertEquals(AnalogDialStyle.RAILWAY, AnalogDialStyle.fromStorage("Railway"))
        assertEquals(AnalogDialStyle.ROMAN, AnalogDialStyle.fromStorage("ROMAN"))
    }

    @Test
    fun sleepSoundCycleOrderIsDeterministicAndWraps() {
        val off = SleepSoundType.OFF
        val brown = QuickDockSoundPolicy.nextSound(off)
        val pink = QuickDockSoundPolicy.nextSound(brown)
        val rain = QuickDockSoundPolicy.nextSound(pink)
        val backToOff = QuickDockSoundPolicy.nextSound(rain)

        assertEquals(SleepSoundType.BROWN_NOISE, brown)
        assertEquals(SleepSoundType.PINK_NOISE, pink)
        assertEquals(SleepSoundType.SOFT_RAIN, rain)
        assertEquals(SleepSoundType.OFF, backToOff)

        assertFalse(QuickDockSoundPolicy.isPlaying(off))
        assertTrue(QuickDockSoundPolicy.isPlaying(brown))
        assertEquals("Sound", QuickDockSoundPolicy.shortLabel(off))
        assertEquals("Brown", QuickDockSoundPolicy.shortLabel(brown))
        assertEquals("Pink", QuickDockSoundPolicy.shortLabel(pink))
        assertEquals("Rain", QuickDockSoundPolicy.shortLabel(rain))
    }

    @Test
    fun widgetBudgetMathComputesCapAndRespectsBudget() {
        val cap1080p = WidgetBudgetMath.capBytesForPixels(1080, 2400)
        assertEquals(6L * 1080L * 2400L, cap1080p)

        // Normal 180dp widget on 3x density stays 540px and well under 1080p cap
        val normalSide = WidgetBudgetMath.clampedTargetPx(
            minDp = 180,
            density = 3.0f,
            budgetBytes = cap1080p
        )
        assertEquals(540, normalSide)
        assertTrue(WidgetBudgetMath.estimateBitmapBytes(normalSide, normalSide) <= cap1080p)

        // Out-of-range dp clamps to MIN_WIDGET_DP..MAX_WIDGET_DP
        val tinyDpSide = WidgetBudgetMath.clampedTargetPx(
            minDp = 20,
            density = 2.0f,
            budgetBytes = cap1080p
        )
        assertEquals(240, tinyDpSide)

        val hugeDpSide = WidgetBudgetMath.clampedTargetPx(
            minDp = 900,
            density = 2.0f,
            budgetBytes = cap1080p
        )
        assertEquals(560, hugeDpSide)

        // Tight byte budget forces square side down strictly within budget
        val tightBudget = 50_000L
        val budgetedSide = WidgetBudgetMath.clampedTargetPx(
            minDp = 240,
            density = 3.0f,
            budgetBytes = tightBudget,
            bytesPerPixel = WidgetBudgetMath.RGB_565_BYTES_PER_PIXEL
        )
        assertTrue(
            "Expected bitmap bytes <= $tightBudget, got ${WidgetBudgetMath.estimateBitmapBytes(budgetedSide, budgetedSide)}",
            WidgetBudgetMath.estimateBitmapBytes(budgetedSide, budgetedSide) <= tightBudget
        )

        // Invalid density / zero pixels stay finite and safe
        val safeSide = WidgetBudgetMath.clampedTargetPx(
            minDp = 180,
            density = Float.NaN,
            budgetBytes = cap1080p
        )
        assertEquals(180, safeSide)

        val (rw, rh) = WidgetBudgetMath.clampDimensionsToBudget(
            widthPx = 1200,
            heightPx = 800,
            budgetBytes = 100_000L,
            bytesPerPixel = WidgetBudgetMath.RGB_565_BYTES_PER_PIXEL
        )
        assertTrue(WidgetBudgetMath.estimateBitmapBytes(rw, rh) <= 100_000L)
    }

    @Test
    fun batteryGaugePolicyClassifiesThermalTiersAndRingColors() {
        val accent = 0xFF00D1FFL
        assertEquals(BatteryThermalTier.NORMAL, BatteryGaugePolicy.thermalTier(29.5f))
        assertEquals(BatteryThermalTier.NORMAL, BatteryGaugePolicy.thermalTier(39.9f))
        assertEquals(BatteryThermalTier.WARM, BatteryGaugePolicy.thermalTier(40.0f))
        assertEquals(BatteryThermalTier.WARM, BatteryGaugePolicy.thermalTier(44.9f))
        assertEquals(BatteryThermalTier.HOT, BatteryGaugePolicy.thermalTier(45.0f))
        assertEquals(BatteryThermalTier.HOT, BatteryGaugePolicy.thermalTier(52.0f))
        assertEquals(BatteryThermalTier.NORMAL, BatteryGaugePolicy.thermalTier(Float.NaN))

        assertEquals(accent, BatteryGaugePolicy.ringColorArgb(34.0f, accent))
        assertEquals(BatteryGaugePolicy.COLOR_WARM_AMBER_ARGB, BatteryGaugePolicy.ringColorArgb(41.2f, accent))
        assertEquals(BatteryGaugePolicy.COLOR_DANGER_RED_ARGB, BatteryGaugePolicy.ringColorArgb(46.0f, accent))
    }

    @Test
    fun batteryGaugePolicyFormatsTelemetryAndClampsPercent() {
        assertEquals(0, BatteryGaugePolicy.clampPercent(-10))
        assertEquals(57, BatteryGaugePolicy.clampPercent(57))
        assertEquals(100, BatteryGaugePolicy.clampPercent(145))
        assertEquals("31.2\u00B0C", BatteryGaugePolicy.formatTempC(31.2f))
        assertEquals("25.0\u00B0C", BatteryGaugePolicy.formatTempC(Float.NaN))
        assertEquals("18.4W", BatteryGaugePolicy.formatWatts(18.4f))
        assertEquals("0.0W", BatteryGaugePolicy.formatWatts(Float.POSITIVE_INFINITY))
    }
}
