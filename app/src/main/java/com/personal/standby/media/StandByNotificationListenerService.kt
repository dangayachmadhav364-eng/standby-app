package com.personal.standby.media

import android.service.notification.NotificationListenerService

/**
 * Bound by the Android system once Notification Access is granted.
 * Enables MediaSessionManager.getActiveSessions(...) so StandBy can control
 * Apple Music and any other active media player from DreamService.
 */
class StandByNotificationListenerService : NotificationListenerService()
