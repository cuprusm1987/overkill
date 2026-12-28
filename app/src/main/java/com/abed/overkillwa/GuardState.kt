package com.abed.overkillwa

import kotlinx.coroutines.flow.MutableStateFlow

data class UiSnapshot(
    val running: Boolean = false,
    val ramPct: Float = 0f,
    val cpuPct: Float = 0f,
    val totalKills: Int = 0,
    val lastAction: String = "Siap",
    val logs: List<String> = emptyList()
)

object GuardState {
    val flow = MutableStateFlow(UiSnapshot())

    fun addLog(msg: String) {
        val cur = flow.value
        val ts = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            .format(java.util.Date())
        val next = (listOf("[$ts] $msg") + cur.logs).take(60)
        flow.value = cur.copy(logs = next)
    }
}
