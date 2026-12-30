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
import kotlinx.coroutines.delay
import java.util.TimeZone
import kotlin.math.floor

/**
 * Adaptive frame-time ticker: runs VSync only when smooth analog sweep or active chronograph
 * requires it, dropping to 125ms (8Hz) or boundary-aligned 1000ms ticks otherwise.
 * Callers MUST read `state.value` ONLY inside Canvas draw scopes (via lambda)
 * so Compose skips recomposition and only invalidates the draw phase.
 */
@Composable
fun rememberAdaptiveFrameTimeState(tickMode: TickRateMode): State<Long> {
    val state = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(tickMode) {
        when (tickMode) {
            TickRateMode.VSYNC -> {
                while (true) {
                    withFrameNanos {
                        state.longValue = System.currentTimeMillis()
                    }
                }
            }
            TickRateMode.INTERVAL_125MS -> {
                while (true) {
                    state.longValue = System.currentTimeMillis()
                    delay(125L)
                }
            }
            TickRateMode.SECOND_ALIGNED -> {
                while (true) {
                    val now = System.currentTimeMillis()
                    state.longValue = now
                    delay(ClockTickPolicy.millisUntilNextSecond(now))
                }
            }
        }
    }
    return state
}

@Composable
fun rememberFrameTimeState(): State<Long> =
    rememberAdaptiveFrameTimeState(TickRateMode.VSYNC)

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
    use24Hour: Boolean,
    timeMillisProvider: () -> Long,
    minuteEpoch: Long,
    secondEpoch: Long,
    isOverheating: Boolean,
    nextAlarmLabel: String?,
    worldTimeCitiesCsv: String = WorldTimeCatalog.DEFAULT_CSV,
    homeLat: Double = 26.9124,
    homeLon: Double = 75.7873,
    homeCityLabel: String = "Local",
    onCycleWorldCity: ((Int) -> Unit)? = null,
    onOpenCityPicker: ((Int) -> Unit)? = null,
    compact: Boolean = false,
    sunriseEpochMs: Long? = null,
    sunsetEpochMs: Long? = null,
    modifier: Modifier = Modifier
) {
    when (faceId) {
        ClockFaceId.CLASSIC -> ClassicAnalogFace(
            accentColor = accentColor,
            beatMode = beatMode,
            timeMillisProvider = timeMillisProvider,
            minuteEpoch = minuteEpoch,
            compact = compact,
            modifier = modifier
        )
        ClockFaceId.MINIMAL -> MinimalAnalogFace(
            accentColor = accentColor,
            beatMode = beatMode,
            timeMillisProvider = timeMillisProvider,
            compact = compact,
            modifier = modifier
        )
        ClockFaceId.ROMAN -> RomanAnalogFace(
            accentColor = accentColor,
            beatMode = beatMode,
            timeMillisProvider = timeMillisProvider,
            minuteEpoch = minuteEpoch,
            compact = compact,
            modifier = modifier
        )
        ClockFaceId.CHRONOGRAPH -> ChronographAnalogFace(
            accentColor = accentColor,
            beatMode = beatMode,
            timeMillisProvider = timeMillisProvider,
            compact = compact,
            modifier = modifier
        )
        ClockFaceId.RAILWAY -> RailwayAnalogFace(
            accentColor = accentColor,
            beatMode = beatMode,
            timeMillisProvider = timeMillisProvider,
            compact = compact,
            modifier = modifier
        )
        ClockFaceId.WORLD_TIME -> WorldTimeAnalogFace(
            accentColor = accentColor,
            beatMode = beatMode,
            use24Hour = use24Hour,
            worldTimeCitiesCsv = worldTimeCitiesCsv,
            onCycleCity = onCycleWorldCity,
            compact = compact,
            timeMillisProvider = timeMillisProvider,
            minuteEpoch = minuteEpoch,
            modifier = modifier,
            onOpenCityPicker = onOpenCityPicker
        )
        ClockFaceId.WORLD_MAP -> WorldMapClockFace(
            accentColor = accentColor,
            use24Hour = use24Hour,
            minuteEpoch = minuteEpoch,
            homeLat = homeLat,
            homeLon = homeLon,
            homeCityLabel = homeCityLabel,
            worldTimeCitiesCsv = worldTimeCitiesCsv,
            onCycleCity = onCycleWorldCity,
            compact = compact,
            modifier = modifier,
            onOpenCityPicker = onOpenCityPicker
        )
        ClockFaceId.LARGE_DIGITAL -> LargeDigitalFace(
            accentColor = accentColor,
            secondEpoch = secondEpoch,
            use24Hour = use24Hour,
            nextAlarmLabel = nextAlarmLabel,
            compact = compact,
            modifier = modifier
        )
        ClockFaceId.FLIP_CLOCK -> FlipClockFace(
            accentColor = accentColor,
            secondEpoch = secondEpoch,
            use24Hour = use24Hour,
            compact = compact,
            modifier = modifier
        )
        ClockFaceId.SOLAR_DIGITAL -> SolarDigitalFace(
            accentColor = accentColor,
            secondEpoch = secondEpoch,
            use24Hour = use24Hour,
            isOverheating = isOverheating,
            sunriseEpochMs = sunriseEpochMs,
            sunsetEpochMs = sunsetEpochMs,
            compact = compact,
            modifier = modifier
        )
    }
}
