package com.personal.standby.ui.faces

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeRadius
import com.personal.standby.ui.theme.LumeSpace
import com.personal.standby.ui.theme.LumeTouch
import com.personal.standby.ui.theme.lumePressScale
import java.text.SimpleDateFormat
import java.util.Date
import java.util.TimeZone
import kotlin.math.abs

/**
 * Precomputed equirectangular land-dot coordinates `(normX, normY, lonDeg, latDeg)` stored flat
 * in a primitive `FloatArray` (4 floats per dot) for zero-allocation OLED dot-matrix drawing.
 */
private object WorldMapDotCache {
    val dots: FloatArray by lazy {
        val stepDeg = 4.2
        val tmp = ArrayList<Float>(4096)
        var lat = WorldMapMath.MIN_LAT + 2.0
        while (lat <= WorldMapMath.MAX_LAT - 2.0) {
            var lon = -178.0
            while (lon <= 178.0) {
                if (WorldMapMath.isLand(lon, lat)) {
                    tmp.add(WorldMapMath.projectX(lon))
                    tmp.add(WorldMapMath.projectY(lat))
                    tmp.add(lon.toFloat())
                    tmp.add(lat.toFloat())
                }
                lon += stepDeg
            }
            lat += stepDeg
        }
        FloatArray(tmp.size) { tmp[it] }
    }
}

/**
 * iPhone StandBy-inspired full-screen World Map clock face (kept & elevated in Lume after
 * iOS 27.3 removed Apple's classic World face).
 *
 * Features:
 * - True `#000000` OLED dot-matrix world map built from pure JVM continent geometry
 * - Live real-time solar day/night terminator lighting (recalculated once per minute)
 * - Highlighted local home pin using configured weather latitude/longitude
 * - Interactive pins and city strip for your 4 World Time cities
 */
@Composable
fun WorldMapClockFace(
    accentColor: Color,
    use24Hour: Boolean,
    minuteEpoch: Long,
    homeLat: Double,
    homeLon: Double,
    homeCityLabel: String,
    worldTimeCitiesCsv: String = WorldTimeCatalog.DEFAULT_CSV,
    onCycleCity: ((Int) -> Unit)? = null,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
    onOpenCityPicker: ((Int) -> Unit)? = null
) {
    val locale = LocalLocale.current.platformLocale
    val haptic = LocalHapticFeedback.current
    val epochMs = minuteEpoch * 60_000L
    val cities = remember(worldTimeCitiesCsv) { WorldTimeCatalog.resolveCities(worldTimeCitiesCsv) }
    val localTz = remember { TimeZone.getDefault() }
    val localTimeText = remember(minuteEpoch, use24Hour) {
        TimeFormatHelper.formatShortTime(epochMs, use24Hour, localTz)
    }
    val localDateText = remember(minuteEpoch, locale) {
        SimpleDateFormat("EEE, d MMM", locale).format(Date(epochMs)).uppercase(locale)
    }
    val localUtcOffset = remember(minuteEpoch, localTz) {
        WorldTimeCatalog.formatUtcOffset(localTz, epochMs)
    }

    val pinLabelPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(218, 222, 235)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
        }
    }
    val terminatorPath = remember { Path() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (compact) Color.Transparent else LumeColors.Background)
    ) {
        val isLandscape = maxWidth > maxHeight

        // Full-bleed dot-matrix world map rendered via drawWithCache (zero per-frame allocations)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (compact) 4.dp else 10.dp,
                    top = if (compact) 6.dp else 14.dp,
                    end = if (compact) 4.dp else 10.dp,
                    bottom = if (compact) 6.dp else if (isLandscape) 66.dp else 120.dp
                )
                .drawWithCache {
                    val mapW = size.width
                    val mapH = size.height
                    val dots = WorldMapDotCache.dots
                    val baseDotR = (minOf(mapW, mapH) * if (compact) 0.011f else 0.0072f).coerceIn(1.5f, 3.6f)
                    val homeX = WorldMapMath.projectX(homeLon) * mapW
                    val homeY = WorldMapMath.projectY(homeLat) * mapH

                    // Build smooth day/night terminator ribbon once per size/minute
                    terminatorPath.rewind()
                    var prevDay = false
                    var moved = false
                    for (xi in 0..72) {
                        val lon = -180.0 + xi * 5.0
                        // Binary-search latitude where solarElevationSin crosses 0 along this meridian
                        var lo = WorldMapMath.MIN_LAT
                        var hi = WorldMapMath.MAX_LAT
                        val sLo = WorldMapMath.solarElevationSin(lo, lon, epochMs)
                        val sHi = WorldMapMath.solarElevationSin(hi, lon, epochMs)
                        val crosses = (sLo < 0.0 && sHi > 0.0) || (sLo > 0.0 && sHi < 0.0)
                        if (crosses) {
                            repeat(10) {
                                val mid = (lo + hi) * 0.5
                                val sMid = WorldMapMath.solarElevationSin(mid, lon, epochMs)
                                if ((sLo < 0.0 && sMid < 0.0) || (sLo > 0.0 && sMid > 0.0)) {
                                    lo = mid
                                } else {
                                    hi = mid
                                }
                            }
                            val px = WorldMapMath.projectX(lon) * mapW
                            val py = WorldMapMath.projectY((lo + hi) * 0.5) * mapH
                            if (!moved || !prevDay) {
                                terminatorPath.moveTo(px, py)
                                moved = true
                            } else {
                                terminatorPath.lineTo(px, py)
                            }
                            prevDay = true
                        } else {
                            prevDay = false
                        }
                    }

                    val nightLand = Color(0xFF282D3D)
                    val dayLand = Color(0xFF98A3BA)
                    val twilightTint = accentColor.copy(alpha = 0.55f)
                    val haloBrush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(homeX, homeY),
                        radius = baseDotR * (if (compact) 7.5f else 9.5f)
                    )
                    val meridianColor = Color(0xFF141720)
                    val eqY = WorldMapMath.projectY(0.0) * mapH

                    onDrawBehind {
                        // Ultra-subtle equator + prime meridian hairlines (true OLED depth)
                        drawLine(meridianColor, Offset(0f, eqY), Offset(mapW, eqY), strokeWidth = 1f)
                        drawLine(
                            meridianColor,
                            Offset(mapW * 0.5f, 0f),
                            Offset(mapW * 0.5f, mapH),
                            strokeWidth = 1f
                        )

                        // Render solar-lit dot-matrix continents
                        var i = 0
                        while (i < dots.size) {
                            val nx = dots[i]
                            val ny = dots[i + 1]
                            val lon = dots[i + 2].toDouble()
                            val lat = dots[i + 3].toDouble()
                            val elev = WorldMapMath.solarElevationSin(lat, lon, epochMs)
                            val dotColor = when {
                                abs(elev) < 0.08 -> lerp(nightLand, twilightTint, (1.0 - abs(elev) / 0.08).toFloat() * 0.65f)
                                elev > 0.0 -> lerp(nightLand, dayLand, (elev * 2.2).toFloat().coerceIn(0.25f, 1f))
                                else -> nightLand
                            }
                            val radius = if (elev > 0.0) baseDotR * 1.08f else baseDotR * 0.88f
                            drawCircle(
                                color = dotColor,
                                radius = radius,
                                center = Offset(nx * mapW, ny * mapH)
                            )
                            i += 4
                        }

                        // Delicate twilight terminator arc
                        drawPath(
                            path = terminatorPath,
                            color = accentColor.copy(alpha = 0.28f),
                            style = Stroke(width = if (compact) 1.2f else 1.8f, cap = StrokeCap.Round)
                        )

                        // World Time city pins
                        if (!compact) {
                            pinLabelPaint.textSize = (minOf(mapW, mapH) * 0.032f).coerceIn(10f, 14f)
                            cities.forEach { city ->
                                val cx = WorldMapMath.projectX(city.lon) * mapW
                                val cy = WorldMapMath.projectY(city.lat) * mapH
                                val isDay = WorldMapMath.isDaylight(city.lat, city.lon, epochMs)
                                val pinColor = if (isDay) Color(0xFFD6E0F5) else Color(0xFF4A94FF)
                                drawCircle(pinColor.copy(alpha = 0.28f), radius = baseDotR * 3.1f, center = Offset(cx, cy))
                                drawCircle(pinColor, radius = baseDotR * 1.45f, center = Offset(cx, cy))
                                drawContext.canvas.nativeCanvas.drawText(
                                    city.code,
                                    cx,
                                    cy - baseDotR * 2.8f,
                                    pinLabelPaint
                                )
                            }
                        }

                        // Glowing Home beacon pin
                        drawCircle(brush = haloBrush, radius = baseDotR * (if (compact) 7.5f else 9.5f), center = Offset(homeX, homeY))
                        drawCircle(
                            color = accentColor.copy(alpha = 0.6f),
                            radius = baseDotR * 3.4f,
                            center = Offset(homeX, homeY),
                            style = Stroke(width = 1.6f)
                        )
                        drawCircle(
                            color = accentColor,
                            radius = baseDotR * 1.85f,
                            center = Offset(homeX, homeY)
                        )
                    }
                }
        )

        if (compact) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 8.dp, bottom = 6.dp)
            ) {
                Text(
                    text = localTimeText,
                    color = LumeColors.TextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Text(
                    text = "$homeCityLabel · $localUtcOffset",
                    color = accentColor,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            return@BoxWithConstraints
        }

        // Hero Local Time & Home Location readout (top-left, crisp over pure black corner)
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = LumeSpace.Xxl + LumeSpace.Sm, top = LumeSpace.Xl + LumeSpace.Sm)
        ) {
            Text(
                text = localTimeText,
                color = LumeColors.TextPrimary,
                fontSize = if (isLandscape) 64.sp else 54.sp,
                lineHeight = if (isLandscape) 64.sp else 54.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = "$localDateText · $homeCityLabel · $localUtcOffset",
                    color = LumeColors.TextSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.0.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Bottom 4-city interactive world clock strip (above bottom HUD pill bar)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(
                    start = LumeSpace.Xl,
                    end = LumeSpace.Xl,
                    bottom = if (isLandscape) 68.dp else 74.dp
                ),
            horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
        ) {
            cities.forEachIndexed { idx, city ->
                val tz = remember(city.timeZoneId) { TimeZone.getTimeZone(city.timeZoneId) }
                val cityTime = remember(minuteEpoch, use24Hour, tz) {
                    TimeFormatHelper.formatShortTime(epochMs, use24Hour, tz)
                }
                val isDay = WorldMapMath.isDaylight(city.lat, city.lon, epochMs)
                val cityOffset = remember(minuteEpoch, tz) {
                    WorldTimeCatalog.formatUtcOffset(tz, epochMs)
                }
                val canInteract = onOpenCityPicker != null || onCycleCity != null
                val interaction = remember(city.code, idx) { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .lumePressScale(interaction, pressedScale = 0.94f, enabled = canInteract)
                        .heightIn(min = LumeTouch.CompactTarget)
                        .clip(RoundedCornerShape(LumeRadius.Chip))
                        .background(Color(0xD80E0E14))
                        .border(1.dp, LumeColors.CardBorder, RoundedCornerShape(LumeRadius.Chip))
                        .combinedClickable(
                            interactionSource = interaction,
                            indication = null,
                            enabled = canInteract,
                            onLongClick = if (onOpenCityPicker != null && onCycleCity != null) {
                                {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onCycleCity.invoke(idx)
                                }
                            } else {
                                null
                            },
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (onOpenCityPicker != null) {
                                    onOpenCityPicker.invoke(idx)
                                } else {
                                    onCycleCity?.invoke(idx)
                                }
                            }
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isDay) accentColor else Color(0xFF4A94FF))
                            )
                            Text(
                                text = city.code,
                                color = if (isDay) accentColor else Color(0xFF7FB2FF),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }
                        Text(
                            text = cityOffset,
                            color = LumeColors.TextMuted,
                            fontSize = 10.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = cityTime,
                        color = LumeColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                }
            }
        }
    }
}
