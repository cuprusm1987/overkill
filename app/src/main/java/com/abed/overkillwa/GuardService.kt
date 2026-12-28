package com.abed.overkillwa

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*

class GuardService : Service() {
    companion object {
        const val CHANNEL_ID = "overkill_wa_channel"
        const val NOTIF_ID = 1001
        const val ACTION_STOP = "com.abed.overkillwa.STOP"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var prevCpuTot = 0L
    private var prevCpuIdle = 0L
    private var lastKillMs = 0L
    private var lastTrimMs = 0L
    private var totalKills = 0

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        GuardConfig.load(this)
        startForeground(NOTIF_ID, buildNotif("Memulai OverkillWA Guard..."))
        GuardState.flow.value = GuardState.flow.value.copy(running = true)
        GuardState.addLog("GUARD AKTIF — Prioritas penuh: WhatsApp & WA Business")

        lastKillMs = System.currentTimeMillis()
        lastTrimMs = System.currentTimeMillis()

        scope.launch {
            while (isActive) {
                try {
                    val ram = readRamPct()
                    val cpu = readCpuPct()
                    val now = System.currentTimeMillis()

                    var reason: String? = null
                    when {
                        ram > GuardConfig.ramLimitPct ->
                            reason = "RAM ${"%.1f".format(ram)}% > ${GuardConfig.ramLimitPct}%"
                        cpu > GuardConfig.cpuLimitPct ->
                            reason = "CPU ${"%.1f".format(cpu)}% > ${GuardConfig.cpuLimitPct}%"
                        (now - lastKillMs) >= GuardConfig.routineKillSec * 1000L ->
                            reason = "Rutin ${GuardConfig.routineKillSec}s"
                    }

                    var actionText = GuardState.flow.value.lastAction
                    if (reason != null && ShizukuShell.isReady()) {
                        val (count, msg) = ShizukuShell.overkillKill(GuardConfig.aggressiveForceStop)
                        totalKills += count
                        lastKillMs = now
                        actionText = "KILL ($reason): $msg"
                        GuardState.addLog(actionText)
                    }

                    if ((now - lastTrimMs) >= GuardConfig.trimCacheMin * 60_000L && ShizukuShell.isReady()) {
                        val tMsg = ShizukuShell.trimCaches()
                        lastTrimMs = now
                        GuardState.addLog(tMsg)
                    }

                    GuardState.flow.value = GuardState.flow.value.copy(
                        running = true,
                        ramPct = ram,
                        cpuPct = cpu,
                        totalKills = totalKills,
                        lastAction = actionText
                    )
                    updateNotif(
                        "RAM ${"%.0f".format(ram)}% | CPU ${"%.0f".format(cpu)}% | WA Prioritas | Total kill: $totalKills"
                    )
                } catch (t: Throwable) {
                    GuardState.addLog("ERR loop: ${t.message}")
                }
                delay(GuardConfig.checkIntervalSec * 1000L)
            }
        }
        return START_STICKY
    }

    private fun readRamPct(): Float {
        val raw = ShizukuShell.exec("grep -E 'MemTotal|MemAvailable' /proc/meminfo")
        var total = 0.0
        var avail = 0.0
        raw.lines().forEach { line ->
            if (line.startsWith("MemTotal:")) total = Regex("\\d+").find(line)?.value?.toDouble() ?: 0.0
            if (line.startsWith("MemAvailable:")) avail = Regex("\\d+").find(line)?.value?.toDouble() ?: 0.0
        }
        return if (total > 0) (((total - avail) / total) * 100.0).toFloat() else 0f
    }

    private fun readCpuPct(): Float {
        val line = ShizukuShell.exec("head -n 1 /proc/stat")
        val parts = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
        if (parts.size < 5) return 0f
        val tot = parts.take(8).sum()
        val idle = parts.getOrElse(3) { 0L } + parts.getOrElse(4) { 0L }
        var pct = 0f
        if (prevCpuTot > 0 && tot > prevCpuTot) {
            val dt = (tot - prevCpuTot).toDouble()
            val di = (idle - prevCpuIdle).toDouble()
            pct = (((dt - di) / dt) * 100.0).toFloat().coerceIn(0f, 100f)
        }
        prevCpuTot = tot
        prevCpuIdle = idle
        return pct
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "OverkillWA Guard",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    private fun buildNotif(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle("OverkillWA Guard Aktif")
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotif(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotif(text))
    }

    override fun onDestroy() {
        scope.cancel()
        GuardState.flow.value = GuardState.flow.value.copy(running = false)
        GuardState.addLog("GUARD DIHENTIKAN.")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
