package com.personal.standby.data

import android.content.Context
import android.content.Intent

object BixbyLauncher {
    private const val BIXBY_PACKAGE = "com.samsung.android.bixby.agent"

    /**
     * Attempts to launch Bixby directly from DreamService without faking a workaround.
     * Note: Starting an external Activity from DreamService typically ends the dream,
     * may prompt for device unlock for protected actions, and Bixby's own foreground
     * Activity time can be recorded by Digital Wellbeing.
     */
    fun launch(context: Context): String {
        val pm = context.packageManager

        val bixbyLaunch = pm.getLaunchIntentForPackage(BIXBY_PACKAGE)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (bixbyLaunch != null) {
            return runCatching {
                context.startActivity(bixbyLaunch)
                "Launched Bixby"
            }.getOrElse { "Bixby launch blocked: ${it.message}" }
        }

        val voiceIntent = Intent(Intent.ACTION_VOICE_COMMAND).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(voiceIntent)
            "Launched voice assistant"
        }.getOrElse { "Bixby unavailable on this device" }
    }
}
