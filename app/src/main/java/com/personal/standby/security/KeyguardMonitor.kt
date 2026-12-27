package com.personal.standby.security

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Observes live device lock state so Lume can redact sensitive Calendar titles,
 * hide personal Photos, and gate voice assistants while the keyguard is locked.
 */
class KeyguardMonitor(context: Context) {

    private val appContext = context.applicationContext
    private val keyguardManager =
        appContext.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager

    private val _isLocked = MutableStateFlow(readLocked())
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private var started = false

    private val lockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refresh()
        }
    }

    fun refresh(): Boolean {
        val locked = readLocked()
        _isLocked.value = locked
        return locked
    }

    fun start() {
        refresh()
        if (started) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        ContextCompat.registerReceiver(
            appContext,
            lockReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        started = true
    }

    fun stop() {
        if (!started) return
        try { appContext.unregisterReceiver(lockReceiver) } catch (_: Exception) {}
        started = false
    }

    private fun readLocked(): Boolean =
        runCatching { keyguardManager.isKeyguardLocked }.getOrDefault(false)
}
