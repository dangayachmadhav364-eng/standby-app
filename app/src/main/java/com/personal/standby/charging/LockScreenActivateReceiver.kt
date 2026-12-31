package com.personal.standby.charging

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.personal.standby.diagnostics.SessionTrigger
import com.personal.standby.overlay.LumeLaunchRouter

/**
 * Internal non-exported receiver invoked when the user taps the "Activate" action button on the
 * lock-screen charging notification. Using a BroadcastReceiver action with
 * setAuthenticationRequired(false) avoids Android forcing a PIN/biometric unlock before launch.
 */
class LockScreenActivateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        ChargingPromptNotifier.cancel(context)
        LumeLaunchRouter.launchOverLockScreen(context, trigger = SessionTrigger.CHARGING_PROMPT)
    }
}
