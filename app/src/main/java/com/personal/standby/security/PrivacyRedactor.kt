package com.personal.standby.security

import com.personal.standby.data.CalendarEventItem

/**
 * Pure JVM-testable lock-screen redaction rules.
 */
object PrivacyRedactor {

    const val REDACTED_EVENT_TITLE = "Private event"

    fun shouldRedact(privacyEnabled: Boolean, isDeviceLocked: Boolean): Boolean =
        privacyEnabled && isDeviceLocked

    fun redactCalendarEvents(
        events: List<CalendarEventItem>,
        redact: Boolean
    ): List<CalendarEventItem> {
        if (!redact) return events
        return events.map { it.copy(title = REDACTED_EVENT_TITLE) }
    }
}
