package com.personal.standby.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke

@Composable
fun PlayIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.28f, h * 0.16f)
            lineTo(w * 0.84f, h * 0.50f)
            lineTo(w * 0.28f, h * 0.84f)
            close()
        }
        drawPath(path, color = color)
    }
}

@Composable
fun PauseIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val barW = w * 0.22f
        val barH = h * 0.66f
        val top = h * 0.17f
        val cr = CornerRadius(w * 0.08f, w * 0.08f)
        drawRoundRect(color = color, topLeft = Offset(w * 0.22f, top), size = Size(barW, barH), cornerRadius = cr)
        drawRoundRect(color = color, topLeft = Offset(w * 0.56f, top), size = Size(barW, barH), cornerRadius = cr)
    }
}

@Composable
fun SkipPreviousIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.18f, h * 0.20f),
            size = Size(w * 0.12f, h * 0.60f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )
        val path = Path().apply {
            moveTo(w * 0.80f, h * 0.20f)
            lineTo(w * 0.34f, h * 0.50f)
            lineTo(w * 0.80f, h * 0.80f)
            close()
        }
        drawPath(path, color = color)
    }
}

@Composable
fun SkipNextIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.20f, h * 0.20f)
            lineTo(w * 0.66f, h * 0.50f)
            lineTo(w * 0.20f, h * 0.80f)
            close()
        }
        drawPath(path, color = color)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.70f, h * 0.20f),
            size = Size(w * 0.12f, h * 0.60f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )
    }
}

@Composable
fun MusicPlaceholderIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = (w * 0.06f).coerceAtLeast(2f)
        drawCircle(color = color.copy(alpha = 0.28f), radius = w * 0.34f, style = Stroke(stroke))
        drawLine(color = color, start = Offset(w * 0.44f, h * 0.62f), end = Offset(w * 0.44f, h * 0.36f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.44f, h * 0.36f), end = Offset(w * 0.66f, h * 0.31f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.66f, h * 0.31f), end = Offset(w * 0.66f, h * 0.56f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawCircle(color = color, radius = w * 0.065f, center = Offset(w * 0.39f, h * 0.63f))
        drawCircle(color = color, radius = w * 0.065f, center = Offset(w * 0.61f, h * 0.57f))
    }
}

@Composable
fun TuneIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = (w * 0.09f).coerceAtLeast(2f)
        drawLine(color, Offset(w * 0.15f, h * 0.30f), Offset(w * 0.85f, h * 0.30f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.15f, h * 0.70f), Offset(w * 0.85f, h * 0.70f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.36f, h * 0.16f), Offset(w * 0.36f, h * 0.44f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.64f, h * 0.56f), Offset(w * 0.64f, h * 0.84f), sw, StrokeCap.Round)
    }
}

@Composable
fun CycleIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = (w * 0.10f).coerceAtLeast(2f)
        drawArc(
            color = color,
            startAngle = -60f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(w * 0.18f, h * 0.18f),
            size = Size(w * 0.64f, h * 0.64f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        drawLine(color, Offset(w * 0.66f, h * 0.14f), Offset(w * 0.68f, h * 0.34f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.68f, h * 0.34f), Offset(w * 0.48f, h * 0.30f), sw, StrokeCap.Round)
    }
}
