package com.personal.standby.ui

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.personal.standby.BuildConfig
import com.personal.standby.charging.ChargingJobService
import com.personal.standby.data.ReleaseInfo
import com.personal.standby.data.ReleaseUpdateChecker
import com.personal.standby.charging.ChargingPromptNotifier
import com.personal.standby.media.MediaControllerBridge
import com.personal.standby.overlay.LumeLaunchRouter
import com.personal.standby.prefs.BeatMode
import com.personal.standby.prefs.ClockFaceId
import com.personal.standby.prefs.StandByPreferences
import com.personal.standby.prefs.StandBySettings
import com.personal.standby.prefs.TimeFormatMode
import com.personal.standby.ui.faces.WorldTimeCatalog
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.widget.LiveClockWidgetProvider
import kotlinx.coroutines.launch

class SettingsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        ChargingJobService.schedule(this)

        val prefs = StandByPreferences(applicationContext)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = LumeColors.Background,
                    surface = LumeColors.CardSurface,
                    primary = Color(0xFFFF5500)
                )
            ) {
                LumeSettingsScreen(
                    prefs = prefs,
                    onLaunchLume = { overlayEnabled ->
                        LumeLaunchRouter.launch(
                            context = this,
                            overlayEnabled = overlayEnabled,
                            fromChargingPrompt = false
                        )
                    },
                    onOpenDreamSettings = {
                        runCatching { startActivity(Intent(Settings.ACTION_DREAM_SETTINGS)) }
                    },
                    onOpenNotificationAccess = {
                        runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                    },
                    onOpenExactAlarmSettings = {
                        runCatching { startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)) }
                    },
                    onOpenOverlayPermission = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                        runCatching { startActivity(intent) }
                    },
                    onOpenBatterySettings = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", packageName, null)
                        }
                        runCatching { startActivity(intent) }
                        Toast.makeText(this, "Tap Battery -> Unrestricted", Toast.LENGTH_LONG).show()
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        MediaControllerBridge(applicationContext).requestListenerRebindIfPermitted()
        LiveClockWidgetProvider.refreshAll(applicationContext)
    }
}

private data class PermissionStatus(
    val notifications: Boolean,
    val listener: Boolean,
    val calendar: Boolean,
    val location: Boolean,
    val exactAlarms: Boolean,
    val overlay: Boolean,
    val batteryUnrestricted: Boolean
)

private fun readPermissionStatus(context: Context): PermissionStatus {
    val notif = ChargingPromptNotifier.hasNotificationPermission(context)
    val listener = MediaControllerBridge(context).isNotificationAccessGranted()
    val cal = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
        PackageManager.PERMISSION_GRANTED
    val loc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val exact = am.canScheduleExactAlarms()
    val overlay = LumeLaunchRouter.canDrawOverlays(context)
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val battery = pm.isIgnoringBatteryOptimizations(context.packageName)
    return PermissionStatus(notif, listener, cal, loc, exact, overlay, battery)
}

@Composable
private fun LumeSettingsScreen(
    prefs: StandByPreferences,
    onLaunchLume: (overlayEnabled: Boolean) -> Unit,
    onOpenDreamSettings: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val settings by prefs.settingsFlow.collectAsState(initial = StandBySettings())
    val scope = rememberCoroutineScope()

    val accent = Color(settings.accentColorArgb)
    val onAccent = LumeColors.onAccentColor(accent)

    var refreshTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val perms = remember(refreshTick) { readPermissionStatus(context) }
    var releaseInfo by remember { mutableStateOf<ReleaseInfo?>(null) }
    var updateChecking by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf("Checking GitHub Releases...") }

    LaunchedEffect(Unit) {
        updateChecking = true
        val info = ReleaseUpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME, forceRefresh = false)
        releaseInfo = info
        updateChecking = false
        updateStatusText = when {
            info == null -> "Offline or rate-limited · Tap to retry"
            info.isUpdateAvailable -> "Update available: ${info.tagName}"
            else -> "Up to date (v${BuildConfig.VERSION_NAME})"
        }
    }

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

    val singlePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { refreshTick++ }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumeColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Lume", color = LumeColors.TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text(
                    "OLED horology · 9 dials, widgets, media & alarms",
                    color = LumeColors.TextSecondary,
                    fontSize = 13.sp
                )
            }
            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                color = LumeColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(LumeColors.ElevatedSurface)
                    .border(1.dp, LumeColors.ElevatedBorder, RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }

        // GitHub Release Update Banner (shown when a newer release exists on GitHub)
        releaseInfo?.takeIf { it.isUpdateAvailable }?.let { update ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF1A1614))
                    .border(1.5.dp, accent, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "UPDATE AVAILABLE · ${update.tagName}",
                        color = accent,
                        fontSize = 11.sp,
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Current v${BuildConfig.VERSION_NAME}",
                        color = LumeColors.TextMuted,
                        fontSize = 11.sp
                    )
                }
                Text(
                    text = update.title,
                    color = LumeColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                if (update.notesPreview.isNotBlank()) {
                    Text(
                        text = update.notesPreview,
                        color = LumeColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 2
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent)
                        .clickable {
                            val targetUrl = update.releasePageUrl
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Open GitHub Release", color = onAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Primary CTA
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(accent)
                .clickable { onLaunchLume(settings.overlayLaunchEnabled) },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (settings.overlayLaunchEnabled && perms.overlay) "Launch Lume (Overlay)" else "Launch Lume",
                color = onAccent,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // CARD 1: DIAL, MOVEMENT & DISPLAY
        SettingsCard(title = "DIAL & MOVEMENT") {
            // Direct 9-Face Chip Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClockFaceId.entries.forEach { face ->
                    val selected = face == settings.selectedFace
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) Color(0xFF242430) else LumeColors.ElevatedSurface)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) accent else LumeColors.CardBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { scope.launch { prefs.setSelectedFace(face) } }
                            .padding(horizontal = 15.dp, vertical = 11.dp)
                    ) {
                        Text(
                            text = face.displayName,
                            color = if (selected) Color.White else LumeColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text("Accent Color", color = Color(0xFFB8B8C4), fontSize = 13.sp)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LumeColors.AccentSwatches.forEach { (_, argb) ->
                    val selected = argb == settings.accentColorArgb
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clickable { scope.launch { prefs.setAccentColor(argb) } },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    if (selected) 3.dp else 1.dp,
                                    if (selected) Color.White else Color(0xFF383846),
                                    CircleShape
                                )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text("Second Hand Movement", color = Color(0xFFB8B8C4), fontSize = 13.sp)
            Spacer(modifier = Modifier.height(8.dp))
            SegmentedBar(
                labels = BeatMode.entries.map { it.displayName },
                selectedIndex = settings.beatMode.ordinal,
                accent = accent,
                onAccent = onAccent,
                onSelect = { idx -> scope.launch { prefs.setBeatMode(BeatMode.entries[idx]) } }
            )

            Spacer(modifier = Modifier.height(14.dp))
            Text("Time Format (Digital & World Time)", color = Color(0xFFB8B8C4), fontSize = 13.sp)
            Spacer(modifier = Modifier.height(8.dp))
            SegmentedBar(
                labels = TimeFormatMode.entries.map { it.displayName },
                selectedIndex = settings.timeFormatMode.ordinal,
                accent = accent,
                onAccent = onAccent,
                onSelect = { idx -> scope.launch { prefs.setTimeFormatMode(TimeFormatMode.entries[idx]) } }
            )

            Spacer(modifier = Modifier.height(14.dp))
            Text("Weather Temperature Unit", color = Color(0xFFB8B8C4), fontSize = 13.sp)
            Spacer(modifier = Modifier.height(8.dp))
            SegmentedBar(
                labels = listOf("Celsius (°C)", "Fahrenheit (°F)"),
                selectedIndex = if (settings.useFahrenheit) 1 else 0,
                accent = accent,
                onAccent = onAccent,
                onSelect = { idx -> scope.launch { prefs.setUseFahrenheit(idx == 1) } }
            )

            Spacer(modifier = Modifier.height(14.dp))
            Text("Default Start Page", color = Color(0xFFB8B8C4), fontSize = 13.sp)
            Spacer(modifier = Modifier.height(8.dp))
            SegmentedBar(
                labels = LumeColors.PageLabels,
                selectedIndex = settings.defaultPage,
                accent = accent,
                onAccent = onAccent,
                onSelect = { idx -> scope.launch { prefs.setDefaultPage(idx) } }
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = LumeColors.Divider)

            OledToggleRow("Ambient Album-Art Glow (Media)", settings.ambientAlbumGlowEnabled, accent) {
                scope.launch { prefs.setAmbientAlbumGlowEnabled(it) }
            }
            OledToggleRow("Auto-Fade Bedside HUD (4s)", settings.autoFadeHudEnabled, accent) {
                scope.launch { prefs.setAutoFadeHudEnabled(it) }
            }
            OledToggleRow("Force Landscape in Screen Saver", settings.forceLandscapeDreamEnabled, accent) {
                scope.launch { prefs.setForceLandscapeDreamEnabled(it) }
            }
            OledToggleRow("Overlay Mode (Skip Screen Time)", settings.overlayLaunchEnabled, accent) { enabled ->
                scope.launch {
                    prefs.setOverlayLaunchEnabled(enabled)
                    LiveClockWidgetProvider.refreshAll(context)
                }
                if (enabled && !perms.overlay) {
                    Toast.makeText(context, "Grant 'Appear on top' to enable Overlay Mode", Toast.LENGTH_LONG).show()
                    onOpenOverlayPermission()
                }
            }
            OledToggleRow("Prompt on Charger Plug-In", settings.chargingPromptEnabled, accent) {
                scope.launch { prefs.setChargingPromptEnabled(it) }
            }
            OledToggleRow("Allow Wired Charging (USB / AC)", settings.allowWired, accent) {
                scope.launch { prefs.setAllowWired(it) }
            }
            OledToggleRow("Allow Wireless Charging", settings.allowWireless, accent) {
                scope.launch { prefs.setAllowWireless(it) }
            }
            OledToggleRow("OLED Burn-In Protection (+/-4px drift)", settings.burnInProtectionEnabled, accent) {
                scope.launch { prefs.setBurnInProtectionEnabled(it) }
            }
            OledToggleRow("Lock-Screen Privacy (Hide Calendar & Photos)", settings.lockScreenPrivacyEnabled, accent) {
                scope.launch { prefs.setLockScreenPrivacyEnabled(it) }
            }
            OledToggleRow("Auto Night Mode (Crimson Tint)", settings.nightModeEnabled, accent) {
                scope.launch { prefs.setNightModeEnabled(it) }
            }

            if (settings.nightModeEnabled) {
                Column(modifier = Modifier.padding(top = 4.dp)) {
                    Text(
                        text = "Night Mode threshold: ${settings.nightModeLuxThreshold.toInt()} lux",
                        color = LumeColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    Slider(
                        value = settings.nightModeLuxThreshold,
                        onValueChange = { scope.launch { prefs.setNightModeLuxThreshold(it) } },
                        valueRange = 1f..30f,
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = Color(0xFF282834)
                        )
                    )
                }
            }


            Spacer(modifier = Modifier.height(10.dp))
            Text("World Time Cities (tap to cycle)", color = Color(0xFFB8B8C4), fontSize = 13.sp)
            Spacer(modifier = Modifier.height(8.dp))
            val worldCities = remember(settings.worldTimeCitiesCsv) {
                WorldTimeCatalog.resolveCities(settings.worldTimeCitiesCsv)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                worldCities.forEachIndexed { idx, city ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(LumeColors.ElevatedSurface)
                            .border(1.dp, LumeColors.CardBorder, RoundedCornerShape(12.dp))
                            .clickable {
                                val nextCsv = WorldTimeCatalog.cycleCityAt(settings.worldTimeCitiesCsv, idx)
                                scope.launch { prefs.setWorldTimeCitiesCsv(nextCsv) }
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(city.code, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(LumeColors.ElevatedSurface)
                    .border(1.dp, LumeColors.ElevatedBorder, RoundedCornerShape(999.dp))
                    .clickable { folderPicker.launch(null) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (settings.photoTreeUri.isBlank()) "Choose Photo Slideshow Folder"
                    else "Change Photo Slideshow Folder (Configured)",
                    color = LumeColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // CARD 2: PERMISSIONS & ACTIVATION
        SettingsCard(title = "ACTIVATION & PERMISSIONS") {
            PermissionRow(
                title = "Charging Prompt Notifications",
                subtitle = "Shows Activate banner when plugged in",
                ready = perms.notifications,
                onClick = { singlePermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            )
            HorizontalDivider(color = LumeColors.Divider)

            PermissionRow(
                title = "Media & Instant Plug-In Trigger",
                subtitle = "3-tier album art, play controls & charger hook",
                ready = perms.listener,
                onClick = onOpenNotificationAccess
            )
            HorizontalDivider(color = LumeColors.Divider)

            PermissionRow(
                title = "Appear on Top (Overlay Mode)",
                subtitle = "Launches bedside overlay without Screen Time",
                ready = perms.overlay,
                onClick = onOpenOverlayPermission
            )
            HorizontalDivider(color = LumeColors.Divider)

            PermissionRow(
                title = "Calendar Events",
                subtitle = "Deduplicated multi-event upcoming agenda",
                ready = perms.calendar,
                onClick = { singlePermLauncher.launch(Manifest.permission.READ_CALENDAR) }
            )
            HorizontalDivider(color = LumeColors.Divider)

            PermissionRow(
                title = "Location (Local Weather)",
                subtitle = "Coarse location for Open-Meteo widget",
                ready = perms.location,
                onClick = { singlePermLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
            )
            HorizontalDivider(color = LumeColors.Divider)

            PermissionRow(
                title = "Exact Alarms & Timers",
                subtitle = "Ensures alarms ring on time",
                ready = perms.exactAlarms,
                onClick = onOpenExactAlarmSettings
            )
            HorizontalDivider(color = LumeColors.Divider)

            PermissionRow(
                title = "Battery Unrestricted (One UI)",
                subtitle = "Prevents sleeping the plug-in listener",
                ready = perms.batteryUnrestricted,
                onClick = onOpenBatterySettings
            )
            HorizontalDivider(color = LumeColors.Divider)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clickable { onOpenDreamSettings() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Android Screen Saver Settings",
                    color = LumeColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text("Open", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(LumeColors.ElevatedSurface)
                    .border(1.dp, LumeColors.ElevatedBorder, RoundedCornerShape(999.dp))
                    .clickable {
                        val sent = ChargingPromptNotifier.show(
                            context = context,
                            preferOverlay = settings.overlayLaunchEnabled
                        )
                        Toast.makeText(
                            context,
                            if (sent) "Charging prompt sent — tap Activate to test"
                            else "Allow Notifications first",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("Test Charging Notification", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        // CARD 3: UPDATES & BEDSIDE BEHAVIOR
        SettingsCard(title = "UPDATES & KILLSWITCH") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !updateChecking) {
                        scope.launch {
                            updateChecking = true
                            updateStatusText = "Checking GitHub Releases..."
                            val info = ReleaseUpdateChecker.checkLatestRelease(
                                BuildConfig.VERSION_NAME,
                                forceRefresh = true
                            )
                            releaseInfo = info
                            updateChecking = false
                            updateStatusText = when {
                                info == null -> "Offline or rate-limited · Tap to retry"
                                info.isUpdateAvailable -> "Update available: ${info.tagName}"
                                else -> "Up to date (v${BuildConfig.VERSION_NAME})"
                            }
                        }
                    }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "GitHub Releases Update Check",
                        color = LumeColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = updateStatusText,
                        color = LumeColors.TextMuted,
                        fontSize = 12.sp
                    )
                }
                Text(
                    text = if (updateChecking) "..." else "Check",
                    color = accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            HorizontalDivider(color = LumeColors.Divider)
            Column(modifier = Modifier.padding(top = 10.dp)) {
                Text(
                    text = "Unplug Killswitch & 20s Auto-Resume",
                    color = LumeColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Unplugging closes Lume immediately across all modes. Plugging back in under 20 seconds resumes Lume automatically without re-prompting.",
                    color = LumeColors.TextMuted,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(LumeColors.CardSurface)
            .border(1.dp, LumeColors.CardBorder, RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Text(
            text = title,
            color = LumeColors.TextSecondary,
            fontSize = 11.sp,
            letterSpacing = 1.2.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun SegmentedBar(
    labels: List<String>,
    selectedIndex: Int,
    accent: Color,
    onAccent: Color,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF15151C))
            .border(1.dp, Color(0xFF262630), RoundedCornerShape(14.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        labels.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (selected) accent else Color.Transparent)
                    .clickable { onSelect(idx) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (selected) onAccent else Color(0xFFA4A4B2),
                    fontSize = 12.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun OledToggleRow(
    title: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = title, color = LumeColors.TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = LumeColors.onAccentColor(accent),
                checkedTrackColor = accent,
                uncheckedThumbColor = Color(0xFF8C8C9A),
                uncheckedTrackColor = Color(0xFF22222C),
                uncheckedBorderColor = Color(0xFF343440)
            )
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    ready: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clickable { onClick() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = LumeColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, color = LumeColors.TextMuted, fontSize = 12.sp)
        }
        val fg = if (ready) LumeColors.ReadyGreen else LumeColors.SetupAmber
        val bg = if (ready) LumeColors.ReadyGreenBg else LumeColors.SetupAmberBg
        Text(
            text = if (ready) "READY" else "SETUP",
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(bg)
                .border(1.dp, fg, RoundedCornerShape(999.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
