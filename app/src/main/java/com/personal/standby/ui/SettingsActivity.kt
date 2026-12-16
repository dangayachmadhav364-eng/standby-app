package com.personal.standby.ui

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
                        runCatching { startActivity(Intent(Settings.ACTION_DREAM_SETTINGS)) }
                    },
                    onOpenNotificationAccess = {
                        runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                    },
                    onOpenExactAlarmSettings = {
                        runCatching { startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)) }
                    }
                )
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    prefs: StandByPreferences,
    onOpenDreamSettings: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit
) {
    val context = LocalContext.current
    val settings by prefs.settingsFlow.collectAsState(initial = StandBySettings())
    val scope = rememberCoroutineScope()

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            scope.launch { prefs.setPhotoTreeUri(uri.toString()) }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("StandBy Settings", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)

        ToggleRow("Wired charging (USB / AC)", settings.allowWired) {
            scope.launch { prefs.setAllowWired(it) }
        }
        ToggleRow("Wireless charging", settings.allowWireless) {
            scope.launch { prefs.setAllowWireless(it) }
        }
        ToggleRow("Night Mode (ambient light red tint)", settings.nightModeEnabled) {
            scope.launch { prefs.setNightModeEnabled(it) }
        }

        Column {
            Text(
                text = "Night Mode threshold: ${settings.nightModeLuxThreshold.toInt()} lux",
                color = Color(0xFFCCCCCC),
                fontSize = 14.sp
            )
            Slider(
                value = settings.nightModeLuxThreshold,
                onValueChange = { scope.launch { prefs.setNightModeLuxThreshold(it) } },
                valueRange = 1f..30f
            )
        }

        OutlinedButton(
            onClick = { folderPicker.launch(null) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (settings.photoTreeUri.isBlank()) "Choose Photo Slideshow Folder"
                else "Change Photo Slideshow Folder (Selected)"
            )
        }

        OutlinedButton(
            onClick = {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.READ_CALENDAR,
                        Manifest.permission.POST_NOTIFICATIONS
                    )
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Grant Location, Calendar & Notification Permissions")
        }

        OutlinedButton(
            onClick = onOpenNotificationAccess,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Grant Notification Access (Apple Music / Media)")
        }

        OutlinedButton(
            onClick = onOpenExactAlarmSettings,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Allow Exact Alarms (Alarms & Timers)")
        }

        Spacer(modifier = Modifier.height(6.dp))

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
