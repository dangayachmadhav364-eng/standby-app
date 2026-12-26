package com.personal.standby.charging

/**
 * Pure JVM-testable killswitch & 20-second reconnect policy:
 * - Unplugging while Lume is running immediately terminates Lume in every circumstance.
 * - Plugging back in under 20 seconds (< 20_000 ms) automatically resumes Lume without prompting.
 */
object UnplugKillswitchPolicy {

    const val RECONNECT_GRACE_MS = 20_000L

    fun shouldKillOnBatteryUpdate(wasPlugged: Boolean, currentPluggedType: Int): Boolean =
        wasPlugged && currentPluggedType == 0

    fun shouldAutoResume(
        lastUnplugKillMs: Long,
        nowMs: Long,
        windowMs: Long = RECONNECT_GRACE_MS
    ): Boolean {
        if (lastUnplugKillMs <= 0L || windowMs <= 0L) return false
        val elapsed = nowMs - lastUnplugKillMs
        return elapsed in 0L until windowMs
    }
}
