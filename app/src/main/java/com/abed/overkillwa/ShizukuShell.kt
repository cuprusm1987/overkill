package com.abed.overkillwa

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader
import java.lang.reflect.Method

object ShizukuShell {
    fun isReady(): Boolean {
        return try {
            Shizuku.pingBinder() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    fun exec(command: String): String {
        if (!isReady()) return ""
        return try {
            val method: Method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            val process = method.invoke(
                null,
                arrayOf("sh", "-c", command),
                null,
                null
            ) as Process

            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val sb = StringBuilder()
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                sb.append(line).append('\n')
            }
            process.waitFor()
            sb.toString().trim()
        } catch (t: Throwable) {
            "ERR: ${t.message}"
        }
    }

    fun getForegroundPackage(): String {
        val out = exec("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' | head -n 3")
        val regex = Regex("""([a-zA-Z0-9_]+(\.[a-zA-Z0-9_]+)+)/""")
        return regex.find(out)?.groupValues?.getOrNull(1).orEmpty()
    }

    fun applyWhatsAppPriorityAndSleepOthers(): String {
        val waCmd = listOf("com.whatsapp", "com.whatsapp.w4b").joinToString("; ") { pkg ->
            "dumpsys deviceidle whitelist +$pkg; " +
                "am set-standby-bucket $pkg active; " +
                "cmd appops set $pkg RUN_IN_BACKGROUND allow; " +
                "cmd appops set $pkg RUN_ANY_IN_BACKGROUND allow"
        }
        exec(waCmd)

        val userPkgs = exec("pm list packages -3")
            .lines()
            .map { it.removePrefix("package:").trim() }
            .filter { it.isNotEmpty() && it !in GuardConfig.PROTECTED_PACKAGES }

        if (userPkgs.isEmpty()) return "WA diprioritaskan. Tidak ada app user lain."

        val sleepCmd = userPkgs.joinToString("; ") { pkg ->
            "cmd appops set $pkg RUN_IN_BACKGROUND ignore; " +
                "cmd appops set $pkg RUN_ANY_IN_BACKGROUND ignore; " +
                "am set-standby-bucket $pkg restricted"
        }
        exec(sleepCmd)
        exec("settings put global cached_apps_freezer enabled")
        exec("device_config put activity_manager max_cached_processes 12")
        return "WA Prioritas AKTIF. ${userPkgs.size} app user masuk mode MATI SURI."
    }

    fun overkillKill(aggressive: Boolean): Pair<Int, String> {
        val fg = getForegroundPackage()
        exec("am kill-all")
        if (!aggressive) return Pair(0, "am kill-all selesai (FG: $fg)")

        val userPkgs = exec("pm list packages -3")
            .lines()
            .map { it.removePrefix("package:").trim() }
            .filter {
                it.isNotEmpty() &&
                    it !in GuardConfig.PROTECTED_PACKAGES &&
                    it != fg
            }

        if (userPkgs.isNotEmpty()) {
            val killCmd = userPkgs.joinToString("; ") { "am force-stop $it" }
            exec(killCmd)
        }
        return Pair(userPkgs.size, "Killed ${userPkgs.size} app user (Aman: WA + $fg)")
    }

    fun trimCaches(): String {
        exec("pm trim-caches 1G")
        return "Trim cache 1G selesai."
    }
}
