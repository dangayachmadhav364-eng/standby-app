package com.personal.standby.ui.faces

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.prefs.BeatMode
import com.personal.standby.ui.theme.LumeColors
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun ClassicAnalogFace(
    accentColor: Color,
    beatMode: BeatMode = BeatMode.CONTINUOUS,
    timeMillisProvider: () -> Long,
    minuteEpoch: Long,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val locale = LocalLocale.current.platformLocale
    val dayFormat = remember(locale) { SimpleDateFormat("EEEE", locale) }
    val dateFormat = remember(locale) { SimpleDateFormat("d MMM", locale) }
    val dateObj = remember(minuteEpoch) { Date(minuteEpoch * 60_000L) }
    val dayLabel = remember(dateObj, locale) { dayFormat.format(dateObj).uppercase(locale) }
    val dateLabel = remember(dateObj, locale) { dateFormat.format(dateObj) }

    val dayFontSize = if (compact) 11.sp else 15.sp
    val dayLetterSpacing = if (compact) 1.4.sp else 2.4.sp
    val dateFontSize = if (compact) 24.sp else 36.sp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (compact) Color.Transparent else Color.Black)
            .padding(all = if (compact) 4.dp else 24.dp),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        val dialSize: Dp = if (compact) {
            if (isLandscape) {
                min(maxHeight.value * 0.84f, maxWidth.value * 0.46f).dp
            } else {
                min(maxWidth.value * 0.80f, maxHeight.value * 0.56f).dp
            }
        } else if (isLandscape) {
            min(maxHeight.value * 0.88f, maxWidth.value * 0.50f).dp
        } else {
            min(maxWidth.value * 0.84f, maxHeight.value * 0.54f).dp
        }

        if (isLandscape) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                ClassicDialCanvas(accentColor, beatMode, timeMillisProvider, Modifier.size(dialSize))
                Spacer(modifier = Modifier.width(if (compact) 14.dp else 44.dp))
                Column(horizontalAlignment = Alignment.Start) {
                    Text(
                        text = dayLabel,
                        color = accentColor,
                        fontSize = dayFontSize,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = dayLetterSpacing,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .width(if (compact) 22.dp else 28.dp)
                            .height(1.5.dp)
                            .background(accentColor.copy(alpha = 0.55f))
                    )
                    Spacer(modifier = Modifier.height(if (compact) 6.dp else 8.dp))
                    Text(
                        text = dateLabel,
                        color = LumeColors.TextPrimary,
                        fontSize = dateFontSize,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-0.5).sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                ClassicDialCanvas(accentColor, beatMode, timeMillisProvider, Modifier.size(dialSize))
                Spacer(modifier = Modifier.height(if (compact) 12.dp else 28.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = dayLabel,
                        color = accentColor,
                        fontSize = dayFontSize,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = dayLetterSpacing,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .width(if (compact) 22.dp else 28.dp)
                            .height(1.5.dp)
                            .background(accentColor.copy(alpha = 0.55f))
                    )
                    Spacer(modifier = Modifier.height(if (compact) 6.dp else 8.dp))
                    Text(
                        text = dateLabel,
                        color = LumeColors.TextPrimary,
                        fontSize = dateFontSize,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-0.5).sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawClassicDauphineHand(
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

    val sOx = 2.2f
    val sOy = 3.2f
    shadowPath.reset()
    shadowPath.moveTo(tip.x + sOx, tip.y + sOy)
    shadowPath.lineTo(shoulder.x + tx * (baseHalfWidth * 0.72f) + sOx, shoulder.y + ty * (baseHalfWidth * 0.72f) + sOy)
    shadowPath.lineTo(tail.x + tx * (baseHalfWidth * 0.70f) + sOx, tail.y + ty * (baseHalfWidth * 0.70f) + sOy)
    shadowPath.lineTo(tail.x - tx * (baseHalfWidth * 0.70f) + sOx, tail.y - ty * (baseHalfWidth * 0.70f) + sOy)
    shadowPath.lineTo(shoulder.x - tx * (baseHalfWidth * 0.72f) + sOx, shoulder.y - ty * (baseHalfWidth * 0.72f) + sOy)
    shadowPath.close()
    drawPath(shadowPath, color = Color.Black.copy(alpha = 0.45f))

    handPath.reset()
    handPath.moveTo(tip.x, tip.y)
    handPath.lineTo(shoulder.x + tx * (baseHalfWidth * 0.72f), shoulder.y + ty * (baseHalfWidth * 0.72f))
    handPath.lineTo(center.x + tx * baseHalfWidth, center.y + ty * baseHalfWidth)
    handPath.lineTo(tail.x + tx * (baseHalfWidth * 0.58f), tail.y + ty * (baseHalfWidth * 0.58f))
    handPath.lineTo(tail.x - tx * (baseHalfWidth * 0.58f), tail.y - ty * (baseHalfWidth * 0.58f))
    handPath.lineTo(center.x - tx * baseHalfWidth, center.y - ty * baseHalfWidth)
    handPath.lineTo(shoulder.x - tx * (baseHalfWidth * 0.72f), shoulder.y - ty * (baseHalfWidth * 0.72f))
    handPath.close()
    drawPath(handPath, color = bodyColor)

    drawLine(
        color = lumeColor,
        start = Offset(center.x + dx * (length * 0.14f), center.y + dy * (length * 0.14f)),
        end = Offset(center.x + dx * (length * 0.72f), center.y + dy * (length * 0.72f)),
        strokeWidth = (baseHalfWidth * 0.80f).coerceAtLeast(1.8f),
        cap = StrokeCap.Round
    )
}

@Composable
private fun ClassicDialCanvas(
    accentColor: Color,
    beatMode: BeatMode,
    timeMillisProvider: () -> Long,
    modifier: Modifier = Modifier
) {
    val shadowPath = remember { Path() }
    val handPath = remember { Path() }
    val brandPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(238, 240, 248)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }
    val subBrandPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(148, 152, 168)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }

    Canvas(modifier = modifier) {
        // Animation time read strictly in draw phase — zero recomposition per frame
        val angles = computeAnalogAngles(timeMillisProvider(), beatMode)
        val outerR = size.minDimension * 0.485f
        val dialR = outerR * 0.945f
        val center = Offset(size.width / 2f, size.height / 2f)

        // Subtle radial sunburst dial fading toward OLED black rim
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF181A24), Color(0xFF0C0D12), Color(0xFF040406)),
                center = Offset(center.x, center.y - dialR * 0.12f),
                radius = dialR * 1.12f
            ),
            radius = outerR,
            center = center
        )

        // Chamfered metallic bezel rim & stepped chapter ring
        drawCircle(
            color = Color(0xFF474B5C),
            radius = outerR,
            center = center,
            style = Stroke(width = (outerR * 0.016f).coerceAtLeast(1.6f))
        )
        drawCircle(
            color = Color(0xFF282B38),
            radius = dialR * 0.985f,
            center = center,
            style = Stroke(width = (dialR * 0.009f).coerceAtLeast(1f))
        )
        drawCircle(
            color = Color(0xFF1E202B),
            radius = dialR * 0.875f,
            center = center,
            style = Stroke(width = (dialR * 0.007f).coerceAtLeast(0.8f))
        )

        // 60-tick precision minute chapter ring
        for (i in 0 until 60) {
            val angleRad = (i * 6.0 - 90.0) * (PI / 180.0)
            val isHour = i % 5 == 0
            val outerTick = dialR * 0.965f
            val innerTick = if (isHour) dialR * 0.895f else dialR * 0.920f
            drawLine(
                color = if (isHour) Color(0xFFE8EAF2) else Color(0xFF5D6173),
                start = Offset(
                    center.x + (innerTick * cos(angleRad)).toFloat(),
                    center.y + (innerTick * sin(angleRad)).toFloat()
                ),
                end = Offset(
                    center.x + (outerTick * cos(angleRad)).toFloat(),
                    center.y + (outerTick * sin(angleRad)).toFloat()
                ),
                strokeWidth = (dialR * if (isHour) 0.016f else 0.007f).coerceAtLeast(if (isHour) 1.5f else 0.8f),
                cap = StrokeCap.Butt
            )
        }

        // Applied beveled baton hour indices + luminous pips
        for (h in 0 until 12) {
            val angleRad = (h * 30.0 - 90.0) * (PI / 180.0)
            val dx = cos(angleRad).toFloat()
            val dy = sin(angleRad).toFloat()
            val tx = -dy
            val ty = dx
            val isQuarter = h % 3 == 0
            val outerIdx = dialR * 0.865f
            val innerIdx = if (isQuarter) dialR * 0.69f else dialR * 0.725f

            drawCircle(
                color = if (h == 0) accentColor else Color(0xFFDDE2F0),
                radius = (dialR * if (h == 0) 0.020f else 0.012f).coerceAtLeast(1.5f),
                center = Offset(center.x + dx * (dialR * 0.93f), center.y + dy * (dialR * 0.93f))
            )

            if (h == 0) {
                val spread = dialR * 0.028f
                for (sign in listOf(-1f, 1f)) {
                    val ox = tx * spread * sign
                    val oy = ty * spread * sign
                    drawLine(
                        color = Color(0xFF565A6D),
                        start = Offset(center.x + dx * innerIdx + ox, center.y + dy * innerIdx + oy),
                        end = Offset(center.x + dx * outerIdx + ox, center.y + dy * outerIdx + oy),
                        strokeWidth = (dialR * 0.034f).coerceAtLeast(3f),
                        cap = StrokeCap.Butt
                    )
                    drawLine(
                        color = Color(0xFFF6F7FC),
                        start = Offset(center.x + dx * (innerIdx + dialR * 0.015f) + ox, center.y + dy * (innerIdx + dialR * 0.015f) + oy),
                        end = Offset(center.x + dx * (outerIdx - dialR * 0.015f) + ox, center.y + dy * (outerIdx - dialR * 0.015f) + oy),
                        strokeWidth = (dialR * 0.018f).coerceAtLeast(1.6f),
                        cap = StrokeCap.Butt
                    )
                }
            } else {
                drawLine(
                    color = Color(0xFF505466),
                    start = Offset(center.x + dx * innerIdx, center.y + dy * innerIdx),
                    end = Offset(center.x + dx * outerIdx, center.y + dy * outerIdx),
                    strokeWidth = (dialR * if (isQuarter) 0.038f else 0.030f).coerceAtLeast(2.6f),
                    cap = StrokeCap.Butt
                )
                drawLine(
                    color = if (isQuarter) Color(0xFFF6F7FC) else Color(0xFFE6E8F2),
                    start = Offset(center.x + dx * (innerIdx + dialR * 0.014f), center.y + dy * (innerIdx + dialR * 0.014f)),
                    end = Offset(center.x + dx * (outerIdx - dialR * 0.014f), center.y + dy * (outerIdx - dialR * 0.014f)),
                    strokeWidth = (dialR * if (isQuarter) 0.020f else 0.015f).coerceAtLeast(1.5f),
                    cap = StrokeCap.Butt
                )
            }
        }

        // Horological dial signature
        brandPaint.textSize = (dialR * 0.088f).coerceAtLeast(10f)
        subBrandPaint.textSize = (dialR * 0.044f).coerceAtLeast(7.5f)
        drawContext.canvas.nativeCanvas.drawText("LUME", center.x, center.y - dialR * 0.36f, brandPaint)
        drawContext.canvas.nativeCanvas.drawText("AUTOMATIC", center.x, center.y - dialR * 0.275f, subBrandPaint)
        drawContext.canvas.nativeCanvas.drawText("CHRONOMETER", center.x, center.y + dialR * 0.36f, subBrandPaint)

        // Faceted dauphine hour & minute hands
        val hRad = (angles.hours * 30.0 - 90.0) * (PI / 180.0)
        drawClassicDauphineHand(
            center = center,
            angleRad = hRad,
            length = dialR * 0.54f,
            tailLength = dialR * 0.13f,
            baseHalfWidth = dialR * 0.036f,
            bodyColor = Color(0xFFB8BCCB),
            lumeColor = Color(0xFFFFFFFF),
            shadowPath = shadowPath,
            handPath = handPath
        )

        val mRad = (angles.minutes * 6.0 - 90.0) * (PI / 180.0)
        drawClassicDauphineHand(
            center = center,
            angleRad = mRad,
            length = dialR * 0.80f,
            tailLength = dialR * 0.15f,
            baseHalfWidth = dialR * 0.026f,
            bodyColor = Color(0xFFC8CCD9),
            lumeColor = Color(0xFFFFFFFF),
            shadowPath = shadowPath,
            handPath = handPath
        )

        // Counterweighted sweep second hand
        val sRad = (angles.seconds * 6.0 - 90.0) * (PI / 180.0)
        val sDx = cos(sRad).toFloat()
        val sDy = sin(sRad).toFloat()
        val counterCenter = Offset(center.x - sDx * dialR * 0.18f, center.y - sDy * dialR * 0.18f)
        drawLine(
            color = accentColor,
            start = Offset(center.x - sDx * dialR * 0.24f, center.y - sDy * dialR * 0.24f),
            end = Offset(center.x + sDx * dialR * 0.88f, center.y + sDy * dialR * 0.88f),
            strokeWidth = (dialR * 0.014f).coerceAtLeast(1.6f),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = accentColor,
            radius = (dialR * 0.034f).coerceAtLeast(3f),
            center = counterCenter,
            style = Stroke(width = (dialR * 0.013f).coerceAtLeast(1.4f))
        )
        drawCircle(
            color = Color.White,
            radius = (dialR * 0.012f).coerceAtLeast(1.3f),
            center = Offset(center.x + sDx * dialR * 0.72f, center.y + sDy * dialR * 0.72f)
        )

        // Multi-layer central metallic pinion cap
        drawCircle(color = Color(0xFF424656), radius = dialR * 0.054f, center = center)
        drawCircle(color = accentColor, radius = dialR * 0.038f, center = center)
        drawCircle(color = Color(0xFF0A0B0F), radius = dialR * 0.015f, center = center)
    }
}
