package com.personal.standby.charging

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.personal.standby.media.MediaControllerBridge
import com.personal.standby.prefs.StandByPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Backup charging trigger when Notification Access is not enabled.
 * Returns true while charging so onStopJob fires on unplug and reschedules cleanly.
 */
class ChargingJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        scope.launch {
            val bridge = MediaControllerBridge(applicationContext)
            val settings = runCatching {
                StandByPreferences(applicationContext).settingsFlow.first()
            }.getOrNull()
            if (!bridge.isNotificationAccessGranted() && settings?.chargingPromptEnabled == true) {
                ChargingPromptNotifier.show(applicationContext, preferOverlay = settings.overlayLaunchEnabled)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        ChargingPromptNotifier.cancel(applicationContext)
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val JOB_ID = 4201

        fun schedule(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            if (scheduler.getPendingJob(JOB_ID) != null) return
            val info = JobInfo.Builder(JOB_ID, ComponentName(context, ChargingJobService::class.java))
                .setRequiresCharging(true)
                .setPersisted(true)
                .build()
            scheduler.schedule(info)
        }
    }
}
