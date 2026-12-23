package com.personal.standby.ui.faces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.personal.standby.prefs.BeatMode
import com.personal.standby.prefs.ClockFaceId
import java.util.TimeZone
import kotlin.math.floor

/**
 * Updates a LongState on every display VSync frame.
 * Callers MUST read `state.value` ONLY inside Canvas draw scopes (via lambda)
 * so Compose skips recomposition and only invalidates the draw phase.
 */
@Composable
fun rememberFrameTimeState(): State<Long> {
    val state = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos {
                state.longValue = System.currentTimeMillis()
            }
        }
    }
    return state
}

internal data class AnalogAngles(
    val hours: Float,
    val minutes: Float,
    val seconds: Float
)

internal fun quantizeSubsecond(subsecond: Double, beatMode: BeatMode): Double {
    val clamped = subsecond.coerceIn(0.0, 0.999999)
    return when (beatMode) {
        BeatMode.QUARTZ_1HZ -> 0.0
        BeatMode.HIGH_BEAT_8HZ -> floor(clamped * 8.0) / 8.0
        BeatMode.CONTINUOUS -> clamped
    }
}

internal fun computeAnalogAngles(
    epochMillis: Long,
    beatMode: BeatMode = BeatMode.CONTINUOUS,
    timeZone: TimeZone = TimeZone.getDefault()
): AnalogAngles {
    val offset = timeZone.getOffset(epochMillis)
    val localMs = epochMillis + offset
    val dayMs = ((localMs % 86_400_000L) + 86_400_000L) % 86_400_000L
    val rawTotalSeconds = dayMs / 1000.0
    val wholeSec = floor(rawTotalSeconds)
    val frac = quantizeSubsecond(rawTotalSeconds - wholeSec, beatMode)
    val quantizedTotalSeconds = wholeSec + frac

    val seconds = (quantizedTotalSeconds % 60.0).toFloat()
    val minutes = ((rawTotalSeconds / 60.0) % 60.0).toFloat()
    val hours = ((rawTotalSeconds / 3600.0) % 12.0).toFloat()
    return AnalogAngles(hours, minutes, seconds)
}

@Composable
fun StandByClockFaceHost(
    faceId: ClockFaceId,
    accentColor: Color,
    beatMode: BeatMode,
    timeMillisProvider: () -> Long,
    minuteEpoch: Long,
    secondEpoch: Long,
    isOverheating: Boolean,
    nextAlarmLabel: String?,
    modifier: Modifier = Modifier
) {
    when (faceId) {
        ClockFaceId.CLASSIC -> ClassicAnalogFace(
            accentColor = accentColor,
            beatMode = beatMode,
            timeMillisProvider = timeMillisProvider,
            minuteEpoch = minuteEpoch,
            modifier = modifier
        )
        ClockFaceId.MINIMAL -> MinimalAnalogFace(
            accentColor = accentColor,
            beatMode = beatMode,
            timeMillisProvider = timeMillisProvider,
            modifier = modifier
        )
        ClockFaceId.ROMAN -> RomanAnalogFace(
            accentColor = accentColor,
            beatMode = beatMode,
            timeMillisProvider = timeMillisProvider,
            minuteEpoch = minuteEpoch,
            modifier = modifier
        )
        ClockFaceId.CHRONOGRAPH -> ChronographAnalogFace(
            accentColor = accentColor,
            beatMode = beatMode,
            timeMillisProvider = timeMillisProvider,
            modifier = modifier
        )
        ClockFaceId.RAILWAY -> RailwayAnalogFace(
            accentColor = accentColor,
            beatMode = beatMode,
            timeMillisProvider = timeMillisProvider,
            modifier = modifier
        )
        ClockFaceId.WORLD_TIME -> WorldTimeAnalogFace(
            accentColor = accentColor,
            beatMode = beatMode,
            timeMillisProvider = timeMillisProvider,
            minuteEpoch = minuteEpoch,
            modifier = modifier
        )
        ClockFaceId.LARGE_DIGITAL -> LargeDigitalFace(
            accentColor = accentColor,
            secondEpoch = secondEpoch,
            nextAlarmLabel = nextAlarmLabel,
            modifier = modifier
        )
        ClockFaceId.FLIP_CLOCK -> FlipClockFace(
            accentColor = accentColor,
            secondEpoch = secondEpoch,
            modifier = modifier
        )
        ClockFaceId.SOLAR_DIGITAL -> SolarDigitalFace(
            accentColor = accentColor,
            secondEpoch = secondEpoch,
            isOverheating = isOverheating,
            modifier = modifier
        )
    }
}
