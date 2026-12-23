package com.personal.standby.charging

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class DismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        ChargingPromptNotifier.cancel(context)
    }
}
