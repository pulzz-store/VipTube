# VipTube — Nonton YouTube & Dengar Musik Tanpa Iklan

Proyek Android (Kotlin + Jetpack Compose + Media3/ExoPlayer + Room + WorkManager + NewPipeExtractor) yang siap dikompilasi menjadi APK langsung via **GitHub Actions** tanpa PC lokal.

## Cara Build APK di GitHub Actions
1. Ekstrak seluruh isi ZIP ini ke repository GitHub baru (branch `main`).
2. Buka tab **Actions** → pilih workflow **Build & Release VipTube APK** → tunggu selesai.
3. Unduh file `.apk` dari bagian **Artifacts** (`VipTube-APK`).
4. Untuk membuat rilis otomatis agar fitur **Cek Update** di menu Koleksi aktif, buat tag versi misalnya `v1.0.0` di GitHub (`Releases` → `Draft a new release` / push tag `v1.0.0`).

## Konfigurasi Opsional
- **Endpoint Cek Update:** Ubah `GITHUB_OWNER` dan `GITHUB_REPO` di `app/build.gradle.kts`.
- **Signing APK Release:** Tambahkan secrets berikut di Settings → Secrets and variables → Actions:
  - `KEYSTORE_BASE64`
  - `STORE_PASSWORD`
  - `KEY_ALIAS`
  - `KEY_PASSWORD`
  Jika tidak diisi, workflow otomatis mem-build **Debug APK** yang tetap siap dipasang.
- **Ringkas AI (BYOK):** Masukkan Gemini API Key milik sendiri di menu **Koleksi → Pengaturan AI**. Tanpa API Key, tombol **Ringkas AI** & **Tanya Gemini** akan otomatis mengarahkan ke aplikasi/web Gemini.

## Catatan Kejujuran
- Ekstraksi YouTube memakai `NewPipeExtractor` (tanpa API resmi Google). Perubahan sisi server YouTube dapat memerlukan pembaruan versi `newpipeExtractor` di `gradle/libs.versions.toml`.
- Fitur Login Akun Google sengaja tidak memaksa WebView/cookie scraping karena risiko keamanan & suspend akun; seluruh Playlist, Tonton Nanti, Riwayat, dan Langganan berjalan 100% lokal (Room DB) dengan fitur backup/restore JSON.
