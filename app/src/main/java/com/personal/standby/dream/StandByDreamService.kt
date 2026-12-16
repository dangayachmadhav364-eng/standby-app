package com.personal.standby.dream

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.service.dreams.DreamService
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.IntOffset
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.personal.standby.prefs.StandByPreferences
import com.personal.standby.prefs.StandBySettings
import com.personal.standby.ui.faces.ClassicAnalogFace
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class StandByDreamService : DreamService() {

    private lateinit var prefs: StandByPreferences
    private var lifecycleOwner: DreamComposeLifecycleOwner? = null
    private var receiverRegistered = false
    private var currentSettings = StandBySettings()

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_POWER_DISCONNECTED -> finish()
                Intent.ACTION_BATTERY_CHANGED -> {
                    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                    if (!isAllowedForPluggedType(plugged, currentSettings)) {
                        finish()
                    }
                }
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        prefs = StandByPreferences(applicationContext)
        currentSettings = runBlocking { prefs.settingsFlow.first() }

        val initialBattery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val plugged = initialBattery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        if (!isAllowedForPluggedType(plugged, currentSettings)) {
            finish()
            return
        }

        isInteractive = true
        isFullscreen = true
        isScreenBright = true

        window?.let { win ->
            WindowCompat.setDecorFitsSystemWindows(win, false)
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

                // Burn-in pixel shift: gentle 8-point orbit every 60 seconds
                var shiftIndex by remember { mutableIntStateOf(0) }
                LaunchedEffect(Unit) {
                    while (true) {
                        delay(60_000L)
                        shiftIndex = (shiftIndex + 1) % 8
                    }
                }
                val shiftOffsets = remember {
                    listOf(
                        IntOffset(0, 0),
                        IntOffset(6, 4),
                        IntOffset(8, -4),
                        IntOffset(0, -8),
                        IntOffset(-6, -4),
                        IntOffset(-8, 4),
                        IntOffset(-4, 8),
                        IntOffset(4, 6)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.offset { shiftOffsets[shiftIndex] }) {
                        ClassicAnalogFace(
                            accentColor = Color(settings.accentColorArgb),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        setContentView(composeView)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        lifecycleOwner?.onStart()
    }

    override fun onDreamingStopped() {
        super.onDreamingStopped()
        lifecycleOwner?.onStop()
    }

    override fun onDetachedFromWindow() {
        if (receiverRegistered) {
            unregisterReceiver(powerReceiver)
            receiverRegistered = false
        }
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        super.onDetachedFromWindow()
    }

    private fun isAllowedForPluggedType(plugged: Int, settings: StandBySettings): Boolean {
        val isWired = (plugged and BatteryManager.BATTERY_PLUGGED_AC) != 0 ||
            (plugged and BatteryManager.BATTERY_PLUGGED_USB) != 0 ||
            (plugged and BatteryManager.BATTERY_PLUGGED_DOCK) != 0
        val isWireless = (plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0
        return (isWired && settings.allowWired) || (isWireless && settings.allowWireless)
    }
}
