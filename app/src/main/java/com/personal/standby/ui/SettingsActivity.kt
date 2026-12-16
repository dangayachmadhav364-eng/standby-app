package com.personal.standby.ui

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.prefs.StandByPreferences
import com.personal.standby.prefs.StandBySettings
import kotlinx.coroutines.launch

class SettingsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = StandByPreferences(applicationContext)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black)) {
                SettingsScreen(
                    prefs = prefs,
                    onOpenDreamSettings = {
                        runCatching {
                            startActivity(Intent(Settings.ACTION_DREAM_SETTINGS))
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    prefs: StandByPreferences,
    onOpenDreamSettings: () -> Unit
) {
    val settings by prefs.settingsFlow.collectAsState(initial = StandBySettings())
    val scope = rememberCoroutineScope()

    val swatches = listOf(
        0xFFFF6B35L, // Signal Orange
        0xFFE63946L, // Crimson
        0xFF3A86FFL, // Cobalt
        0xFF2EC4B6L, // Teal
        0xFFFFBE0BL, // Amber
        0xFFFFFFFFL  // Pure White
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = "StandBy Settings",
            color = Color.White,
            fontSize = 26.sp
        )

        ToggleRow(
            title = "Wired charging (USB / AC)",
            checked = settings.allowWired,
            onCheckedChange = { scope.launch { prefs.setAllowWired(it) } }
        )

        ToggleRow(
            title = "Wireless charging",
            checked = settings.allowWireless,
            onCheckedChange = { scope.launch { prefs.setAllowWireless(it) } }
        )

        Text(text = "Second-hand & accent color", color = Color(0xFFCCCCCC), fontSize = 15.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            swatches.forEach { argb ->
                val selected = settings.accentColorArgb == argb
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) Color.White else Color(0xFF444444),
                            shape = CircleShape
                        )
                        .clickable { scope.launch { prefs.setAccentColor(argb) } }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = onOpenDreamSettings,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Open System Screen Saver Settings")
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = title, color = Color.White, fontSize = 16.sp)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
