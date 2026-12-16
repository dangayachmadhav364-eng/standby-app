package com.personal.standby.ui.faces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.personal.standby.prefs.ClockFaceId
import java.util.Calendar
import java.util.TimeZone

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

internal fun computeAnalogAngles(epochMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): AnalogAngles {
    val offset = timeZone.getOffset(epochMillis)
    val localMs = epochMillis + offset
    val dayMs = ((localMs % 86_400_000L) + 86_400_000L) % 86_400_000L
    val totalSeconds = dayMs / 1000.0
    val seconds = (totalSeconds % 60.0).toFloat()
    val minutes = ((totalSeconds / 60.0) % 60.0).toFloat()
    val hours = ((totalSeconds / 3600.0) % 12.0).toFloat()
    return AnalogAngles(hours, minutes, seconds)
}

@Composable
fun StandByClockFaceHost(
    faceId: ClockFaceId,
    accentColor: Color,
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
            timeMillisProvider = timeMillisProvider,
            minuteEpoch = minuteEpoch,
            modifier = modifier
        )
        ClockFaceId.MINIMAL -> MinimalAnalogFace(
            accentColor = accentColor,
            timeMillisProvider = timeMillisProvider,
            modifier = modifier
        )
        ClockFaceId.ROMAN -> RomanAnalogFace(
            accentColor = accentColor,
            timeMillisProvider = timeMillisProvider,
            minuteEpoch = minuteEpoch,
            modifier = modifier
        )
        ClockFaceId.CHRONOGRAPH -> ChronographAnalogFace(
            accentColor = accentColor,
            timeMillisProvider = timeMillisProvider,
            modifier = modifier
        )
        ClockFaceId.RAILWAY -> RailwayAnalogFace(
            accentColor = accentColor,
            timeMillisProvider = timeMillisProvider,
            modifier = modifier
        )
        ClockFaceId.WORLD_TIME -> WorldTimeAnalogFace(
            accentColor = accentColor,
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
