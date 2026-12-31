package com.personal.standby.ui

import android.Manifest
import android.app.AlarmManager
import android.content.ClipData
import android.content.ClipboardManager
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.TextStyle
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
import com.personal.standby.charging.ChargingPromptNotifier
import com.personal.standby.data.ApkDownloadResult
import com.personal.standby.data.ApkUpdateInstaller
import com.personal.standby.data.ReleaseInfo
import com.personal.standby.data.ReleaseUpdateChecker
import com.personal.standby.diagnostics.LumeSurface
import com.personal.standby.diagnostics.SessionEndReason
import com.personal.standby.diagnostics.SessionLogCodec
import com.personal.standby.diagnostics.SessionLogEntry
import com.personal.standby.diagnostics.SessionLogStore
import com.personal.standby.media.MediaControllerBridge
import com.personal.standby.overlay.LumeLaunchRouter
import com.personal.standby.prefs.BeatMode
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import com.personal.standby.prefs.ClockFaceId
import com.personal.standby.prefs.DisplaySleepMode
import com.personal.standby.prefs.SettingsBackupCodec
import com.personal.standby.prefs.StandByPreferences
import com.personal.standby.prefs.StandBySettings
import com.personal.standby.prefs.TimeFormatMode
import com.personal.standby.security.SafeNetworkGuard
import com.personal.standby.ui.components.LumePrimaryPillButton
import com.personal.standby.ui.components.LumeSecondaryPillButton
import com.personal.standby.ui.components.LumeSegmentedTabs
import com.personal.standby.ui.components.LumeStatusBadge
import com.personal.standby.ui.components.lumeSwitchColors
import com.personal.standby.ui.faces.WorldTimeCatalog
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeRadius
import com.personal.standby.ui.theme.LumeSpace
import com.personal.standby.ui.theme.LumeThemes
import com.personal.standby.ui.theme.LumeTouch
import com.personal.standby.widget.LiveClockWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
                        try { startActivity(Intent(Settings.ACTION_DREAM_SETTINGS)) } catch (_: Exception) {}
                    },
                    onOpenNotificationAccess = {
                        try { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } catch (_: Exception) {}
                    },
                    onOpenExactAlarmSettings = {
                        try { startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)) } catch (_: Exception) {}
                    },
                    onOpenOverlayPermission = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                        try { startActivity(intent) } catch (_: Exception) {}
                    },
                    onOpenFullScreenIntentSettings = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                            Uri.parse("package:$packageName")
                        )
                        try {
                            startActivity(intent)
                        } catch (_: Exception) {
                            try {
                                startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                                )
                            } catch (_: Exception) {}
                        }
                    },
                    onOpenBatterySettings = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", packageName, null)
                        }
                        try { startActivity(intent) } catch (_: Exception) {}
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

internal data class PermissionStatus(
    val notifications: Boolean,
    val listener: Boolean,
    val calendar: Boolean,
    val location: Boolean,
    val exactAlarms: Boolean,
    val overlay: Boolean,
    val fullScreenIntent: Boolean,
    val batteryUnrestricted: Boolean
) {
    val totalCount: Int get() = 8
    val readyCount: Int
        get() = listOf(
            notifications,
            listener,
            calendar,
            location,
            exactAlarms,
            overlay,
            fullScreenIntent,
            batteryUnrestricted
        ).count { it }
}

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
    val fsi = LumeLaunchRouter.canUseFullScreenIntent(context)
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val battery = pm.isIgnoringBatteryOptimizations(context.packageName)
    return PermissionStatus(notif, listener, cal, loc, exact, overlay, fsi, battery)
}

@Composable
private fun LumeSettingsScreen(
    prefs: StandByPreferences,
    onLaunchLume: (overlayEnabled: Boolean) -> Unit,
    onOpenDreamSettings: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenFullScreenIntentSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val settings by prefs.settingsFlow.collectAsState(initial = StandBySettings())
    val scope = rememberCoroutineScope()

    val accent = Color(settings.accentColorArgb)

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
    val canInstallPackages = remember(refreshTick) { ApkUpdateInstaller.canInstallPackages(context) }
    var releaseInfo by remember { mutableStateOf<ReleaseInfo?>(null) }
    var updateChecking by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf("Checking GitHub Releases...") }
    var downloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf(0f) }
    var downloadedBytes by remember { mutableStateOf(0L) }
    var downloadTotalBytes by remember { mutableStateOf(-1L) }
    var downloadedApkFile by remember { mutableStateOf<File?>(null) }
    var downloadVerifiedSha256 by remember { mutableStateOf(false) }
    var downloadError by remember { mutableStateOf<String?>(null) }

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
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
                // Ignore if provider does not support persistable permissions
            }
            scope.launch { prefs.setPhotoTreeUri(uri.toString()) }
        }
    }

    val singlePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { refreshTick++ }

    val currentSettings by rememberUpdatedState(settings)
    var backupStatusText by remember { mutableStateOf<String?>(null) }
    var backupStatusIsError by remember { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val snapshot = currentSettings
            scope.launch(Dispatchers.IO) {
                val ok = try {
                    val payload = SettingsBackupCodec.encode(snapshot)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                        out.flush()
                        true
                    } ?: false
                } catch (_: Exception) {
                    false
                }
                withContext(Dispatchers.Main) {
                    if (ok) {
                        backupStatusIsError = false
                        backupStatusText = "Exported settings backup"
                    } else {
                        backupStatusIsError = true
                        backupStatusText = "Could not export backup file"
                    }
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val decoded = try {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                        SafeNetworkGuard.readBoundedBytes(input, SettingsBackupCodec.MAX_BACKUP_BYTES)
                    }
                    if (bytes != null) {
                        SettingsBackupCodec.decode(String(bytes, Charsets.UTF_8))
                    } else {
                        null
                    }
                } catch (_: Exception) {
                    null
                }
                val restored = if (decoded != null) {
                    try {
                        prefs.restoreSettings(decoded)
                        true
                    } catch (_: Exception) {
                        false
                    }
                } else {
                    false
                }
                withContext(Dispatchers.Main) {
                    if (restored && decoded != null) {
                        LiveClockWidgetProvider.syncPrefs(
                            context = context,
                            accentColorArgb = decoded.accentColorArgb,
                            overlayLaunchEnabled = decoded.overlayLaunchEnabled
                        )
                        backupStatusIsError = false
                        backupStatusText = "Restored settings · re-pick Photos folder if used"
                    } else {
                        backupStatusIsError = true
                        backupStatusText = "Invalid backup file"
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumeColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LumeSpace.Xl, vertical = LumeSpace.Lg),
        verticalArrangement = Arrangement.spacedBy(LumeSpace.Lg)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Lume", color = LumeColors.TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text(
                    "OLED horology · 10 dials, widgets, media & alarms",
                    color = LumeColors.TextSecondary,
                    fontSize = 13.sp
                )
            }
            LumeStatusBadge(
                text = "v${BuildConfig.VERSION_NAME}",
                fgColor = LumeColors.TextSecondary,
                bgColor = LumeColors.ElevatedSurface
            )
        }

        // GitHub Release Update Banner (shown when a newer release exists on GitHub)
        releaseInfo?.takeIf { it.isUpdateAvailable }?.let { update ->
            val expectedFile = remember(update.tagName) {
                ApkUpdateInstaller.cachedApkFile(context, update.tagName)
            }
            val readyFile = downloadedApkFile?.takeIf {
                it.absolutePath == expectedFile.absolutePath && it.isFile
            }
            val hasApkUrl = !update.apkDownloadUrl.isNullOrBlank()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(LumeRadius.Card))
                    .background(LumeColors.ElevatedSurface)
                    .border(1.5.dp, accent, RoundedCornerShape(LumeRadius.Card))
                    .padding(LumeSpace.Lg),
                verticalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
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
                        fontSize = 12.5.sp,
                        maxLines = 2
                    )
                }

                if (downloadingUpdate) {
                    val progressFraction = downloadProgress.coerceIn(0f, 1f)
                    val mbDone = downloadedBytes / (1024.0 * 1024.0)
                    val progressLabel = if (downloadTotalBytes > 0L) {
                        val mbTotal = downloadTotalBytes / (1024.0 * 1024.0)
                        val pct = (progressFraction * 100f).toInt()
                        String.format(Locale.US, "Downloading %d%% · %.1f / %.1f MB", pct, mbDone, mbTotal)
                    } else {
                        String.format(Locale.US, "Downloading %.1f MB…", mbDone)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(LumeRadius.Pill))
                            .background(LumeColors.ControlTrack)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction = if (progressFraction > 0.02f) progressFraction else 0.06f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(LumeRadius.Pill))
                                .background(accent)
                        )
                    }
                    Text(
                        text = progressLabel,
                        color = LumeColors.TextSecondary,
                        fontSize = 11.5.sp
                    )
                } else if (readyFile != null) {
                    val readyHint = when {
                        !canInstallPackages && downloadVerifiedSha256 ->
                            "SHA-256 verified · Allow install permission to finish updating"
                        !canInstallPackages ->
                            "Download ready · Allow install permission to finish updating"
                        downloadVerifiedSha256 ->
                            "SHA-256 verified · Ready to install in-place"
                        else ->
                            "Download ready · Tap Install to update in-place"
                    }
                    Text(
                        text = readyHint,
                        color = if (canInstallPackages) LumeColors.ReadyGreen else LumeColors.SetupAmber,
                        fontSize = 11.5.sp
                    )
                }

                downloadError?.let { err ->
                    Text(
                        text = err,
                        color = LumeColors.DangerRed,
                        fontSize = 11.5.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when {
                        downloadingUpdate -> {
                            LumeSecondaryPillButton(
                                text = "Downloading…",
                                textColor = LumeColors.TextSecondary,
                                borderColor = LumeColors.CardBorder,
                                height = LumeTouch.CompactTarget,
                                modifier = Modifier.weight(1f),
                                onClick = {}
                            )
                        }
                        readyFile != null && !canInstallPackages -> {
                            LumePrimaryPillButton(
                                text = "Allow Install",
                                accentColor = accent,
                                height = LumeTouch.CompactTarget,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    ApkUpdateInstaller.openInstallPermissionSettings(context)
                                }
                            )
                        }
                        readyFile != null -> {
                            LumePrimaryPillButton(
                                text = "Install ${update.tagName}",
                                accentColor = accent,
                                height = LumeTouch.CompactTarget,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val launched = ApkUpdateInstaller.launchPackageInstaller(context, readyFile)
                                    if (!launched) {
                                        downloadError = "Could not open installer · tap GitHub to install manually"
                                    }
                                }
                            )
                        }
                        hasApkUrl -> {
                            LumePrimaryPillButton(
                                text = "Download & Install",
                                accentColor = accent,
                                height = LumeTouch.CompactTarget,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    downloadError = null
                                    downloadVerifiedSha256 = false
                                    downloadedBytes = 0L
                                    downloadTotalBytes = -1L
                                    downloadProgress = 0f
                                    downloadingUpdate = true
                                    scope.launch {
                                        val result = ApkUpdateInstaller.downloadReleaseApk(
                                            context = context,
                                            release = update,
                                            onProgress = { done, total ->
                                                scope.launch(Dispatchers.Main) {
                                                    downloadedBytes = done
                                                    downloadTotalBytes = total
                                                    downloadProgress = if (total > 0L) {
                                                        done.toFloat() / total.toFloat()
                                                    } else {
                                                        0f
                                                    }
                                                }
                                            }
                                        )
                                        downloadingUpdate = false
                                        when (result) {
                                            is ApkDownloadResult.Ready -> {
                                                downloadedApkFile = result.apkFile
                                                downloadVerifiedSha256 = !update.expectedSha256.isNullOrBlank()
                                                if (ApkUpdateInstaller.canInstallPackages(context)) {
                                                    val launched = ApkUpdateInstaller.launchPackageInstaller(
                                                        context,
                                                        result.apkFile
                                                    )
                                                    if (!launched) {
                                                        downloadError = "Could not launch package installer"
                                                    }
                                                }
                                            }
                                            is ApkDownloadResult.Error -> {
                                                downloadedApkFile = null
                                                downloadError = result.message
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }

                    LumeSecondaryPillButton(
                        text = if (hasApkUrl) "GitHub" else "Open GitHub Release",
                        height = LumeTouch.CompactTarget,
                        modifier = if (hasApkUrl) Modifier else Modifier.fillMaxWidth(),
                        onClick = {
                            val targetUrl = update.releasePageUrl
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                            } catch (_: Exception) {
                                // Ignore if no browser handler is available
                            }
                        }
                    )
                }
            }
        }

        // Primary CTA
        LumePrimaryPillButton(
            text = if (settings.overlayLaunchEnabled && perms.overlay) "Launch Lume (Overlay)" else "Launch Lume",
            accentColor = accent,
            height = LumeTouch.PrimaryCtaHeight,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onLaunchLume(settings.overlayLaunchEnabled) }
        )

        // CARD 1: DIAL & APPEARANCE
        SettingsCard(title = "DIAL & APPEARANCE") {
            // Direct 10-Face Chip Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
            ) {
                ClockFaceId.entries.forEach { face ->
                    val selected = face == settings.selectedFace
                    Box(
                        modifier = Modifier
                            .heightIn(min = LumeTouch.CompactTarget)
                            .clip(RoundedCornerShape(LumeRadius.Chip))
                            .background(if (selected) LumeColors.SelectedSurface else LumeColors.ElevatedSurface)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) accent else LumeColors.CardBorder,
                                shape = RoundedCornerShape(LumeRadius.Chip)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                scope.launch { prefs.setSelectedFace(face) }
                            }
                            .padding(horizontal = 15.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = face.displayName,
                            color = if (selected) LumeColors.TextPrimary else LumeColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            SectionLabel("CURATED THEMES")
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
            ) {
                items(LumeThemes.Presets, key = { it.id }) { preset ->
                    val presetAccent = Color(preset.accentArgb)
                    val selected = preset.accentArgb == settings.accentColorArgb
                    val onPresetAccent = LumeColors.onAccentColor(presetAccent)
                    Row(
                        modifier = Modifier
                            .height(LumeTouch.CompactTarget)
                            .clip(RoundedCornerShape(LumeRadius.Chip))
                            .background(
                                if (selected) presetAccent else Color(preset.elevatedTintArgb)
                            )
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) presetAccent else LumeColors.CardBorder,
                                shape = RoundedCornerShape(LumeRadius.Chip)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                scope.launch {
                                    prefs.setAccentColor(preset.accentArgb)
                                    LiveClockWidgetProvider.syncPrefs(
                                        context = context,
                                        accentColorArgb = preset.accentArgb,
                                        overlayLaunchEnabled = settings.overlayLaunchEnabled
                                    )
                                }
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(if (selected) onPresetAccent else presetAccent)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) onPresetAccent.copy(alpha = 0.5f) else LumeColors.ElevatedBorder,
                                    shape = CircleShape
                                )
                        )
                        Text(
                            text = preset.displayName,
                            color = if (selected) onPresetAccent else LumeColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            SectionLabel("Accent Color")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LumeColors.AccentSwatches.forEach { (_, argb) ->
                    val selected = argb == settings.accentColorArgb
                    Box(
                        modifier = Modifier
                            .size(LumeTouch.CompactTarget)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                scope.launch {
                                    prefs.setAccentColor(argb)
                                    LiveClockWidgetProvider.syncPrefs(
                                        context = context,
                                        accentColorArgb = argb,
                                        overlayLaunchEnabled = settings.overlayLaunchEnabled
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    if (selected) 3.dp else 1.dp,
                                    if (selected) LumeColors.TextPrimary else LumeColors.ElevatedBorder,
                                    CircleShape
                                )
                        )
                    }
                }
            }

            SectionLabel("Second Hand Movement")
            LumeSegmentedTabs(
                labels = BeatMode.entries.map { it.displayName },
                selectedIndex = settings.beatMode.ordinal,
                accentColor = accent,
                onSelect = { idx -> scope.launch { prefs.setBeatMode(BeatMode.entries[idx]) } },
                modifier = Modifier.fillMaxWidth()
            )

            SectionLabel("Time Format (Digital & World Time)")
            LumeSegmentedTabs(
                labels = TimeFormatMode.entries.map { it.displayName },
                selectedIndex = settings.timeFormatMode.ordinal,
                accentColor = accent,
                onSelect = { idx -> scope.launch { prefs.setTimeFormatMode(TimeFormatMode.entries[idx]) } },
                modifier = Modifier.fillMaxWidth()
            )

            SectionLabel("Weather Temperature Unit")
            LumeSegmentedTabs(
                labels = listOf("Celsius (°C)", "Fahrenheit (°F)"),
                selectedIndex = if (settings.useFahrenheit) 1 else 0,
                accentColor = accent,
                onSelect = { idx -> scope.launch { prefs.setUseFahrenheit(idx == 1) } },
                modifier = Modifier.fillMaxWidth()
            )

            SectionLabel("Default Start Page")
            LumeSegmentedTabs(
                labels = LumeColors.PageLabels,
                selectedIndex = settings.defaultPage,
                accentColor = accent,
                onSelect = { idx -> scope.launch { prefs.setDefaultPage(idx) } },
                modifier = Modifier.fillMaxWidth()
            )

            SectionLabel("World Time Cities (tap to cycle)")
            val worldCities = remember(settings.worldTimeCitiesCsv) {
                WorldTimeCatalog.resolveCities(settings.worldTimeCitiesCsv)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
            ) {
                worldCities.forEachIndexed { idx, city ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(LumeTouch.CompactTarget)
                            .clip(RoundedCornerShape(LumeRadius.Control))
                            .background(LumeColors.ElevatedSurface)
                            .border(1.dp, LumeColors.CardBorder, RoundedCornerShape(LumeRadius.Control))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val nextCsv = WorldTimeCatalog.cycleCityAt(settings.worldTimeCitiesCsv, idx)
                                scope.launch { prefs.setWorldTimeCitiesCsv(nextCsv) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(city.code, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(LumeSpace.Md))
            LumeSecondaryPillButton(
                text = if (settings.photoTreeUri.isBlank()) "Choose Photo Slideshow Folder"
                else "Change Photo Slideshow Folder (Configured)",
                height = LumeTouch.CompactTarget,
                modifier = Modifier.fillMaxWidth(),
                onClick = { folderPicker.launch(null) }
            )
        }

        // CARD 2: BEDSIDE & CHARGING BEHAVIOR
        SettingsCard(title = "BEDSIDE & CHARGING") {
            OledToggleRow("Auto-Launch on Plug-In (When Locked)", settings.autoLaunchWhenLocked, accent) { enabled ->
                scope.launch { prefs.setAutoLaunchWhenLocked(enabled) }
                if (enabled && !perms.overlay && !perms.fullScreenIntent) {
                    Toast.makeText(context, "Grant Appear on Top or Full-Screen Lock Launch", Toast.LENGTH_LONG).show()
                    onOpenFullScreenIntentSettings()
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
            OledToggleRow("Overlay Mode (Skip Screen Time)", settings.overlayLaunchEnabled, accent) { enabled ->
                scope.launch {
                    prefs.setOverlayLaunchEnabled(enabled)
                    LiveClockWidgetProvider.syncPrefs(
                        context = context,
                        accentColorArgb = settings.accentColorArgb,
                        overlayLaunchEnabled = enabled
                    )
                }
                if (enabled && !perms.overlay) {
                    Toast.makeText(context, "Grant 'Appear on top' to enable Overlay Mode", Toast.LENGTH_LONG).show()
                    onOpenOverlayPermission()
                }
            }
            HorizontalDivider(color = LumeColors.Divider, modifier = Modifier.padding(vertical = LumeSpace.Xs))
            OledToggleRow("Smart Stack Auto-Rotate (Widgets)", settings.smartStackEnabled, accent) {
                scope.launch { prefs.setSmartStackEnabled(it) }
            }
            OledToggleRow("Auto-Fade Idle Controls (Widgets)", settings.idleChromeFadeEnabled, accent) {
                scope.launch { prefs.setIdleChromeFadeEnabled(it) }
            }
            OledToggleRow("Media Ambient Glow", settings.ambientAlbumGlowEnabled, accent) {
                scope.launch { prefs.setAmbientAlbumGlowEnabled(it) }
            }
            OledToggleRow("Auto-Fade Bedside HUD (4s)", settings.autoFadeHudEnabled, accent) {
                scope.launch { prefs.setAutoFadeHudEnabled(it) }
            }
            OledToggleRow("Force Landscape in Screen Saver", settings.forceLandscapeDreamEnabled, accent) {
                scope.launch { prefs.setForceLandscapeDreamEnabled(it) }
            }
            OledToggleRow("OLED Burn-In Protection (+/-4px drift)", settings.burnInProtectionEnabled, accent) {
                scope.launch { prefs.setBurnInProtectionEnabled(it) }
            }
            OledToggleRow("Lock-Screen Privacy (Hide Calendar & Photos)", settings.lockScreenPrivacyEnabled, accent) {
                scope.launch { prefs.setLockScreenPrivacyEnabled(it) }
            }
            OledToggleRow("Sunrise Wake-Up Ramp (Pre-Alarm)", settings.sunriseRampEnabled, accent) {
                scope.launch { prefs.setSunriseRampEnabled(it) }
            }
            if (settings.sunriseRampEnabled) {
                Column(modifier = Modifier.padding(top = LumeSpace.Xs)) {
                    Text(
                        text = "Sunrise ramp duration: ${settings.sunriseRampMinutes} min",
                        color = LumeColors.TextSecondary,
                        fontSize = 12.5.sp
                    )
                    Slider(
                        value = settings.sunriseRampMinutes.toFloat(),
                        onValueChange = { scope.launch { prefs.setSunriseRampMinutes(it.roundToInt().coerceIn(5, 15)) } },
                        valueRange = 5f..15f,
                        steps = 9,
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = LumeColors.SwitchUncheckedTrack
                        )
                    )
                }
            }
            OledToggleRow("Auto Night Mode (Crimson Tint)", settings.nightModeEnabled, accent) {
                scope.launch { prefs.setNightModeEnabled(it) }
            }

            if (settings.nightModeEnabled) {
                Column(modifier = Modifier.padding(top = LumeSpace.Xs)) {
                    Text(
                        text = "Night Mode threshold: ${settings.nightModeLuxThreshold.toInt()} lux",
                        color = LumeColors.TextSecondary,
                        fontSize = 12.5.sp
                    )
                    Slider(
                        value = settings.nightModeLuxThreshold,
                        onValueChange = { scope.launch { prefs.setNightModeLuxThreshold(it) } },
                        valueRange = 1f..30f,
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = LumeColors.SwitchUncheckedTrack
                        )
                    )
                }
            }

            HorizontalDivider(color = LumeColors.Divider, modifier = Modifier.padding(vertical = LumeSpace.Xs))
            SectionLabel("Display Sleep (Nudge or Tap to Wake)")
            LumeSegmentedTabs(
                labels = DisplaySleepMode.entries.map { it.displayName },
                selectedIndex = settings.displaySleepMode.ordinal,
                accentColor = accent,
                onSelect = { idx -> scope.launch { prefs.setDisplaySleepMode(DisplaySleepMode.entries[idx]) } },
                modifier = Modifier.fillMaxWidth()
            )
            OledToggleRow("Glanceable Notification Takeover", settings.standByNotificationsEnabled, accent) {
                scope.launch { prefs.setStandByNotificationsEnabled(it) }
            }
            if (settings.standByNotificationsEnabled) {
                OledToggleRow("Preview Notification on Tap Only", settings.notificationTapToReveal, accent) {
                    scope.launch { prefs.setNotificationTapToReveal(it) }
                }
            }
        }

        // CARD 2B: WIDGET CUSTOMIZATION (StandBy Tinted vs Nothing Mono, Home & Bedside)
        SettingsCard(title = "WIDGET CUSTOMIZATION") {
            SectionLabel("Visual Style (StandBy Tinted vs Mono)")
            LumeSegmentedTabs(
                labels = com.personal.standby.prefs.WidgetVisualStyle.entries.map { it.displayName },
                selectedIndex = settings.widgetVisualStyle.ordinal,
                accentColor = accent,
                onSelect = { idx ->
                    val next = com.personal.standby.prefs.WidgetVisualStyle.entries[idx]
                    scope.launch {
                        prefs.setWidgetVisualStyle(next)
                        LiveClockWidgetProvider.syncPrefs(
                            context = context,
                            accentColorArgb = settings.accentColorArgb,
                            overlayLaunchEnabled = settings.overlayLaunchEnabled,
                            widgetMono = next == com.personal.standby.prefs.WidgetVisualStyle.MONO
                        )
                        com.personal.standby.widget.AnalogDialWidgetProvider.refreshAll(context)
                        com.personal.standby.widget.BatteryGaugeWidgetProvider.refreshAll(context)
                        com.personal.standby.widget.QuickDockWidgetProvider.refreshAll(context)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            SectionLabel("Home Widget Background")
            LumeSegmentedTabs(
                labels = com.personal.standby.prefs.HomeWidgetBg.entries.map { it.displayName },
                selectedIndex = settings.homeWidgetBg.ordinal,
                accentColor = accent,
                onSelect = { idx ->
                    val next = com.personal.standby.prefs.HomeWidgetBg.entries[idx]
                    scope.launch {
                        prefs.setHomeWidgetBg(next)
                        LiveClockWidgetProvider.syncPrefs(
                            context = context,
                            accentColorArgb = settings.accentColorArgb,
                            overlayLaunchEnabled = settings.overlayLaunchEnabled,
                            homeWidgetBg = next.name
                        )
                        com.personal.standby.widget.AnalogDialWidgetProvider.refreshAll(context)
                        com.personal.standby.widget.BatteryGaugeWidgetProvider.refreshAll(context)
                        com.personal.standby.widget.QuickDockWidgetProvider.refreshAll(context)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            OledToggleRow("Show Home Widget Labels & Pills", settings.showHomeWidgetLabels, accent) { show ->
                scope.launch {
                    prefs.setShowHomeWidgetLabels(show)
                    LiveClockWidgetProvider.syncPrefs(
                        context = context,
                        accentColorArgb = settings.accentColorArgb,
                        overlayLaunchEnabled = settings.overlayLaunchEnabled,
                        showWidgetLabels = show
                    )
                    com.personal.standby.widget.AnalogDialWidgetProvider.refreshAll(context)
                    com.personal.standby.widget.BatteryGaugeWidgetProvider.refreshAll(context)
                }
            }

            var analogStyle by remember {
                mutableStateOf(com.personal.standby.widget.AnalogDialWidgetProvider.readStyle(context))
            }
            SectionLabel("Analog Home Widget Style")
            LumeSegmentedTabs(
                labels = com.personal.standby.widget.AnalogDialStyle.entries.map { it.label },
                selectedIndex = analogStyle.ordinal,
                accentColor = accent,
                onSelect = { idx ->
                    val next = com.personal.standby.widget.AnalogDialStyle.entries[idx]
                    analogStyle = next
                    com.personal.standby.widget.AnalogDialWidgetProvider.setStyle(context, next)
                },
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(color = LumeColors.Divider, modifier = Modifier.padding(vertical = LumeSpace.Xs))

            SectionLabel("World Clocks Bedside Layout")
            LumeSegmentedTabs(
                labels = com.personal.standby.prefs.WorldClocksLayout.entries.map { it.displayName },
                selectedIndex = settings.worldClocksLayout.ordinal,
                accentColor = accent,
                onSelect = { idx ->
                    scope.launch {
                        prefs.setWorldClocksLayout(com.personal.standby.prefs.WorldClocksLayout.entries[idx])
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            SectionLabel("Default Battery Dial Metric")
            val batMetrics = listOf("PERCENT" to "SOC %", "WATTS" to "Power W", "TEMP" to "Temp °C")
            LumeSegmentedTabs(
                labels = batMetrics.map { it.second },
                selectedIndex = batMetrics.indexOfFirst { it.first == settings.defaultBatteryMetric }.coerceAtLeast(0),
                accentColor = accent,
                onSelect = { idx -> scope.launch { prefs.setDefaultBatteryMetric(batMetrics[idx].first) } },
                modifier = Modifier.fillMaxWidth()
            )

            SectionLabel("Default Weather Dial Metric")
            val wxMetrics = listOf("TEMP" to "Temp", "RAIN" to "Rain %", "UV" to "UV")
            LumeSegmentedTabs(
                labels = wxMetrics.map { it.second },
                selectedIndex = wxMetrics.indexOfFirst { it.first == settings.defaultWeatherMetric }.coerceAtLeast(0),
                accentColor = accent,
                onSelect = { idx -> scope.launch { prefs.setDefaultWeatherMetric(wxMetrics[idx].first) } },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // CARD 3: ACTIVATION & PERMISSIONS (with live readiness summary badge)
        val allReady = perms.readyCount == perms.totalCount
        SettingsCard(
            title = "ACTIVATION & PERMISSIONS",
            trailingBadge = {
                LumeStatusBadge(
                    text = "${perms.readyCount}/${perms.totalCount} READY",
                    fgColor = if (allReady) LumeColors.ReadyGreen else LumeColors.SetupAmber,
                    bgColor = if (allReady) LumeColors.ReadyGreenBg else LumeColors.SetupAmberBg
                )
            }
        ) {
            if (!perms.overlay || !perms.listener) {
                Text(
                    text = "Denied on Android 13–15+? Open App info → ⋮ → Allow restricted settings, then retry.",
                    color = LumeColors.TextMuted,
                    fontSize = 11.5.sp,
                    modifier = Modifier.padding(bottom = LumeSpace.Xs)
                )
            }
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
                title = "Appear on Top (Overlay & Lock Launch)",
                subtitle = "Enables Overlay Mode & instant lock-screen launch",
                ready = perms.overlay,
                onClick = onOpenOverlayPermission
            )
            HorizontalDivider(color = LumeColors.Divider)

            PermissionRow(
                title = "Full-Screen Lock Launch",
                subtitle = "Wakes and opens Lume directly over lock screen",
                ready = perms.fullScreenIntent,
                onClick = onOpenFullScreenIntentSettings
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
                subtitle = "Coarse location & city name for Open-Meteo",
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
                title = "Battery Unrestricted",
                subtitle = "Prevents sleeping the plug-in listener",
                ready = perms.batteryUnrestricted,
                onClick = onOpenBatterySettings
            )
            HorizontalDivider(color = LumeColors.Divider)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(LumeTouch.RowMinHeight)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenDreamSettings()
                    },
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

            Spacer(modifier = Modifier.height(LumeSpace.Sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
            ) {
                LumeSecondaryPillButton(
                    text = "Test Prompt",
                    textColor = accent,
                    height = LumeTouch.CompactTarget,
                    modifier = Modifier.weight(1f),
                    onClick = {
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
                    }
                )
                LumeSecondaryPillButton(
                    text = "Test Lock (5s)",
                    height = LumeTouch.CompactTarget,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        Toast.makeText(
                            context,
                            "Lock your phone now — Lume will wake in 5 seconds",
                            Toast.LENGTH_LONG
                        ).show()
                        scope.launch {
                            delay(5_000L)
                            LumeLaunchRouter.launchOverLockScreen(context.applicationContext)
                        }
                    }
                )
            }
        }

        // CARD 4: UPDATES & KILLSWITCH
        SettingsCard(title = "UPDATES & KILLSWITCH") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = LumeTouch.RowMinHeight)
                    .clickable(enabled = !updateChecking) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                    .padding(vertical = LumeSpace.Sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
            Column(
                modifier = Modifier.padding(top = LumeSpace.Md),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Unplug Killswitch & 20s Auto-Resume",
                    color = LumeColors.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Unplugging closes Lume immediately across all modes. Plugging back in under 20 seconds resumes Lume automatically without re-prompting.",
                    color = LumeColors.TextMuted,
                    fontSize = 12.sp
                )
            }
        }

        // CARD 5: BACKUP & RESTORE
        SettingsCard(title = "BACKUP & RESTORE") {
            Text(
                text = "Device backup is disabled (allowBackup=\"false\") to protect your data. Export a JSON snapshot before reinstalling or switching signing keys.",
                color = LumeColors.TextMuted,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(LumeSpace.Md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
            ) {
                LumeSecondaryPillButton(
                    text = "Export JSON",
                    textColor = accent,
                    height = LumeTouch.CompactTarget,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        exportBackupLauncher.launch("lume-settings-backup.json")
                    }
                )
                LumeSecondaryPillButton(
                    text = "Import JSON",
                    height = LumeTouch.CompactTarget,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        importBackupLauncher.launch(arrayOf("application/json", "text/plain"))
                    }
                )
            }
            backupStatusText?.let { status ->
                Spacer(modifier = Modifier.height(LumeSpace.Sm))
                Text(
                    text = status,
                    color = if (backupStatusIsError) LumeColors.DangerRed else LumeColors.ReadyGreen,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // CARD 6: USAGE & TRIGGER LOG (zero extra permissions)
        UsageAndTriggerLogCard(accent = accent)

        Spacer(modifier = Modifier.height(LumeSpace.Md))
    }
}

@Composable
private fun UsageAndTriggerLogCard(accent: Color) {
    val context = LocalContext.current
    val locale = LocalLocale.current.platformLocale
    val revision by SessionLogStore.revision.collectAsState()
    var showAll by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val entries = remember(context, revision) { SessionLogStore.load(context) }
    val nowMs = remember(revision) { System.currentTimeMillis() }
    val timeZone = remember { TimeZone.getDefault() }
    val totals = remember(entries, nowMs, timeZone) {
        SessionLogCodec.todayTotals(entries, nowMs, timeZone)
    }
    val rowTimeFormat = remember(locale, timeZone) {
        SimpleDateFormat("EEE HH:mm", locale).apply { this.timeZone = timeZone }
    }
    val exportUsageLogLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val ok = try {
                    val payload = SessionLogCodec.encodeReportJson(
                        entries = SessionLogStore.load(context),
                        nowEpochMs = System.currentTimeMillis(),
                        appVersion = BuildConfig.VERSION_NAME,
                        timeZone = timeZone
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                        out.flush()
                        true
                    } ?: false
                } catch (_: Exception) {
                    false
                }
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        context,
                        if (ok) "Exported usage log JSON" else "Could not export usage log",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    SettingsCard(title = "USAGE & TRIGGER LOG") {
        Text(
            text = "Recorded locally with zero extra permissions. Only Activity sessions count toward Android Digital Wellbeing screen time.",
            color = LumeColors.TextMuted,
            fontSize = 12.sp
        )
        Spacer(modifier = Modifier.height(LumeSpace.Md))

        // Today's per-surface summary (matches Digital Wellbeing midnight reset)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
        ) {
            SurfaceTotalTile(
                label = "ACTIVITY",
                value = SessionLogCodec.formatDuration(totals.activityMs),
                valueColor = if (totals.activityMs > 0L) LumeColors.SetupAmber else LumeColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            SurfaceTotalTile(
                label = "OVERLAY",
                value = SessionLogCodec.formatDuration(totals.overlayMs),
                valueColor = if (totals.overlayMs > 0L) LumeColors.ReadyGreen else LumeColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            SurfaceTotalTile(
                label = "SAVER",
                value = SessionLogCodec.formatDuration(totals.screenSaverMs),
                valueColor = if (totals.screenSaverMs > 0L) LumeColors.ReadyGreen else LumeColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(LumeSpace.Md))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
        ) {
            LumeSecondaryPillButton(
                text = "Export JSON",
                textColor = accent,
                height = LumeTouch.CompactTarget,
                modifier = Modifier.weight(1f),
                onClick = {
                    exportUsageLogLauncher.launch("lume-usage-log.json")
                }
            )
            LumeSecondaryPillButton(
                text = "Copy Log",
                height = LumeTouch.CompactTarget,
                modifier = Modifier.weight(1f),
                onClick = {
                    try {
                        val text = SessionLogCodec.formatPlainText(
                            entries = entries,
                            nowEpochMs = System.currentTimeMillis(),
                            timeZone = timeZone,
                            locale = locale
                        )
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Lume Usage Log", text))
                        Toast.makeText(context, "Copied ${entries.size} log entries", Toast.LENGTH_SHORT).show()
                    } catch (_: Exception) {
                        Toast.makeText(context, "Could not copy log", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
        Spacer(modifier = Modifier.height(LumeSpace.Sm))
        LumeSecondaryPillButton(
            text = "Clear Log",
            textColor = if (entries.isNotEmpty()) LumeColors.DangerRed else LumeColors.TextMuted,
            height = LumeTouch.CompactTarget,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (entries.isNotEmpty()) {
                    SessionLogStore.clear(context)
                    showAll = false
                    Toast.makeText(context, "Usage log cleared", Toast.LENGTH_SHORT).show()
                }
            }
        )

        Spacer(modifier = Modifier.height(LumeSpace.Md))

        if (entries.isEmpty()) {
            Text(
                text = "No sessions recorded yet. Launches from charging, widget, Quick Settings, or Screen Saver will appear here.",
                color = LumeColors.TextMuted,
                fontSize = 12.sp
            )
        } else {
            val visible = if (showAll) entries else entries.take(8)
            Column(verticalArrangement = Arrangement.spacedBy(LumeSpace.Sm)) {
                visible.forEach { entry ->
                    SessionLogRow(
                        entry = entry,
                        nowMs = nowMs,
                        startText = rowTimeFormat.format(Date(entry.startEpochMs))
                    )
                }
            }
            if (entries.size > 8) {
                Spacer(modifier = Modifier.height(LumeSpace.Sm))
                LumeSecondaryPillButton(
                    text = if (showAll) "Show recent 8" else "Show all (${entries.size})",
                    height = LumeTouch.CompactTarget,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { showAll = !showAll }
                )
            }
        }
    }
}

@Composable
private fun SurfaceTotalTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(LumeRadius.Chip)
    Column(
        modifier = modifier
            .clip(shape)
            .background(LumeColors.ElevatedSurface)
            .border(1.dp, LumeColors.CardBorder, shape)
            .padding(horizontal = LumeSpace.Sm, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            color = LumeColors.TextMuted,
            fontSize = 10.sp,
            letterSpacing = 0.8.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1
        )
    }
}

@Composable
private fun SessionLogRow(
    entry: SessionLogEntry,
    nowMs: Long,
    startText: String
) {
    val badgeFg = if (entry.surface == LumeSurface.ACTIVITY) LumeColors.SetupAmber else LumeColors.ReadyGreen
    val badgeBg = if (entry.surface == LumeSurface.ACTIVITY) LumeColors.SetupAmberBg else LumeColors.ReadyGreenBg
    val durationLabel = if (entry.endEpochMs == null) {
        "${SessionLogCodec.formatDuration(entry.durationMs(nowMs))} · Active"
    } else {
        "${SessionLogCodec.formatDuration(entry.durationMs(nowMs))} · ${entry.endReason.label}"
    }
    val lockLabel = if (entry.lockedAtStart) "Locked" else "Unlocked"
    val overlayLabel = if (entry.overlayEnabled) "Overlay ON" else "Overlay OFF"
    val drawLabel = if (entry.canDrawOverlays) "Draw OK" else "Draw NO"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LumeRadius.Control))
            .background(LumeColors.Background)
            .border(1.dp, LumeColors.Divider, RoundedCornerShape(LumeRadius.Control))
            .padding(horizontal = LumeSpace.Md, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LumeStatusBadge(
                text = entry.surface.label.uppercase(LocalLocale.current.platformLocale),
                fgColor = badgeFg,
                bgColor = badgeBg
            )
            Text(
                text = "$startText · $durationLabel",
                color = LumeColors.TextSecondary,
                fontSize = 11.5.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1
            )
        }
        Text(
            text = entry.trigger.label,
            color = LumeColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Text(
            text = buildString {
                append("$lockLabel · ${entry.pluggedLabel} · $overlayLabel · $drawLabel")
                if (entry.versionName.isNotBlank()) append(" · v${entry.versionName}")
            },
            color = LumeColors.TextMuted,
            fontSize = 11.5.sp,
            maxLines = 2
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Spacer(modifier = Modifier.height(14.dp))
    Text(text = text, color = LumeColors.TextSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
    Spacer(modifier = Modifier.height(LumeSpace.Sm))
}

@Composable
private fun SettingsCard(
    title: String,
    trailingBadge: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LumeRadius.Card))
            .background(LumeColors.CardSurface)
            .border(1.dp, LumeColors.CardBorder, RoundedCornerShape(LumeRadius.Card))
            .padding(LumeSpace.Lg)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = LumeColors.TextSecondary,
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.Bold
            )
            trailingBadge?.invoke()
        }
        Spacer(modifier = Modifier.height(LumeSpace.Md))
        content()
    }
}

@Composable
private fun OledToggleRow(
    title: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = LumeTouch.MinTarget)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = LumeColors.TextPrimary,
            fontSize = 14.sp,
            modifier = Modifier
                .weight(1f)
                .padding(end = LumeSpace.Sm)
        )
        Switch(
            checked = checked,
            onCheckedChange = { next ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(next)
            },
            colors = lumeSwitchColors(accent)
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
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = LumeSpace.Sm),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = title, color = LumeColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, color = LumeColors.TextMuted, fontSize = 12.sp)
        }
        LumeStatusBadge(
            text = if (ready) "READY" else "SETUP",
            fgColor = if (ready) LumeColors.ReadyGreen else LumeColors.SetupAmber,
            bgColor = if (ready) LumeColors.ReadyGreenBg else LumeColors.SetupAmberBg
        )
    }
}
