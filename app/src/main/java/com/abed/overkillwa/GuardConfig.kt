package com.abed.overkillwa

import android.content.Context

object GuardConfig {
    private const val PREF = "overkill_wa_prefs"

    // Paket inti yang TIDAK PERNAH di-kill / di-restrict
    val PROTECTED_PACKAGES = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "com.abed.overkillwa",
        "moe.shizuku.privileged.api",
        "com.android.systemui",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.android.vending",
        "com.google.android.inputmethod.latin",
        "com.samsung.android.honeyboard",
        "com.coloros.inputmethod",
        "com.oplus.inputmethod"
    )

    var ramLimitPct: Int = 80
    var cpuLimitPct: Int = 80
    var checkIntervalSec: Int = 5
    var routineKillSec: Int = 30
    var trimCacheMin: Int = 10
    var aggressiveForceStop: Boolean = true

    fun load(ctx: Context) {
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        ramLimitPct = sp.getInt("ram_limit", 80).coerceIn(50, 95)
        cpuLimitPct = sp.getInt("cpu_limit", 80).coerceIn(50, 95)
        checkIntervalSec = sp.getInt("check_sec", 5).coerceIn(3, 60)
        routineKillSec = sp.getInt("kill_sec", 30).coerceIn(10, 600)
        trimCacheMin = sp.getInt("trim_min", 10).coerceIn(1, 120)
        aggressiveForceStop = sp.getBoolean("aggressive", true)
    }

    fun save(ctx: Context) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putInt("ram_limit", ramLimitPct)
            .putInt("cpu_limit", cpuLimitPct)
            .putInt("check_sec", checkIntervalSec)
            .putInt("kill_sec", routineKillSec)
            .putInt("trim_min", trimCacheMin)
            .putBoolean("aggressive", aggressiveForceStop)
            .apply()
    }
}
