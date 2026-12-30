package com.personal.standby

import com.personal.standby.alarm.SunriseRampPolicy
import com.personal.standby.media.SleepSoundSynthesis
import com.personal.standby.media.SleepSoundSynthesisState
import com.personal.standby.media.SleepSoundType
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class LumePhase12AudioSunriseUnitTest {

    // ---- SunriseRampPolicy ----

    @Test
    fun sunriseRampInactiveEdgeCases() {
        val alarmMs = 1_700_000_000_000L

        assertFalse(
            SunriseRampPolicy.evaluate(
                nowMillis = alarmMs - 4 * 60_000L,
                nextAlarmEpochMs = alarmMs,
                enabled = false
            ).active
        )
        assertFalse(
            SunriseRampPolicy.evaluate(
                nowMillis = alarmMs - 4 * 60_000L,
                nextAlarmEpochMs = null,
                enabled = true
            ).active
        )
        assertFalse(
            SunriseRampPolicy.evaluate(
                nowMillis = alarmMs + 1_000L,
                nextAlarmEpochMs = alarmMs,
                enabled = true
            ).active
        )
        assertFalse(
            SunriseRampPolicy.evaluate(
                nowMillis = alarmMs - 9 * 60_000L,
                nextAlarmEpochMs = alarmMs,
                enabled = true,
                rampDurationMinutes = 8
            ).active
        )
        assertFalse(
            SunriseRampPolicy.evaluate(
                nowMillis = alarmMs - 60_000L,
                nextAlarmEpochMs = alarmMs,
                enabled = true,
                rampDurationMinutes = 0
            ).active
        )
    }

    @Test
    fun sunriseRampStartMidpointAndEndProgression() {
        val alarmMs = 1_700_000_000_000L
        val maxBrightness = 0.80f

        val start = SunriseRampPolicy.evaluate(
            nowMillis = alarmMs - 8 * 60_000L,
            nextAlarmEpochMs = alarmMs,
            enabled = true,
            rampDurationMinutes = 8,
            maxBrightness = maxBrightness
        )
        assertTrue(start.active)
        assertEquals(0f, start.progress, 1e-4f)
        assertEquals(0f, start.targetBrightness, 1e-4f)
        assertEquals(SunriseRampPolicy.COLOR_DEEP_CRIMSON, start.argbColor)
        assertEquals(8, start.minutesUntilAlarm)

        val mid = SunriseRampPolicy.evaluate(
            nowMillis = alarmMs - 4 * 60_000L,
            nextAlarmEpochMs = alarmMs,
            enabled = true,
            rampDurationMinutes = 8,
            maxBrightness = maxBrightness
        )
        assertTrue(mid.active)
        // Ease-in quadratic at t = 0.5 -> progress = 0.25.
        assertEquals(0.25f, mid.progress, 1e-4f)
        assertEquals(0.25f * maxBrightness, mid.targetBrightness, 1e-4f)
        assertEquals(4, mid.minutesUntilAlarm)

        val nearEnd = SunriseRampPolicy.evaluate(
            nowMillis = alarmMs - 1_000L,
            nextAlarmEpochMs = alarmMs,
            enabled = true,
            rampDurationMinutes = 8,
            maxBrightness = maxBrightness
        )
        assertTrue(nearEnd.active)
        assertTrue(nearEnd.progress > 0.99f)
        assertEquals(1, nearEnd.minutesUntilAlarm)

        val end = SunriseRampPolicy.evaluate(
            nowMillis = alarmMs,
            nextAlarmEpochMs = alarmMs,
            enabled = true,
            rampDurationMinutes = 8,
            maxBrightness = maxBrightness
        )
        assertTrue(end.active)
        assertEquals(1f, end.progress, 1e-4f)
        assertEquals(maxBrightness, end.targetBrightness, 1e-4f)
        assertEquals(SunriseRampPolicy.COLOR_WARM_GOLD, end.argbColor)
        assertEquals(0, end.minutesUntilAlarm)
    }

    @Test
    fun sunriseRampClampsBrightnessAndIsMonotonic() {
        val alarmMs = 1_700_000_000_000L

        val overMax = SunriseRampPolicy.evaluate(
            nowMillis = alarmMs,
            nextAlarmEpochMs = alarmMs,
            enabled = true,
            maxBrightness = 2.5f
        )
        assertEquals(1f, overMax.targetBrightness, 1e-4f)

        val underMin = SunriseRampPolicy.evaluate(
            nowMillis = alarmMs,
            nextAlarmEpochMs = alarmMs,
            enabled = true,
            maxBrightness = -0.5f
        )
        assertEquals(0f, underMin.targetBrightness, 1e-4f)

        val nanBrightness = SunriseRampPolicy.evaluate(
            nowMillis = alarmMs,
            nextAlarmEpochMs = alarmMs,
            enabled = true,
            maxBrightness = Float.NaN
        )
        assertEquals(0f, nanBrightness.targetBrightness, 1e-4f)

        var prevBrightness = -1f
        for (minLeft in 8 downTo 0) {
            val state = SunriseRampPolicy.evaluate(
                nowMillis = alarmMs - minLeft * 60_000L,
                nextAlarmEpochMs = alarmMs,
                enabled = true,
                rampDurationMinutes = 8,
                maxBrightness = 0.75f
            )
            assertTrue(state.targetBrightness >= prevBrightness)
            prevBrightness = state.targetBrightness
        }
    }

    // ---- SleepSoundSynthesis ----

    @Test
    fun sleepSoundOffProducesExactSilence() {
        val buf = FloatArray(1024) { 0.5f }
        val state = SleepSoundSynthesisState()
        SleepSoundSynthesis.generateSamples(SleepSoundType.OFF, buf, state)
        for (sample in buf) {
            assertEquals(0f, sample, 0f)
        }
    }

    @Test
    fun sleepSoundProfilesAreBoundedFiniteNonSilentAndSpectrallyDistinct() {
        val sampleCount = 16_384
        val activeTypes = listOf(
            SleepSoundType.BROWN_NOISE,
            SleepSoundType.PINK_NOISE,
            SleepSoundType.SOFT_RAIN
        )

        val diffRatios = mutableMapOf<SleepSoundType, Double>()
        for (type in activeTypes) {
            val state = SleepSoundSynthesisState()
            val buf = FloatArray(sampleCount)
            SleepSoundSynthesis.generateSamples(type, buf, state)

            var sumSq = 0.0
            var diffSq = 0.0
            for (i in buf.indices) {
                val s = buf[i]
                assertTrue("Sample must be finite for $type", s.isFinite())
                assertTrue("Sample out of bounds for $type: $s", s in -1f..1f)
                sumSq += s.toDouble() * s.toDouble()
                if (i > 0) {
                    val d = s.toDouble() - buf[i - 1].toDouble()
                    diffSq += d * d
                }
            }
            val rms = sqrt(sumSq / buf.size)
            assertTrue("Expected non-silent output for $type, got RMS=$rms", rms > 0.01)
            diffRatios[type] = diffSq / sumSq
        }

        val brownRatio = diffRatios.getValue(SleepSoundType.BROWN_NOISE)
        val pinkRatio = diffRatios.getValue(SleepSoundType.PINK_NOISE)
        val rainRatio = diffRatios.getValue(SleepSoundType.SOFT_RAIN)

        assertTrue(
            "Expected brown ($brownRatio) < pink ($pinkRatio) spectral tilt",
            brownRatio < pinkRatio
        )
        assertTrue(
            "Expected pink ($pinkRatio) < soft rain ($rainRatio) spectral tilt",
            pinkRatio < rainRatio
        )
    }

    @Test
    fun sleepSoundSynthesisIsDeterministicAndPcmConversionClampsSafely() {
        val bufA = FloatArray(512)
        val bufB = FloatArray(512)
        SleepSoundSynthesis.generateSamples(
            SleepSoundType.PINK_NOISE,
            bufA,
            SleepSoundSynthesisState(seed = 42L)
        )
        SleepSoundSynthesis.generateSamples(
            SleepSoundType.PINK_NOISE,
            bufB,
            SleepSoundSynthesisState(seed = 42L)
        )
        assertArrayEquals(bufA, bufB, 0f)

        val pcmZero = ShortArray(4) { 123 }
        SleepSoundSynthesis.convertToPcm16(floatArrayOf(0.5f, -0.5f, 2f, Float.NaN), pcmZero, 0f)
        assertArrayEquals(shortArrayOf(0, 0, 0, 0), pcmZero)

        val pcmFull = ShortArray(4)
        SleepSoundSynthesis.convertToPcm16(floatArrayOf(2f, -2f, Float.POSITIVE_INFINITY, 0f), pcmFull, 1f)
        assertEquals(32767.toShort(), pcmFull[0])
        assertEquals((-32767).toShort(), pcmFull[1])
        assertEquals(0.toShort(), pcmFull[2])
        assertEquals(0.toShort(), pcmFull[3])
    }
}
