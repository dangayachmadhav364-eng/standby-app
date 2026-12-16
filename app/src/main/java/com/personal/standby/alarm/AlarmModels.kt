package com.personal.standby.alarm

import org.json.JSONArray
import org.json.JSONObject

data class StandByAlarm(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val label: String = "Alarm",
    val enabled: Boolean = true,
    val repeatDays: Set<Int> = emptySet(), // Calendar.SUNDAY (1) .. Calendar.SATURDAY (7)
    val snoozeMinutes: Int = 9
)

data class StandByTimer(
    val id: Int,
    val label: String = "Timer",
    val totalMillis: Long,
    val remainingMillis: Long,
    val isRunning: Boolean = false,
    val endEpochMillis: Long = 0L
)

object AlarmJsonCodec {
    fun encodeAlarms(list: List<StandByAlarm>): String {
        val arr = JSONArray()
        list.forEach { a ->
            val days = JSONArray()
            a.repeatDays.forEach { days.put(it) }
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("hour", a.hour)
                    put("minute", a.minute)
                    put("label", a.label)
                    put("enabled", a.enabled)
                    put("repeatDays", days)
                    put("snoozeMinutes", a.snoozeMinutes)
                }
            )
        }
        return arr.toString()
    }

    fun decodeAlarms(raw: String): List<StandByAlarm> = runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { idx ->
            val obj = arr.getJSONObject(idx)
            val daysArr = obj.optJSONArray("repeatDays") ?: JSONArray()
            val days = mutableSetOf<Int>()
            for (i in 0 until daysArr.length()) days.add(daysArr.getInt(i))
            StandByAlarm(
                id = obj.getInt("id"),
                hour = obj.getInt("hour"),
                minute = obj.getInt("minute"),
                label = obj.optString("label", "Alarm"),
                enabled = obj.optBoolean("enabled", true),
                repeatDays = days,
                snoozeMinutes = obj.optInt("snoozeMinutes", 9)
            )
        }
    }.getOrDefault(emptyList())

    fun encodeTimers(list: List<StandByTimer>): String {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("label", t.label)
                    put("totalMillis", t.totalMillis)
                    put("remainingMillis", t.remainingMillis)
                    put("isRunning", t.isRunning)
                    put("endEpochMillis", t.endEpochMillis)
                }
            )
        }
        return arr.toString()
    }

    fun decodeTimers(raw: String): List<StandByTimer> = runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { idx ->
            val obj = arr.getJSONObject(idx)
            StandByTimer(
                id = obj.getInt("id"),
                label = obj.optString("label", "Timer"),
                totalMillis = obj.getLong("totalMillis"),
                remainingMillis = obj.getLong("remainingMillis"),
                isRunning = obj.optBoolean("isRunning", false),
                endEpochMillis = obj.optLong("endEpochMillis", 0L)
            )
        }
    }.getOrDefault(emptyList())
}
