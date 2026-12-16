package com.personal.standby.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.data.BatteryTelemetry
import java.util.Locale

@Composable
fun ChargingPanelOverlay(
    telemetry: BatteryTelemetry,
    accentColor: Color,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeFullStr = if (telemetry.timeToFullMillis > 0L) {
        val totalMin = telemetry.timeToFullMillis / 60_000L
        val h = totalMin / 60
        val m = totalMin % 60
        if (h > 0) "${h}h ${m}m" else "${m}m"
    } else "Estimating"

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xF2000000))
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("CHARGING TELEMETRY", color = accentColor, fontSize = 14.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "${telemetry.percent}% • ${telemetry.chargingLabel}" +
                        if (telemetry.isOverheating) " • THERMAL GUARD (>40°C)" else "",
                    color = if (telemetry.isOverheating) Color(0xFFFF4D4D) else Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            OutlinedButton(onClick = onClose) {
                Text("Close", color = Color.White)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricTile("POWER", String.format(Locale.US, "%.1f W", telemetry.watts), accentColor, Modifier.weight(1f))
            MetricTile("TEMP", String.format(Locale.US, "%.1f °C", telemetry.tempC), if (telemetry.isOverheating) Color(0xFFFF4D4D) else Color.White, Modifier.weight(1f))
            MetricTile("TO FULL", timeFullStr, Color.White, Modifier.weight(1f))
            MetricTile("V / mA", String.format(Locale.US, "%.2fV / %.0f", telemetry.voltageVolts, telemetry.currentMa), Color(0xFFCCCCCC), Modifier.weight(1f))
        }

        // Session Watts Graph
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color(0xFF101010), RoundedCornerShape(18.dp))
                .padding(16.dp)
        ) {
            Text("Session Power Graph (W)", color = Color(0xFFAAAAAA), fontSize = 13.sp)
            Spacer(modifier = Modifier.height(10.dp))
            Canvas(modifier = Modifier.fillMaxSize()) {
                val samples = telemetry.sessionHistory
                val w = size.width
                val h = size.height
                // Grid lines
                for (i in 0..3) {
                    val y = h * (i / 3f)
                    drawLine(Color(0xFF262626), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                }
                if (samples.size >= 2) {
                    val maxW = (samples.maxOf { it.watts }).coerceAtLeast(15f)
                    val path = Path()
                    samples.forEachIndexed { idx, s ->
                        val x = w * (idx.toFloat() / (samples.size - 1).coerceAtLeast(1))
                        val y = h - (s.watts / maxW).coerceIn(0f, 1f) * (h * 0.9f)
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, color = accentColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
                } else if (samples.size == 1) {
                    drawCircle(accentColor, radius = 8f, center = Offset(w / 2f, h / 2f))
                }
            }
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, valueColor: Color, modifier: Modifier) {
    Column(
        modifier = modifier
            .background(Color(0xFF121212), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(label, color = Color(0xFF888888), fontSize = 11.sp, letterSpacing = 1.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Text(value, color = valueColor, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}
