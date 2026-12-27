package com.personal.standby.charging

enum class PlugInAction {
    IGNORE,
    AUTO_RESUME_20S,
    AUTO_LAUNCH_LOCKED,
    SHOW_LOCK_SCREEN_PROMPT,
    SHOW_UNLOCKED_PROMPT
}

/**
 * Pure JVM-testable decision matrix for charger plug-in events across locked and unlocked states.
 */
object LockScreenLaunchPolicy {

    fun resolvePlugInAction(
        allowedByChargerType: Boolean,
        withinReconnectWindow: Boolean,
        isDeviceLocked: Boolean,
        autoLaunchWhenLocked: Boolean,
        chargingPromptEnabled: Boolean
    ): PlugInAction {
        if (!allowedByChargerType) return PlugInAction.IGNORE
        if (withinReconnectWindow) return PlugInAction.AUTO_RESUME_20S
        if (isDeviceLocked && autoLaunchWhenLocked) return PlugInAction.AUTO_LAUNCH_LOCKED
        if (!chargingPromptEnabled) return PlugInAction.IGNORE
        return if (isDeviceLocked) PlugInAction.SHOW_LOCK_SCREEN_PROMPT else PlugInAction.SHOW_UNLOCKED_PROMPT
    }
}
