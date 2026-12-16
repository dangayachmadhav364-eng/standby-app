package com.personal.standby.alarm

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RingingAlert(
    val id: Int,
    val label: String,
    val isTimer: Boolean,
    val snoozeMinutes: Int
)

object AlarmStateBus {
    private val _ringing = MutableStateFlow<RingingAlert?>(null)
    val ringing: StateFlow<RingingAlert?> = _ringing.asStateFlow()

    fun setRinging(alert: RingingAlert?) {
        _ringing.value = alert
    }
}
