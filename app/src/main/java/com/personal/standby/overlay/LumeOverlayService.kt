package com.personal.standby.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.personal.standby.BuildConfig
import com.personal.standby.R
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
import com.personal.standby.diagnostics.SessionTrigger
import com.personal.standby.dream.DreamComposeLifecycleOwner
import com.personal.standby.media.MediaControllerBridge
import com.personal.standby.prefs.StandByPreferences
import com.personal.standby.prefs.StandBySettings
import com.personal.standby.security.KeyguardMonitor
import com.personal.standby.ui.StandByRootScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Displays StandByRootScreen inside a TYPE_APPLICATION_OVERLAY WindowManager window so
 * launching Lume from the instant charging prompt or 1x1 widget avoids foreground Activity
 * Screen Time tracking in Digital Wellbeing.
 */
class LumeOverlayService : Service() {

    companion object {
        const val ACTION_STOP = "com.personal.standby.ACTION_OVERLAY_STOP"
        const val EXTRA_FROM_CHARGING = "extra_from_charging"
        private const val CHANNEL_ID = "lume_overlay_active_v1"
        private const val NOTIF_ID = 1042

        @Volatile
        var isRunning: Boolean = false
            private set
    }

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: StandByPreferences
    private lateinit var batteryMonitor: BatteryMonitor
    private lateinit var lightMonitor: AmbientLightMonitor
    private lateinit var mediaBridge: MediaControllerBridge
    private lateinit var weatherRepo: WeatherRepository
    private lateinit var calendarRepo: CalendarRepository
    private lateinit var keyguardMonitor: KeyguardMonitor

    private var lifecycleOwner: DreamComposeLifecycleOwner? = null
    private var overlayView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var receiverRegistered = false
    private var wasPlugged = false
    private var activeSessionId = -1L
    private var pendingEndReason = SessionEndReason.SYSTEM_STOP

    private fun closeSessionLog(reason: SessionEndReason) {
        val id = activeSessionId
        if (id > 0L) {
            activeSessionId = -1L
            SessionLogStore.endSession(applicationContext, id, reason)
        }
    }

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val telemetry = batteryMonitor.refresh(intent)
                    if (telemetry.pluggedType != 0) {
                        wasPlugged = true
                    } else if (UnplugKillswitchPolicy.shouldKillOnBatteryUpdate(wasPlugged, telemetry.pluggedType)) {
                        pendingEndReason = SessionEndReason.UNPLUG_KILLSWITCH
                        closeSessionLog(SessionEndReason.UNPLUG_KILLSWITCH)
                        UnplugReconnectStore.recordUnplugKill(applicationContext)
                        stopSelf()
                    }
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    pendingEndReason = SessionEndReason.UNPLUG_KILLSWITCH
                    closeSessionLog(SessionEndReason.UNPLUG_KILLSWITCH)
                    UnplugReconnectStore.recordUnplugKill(applicationContext)
                    stopSelf()
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            pendingEndReason = SessionEndReason.USER_EXIT
            closeSessionLog(SessionEndReason.USER_EXIT)
            stopSelf()
            return START_NOT_STICKY
        }

        // Always enter foreground immediately to satisfy Android 14/15 FGS timeout rules
        ensureChannel()
        startForeground(
            NOTIF_ID,
            buildActiveNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )
        ChargingPromptNotifier.cancel(applicationContext)

        if (!Settings.canDrawOverlays(this)) {
            pendingEndReason = SessionEndReason.OVERLAY_DENIED
            closeSessionLog(SessionEndReason.OVERLAY_DENIED)
            stopSelf()
            return START_NOT_STICKY
        }

        if (overlayView != null) {
            return START_NOT_STICKY
        }

        val trigger = SessionLogCodec.resolveTriggerFromExtras(
            explicitSource = intent?.getStringExtra(LumeLaunchRouter.EXTRA_TRIGGER_SOURCE),
            lockScreenLaunch = false,
            autoResumed = false,
            fromChargingPrompt = intent?.getBooleanExtra(EXTRA_FROM_CHARGING, false) == true
        )
        attachOverlayWindow(trigger)
        return START_NOT_STICKY
    }

    private fun attachOverlayWindow(trigger: SessionTrigger) {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefs = StandByPreferences(applicationContext)
        val initialSettings = runBlocking {
            runCatching { prefs.settingsFlow.first() }.getOrDefault(StandBySettings())
        }
        batteryMonitor = BatteryMonitor(applicationContext)
        val initialTelemetry = batteryMonitor.refresh()
        wasPlugged = initialTelemetry.pluggedType != 0
        lightMonitor = AmbientLightMonitor(applicationContext).apply {
            updateThreshold(initialSettings.nightModeLuxThreshold)
        }
        mediaBridge = MediaControllerBridge(applicationContext)
        weatherRepo = WeatherRepository(applicationContext, prefs)
        calendarRepo = CalendarRepository(applicationContext)
        keyguardMonitor = KeyguardMonitor(applicationContext)

        val owner = DreamComposeLifecycleOwner().also { it.onCreate() }
        lifecycleOwner = owner

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE
        ).apply {
            gravity = Gravity.CENTER
            screenOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        layoutParams = params

        val composeView = ComposeView(this).apply {
            isFocusableInTouchMode = true
            setOnKeyListener { _, keyCode, event ->
                if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    stopSelf()
                    true
                } else {
                    false
                }
            }
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            owner.attachToDecorView(this)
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
                    val target = when {
                        telemetry.isOverheating -> 0.06f
                        nightModeActive -> 0.04f
                        else -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    }
                    updateOverlayBrightness(target)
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
                        stopSelf()
                    }
                )
            }
        }

        val added = runCatching {
            windowManager.addView(composeView, params)
            true
        }.getOrDefault(false)

        if (!added) {
            pendingEndReason = SessionEndReason.OVERLAY_DENIED
            owner.onDestroy()
            lifecycleOwner = null
            stopSelf()
            return
        }

        overlayView = composeView
        isRunning = true
        pendingEndReason = SessionEndReason.SYSTEM_STOP
        activeSessionId = SessionLogStore.startSession(
            context = applicationContext,
            surface = LumeSurface.OVERLAY,
            trigger = trigger,
            lockedAtStart = LumeLaunchRouter.isDeviceLocked(applicationContext),
            overlayEnabled = initialSettings.overlayLaunchEnabled,
            canDrawOverlays = LumeLaunchRouter.canDrawOverlays(applicationContext),
            pluggedType = initialTelemetry.pluggedType,
            versionName = BuildConfig.VERSION_NAME
        )
        composeView.post {
            composeView.requestFocus()
            try {
                composeView.windowInsetsController?.let { ctrl ->
                    ctrl.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                    ctrl.systemBarsBehavior =
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                }
            } catch (_: Exception) {}
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        ContextCompat.registerReceiver(
            this,
            powerReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true

        owner.onStart()
        keyguardMonitor.start()
        lightMonitor.start()
        mediaBridge.start()
    }

    private fun updateOverlayBrightness(level: Float) {
        val view = overlayView ?: return
        val lp = layoutParams ?: return
        if (lp.screenBrightness != level) {
            lp.screenBrightness = level
            try { windowManager.updateViewLayout(view, lp) } catch (_: Exception) {}
        }
    }

    override fun onDestroy() {
        isRunning = false
        closeSessionLog(pendingEndReason)
        if (receiverRegistered) {
            try { unregisterReceiver(powerReceiver) } catch (_: Exception) {}
            receiverRegistered = false
        }
        if (::keyguardMonitor.isInitialized) keyguardMonitor.stop()
        if (::lightMonitor.isInitialized) lightMonitor.stop()
        if (::mediaBridge.isInitialized) mediaBridge.stop()

        overlayView?.let { view ->
            try { windowManager.removeViewImmediate(view) } catch (_: Exception) {}
        }
        overlayView = null
        layoutParams = null

        lifecycleOwner?.onStop()
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Lume Overlay Active",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setSound(null, null)
            enableVibration(false)
            description = "Active while Lume bedside overlay window is displayed"
        }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(channel)
    }

    private fun buildActiveNotification(): Notification {
        val stopIntent = Intent(this, LumeOverlayService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            21,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_lume_mono)
            .setContentTitle("Lume bedside overlay active")
            .setContentText("Double-tap Lume or tap Close to exit")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Close Lume", stopPending)
            .build()
    }
}
