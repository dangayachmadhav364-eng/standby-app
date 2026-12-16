package com.personal.standby.ui.faces

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun ChronographAnalogFace(
    accentColor: Color,
    timeMillisProvider: () -> Long,
    modifier: Modifier = Modifier
) {
    var chronoRunning by remember { mutableStateOf(false) }
    var chronoAccumMs by remember { mutableLongStateOf(0L) }
    var chronoStartMs by remember { mutableLongStateOf(0L) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        val dialSize = if (isLandscape) {
            min(maxHeight.value * 0.88f, maxWidth.value * 0.54f).dp
        } else {
            min(maxWidth.value * 0.84f, maxHeight.value * 0.56f).dp
        }

        val pusherControls: @Composable () -> Unit = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val now = System.currentTimeMillis()
                        if (chronoRunning) {
                            chronoAccumMs += (now - chronoStartMs)
                            chronoRunning = false
                        } else {
                            chronoStartMs = now
                            chronoRunning = true
                        }
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = accentColor)
                ) {
                    Text(if (chronoRunning) "STOP" else "START", fontSize = 14.sp)
                }
                OutlinedButton(
                    onClick = {
                        chronoRunning = false
                        chronoAccumMs = 0L
                        chronoStartMs = 0L
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFCCCCCC))
                ) {
                    Text("RESET", fontSize = 14.sp)
                }
            }
        }

        val dial: @Composable () -> Unit = {
            Canvas(modifier = Modifier.size(dialSize)) {
                val now = timeMillisProvider()
                val angles = computeAnalogAngles(now)
                val chronoElapsedMs = chronoAccumMs + if (chronoRunning) (now - chronoStartMs) else 0L
                val chronoSecs = (chronoElapsedMs / 1000.0) % 60.0
                val chronoMins = (chronoElapsedMs / 60_000.0) % 30.0

                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                // Outer tachymeter bezel
                drawCircle(Color(0xFF222222), radius * 0.98f, center, style = Stroke(radius * 0.04f))
                for (i in 0 until 60) {
                    val rad = (i * 6.0 - 90.0) * (PI / 180.0)
                    val isHour = i % 5 == 0
                    drawLine(
                        color = if (isHour) Color.White else Color(0xFF555555),
                        start = Offset(center.x + (radius * (if (isHour) 0.78f else 0.85f) * cos(rad)).toFloat(), center.y + (radius * (if (isHour) 0.78f else 0.85f) * sin(rad)).toFloat()),
                        end = Offset(center.x + (radius * 0.91f * cos(rad)).toFloat(), center.y + (radius * 0.91f * sin(rad)).toFloat()),
                        strokeWidth = if (isHour) radius * 0.025f else radius * 0.009f,
                        cap = StrokeCap.Round
                    )
                }

                // 30-min chronograph subdial at 9 o'clock
                val leftSubCenter = Offset(center.x - radius * 0.38f, center.y)
                val subR = radius * 0.21f
                drawCircle(Color(0xFF121212), subR, leftSubCenter)
                drawCircle(Color(0xFF3A3A3A), subR, leftSubCenter, style = Stroke(radius * 0.008f))
                val cMinRad = (chronoMins * 12.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = accentColor,
                    start = leftSubCenter,
                    end = Offset(leftSubCenter.x + (subR * 0.8f * cos(cMinRad)).toFloat(), leftSubCenter.y + (subR * 0.8f * sin(cMinRad)).toFloat()),
                    strokeWidth = radius * 0.014f,
                    cap = StrokeCap.Round
                )

                // Running seconds subdial at 3 o'clock (continuously sweeping)
                val rightSubCenter = Offset(center.x + radius * 0.38f, center.y)
                drawCircle(Color(0xFF121212), subR, rightSubCenter)
                drawCircle(Color(0xFF3A3A3A), subR, rightSubCenter, style = Stroke(radius * 0.008f))
                val runSecRad = (angles.seconds * 6.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = Color.White,
                    start = rightSubCenter,
                    end = Offset(rightSubCenter.x + (subR * 0.8f * cos(runSecRad)).toFloat(), rightSubCenter.y + (subR * 0.8f * sin(runSecRad)).toFloat()),
                    strokeWidth = radius * 0.014f,
                    cap = StrokeCap.Round
                )

                val subLabelPaint = Paint().apply {
                    isAntiAlias = true
                    color = android.graphics.Color.GRAY
                    textAlign = Paint.Align.CENTER
                    textSize = radius * 0.07f
                }
                drawContext.canvas.nativeCanvas.drawText("30M", leftSubCenter.x, leftSubCenter.y + subR * 0.55f, subLabelPaint)
                drawContext.canvas.nativeCanvas.drawText("SEC", rightSubCenter.x, rightSubCenter.y + subR * 0.55f, subLabelPaint)

                // Main hour & minute hands
                val hRad = (angles.hours * 30.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = Color.White,
                    start = Offset(center.x - (radius * 0.10f * cos(hRad)).toFloat(), center.y - (radius * 0.10f * sin(hRad)).toFloat()),
                    end = Offset(center.x + (radius * 0.48f * cos(hRad)).toFloat(), center.y + (radius * 0.48f * sin(hRad)).toFloat()),
                    strokeWidth = radius * 0.044f,
                    cap = StrokeCap.Round
                )
                val mRad = (angles.minutes * 6.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = Color.White,
                    start = Offset(center.x - (radius * 0.12f * cos(mRad)).toFloat(), center.y - (radius * 0.12f * sin(mRad)).toFloat()),
                    end = Offset(center.x + (radius * 0.72f * cos(mRad)).toFloat(), center.y + (radius * 0.72f * sin(mRad)).toFloat()),
                    strokeWidth = radius * 0.030f,
                    cap = StrokeCap.Round
                )

                // Central sweeping second hand (sweeps chrono when running, otherwise live time)
                val centralSec = if (chronoRunning || chronoAccumMs > 0L) chronoSecs.toFloat() else angles.seconds
                val sRad = (centralSec * 6.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = accentColor,
                    start = Offset(center.x - (radius * 0.22f * cos(sRad)).toFloat(), center.y - (radius * 0.22f * sin(sRad)).toFloat()),
                    end = Offset(center.x + (radius * 0.86f * cos(sRad)).toFloat(), center.y + (radius * 0.86f * sin(sRad)).toFloat()),
                    strokeWidth = radius * 0.015f,
                    cap = StrokeCap.Round
                )

                drawCircle(color = accentColor, radius = radius * 0.045f, center = center)
                drawCircle(color = Color.Black, radius = radius * 0.018f, center = center)
            }
        }

        if (isLandscape) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                dial()
                Spacer(modifier = Modifier.width(32.dp))
                pusherControls()
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                dial()
                Spacer(modifier = Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    pusherControls()
                }
            }
        }
    }
}
