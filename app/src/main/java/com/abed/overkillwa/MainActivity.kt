package com.abed.overkillwa

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {

    private val permListener = Shizuku.OnRequestPermissionResultListener { _, result ->
        runOnUiThread {
            if (result == PackageManager.PERMISSION_GRANTED) {
                GuardState.addLog("Izin Shizuku DIBERIKAN.")
            } else {
                GuardState.addLog("Izin Shizuku DITOLAK.")
            }
            updateShizukuBadge()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        GuardConfig.load(this)
        Shizuku.addRequestPermissionResultListener(permListener)

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 100)
        }

        val etRam = findViewById<EditText>(R.id.etRamLimit)
        val etCpu = findViewById<EditText>(R.id.etCpuLimit)
        val etCheck = findViewById<EditText>(R.id.etCheckSec)
        val etKill = findViewById<EditText>(R.id.etKillSec)
        val etTrim = findViewById<EditText>(R.id.etTrimMin)
        val cbAgg = findViewById<CheckBox>(R.id.cbAggressiveStop)

        etRam.setText(GuardConfig.ramLimitPct.toString())
        etCpu.setText(GuardConfig.cpuLimitPct.toString())
        etCheck.setText(GuardConfig.checkIntervalSec.toString())
        etKill.setText(GuardConfig.routineKillSec.toString())
        etTrim.setText(GuardConfig.trimCacheMin.toString())
        cbAgg.isChecked = GuardConfig.aggressiveForceStop

        fun saveInputs() {
            GuardConfig.ramLimitPct = etRam.text.toString().toIntOrNull()?.coerceIn(50, 95) ?: 80
            GuardConfig.cpuLimitPct = etCpu.text.toString().toIntOrNull()?.coerceIn(50, 95) ?: 80
            GuardConfig.checkIntervalSec = etCheck.text.toString().toIntOrNull()?.coerceIn(3, 60) ?: 5
            GuardConfig.routineKillSec = etKill.text.toString().toIntOrNull()?.coerceIn(10, 600) ?: 30
            GuardConfig.trimCacheMin = etTrim.text.toString().toIntOrNull()?.coerceIn(1, 120) ?: 10
            GuardConfig.aggressiveForceStop = cbAgg.isChecked
            GuardConfig.save(this)
        }

        val btnToggle = findViewById<Button>(R.id.btnToggleGuard)
        btnToggle.setOnClickListener {
            if (!ensureShizuku()) return@setOnClickListener
            saveInputs()
            if (GuardState.flow.value.running) {
                stopService(Intent(this, GuardService::class.java))
            } else {
                ContextCompat.startForegroundService(this, Intent(this, GuardService::class.java))
            }
        }

        findViewById<Button>(R.id.btnApplyWaPriority).setOnClickListener {
            if (!ensureShizuku()) return@setOnClickListener
            lifecycleScope.launch(Dispatchers.IO) {
                val res = ShizukuShell.applyWhatsAppPriorityAndSleepOthers()
                withContext(Dispatchers.Main) { GuardState.addLog(res) }
            }
        }

        findViewById<Button>(R.id.btnKillNow).setOnClickListener {
            if (!ensureShizuku()) return@setOnClickListener
            saveInputs()
            lifecycleScope.launch(Dispatchers.IO) {
                val (_, msg) = ShizukuShell.overkillKill(GuardConfig.aggressiveForceStop)
                withContext(Dispatchers.Main) { GuardState.addLog("Manual: $msg") }
            }
        }

        findViewById<Button>(R.id.btnTrimNow).setOnClickListener {
            if (!ensureShizuku()) return@setOnClickListener
            lifecycleScope.launch(Dispatchers.IO) {
                val msg = ShizukuShell.trimCaches()
                withContext(Dispatchers.Main) { GuardState.addLog("Manual: $msg") }
            }
        }

        val tvRam = findViewById<TextView>(R.id.tvRamStat)
        val pbRam = findViewById<ProgressBar>(R.id.pbRam)
        val tvCpu = findViewById<TextView>(R.id.tvCpuStat)
        val pbCpu = findViewById<ProgressBar>(R.id.pbCpu)
        val tvInfo = findViewById<TextView>(R.id.tvGuardInfo)
        val tvLogs = findViewById<TextView>(R.id.tvLogs)

        lifecycleScope.launch {
            GuardState.flow.collect { snap ->
                tvRam.text = "RAM: ${"%.1f".format(snap.ramPct)}% (Batas: ${GuardConfig.ramLimitPct}%)"
                pbRam.progress = snap.ramPct.toInt()
                tvCpu.text = "CPU: ${"%.1f".format(snap.cpuPct)}% (Batas: ${GuardConfig.cpuLimitPct}%)"
                pbCpu.progress = snap.cpuPct.toInt()
                tvInfo.text = if (snap.running) {
                    "Guard: AKTIF | Total Kill: ${snap.totalKills} | WA DIPRIORITASKAN"
                } else {
                    "Guard: NONAKTIF | Prioritas: WhatsApp & WA Business"
                }
                btnToggle.text = if (snap.running) "HENTIKAN GUARD" else "MULAI OVERKILL GUARD"
                btnToggle.backgroundTintList = ContextCompat.getColorStateList(
                    this@MainActivity,
                    if (snap.running) R.color.accent_red else R.color.accent_green
                )
                tvLogs.text = snap.logs.joinToString("\n").ifEmpty { "Menunggu mulai..." }
            }
        }

        updateShizukuBadge()
    }

    private fun ensureShizuku(): Boolean {
        return try {
            if (!Shizuku.pingBinder()) {
                Toast.makeText(this, "Shizuku belum aktif! Jalankan dulu di app Shizuku.", Toast.LENGTH_LONG).show()
                false
            } else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(200)
                false
            } else {
                true
            }
        } catch (_: Throwable) {
            Toast.makeText(this, "App Shizuku belum terpasang.", Toast.LENGTH_LONG).show()
            false
        }
    }

    private fun updateShizukuBadge() {
        val tv = findViewById<TextView>(R.id.tvShizukuStatus)
        val ok = ShizukuShell.isReady()
        tv.text = if (ok) "Shizuku: TERHUBUNG (SIAP OVERKILL)" else "Shizuku: BELUM AKTIF / BELUM DIIZINKAN"
        tv.setTextColor(ContextCompat.getColor(this, if (ok) R.color.accent_green else R.color.accent_red))
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permListener)
        super.onDestroy()
    }
}
