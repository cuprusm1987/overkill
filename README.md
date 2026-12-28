# OverkillWA Guard (Android Kotlin + Shizuku)

Aplikasi pemantau RAM & CPU berbasis **Shizuku (tanpa root)** yang mengutamakan **WhatsApp & WhatsApp Business** di atas segalanya.

## Fitur Utama
- **Prioritas Penuh WhatsApp:** `com.whatsapp` dan `com.whatsapp.w4b` otomatis dikunci di whitelist Doze, `standby-bucket active`, `RUN_IN_BACKGROUND allow`, dan **tidak pernah di-kill**.
- **Auto-Kill Darurat:** Langsung menjalankan `am kill-all` + (opsional) `am force-stop` ke semua aplikasi pihak ketiga non-WA & non-foreground saat **RAM > 80%** atau **CPU > 80%**.
- **Auto-Kill Rutin:** Kill berkala tiap **30 detik** (bisa diatur 10–600 detik di UI).
- **Trim Cache Terjadwal:** Default tiap **10 menit** (aman untuk storage) + tombol manual **TRIM CACHE**.
- **1-Tap Deep Sleep Semua App User (Kecuali WA):** Sekaligus mengaktifkan `cached_apps_freezer=enabled` & `max_cached_processes=12`.
- **Foreground Notification Live:** Menampilkan RAM %, CPU %, dan total kill.

## Cara Build APK Tanpa Install Android Studio (GitHub Actions)
1. Buat repository baru di GitHub.
2. Upload seluruh isi folder proyek ini (termasuk `.github/workflows/build-apk.yml`).
3. Buka tab **Actions** → pilih **Build OverkillWA APK** → klik **Run workflow**.
4. Setelah selesai (~2–3 menit), unduh file **`OverkillWA-debug-apk`** lalu install di HP Realme / Samsung.

## Cara Pakai di HP
1. Install & nyalakan **Shizuku** (via Wireless Debugging).
2. Buka **OverkillWA Guard** → izinkan akses **Shizuku**.
3. Klik **KUNCI PRIORITAS WA & MATI SURI SEMUA APP**.
4. Klik **MULAI OVERKILL GUARD**.
