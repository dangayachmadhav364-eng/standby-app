package com.personal.standby.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.personal.standby.BuildConfig
import com.personal.standby.charging.ChargingPromptNotifier
import com.personal.standby.charging.UnplugKillswitchPolicy
import com.personal.standby.charging.UnplugReconnectStore
import com.personal.standby.data.AmbientLightMonitor
import com.personal.standby.data.BatteryMonitor
import com.personal.standby.data.CalendarRepository
import com.personal.standby.data.WeatherRepository
import com.personal.standby.diagnostics.LumeSurface
import com.personal.standby.diagnostics.SessionEndReason
import com.personal.standby.diagnostics.SessionLogCodec
import com.personal.standby.diagnostics.SessionLogStore
import com.personal.standby.media.MediaControllerBridge
import com.personal.standby.overlay.LumeLaunchRouter
import com.personal.standby.prefs.StandByPreferences
import com.personal.standby.prefs.StandBySettings
import com.personal.standby.security.KeyguardMonitor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Standalone lock-screen-ready landscape Lume experience launched from
 * the instant charging prompt, 1x1 live widget, or Settings CTA.
 * Shares StandByRootScreen identically with StandByDreamService.
 */
class LumeActivity : ComponentActivity() {

    private lateinit var prefs: StandByPreferences
    private lateinit var batteryMonitor: BatteryMonitor
    private lateinit var lightMonitor: AmbientLightMonitor
    private lateinit var mediaBridge: MediaControllerBridge
    private lateinit var weatherRepo: WeatherRepository
    private lateinit var calendarRepo: CalendarRepository
    private lateinit var keyguardMonitor: KeyguardMonitor
    private var receiverRegistered = false
    private var wasPlugged = false
    private var activeSessionId = -1L
    private var pendingEndReason = SessionEndReason.SYSTEM_STOP

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_POWER_DISCONNECTED -> {
                    killOnUnplug()
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    val telemetry = batteryMonitor.refresh(intent)
                    if (telemetry.pluggedType != 0) {
                        wasPlugged = true
                    } else if (UnplugKillswitchPolicy.shouldKillOnBatteryUpdate(wasPlugged, telemetry.pluggedType)) {
                        killOnUnplug()
                    }
                }
            }
        }
    }

    private fun killOnUnplug() {
        pendingEndReason = SessionEndReason.UNPLUG_KILLSWITCH
        closeSessionLog(SessionEndReason.UNPLUG_KILLSWITCH)
        UnplugReconnectStore.recordUnplugKill(applicationContext)
        finishAndRemoveTask()
    }

    private fun closeSessionLog(reason: SessionEndReason) {
        val id = activeSessionId
        if (id > 0L) {
            activeSessionId = -1L
            SessionLogStore.endSession(applicationContext, id, reason)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        ChargingPromptNotifier.cancel(this)
        hideSystemBars()

        prefs = StandByPreferences(applicationContext)
        val initialSettings = runBlocking { runCatching { prefs.settingsFlow.first() }.getOrDefault(StandBySettings()) }
        batteryMonitor = BatteryMonitor(applicationContext)
        val initialTelemetry = batteryMonitor.refresh()
        wasPlugged = initialTelemetry.pluggedType != 0
        lightMonitor = AmbientLightMonitor(applicationContext)
        mediaBridge = MediaControllerBridge(applicationContext)
        weatherRepo = WeatherRepository(applicationContext, prefs)
        calendarRepo = CalendarRepository(applicationContext)
        keyguardMonitor = KeyguardMonitor(applicationContext)

        val trigger = SessionLogCodec.resolveTriggerFromExtras(
            explicitSource = intent?.getStringExtra(LumeLaunchRouter.EXTRA_TRIGGER_SOURCE),
            lockScreenLaunch = intent?.getBooleanExtra("lock_screen_launch", false) == true,
            autoResumed = intent?.getBooleanExtra("auto_resumed", false) == true,
            fromChargingPrompt = intent?.getBooleanExtra("from_charging_prompt", false) == true
        )
        pendingEndReason = SessionEndReason.SYSTEM_STOP
        val restoredSessionId = savedInstanceState?.getLong(KEY_ACTIVE_SESSION_ID, -1L) ?: -1L
        activeSessionId = if (restoredSessionId > 0L) {
            restoredSessionId
        } else {
            SessionLogStore.startSession(
                context = applicationContext,
                surface = LumeSurface.ACTIVITY,
                trigger = trigger,
                lockedAtStart = LumeLaunchRouter.isDeviceLocked(applicationContext),
                overlayEnabled = initialSettings.overlayLaunchEnabled,
                canDrawOverlays = LumeLaunchRouter.canDrawOverlays(applicationContext),
                pluggedType = initialTelemetry.pluggedType,
                versionName = BuildConfig.VERSION_NAME
            )
        }

        setContent {
            val settings by prefs.settingsFlow.collectAsState(initial = initialSettings)
            val telemetry by batteryMonitor.telemetry.collectAsState()
            val isDark by lightMonitor.isDark.collectAsState()
            val nowPlaying by mediaBridge.state.collectAsState()
            val isDeviceLocked by keyguardMonitor.isLocked.collectAsState()

            val nightModeActive = settings.nightModeEnabled && isDark

            LaunchedEffect(settings.nightModeLuxThreshold) {
                lightMonitor.updateThreshold(settings.nightModeLuxThreshold)
            }

            LaunchedEffect(nightModeActive, telemetry.isOverheating) {
                val lp = window.attributes
                val target = when {
                    telemetry.isOverheating -> 0.06f
                    nightModeActive -> 0.04f
                    else -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
                if (lp.screenBrightness != target) {
                    lp.screenBrightness = target
                    window.attributes = lp
                }
            }

            StandByRootScreen(
                context = applicationContext,
                prefs = prefs,
                settings = settings,
                telemetry = telemetry,
                nowPlaying = nowPlaying,
                mediaBridge = mediaBridge,
                weatherRepo = weatherRepo,
                calendarRepo = calendarRepo,
                nightModeActive = nightModeActive,
                isDeviceLocked = isDeviceLocked,
                onExit = {
                    pendingEndReason = SessionEndReason.USER_EXIT
                    closeSessionLog(SessionEndReason.USER_EXIT)
                    finish()
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ChargingPromptNotifier.cancel(this)
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        val currentTelemetry = batteryMonitor.refresh()
        if (currentTelemetry.pluggedType != 0) {
            wasPlugged = true
        } else if (UnplugKillswitchPolicy.shouldKillOnBatteryUpdate(wasPlugged, currentTelemetry.pluggedType)) {
            killOnUnplug()
            return
        }
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
            }
            ContextCompat.registerReceiver(
                this,
                batteryReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
        keyguardMonitor.start()
        lightMonitor.start()
        mediaBridge.start()
    }

    override fun onPause() {
        super.onPause()
        if (receiverRegistered) {
            try { unregisterReceiver(batteryReceiver) } catch (_: Exception) {}
            receiverRegistered = false
        }
        keyguardMonitor.stop()
        lightMonitor.stop()
        mediaBridge.stop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (activeSessionId > 0L) {
            outState.putLong(KEY_ACTIVE_SESSION_ID, activeSessionId)
        }
    }

    override fun onDestroy() {
        if (!isChangingConfigurations) {
            closeSessionLog(pendingEndReason)
        }
        super.onDestroy()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private companion object {
        const val KEY_ACTIVE_SESSION_ID = "active_session_id"
    }
}
