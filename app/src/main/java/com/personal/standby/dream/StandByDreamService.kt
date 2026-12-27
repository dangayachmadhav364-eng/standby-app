package com.personal.standby.dream

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.service.dreams.DreamService
import android.view.WindowManager
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.personal.standby.charging.ChargingPromptNotifier
import com.personal.standby.charging.UnplugReconnectStore
import com.personal.standby.data.AmbientLightMonitor
import com.personal.standby.data.BatteryMonitor
import com.personal.standby.data.CalendarRepository
import com.personal.standby.data.WeatherRepository
import com.personal.standby.media.MediaControllerBridge
import com.personal.standby.prefs.StandByPreferences
import com.personal.standby.prefs.StandBySettings
import com.personal.standby.security.KeyguardMonitor
import com.personal.standby.ui.StandByRootScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class StandByDreamService : DreamService() {

    private lateinit var prefs: StandByPreferences
    private lateinit var batteryMonitor: BatteryMonitor
    private lateinit var lightMonitor: AmbientLightMonitor
    private lateinit var mediaBridge: MediaControllerBridge
    private lateinit var weatherRepo: WeatherRepository
    private lateinit var calendarRepo: CalendarRepository
    private lateinit var keyguardMonitor: KeyguardMonitor

    private var lifecycleOwner: DreamComposeLifecycleOwner? = null
    private var receiverRegistered = false
    private var currentSettings = StandBySettings()

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_POWER_DISCONNECTED -> {
                    UnplugReconnectStore.recordUnplugKill(applicationContext)
                    finish()
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    val telemetry = batteryMonitor.refresh(intent)
                    if (!isAllowedForPluggedType(telemetry.pluggedType, currentSettings)) {
                        if (telemetry.pluggedType == 0) {
                            UnplugReconnectStore.recordUnplugKill(applicationContext)
                        }
                        finish()
                    }
                }
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        ChargingPromptNotifier.cancel(applicationContext)
        prefs = StandByPreferences(applicationContext)
        currentSettings = try {
            runBlocking { prefs.settingsFlow.first() }
        } catch (_: Exception) {
            StandBySettings()
        }
        batteryMonitor = BatteryMonitor(applicationContext)

        val initialTelemetry = batteryMonitor.refresh()
        if (!isAllowedForPluggedType(initialTelemetry.pluggedType, currentSettings)) {
            finish()
            return
        }

        lightMonitor = AmbientLightMonitor(applicationContext).apply {
            updateThreshold(currentSettings.nightModeLuxThreshold)
        }
        mediaBridge = MediaControllerBridge(applicationContext)
        weatherRepo = WeatherRepository(applicationContext, prefs)
        calendarRepo = CalendarRepository(applicationContext)
        keyguardMonitor = KeyguardMonitor(applicationContext)

        // Stage 1 fix: keep screen dim/dream-managed rather than forced bright
        isInteractive = true
        isFullscreen = true
        isScreenBright = false

        window?.let { win ->
            WindowCompat.setDecorFitsSystemWindows(win, false)
            win.attributes = win.attributes.apply {
                layoutInDisplayCutoutMode =
                    android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
            WindowInsetsControllerCompat(win, win.decorView).apply {
                hide(WindowInsetsCompat.Type.systemBars())
                systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }

            val owner = DreamComposeLifecycleOwner().also {
                it.attachToDecorView(win.decorView)
                it.onCreate()
            }
            lifecycleOwner = owner
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        registerReceiver(powerReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        receiverRegistered = true

        val composeView = ComposeView(this).apply {
            setContent {
                val settings by prefs.settingsFlow.collectAsState(initial = currentSettings)
                currentSettings = settings
                val telemetry by batteryMonitor.telemetry.collectAsState()
                val isDark by lightMonitor.isDark.collectAsState()
                val nowPlaying by mediaBridge.state.collectAsState()
                val isDeviceLocked by keyguardMonitor.isLocked.collectAsState()

                val nightModeActive = settings.nightModeEnabled && isDark

                LaunchedEffect(settings.nightModeLuxThreshold) {
                    lightMonitor.updateThreshold(settings.nightModeLuxThreshold)
                }

                // Dynamic window dimming for Night Mode or Overheat Guard (> 40 C)
                LaunchedEffect(nightModeActive, telemetry.isOverheating) {
                    applyWindowBrightness(
                        when {
                            telemetry.isOverheating -> 0.06f
                            nightModeActive -> 0.04f
                            else -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                        }
                    )
                }

                LandscapeDreamWrapper(forceLandscape = settings.forceLandscapeDreamEnabled) {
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
        }

        setContentView(composeView)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        lifecycleOwner?.onStart()
        if (::keyguardMonitor.isInitialized) keyguardMonitor.start()
        if (::lightMonitor.isInitialized) lightMonitor.start()
        if (::mediaBridge.isInitialized) mediaBridge.start()
    }

    override fun onDreamingStopped() {
        if (::keyguardMonitor.isInitialized) keyguardMonitor.stop()
        if (::lightMonitor.isInitialized) lightMonitor.stop()
        if (::mediaBridge.isInitialized) mediaBridge.stop()
        lifecycleOwner?.onStop()
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        if (receiverRegistered) {
            unregisterReceiver(powerReceiver)
            receiverRegistered = false
        }
        if (::keyguardMonitor.isInitialized) keyguardMonitor.stop()
        if (::lightMonitor.isInitialized) lightMonitor.stop()
        if (::mediaBridge.isInitialized) mediaBridge.stop()
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        super.onDetachedFromWindow()
    }

    private fun applyWindowBrightness(level: Float) {
        window?.let { win ->
            val lp = win.attributes
            if (lp.screenBrightness != level) {
                lp.screenBrightness = level
                win.attributes = lp
            }
        }
    }

    private fun isAllowedForPluggedType(plugged: Int, settings: StandBySettings): Boolean {
        val isWired = (plugged and BatteryManager.BATTERY_PLUGGED_AC) != 0 ||
            (plugged and BatteryManager.BATTERY_PLUGGED_USB) != 0 ||
            (plugged and BatteryManager.BATTERY_PLUGGED_DOCK) != 0
        val isWireless = (plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0
        return (isWired && settings.allowWired) || (isWireless && settings.allowWireless)
    }
}
