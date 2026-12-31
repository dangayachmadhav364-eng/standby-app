package com.personal.standby.overlay

import android.app.ActivityOptions
import android.app.KeyguardManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.personal.standby.charging.ChargingPromptNotifier
import com.personal.standby.diagnostics.SessionTrigger
import com.personal.standby.ui.LumeActivity

enum class LaunchTarget {
    OVERLAY_SERVICE,
    LUME_ACTIVITY
}

/**
 * Pure JVM-testable launcher routing decision:
 * Uses TYPE_APPLICATION_OVERLAY only when enabled, permitted, and unlocked (since Android blocks
 * overlay windows above a secure keyguard), otherwise routes to showWhenLocked LumeActivity.
 */
object LumeLaunchRouter {

    const val EXTRA_TRIGGER_SOURCE = "extra_trigger_source"

    fun resolveLaunchTarget(
        overlayEnabled: Boolean,
        canDrawOverlays: Boolean,
        isDeviceLocked: Boolean
    ): LaunchTarget {
        return if (overlayEnabled && canDrawOverlays && !isDeviceLocked) {
            LaunchTarget.OVERLAY_SERVICE
        } else {
            LaunchTarget.LUME_ACTIVITY
        }
    }

    fun canDrawOverlays(context: Context): Boolean =
        try {
            Settings.canDrawOverlays(context)
        } catch (_: Exception) {
            false
        }

    fun canUseFullScreenIntent(context: Context): Boolean =
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.canUseFullScreenIntent() ?: false
        } catch (_: Exception) {
            false
        }

    fun isDeviceLocked(context: Context): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return try {
            km?.isKeyguardLocked ?: false
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Explicit Android 14/15/16 BAL creator opt-in so PendingIntents targeting LumeActivity
     * (notifications, full-screen lock-screen intents, Quick Settings tile, home widget)
     * are not silently blocked on targetSdk 35+.
     */
    fun buildCreatorBalOptions(): Bundle {
        val options = ActivityOptions.makeBasic()
        if (Build.VERSION.SDK_INT >= 36) {
            options.setPendingIntentCreatorBackgroundActivityStartMode(
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS
            )
        } else {
            @Suppress("DEPRECATION")
            options.setPendingIntentCreatorBackgroundActivityStartMode(
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            )
        }
        return options.toBundle()
    }

    fun buildLockScreenActivityPendingIntent(
        context: Context,
        requestCode: Int,
        fromChargingPrompt: Boolean = true,
        trigger: SessionTrigger = if (fromChargingPrompt) SessionTrigger.AUTO_LAUNCH_LOCKED else SessionTrigger.MANUAL
    ): PendingIntent {
        val actIntent = Intent(context, LumeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("from_charging_prompt", fromChargingPrompt)
            putExtra("lock_screen_launch", true)
            putExtra(EXTRA_TRIGGER_SOURCE, trigger.name)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            actIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            buildCreatorBalOptions()
        )
    }

    fun buildLaunchPendingIntent(
        context: Context,
        requestCode: Int,
        overlayEnabled: Boolean,
        fromChargingPrompt: Boolean,
        trigger: SessionTrigger = if (fromChargingPrompt) SessionTrigger.CHARGING_PROMPT else SessionTrigger.MANUAL
    ): PendingIntent {
        val target = resolveLaunchTarget(
            overlayEnabled = overlayEnabled,
            canDrawOverlays = canDrawOverlays(context),
            isDeviceLocked = isDeviceLocked(context)
        )
        return when (target) {
            LaunchTarget.OVERLAY_SERVICE -> {
                val svcIntent = Intent(context, LumeOverlayService::class.java).apply {
                    putExtra(LumeOverlayService.EXTRA_FROM_CHARGING, fromChargingPrompt)
                    putExtra(EXTRA_TRIGGER_SOURCE, trigger.name)
                }
                PendingIntent.getForegroundService(
                    context,
                    requestCode + 100,
                    svcIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            LaunchTarget.LUME_ACTIVITY -> {
                buildLockScreenActivityPendingIntent(
                    context = context,
                    requestCode = requestCode,
                    fromChargingPrompt = fromChargingPrompt,
                    trigger = trigger
                )
            }
        }
    }

    fun launch(
        context: Context,
        overlayEnabled: Boolean,
        fromChargingPrompt: Boolean = false,
        trigger: SessionTrigger = if (fromChargingPrompt) SessionTrigger.CHARGING_PROMPT else SessionTrigger.MANUAL
    ) {
        val target = resolveLaunchTarget(
            overlayEnabled = overlayEnabled,
            canDrawOverlays = canDrawOverlays(context),
            isDeviceLocked = isDeviceLocked(context)
        )
        when (target) {
            LaunchTarget.OVERLAY_SERVICE -> {
                val svcIntent = Intent(context, LumeOverlayService::class.java).apply {
                    putExtra(LumeOverlayService.EXTRA_FROM_CHARGING, fromChargingPrompt)
                    putExtra(EXTRA_TRIGGER_SOURCE, trigger.name)
                }
                ContextCompat.startForegroundService(context, svcIntent)
            }
            LaunchTarget.LUME_ACTIVITY -> {
                val actIntent = Intent(context, LumeActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra("from_charging_prompt", fromChargingPrompt)
                    putExtra(EXTRA_TRIGGER_SOURCE, trigger.name)
                }
                context.startActivity(actIntent)
            }
        }
    }

    /**
     * Launches Lume directly above the lock screen without unlocking:
     * 1. When "Appear on Top" (SYSTEM_ALERT_WINDOW) is granted, Android exempts direct
     *    startActivity(LumeActivity) from BAL restrictions and wakes the panel immediately.
     * 2. Also fires a Full-Screen Intent wake notification when USE_FULL_SCREEN_INTENT is allowed
     *    (or as fallback when Appear on Top is not granted), ensuring One UI wakes over AOD/keyguard.
     */
    fun launchOverLockScreen(
        context: Context,
        trigger: SessionTrigger = SessionTrigger.AUTO_LAUNCH_LOCKED
    ): Boolean {
        val canOverlay = canDrawOverlays(context)
        val canFsi = canUseFullScreenIntent(context)
        var launchedDirectly = false

        if (canOverlay) {
            launchedDirectly = try {
                val actIntent = Intent(context, LumeActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra("from_charging_prompt", true)
                    putExtra("lock_screen_launch", true)
                    putExtra(EXTRA_TRIGGER_SOURCE, trigger.name)
                }
                context.startActivity(actIntent)
                true
            } catch (_: Exception) {
                false
            }
        }

        if (!launchedDirectly || canFsi) {
            // If direct launch couldn't run or FSI is needed to wake a sleeping One UI lock screen,
            // post the full-screen intent notification (cancelled automatically in LumeActivity.onCreate).
            if (!launchedDirectly) {
                val posted = ChargingPromptNotifier.show(
                    context = context,
                    preferOverlay = false,
                    triggerFullScreen = canFsi
                )
                return posted
            }
        }
        return launchedDirectly
    }

    /**
     * Silent auto-resume when power is reconnected within 20 seconds of an unplug kill.
     * Relaunches Lume immediately without showing a permission/activation prompt;
     * falls back to a lock-screen FSI or notification only if the OS blocks background start.
     */
    fun launchForAutoResume(context: Context, overlayEnabled: Boolean): Boolean {
        val locked = isDeviceLocked(context)
        if (locked) {
            return launchOverLockScreen(context, trigger = SessionTrigger.AUTO_RESUME_20S)
        }
        val target = resolveLaunchTarget(
            overlayEnabled = overlayEnabled,
            canDrawOverlays = canDrawOverlays(context),
            isDeviceLocked = false
        )
        val launched = try {
            when (target) {
                LaunchTarget.OVERLAY_SERVICE -> {
                    val svcIntent = Intent(context, LumeOverlayService::class.java).apply {
                        putExtra(LumeOverlayService.EXTRA_FROM_CHARGING, true)
                        putExtra(EXTRA_TRIGGER_SOURCE, SessionTrigger.AUTO_RESUME_20S.name)
                    }
                    ContextCompat.startForegroundService(context, svcIntent)
                }
                LaunchTarget.LUME_ACTIVITY -> {
                    val actIntent = Intent(context, LumeActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra("from_charging_prompt", true)
                        putExtra("auto_resumed", true)
                        putExtra(EXTRA_TRIGGER_SOURCE, SessionTrigger.AUTO_RESUME_20S.name)
                    }
                    context.startActivity(actIntent)
                }
            }
            true
        } catch (_: Exception) {
            false
        }

        if (!launched) {
            ChargingPromptNotifier.show(context, preferOverlay = overlayEnabled, triggerFullScreen = false)
        }
        return launched
    }
}
