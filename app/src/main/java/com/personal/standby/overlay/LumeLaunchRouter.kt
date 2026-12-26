package com.personal.standby.overlay

import android.app.KeyguardManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.personal.standby.charging.ChargingPromptNotifier
import com.personal.standby.ui.LumeActivity

enum class LaunchTarget {
    OVERLAY_SERVICE,
    LUME_ACTIVITY
}

/**
 * Pure JVM-testable launcher routing decision:
 * Uses TYPE_APPLICATION_OVERLAY only when enabled, permitted, and unlocked (since Android blocks
 * overlay windows above a secure keyguard), otherwise falls back seamlessly to LumeActivity.
 */
object LumeLaunchRouter {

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
        runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)

    fun isDeviceLocked(context: Context): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return runCatching { km?.isKeyguardLocked ?: false }.getOrDefault(false)
    }

    fun buildLaunchPendingIntent(
        context: Context,
        requestCode: Int,
        overlayEnabled: Boolean,
        fromChargingPrompt: Boolean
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
                }
                PendingIntent.getForegroundService(
                    context,
                    requestCode + 100,
                    svcIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            LaunchTarget.LUME_ACTIVITY -> {
                val actIntent = Intent(context, LumeActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra("from_charging_prompt", fromChargingPrompt)
                }
                PendingIntent.getActivity(
                    context,
                    requestCode,
                    actIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
        }
    }

    fun launch(context: Context, overlayEnabled: Boolean, fromChargingPrompt: Boolean = false) {
        val target = resolveLaunchTarget(
            overlayEnabled = overlayEnabled,
            canDrawOverlays = canDrawOverlays(context),
            isDeviceLocked = isDeviceLocked(context)
        )
        when (target) {
            LaunchTarget.OVERLAY_SERVICE -> {
                val svcIntent = Intent(context, LumeOverlayService::class.java).apply {
                    putExtra(LumeOverlayService.EXTRA_FROM_CHARGING, fromChargingPrompt)
                }
                ContextCompat.startForegroundService(context, svcIntent)
            }
            LaunchTarget.LUME_ACTIVITY -> {
                val actIntent = Intent(context, LumeActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra("from_charging_prompt", fromChargingPrompt)
                }
                context.startActivity(actIntent)
            }
        }
    }

    /**
     * Silent auto-resume when power is reconnected within 20 seconds of an unplug kill.
     * Relaunches Lume immediately without showing a permission/activation prompt;
     * falls back to the notification only if the OS throws on background start.
     */
    fun launchForAutoResume(context: Context, overlayEnabled: Boolean): Boolean {
        val target = resolveLaunchTarget(
            overlayEnabled = overlayEnabled,
            canDrawOverlays = canDrawOverlays(context),
            isDeviceLocked = isDeviceLocked(context)
        )
        val launched = runCatching {
            when (target) {
                LaunchTarget.OVERLAY_SERVICE -> {
                    val svcIntent = Intent(context, LumeOverlayService::class.java).apply {
                        putExtra(LumeOverlayService.EXTRA_FROM_CHARGING, true)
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
                    }
                    context.startActivity(actIntent)
                }
            }
            true
        }.getOrDefault(false)

        if (!launched) {
            ChargingPromptNotifier.show(context, preferOverlay = overlayEnabled)
        }
        return launched
    }
}
