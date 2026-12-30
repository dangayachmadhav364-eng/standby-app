package com.personal.standby.ui.faces

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.prefs.BeatMode
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeRadius
import com.personal.standby.ui.theme.LumeTouch
import com.personal.standby.ui.theme.lumePressScale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private fun DrawScope.drawWorldFacetedHand(
    center: Offset,
    angleRad: Double,
    length: Float,
    tailLength: Float,
    baseHalfWidth: Float,
    bodyColor: Color,
    lumeColor: Color,
    shadowPath: Path,
    handPath: Path
) {
    val dx = cos(angleRad).toFloat()
    val dy = sin(angleRad).toFloat()
    val tx = -dy
    val ty = dx

    val tip = Offset(center.x + dx * length, center.y + dy * length)
    val shoulder = Offset(center.x + dx * (length * 0.76f), center.y + dy * (length * 0.76f))
    val tail = Offset(center.x - dx * tailLength, center.y - dy * tailLength)

    val sOx = 2f
    val sOy = 3f
    shadowPath.reset()
    shadowPath.moveTo(tip.x + sOx, tip.y + sOy)
    shadowPath.lineTo(shoulder.x + tx * (baseHalfWidth * 0.72f) + sOx, shoulder.y + ty * (baseHalfWidth * 0.72f) + sOy)
    shadowPath.lineTo(tail.x + tx * (baseHalfWidth * 0.65f) + sOx, tail.y + ty * (baseHalfWidth * 0.65f) + sOy)
    shadowPath.lineTo(tail.x - tx * (baseHalfWidth * 0.65f) + sOx, tail.y - ty * (baseHalfWidth * 0.65f) + sOy)
    shadowPath.lineTo(shoulder.x - tx * (baseHalfWidth * 0.72f) + sOx, shoulder.y - ty * (baseHalfWidth * 0.72f) + sOy)
    shadowPath.close()
    drawPath(shadowPath, color = Color.Black.copy(alpha = 0.44f))

    handPath.reset()
    handPath.moveTo(tip.x, tip.y)
    handPath.lineTo(shoulder.x + tx * (baseHalfWidth * 0.72f), shoulder.y + ty * (baseHalfWidth * 0.72f))
    handPath.lineTo(center.x + tx * baseHalfWidth, center.y + ty * baseHalfWidth)
    handPath.lineTo(tail.x + tx * (baseHalfWidth * 0.56f), tail.y + ty * (baseHalfWidth * 0.56f))
    handPath.lineTo(tail.x - tx * (baseHalfWidth * 0.56f), tail.y - ty * (baseHalfWidth * 0.56f))
    handPath.lineTo(center.x - tx * baseHalfWidth, center.y - ty * baseHalfWidth)
    handPath.lineTo(shoulder.x - tx * (baseHalfWidth * 0.72f), shoulder.y - ty * (baseHalfWidth * 0.72f))
    handPath.close()
    drawPath(handPath, color = bodyColor)

    drawLine(
        color = lumeColor,
        start = Offset(center.x + dx * (length * 0.14f), center.y + dy * (length * 0.14f)),
        end = Offset(center.x + dx * (length * 0.72f), center.y + dy * (length * 0.72f)),
        strokeWidth = (baseHalfWidth * 0.78f).coerceAtLeast(1.8f),
        cap = StrokeCap.Round
    )
}

@Composable
fun WorldTimeAnalogFace(
    accentColor: Color,
    beatMode: BeatMode = BeatMode.CONTINUOUS,
    use24Hour: Boolean = true,
    worldTimeCitiesCsv: String = WorldTimeCatalog.DEFAULT_CSV,
    onCycleCity: ((Int) -> Unit)? = null,
    compact: Boolean = false,
    timeMillisProvider: () -> Long,
    minuteEpoch: Long,
    modifier: Modifier = Modifier,
    onOpenCityPicker: ((Int) -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val cities = remember(worldTimeCitiesCsv) { WorldTimeCatalog.resolveCities(worldTimeCitiesCsv) }
    val epochMs = minuteEpoch * 60_000L
    val zoneEntries = remember(cities, minuteEpoch, use24Hour) {
        cities.map { city ->
            val tz = TimeZone.getTimeZone(city.timeZoneId)
            Triple(
                city,
                TimeFormatHelper.formatShortTime(epochMs, use24Hour, tz),
                Pair(WorldTimeCatalog.formatUtcOffset(tz, epochMs), WorldTimeCatalog.isDaytime(tz, epochMs))
            )
        }
    }

    val shadowPath = remember { Path() }
    val handPath = remember { Path() }
    val gmtArrowPath = remember { Path() }
    val bezelNumPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(212, 216, 230)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }
    val brandPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(236, 238, 246)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }
    val subPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(142, 146, 162)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (compact) Color.Transparent else Color.Black)
            .padding(all = if (compact) 4.dp else 22.dp),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        val dialSize = when {
            compact -> min(maxWidth.value, maxHeight.value) * 0.92f
            isLandscape -> min(maxHeight.value * 0.88f, maxWidth.value * 0.48f)
            else -> min(maxWidth.value * 0.82f, maxHeight.value * 0.48f)
        }.dp

        val dial: @Composable () -> Unit = {
            Canvas(modifier = Modifier.size(dialSize)) {
                val now = timeMillisProvider()
                val angles = computeAnalogAngles(now, beatMode)
                val outerR = size.minDimension * 0.485f
                val bezelStroke = outerR * (if (compact) 0.10f else 0.145f)
                val bezelMidR = outerR - bezelStroke / 2f
                val dialR = outerR - bezelStroke
                val center = Offset(size.width / 2f, size.height / 2f)

                // Stepped 24-hour GMT bezel: deep indigo night arc (18->6) & slate day arc (6->18)
                val arcTopLeft = Offset(center.x - bezelMidR, center.y - bezelMidR)
                val arcSize = Size(bezelMidR * 2f, bezelMidR * 2f)
                drawArc(
                    color = Color(0xFF1A1E2B),
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = bezelStroke)
                )
                drawArc(
                    color = Color(0xFF111524),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = bezelStroke)
                )

                // Crisp outer & inner bezel chamfer rings
                drawCircle(
                    color = Color(0xFF4B4F60),
                    radius = outerR,
                    center = center,
                    style = Stroke(width = (outerR * 0.016f).coerceAtLeast(1.5f))
                )
                drawCircle(
                    color = Color(0xFF2B2E3C),
                    radius = dialR,
                    center = center,
                    style = Stroke(width = (outerR * 0.012f).coerceAtLeast(1.2f))
                )

                // Deep radial sunburst main dial
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF171923), Color(0xFF0C0D12), Color(0xFF050508)),
                        center = Offset(center.x, center.y - dialR * 0.12f),
                        radius = dialR * 1.12f
                    ),
                    radius = dialR,
                    center = center
                )

                // 24-hour bezel ticks & cardinal numerals
                bezelNumPaint.textSize = (outerR * 0.068f).coerceAtLeast(8.5f)
                for (i in 0 until 24) {
                    val rad = (i * 15.0 - 90.0) * (PI / 180.0)
                    val isCardinal = i % 6 == 0
                    val isEven = i % 2 == 0
                    if (isCardinal && !compact) {
                        val label = if (i == 0) "24" else i.toString()
                        val lx = center.x + (bezelMidR * cos(rad)).toFloat()
                        val ly = center.y + (bezelMidR * sin(rad)).toFloat() -
                            (bezelNumPaint.descent() + bezelNumPaint.ascent()) / 2f
                        drawContext.canvas.nativeCanvas.drawText(label, lx, ly, bezelNumPaint)
                    } else {
                        val tickInner = bezelMidR - bezelStroke * (if (isEven) 0.24f else 0.14f)
                        val tickOuter = bezelMidR + bezelStroke * (if (isEven) 0.24f else 0.14f)
                        drawLine(
                            color = if (isCardinal) accentColor else if (isEven) Color(0xFF9EA2B5) else Color(0xFF565A6D),
                            start = Offset(
                                center.x + (tickInner * cos(rad)).toFloat(),
                                center.y + (tickInner * sin(rad)).toFloat()
                            ),
                            end = Offset(
                                center.x + (tickOuter * cos(rad)).toFloat(),
                                center.y + (tickOuter * sin(rad)).toFloat()
                            ),
                            strokeWidth = (outerR * if (isEven) 0.012f else 0.007f).coerceAtLeast(1f),
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Inner 12-hour chapter ring & applied baton indices
                drawCircle(
                    color = Color(0xFF232632),
                    radius = dialR * 0.94f,
                    center = center,
                    style = Stroke(width = (dialR * 0.008f).coerceAtLeast(0.8f))
                )
                for (h in 0 until 12) {
                    val rad = (h * 30.0 - 90.0) * (PI / 180.0)
                    val dx = cos(rad).toFloat()
                    val dy = sin(rad).toFloat()
                    val isQuarter = h % 3 == 0
                    val innerIdx = dialR * (if (isQuarter) 0.72f else 0.76f)
                    val outerIdx = dialR * 0.91f
                    drawLine(
                        color = if (h == 0) accentColor else Color(0xFF525668),
                        start = Offset(center.x + dx * innerIdx, center.y + dy * innerIdx),
                        end = Offset(center.x + dx * outerIdx, center.y + dy * outerIdx),
                        strokeWidth = (dialR * if (isQuarter) 0.040f else 0.028f).coerceAtLeast(2.2f),
                        cap = StrokeCap.Butt
                    )
                    if (h != 0) {
                        drawLine(
                            color = Color(0xFFF2F4FB),
                            start = Offset(center.x + dx * (innerIdx + dialR * 0.015f), center.y + dy * (innerIdx + dialR * 0.015f)),
                            end = Offset(center.x + dx * (outerIdx - dialR * 0.015f), center.y + dy * (outerIdx - dialR * 0.015f)),
                            strokeWidth = (dialR * if (isQuarter) 0.020f else 0.014f).coerceAtLeast(1.3f),
                            cap = StrokeCap.Butt
                        )
                    }
                }

                if (!compact) {
                    brandPaint.textSize = (dialR * 0.095f).coerceAtLeast(9.5f)
                    subPaint.textSize = (dialR * 0.048f).coerceAtLeast(7.5f)
                    drawContext.canvas.nativeCanvas.drawText("LUME", center.x, center.y - dialR * 0.34f, brandPaint)
                    drawContext.canvas.nativeCanvas.drawText("WORLD GMT", center.x, center.y - dialR * 0.24f, subPaint)
                }

                // 24h UTC GMT arrow-tipped hand
                val utcHour24 = (((now % 86_400_000L) + 86_400_000L) % 86_400_000L) / 3_600_000.0
                val gmtRad = (utcHour24 * 15.0 - 90.0) * (PI / 180.0)
                val gDx = cos(gmtRad).toFloat()
                val gDy = sin(gmtRad).toFloat()
                val gTx = -gDy
                val gTy = gDx
                val gmtColor = Color(0xFF4A94FF)
                val gTip = Offset(center.x + gDx * dialR * 0.90f, center.y + gDy * dialR * 0.90f)
                val gBase = Offset(center.x + gDx * dialR * 0.71f, center.y + gDy * dialR * 0.71f)
                val gW = dialR * 0.056f
                drawLine(
                    color = gmtColor,
                    start = Offset(center.x - gDx * dialR * 0.16f, center.y - gDy * dialR * 0.16f),
                    end = gBase,
                    strokeWidth = (dialR * 0.018f).coerceAtLeast(1.8f),
                    cap = StrokeCap.Round
                )
                gmtArrowPath.reset()
                gmtArrowPath.moveTo(gTip.x, gTip.y)
                gmtArrowPath.lineTo(gBase.x + gTx * gW, gBase.y + gTy * gW)
                gmtArrowPath.lineTo(gBase.x - gTx * gW, gBase.y - gTy * gW)
                gmtArrowPath.close()
                drawPath(gmtArrowPath, color = gmtColor)
                drawCircle(
                    color = Color.White,
                    radius = (dialR * 0.018f).coerceAtLeast(1.5f),
                    center = Offset(center.x + gDx * dialR * 0.78f, center.y + gDy * dialR * 0.78f)
                )

                // Faceted local hour & minute hands
                val hRad = (angles.hours * 30.0 - 90.0) * (PI / 180.0)
                drawWorldFacetedHand(
                    center = center,
                    angleRad = hRad,
                    length = dialR * 0.56f,
                    tailLength = dialR * 0.13f,
                    baseHalfWidth = dialR * 0.042f,
                    bodyColor = Color(0xFFB8BCCB),
                    lumeColor = Color(0xFFFFFFFF),
                    shadowPath = shadowPath,
                    handPath = handPath
                )

                val mRad = (angles.minutes * 6.0 - 90.0) * (PI / 180.0)
                drawWorldFacetedHand(
                    center = center,
                    angleRad = mRad,
                    length = dialR * 0.84f,
                    tailLength = dialR * 0.15f,
                    baseHalfWidth = dialR * 0.030f,
                    bodyColor = Color(0xFFC8CCD9),
                    lumeColor = Color(0xFFFFFFFF),
                    shadowPath = shadowPath,
                    handPath = handPath
                )

                // Sweeping second hand with open-ring counterweight
                val sRad = (angles.seconds * 6.0 - 90.0) * (PI / 180.0)
                val sDx = cos(sRad).toFloat()
                val sDy = sin(sRad).toFloat()
                drawLine(
                    color = accentColor,
                    start = Offset(center.x - sDx * dialR * 0.24f, center.y - sDy * dialR * 0.24f),
                    end = Offset(center.x + sDx * dialR * 0.90f, center.y + sDy * dialR * 0.90f),
                    strokeWidth = (dialR * 0.015f).coerceAtLeast(1.5f),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = accentColor,
                    radius = (dialR * 0.036f).coerceAtLeast(2.8f),
                    center = Offset(center.x - sDx * dialR * 0.18f, center.y - sDy * dialR * 0.18f),
                    style = Stroke(width = (dialR * 0.014f).coerceAtLeast(1.2f))
                )

                // Multi-layer central metallic pinion cap
                drawCircle(color = Color(0xFF424656), radius = dialR * 0.062f, center = center)
                drawCircle(color = accentColor, radius = dialR * 0.044f, center = center)
                drawCircle(color = Color(0xFF0A0B0F), radius = dialR * 0.018f, center = center)
            }
        }

        if (compact) {
            dial()
            return@BoxWithConstraints
        }

        val zoneList: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val canInteract = onOpenCityPicker != null || onCycleCity != null
                zoneEntries.forEachIndexed { idx, (city, timeText, meta) ->
                    val (offsetText, isDay) = meta
                    val interaction = remember(city.code, idx) { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .widthIn(min = 196.dp)
                            .lumePressScale(interaction, pressedScale = 0.96f, enabled = canInteract)
                            .heightIn(min = LumeTouch.CompactTarget)
                            .clip(RoundedCornerShape(LumeRadius.Chip))
                            .background(LumeColors.CardSurface)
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
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isDay) accentColor else Color(0xFF4A94FF))
                            )
                            Column {
                                Text(
                                    text = city.code,
                                    color = accentColor,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.4.sp
                                )
                                Text(
                                    text = offsetText,
                                    color = LumeColors.TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = timeText,
                            color = LumeColors.TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }
                if (canInteract) {
                    val hintText = when {
                        onOpenCityPicker != null && onCycleCity != null -> "Tap to choose · Hold to cycle"
                        onOpenCityPicker != null -> "Tap any city to choose"
                        else -> "Tap any city to switch"
                    }
                    Text(
                        text = hintText,
                        color = LumeColors.TextMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 6.dp, top = 2.dp)
                    )
                }
            }
        }

        if (isLandscape) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                dial()
                Spacer(modifier = Modifier.width(34.dp))
                zoneList()
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                dial()
                Spacer(modifier = Modifier.height(22.dp))
                zoneList()
            }
        }
    }
}
