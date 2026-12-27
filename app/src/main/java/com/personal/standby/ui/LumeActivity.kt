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
import com.personal.standby.charging.ChargingPromptNotifier
import com.personal.standby.charging.UnplugKillswitchPolicy
import com.personal.standby.charging.UnplugReconnectStore
import com.personal.standby.data.AmbientLightMonitor
import com.personal.standby.data.BatteryMonitor
import com.personal.standby.data.CalendarRepository
import com.personal.standby.data.WeatherRepository
import com.personal.standby.media.MediaControllerBridge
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
        UnplugReconnectStore.recordUnplugKill(applicationContext)
        finishAndRemoveTask()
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
        wasPlugged = batteryMonitor.refresh().pluggedType != 0
        lightMonitor = AmbientLightMonitor(applicationContext)
        mediaBridge = MediaControllerBridge(applicationContext)
        weatherRepo = WeatherRepository(applicationContext, prefs)
        calendarRepo = CalendarRepository(applicationContext)
        keyguardMonitor = KeyguardMonitor(applicationContext)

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
                onExit = { finish() }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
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
}
