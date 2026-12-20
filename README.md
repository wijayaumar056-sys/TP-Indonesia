# LayarID Android (Kotlin + Media3 ExoPlayer)

Proyek aplikasi Android native mirip BeeTV dengan brand **LayarID**.

## Keunggulan dibanding versi Blogger/Browser
- **0% masalah CORS** (mesin pemutar Media3 ExoPlayer native).
- **Bebas blokir `http://` vs `https://`** (`usesCleartextTraffic="true"`).
- **Dukung header custom `User-Agent` & `Referer`** dari playlist M3U (`#EXTVLCOPT`).
- **Auto-Failover Multi-Server:** menggabungkan saluran bernama sama (mis. tvOne, iNews) dan otomatis pindah ke server alternatif jika error.
- **Anti-Buffering:** `DefaultLoadControl` disetel untuk koneksi seluler (`minBuffer 15s / maxBuffer 50s`).

## Cara Build APK

### Opsi A — Tanpa Install Android Studio (GitHub Actions, Gratis)
1. Buat repository baru di GitHub.
2. Upload seluruh isi folder `LayarID-Android` ke repository tersebut (termasuk folder `.github/workflows/build-apk.yml`).
3. Buka tab **Actions** di GitHub → pilih workflow **Build LayarID APK** → tunggu ±2–3 menit sampai selesai.
4. Klik hasilnya lalu unduh **LayarID-APK** (berisi `app-debug.apk`), pindahkan ke HP, dan install.

### Opsi B — Menggunakan Android Studio di Komputer
1. Buka **Android Studio** → **Open** → pilih folder `LayarID-Android`.
2. Tunggu **Gradle Sync** selesai.
3. Klik menu **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
