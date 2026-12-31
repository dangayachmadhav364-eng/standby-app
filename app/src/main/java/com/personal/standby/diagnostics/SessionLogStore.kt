package com.personal.standby.diagnostics

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

enum class LumeSurface(val label: String) {
    ACTIVITY("Activity"),
    OVERLAY("Overlay"),
    SCREEN_SAVER("Screen Saver")
}

enum class SessionTrigger(val label: String) {
    AUTO_LAUNCH_LOCKED("Auto-launch (Locked)"),
    AUTO_RESUME_20S("20s Auto-resume"),
    CHARGING_PROMPT("Charging Prompt"),
    QS_TILE("Quick Settings Tile"),
    WIDGET("Home Widget"),
    MANUAL("Manual / Direct"),
    SCREEN_SAVER("Android Screen Saver"),
    UNKNOWN("Unknown")
}

enum class SessionEndReason(val label: String) {
    ACTIVE("Active"),
    UNPLUG_KILLSWITCH("Unplugged"),
    USER_EXIT("User Exit"),
    OVERLAY_DENIED("Overlay Denied"),
    CHARGER_TYPE_BLOCKED("Charger Type Disabled"),
    SYSTEM_STOP("Stopped by System")
}

data class SessionLogEntry(
    val id: Long,
    val surface: LumeSurface,
    val trigger: SessionTrigger,
    val startEpochMs: Long,
    val endEpochMs: Long? = null,
    val lockedAtStart: Boolean = false,
    val overlayEnabled: Boolean = false,
    val canDrawOverlays: Boolean = false,
    val pluggedLabel: String = "UNPLUGGED",
    val endReason: SessionEndReason = SessionEndReason.ACTIVE,
    val versionName: String = ""
) {
    fun durationMs(nowEpochMs: Long): Long {
        val effectiveEnd = endEpochMs ?: nowEpochMs
        return max(0L, effectiveEnd - startEpochMs)
    }
}

data class SurfaceTotals(
    val activityMs: Long = 0L,
    val overlayMs: Long = 0L,
    val screenSaverMs: Long = 0L
) {
    val totalMs: Long
        get() = activityMs + overlayMs + screenSaverMs
}

/**
 * Pure JVM codec, aggregation, and formatting helpers for Lume's zero-permission local session log.
 */
object SessionLogCodec {

    const val MAX_ENTRIES = 80
    private const val STALE_ACTIVE_MS = 24L * 60L * 60L * 1000L

    fun encode(entries: List<SessionLogEntry>): String {
        val arr = JSONArray()
        for (entry in entries.take(MAX_ENTRIES)) {
            val obj = JSONObject()
                .put("id", entry.id)
                .put("surface", entry.surface.name)
                .put("trigger", entry.trigger.name)
                .put("startEpochMs", entry.startEpochMs)
                .put("lockedAtStart", entry.lockedAtStart)
                .put("overlayEnabled", entry.overlayEnabled)
                .put("canDrawOverlays", entry.canDrawOverlays)
                .put("pluggedLabel", entry.pluggedLabel)
                .put("endReason", entry.endReason.name)
                .put("versionName", entry.versionName)
            if (entry.endEpochMs != null) {
                obj.put("endEpochMs", entry.endEpochMs)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decode(raw: String?): List<SessionLogEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = ArrayList<SessionLogEntry>(arr.length().coerceAtMost(MAX_ENTRIES))
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val surface = parseEnum<LumeSurface>(obj.optString("surface")) ?: continue
                val trigger = parseEnum<SessionTrigger>(obj.optString("trigger")) ?: SessionTrigger.UNKNOWN
                val endReason = parseEnum<SessionEndReason>(obj.optString("endReason")) ?: SessionEndReason.SYSTEM_STOP
                val id = obj.optLong("id", -1L)
                val startMs = obj.optLong("startEpochMs", -1L)
                if (id <= 0L || startMs <= 0L) continue
                val endMs = if (obj.has("endEpochMs") && !obj.isNull("endEpochMs")) {
                    obj.optLong("endEpochMs", -1L).takeIf { it >= startMs }
                } else {
                    null
                }
                result.add(
                    SessionLogEntry(
                        id = id,
                        surface = surface,
                        trigger = trigger,
                        startEpochMs = startMs,
                        endEpochMs = endMs,
                        lockedAtStart = obj.optBoolean("lockedAtStart", false),
                        overlayEnabled = obj.optBoolean("overlayEnabled", false),
                        canDrawOverlays = obj.optBoolean("canDrawOverlays", false),
                        pluggedLabel = obj.optString("pluggedLabel", "UNPLUGGED").ifBlank { "UNPLUGGED" },
                        endReason = endReason,
                        versionName = obj.optString("versionName", "")
                    )
                )
            }
            result.sortedByDescending { it.startEpochMs }.take(MAX_ENTRIES)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun recordStart(
        existing: List<SessionLogEntry>,
        entry: SessionLogEntry
    ): List<SessionLogEntry> {
        val cleaned = existing.map { old ->
            val sameSurfaceStale = old.surface == entry.surface && old.endEpochMs == null
            val expiredStale = old.endEpochMs == null && (entry.startEpochMs - old.startEpochMs) > STALE_ACTIVE_MS
            if (sameSurfaceStale || expiredStale) {
                old.copy(
                    endEpochMs = max(old.startEpochMs, entry.startEpochMs),
                    endReason = SessionEndReason.SYSTEM_STOP
                )
            } else {
                old
            }
        }
        return (listOf(entry) + cleaned).take(MAX_ENTRIES)
    }

    fun recordEnd(
        existing: List<SessionLogEntry>,
        sessionId: Long,
        reason: SessionEndReason,
        endEpochMs: Long
    ): List<SessionLogEntry> {
        return existing.map { entry ->
            if (entry.id == sessionId && entry.endEpochMs == null) {
                entry.copy(
                    endEpochMs = max(entry.startEpochMs, endEpochMs),
                    endReason = reason
                )
            } else {
                entry
            }
        }
    }

    /**
     * Computes duration accumulated since local midnight (00:00) of [nowEpochMs], split by surface,
     * so Activity time can be compared directly against Android Digital Wellbeing.
     */
    fun todayTotals(
        entries: List<SessionLogEntry>,
        nowEpochMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): SurfaceTotals {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowEpochMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dayStartMs = cal.timeInMillis
        var activityMs = 0L
        var overlayMs = 0L
        var screenSaverMs = 0L

        for (entry in entries) {
            val rawEnd = entry.endEpochMs ?: nowEpochMs
            val clampedStart = max(entry.startEpochMs, dayStartMs)
            val clampedEnd = rawEnd.coerceAtMost(nowEpochMs)
            val overlap = clampedEnd - clampedStart
            if (overlap <= 0L) continue
            when (entry.surface) {
                LumeSurface.ACTIVITY -> activityMs += overlap
                LumeSurface.OVERLAY -> overlayMs += overlap
                LumeSurface.SCREEN_SAVER -> screenSaverMs += overlap
            }
        }
        return SurfaceTotals(
            activityMs = activityMs,
            overlayMs = overlayMs,
            screenSaverMs = screenSaverMs
        )
    }

    fun formatDuration(durationMs: Long): String {
        val clamped = max(0L, durationMs)
        val totalMinutes = clamped / 60_000L
        if (totalMinutes <= 0L) {
            val secs = clamped / 1_000L
            return if (secs <= 0L) "0m" else "<1m"
        }
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return if (hours > 0L) {
            "${hours}h ${mins}m"
        } else {
            "${mins}m"
        }
    }

    fun resolvePluggedLabel(pluggedType: Int): String {
        return when {
            pluggedType == 0 -> "UNPLUGGED"
            (pluggedType and 4) != 0 -> "WIRELESS"
            (pluggedType and 1) != 0 -> "AC"
            (pluggedType and 2) != 0 -> "USB"
            (pluggedType and 8) != 0 -> "DOCK"
            else -> "WIRED"
        }
    }

    fun resolveTriggerFromExtras(
        explicitSource: String?,
        lockScreenLaunch: Boolean,
        autoResumed: Boolean,
        fromChargingPrompt: Boolean
    ): SessionTrigger {
        val parsed = parseEnum<SessionTrigger>(explicitSource)
        if (parsed != null) return parsed
        return when {
            autoResumed -> SessionTrigger.AUTO_RESUME_20S
            lockScreenLaunch -> SessionTrigger.AUTO_LAUNCH_LOCKED
            fromChargingPrompt -> SessionTrigger.CHARGING_PROMPT
            else -> SessionTrigger.MANUAL
        }
    }

    fun encodeReportJson(
        entries: List<SessionLogEntry>,
        nowEpochMs: Long,
        appVersion: String = "",
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val totals = todayTotals(entries, nowEpochMs, timeZone)
        val totalsObj = JSONObject()
            .put("activityMs", totals.activityMs)
            .put("activityFormatted", formatDuration(totals.activityMs))
            .put("overlayMs", totals.overlayMs)
            .put("overlayFormatted", formatDuration(totals.overlayMs))
            .put("screenSaverMs", totals.screenSaverMs)
            .put("screenSaverFormatted", formatDuration(totals.screenSaverMs))
            .put("totalMs", totals.totalMs)
        val entriesArr = JSONArray(encode(entries))
        return JSONObject()
            .put("schemaVersion", 1)
            .put("exportedAtEpochMs", nowEpochMs)
            .put("appVersion", appVersion)
            .put("timeZone", timeZone.id)
            .put("todayTotals", totalsObj)
            .put("entries", entriesArr)
            .toString(2)
    }

    fun formatPlainText(
        entries: List<SessionLogEntry>,
        nowEpochMs: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.US
    ): String {
        val totals = todayTotals(entries, nowEpochMs, timeZone)
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", locale).apply {
            this.timeZone = timeZone
        }
        val sb = StringBuilder()
        sb.appendLine("Lume Usage & Trigger Log")
        sb.appendLine(
            "Today: Activity=${formatDuration(totals.activityMs)}, " +
                "Overlay=${formatDuration(totals.overlayMs)}, " +
                "ScreenSaver=${formatDuration(totals.screenSaverMs)}"
        )
        sb.appendLine("Entries (${entries.size}):")
        for (entry in entries) {
            val startStr = fmt.format(Date(entry.startEpochMs))
            val durStr = if (entry.endEpochMs == null) {
                "${formatDuration(entry.durationMs(nowEpochMs))} (active)"
            } else {
                formatDuration(entry.durationMs(nowEpochMs))
            }
            val lockStr = if (entry.lockedAtStart) "Locked" else "Unlocked"
            val overlayStr = if (entry.overlayEnabled) "OverlayPref=ON" else "OverlayPref=OFF"
            val drawStr = if (entry.canDrawOverlays) "Draw=OK" else "Draw=NO"
            val verStr = if (entry.versionName.isNotBlank()) " v${entry.versionName}" else ""
            sb.appendLine(
                "- [$startStr] ${entry.surface.label} | ${entry.trigger.label} | " +
                    "$durStr | ${entry.endReason.label} | $lockStr | ${entry.pluggedLabel} | " +
                    "$overlayStr | $drawStr$verStr"
            )
        }
        return sb.toString().trimEnd()
    }

    private inline fun <reified T : Enum<T>> parseEnum(name: String?): T? {
        if (name.isNullOrBlank()) return null
        return try {
            enumValueOf<T>(name)
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}

/**
 * Private, zero-permission local ring-buffer store (never exported, never backed up).
 */
object SessionLogStore {
    private const val PREFS_NAME = "lume_session_logs_v1"
    private const val KEY_ENTRIES_JSON = "entries_json"
    private const val KEY_NEXT_ID = "next_id"

    private val lock = Any()
    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    fun startSession(
        context: Context,
        surface: LumeSurface,
        trigger: SessionTrigger,
        lockedAtStart: Boolean,
        overlayEnabled: Boolean,
        canDrawOverlays: Boolean,
        pluggedType: Int,
        versionName: String = "",
        nowEpochMs: Long = System.currentTimeMillis()
    ): Long {
        synchronized(lock) {
            return try {
                val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val nextId = sp.getLong(KEY_NEXT_ID, 1L).coerceAtLeast(1L)
                val existing = SessionLogCodec.decode(sp.getString(KEY_ENTRIES_JSON, null))
                val entry = SessionLogEntry(
                    id = nextId,
                    surface = surface,
                    trigger = trigger,
                    startEpochMs = nowEpochMs,
                    endEpochMs = null,
                    lockedAtStart = lockedAtStart,
                    overlayEnabled = overlayEnabled,
                    canDrawOverlays = canDrawOverlays,
                    pluggedLabel = SessionLogCodec.resolvePluggedLabel(pluggedType),
                    endReason = SessionEndReason.ACTIVE,
                    versionName = versionName
                )
                val updated = SessionLogCodec.recordStart(existing, entry)
                sp.edit()
                    .putLong(KEY_NEXT_ID, nextId + 1L)
                    .putString(KEY_ENTRIES_JSON, SessionLogCodec.encode(updated))
                    .apply()
                _revision.value = _revision.value + 1L
                nextId
            } catch (_: Exception) {
                -1L
            }
        }
    }

    fun endSession(
        context: Context,
        sessionId: Long,
        reason: SessionEndReason,
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        if (sessionId <= 0L) return
        synchronized(lock) {
            try {
                val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val existing = SessionLogCodec.decode(sp.getString(KEY_ENTRIES_JSON, null))
                val updated = SessionLogCodec.recordEnd(existing, sessionId, reason, nowEpochMs)
                sp.edit()
                    .putString(KEY_ENTRIES_JSON, SessionLogCodec.encode(updated))
                    .apply()
                _revision.value = _revision.value + 1L
            } catch (_: Exception) {}
        }
    }

    fun load(context: Context): List<SessionLogEntry> {
        synchronized(lock) {
            return try {
                val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                SessionLogCodec.decode(sp.getString(KEY_ENTRIES_JSON, null))
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    fun clear(context: Context) {
        synchronized(lock) {
            try {
                val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                sp.edit()
                    .remove(KEY_ENTRIES_JSON)
                    .apply()
                _revision.value = _revision.value + 1L
            } catch (_: Exception) {}
        }
    }
}
