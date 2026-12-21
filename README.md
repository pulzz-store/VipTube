# VipTube — Ad-Free YouTube Client (Android)

Aplikasi Android **VipTube** bergaya YouTube Mobile (Dark Mode) tanpa iklan, berbasis **Kotlin + Jetpack Compose + Media3 (ExoPlayer) + [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor)**.

## Fitur Utama
- **100% Tanpa Iklan**: Memutar *direct stream* video/audio asli YouTube melalui ExoPlayer (bukan embed iframe).
- **Tampilan Dark Mode ala YouTube Mobile**: Tab `Beranda`, `Shorts`, `Langganan`, `Koleksi`, filter chips (`Semua`, `Musik`, `Game`, `Berita`, `Podcast`, `Live`), dan *mini-player* melayang.
- **SponsorBlock Otomatis**: Melewati segmen sponsor/intro/outro secara otomatis (bisa diaktifkan/nonaktifkan di `Koleksi > Pengaturan`).
- **ReturnYouTubeDislike**: Menampilkan perkiraan jumlah dislike asli video.
- **Background Play & Picture-in-Picture (PiP)**: Tetap putar audio saat aplikasi diminimize atau layar mati.
- **Unduh Video/Audio**: Simpan langsung ke penyimpanan HP lewat Android DownloadManager.
- **Tanpa Login Google**: Semua riwayat, tonton nanti, dan langganan disimpan lokal di HP.

## Cara Build APK Otomatis di GitHub (Tanpa PC)
1. Ekstrak `VipTube-Android.zip` lalu upload semua file & folder (termasuk folder `.github/`) ke repository GitHub baru kamu.
2. Buka tab **Actions** di repository GitHub tersebut.
3. Workflow **Build VipTube APK** akan otomatis berjalan (atau klik **Run workflow** jika perlu).
4. Setelah centang hijau selesai, klik hasil build tersebut lalu unduh **VipTube-APK** di bagian **Artifacts**.
5. Ekstrak dan install file `VipTube.apk` di HP Android kamu.

## Jika Suatu Saat YouTube Berubah / Error Ekstrak
Buka file `app/build.gradle.kts`, lalu perbarui versi baris ini ke rilis terbaru dari GitHub TeamNewPipe/NewPipeExtractor (contoh: `v0.27.2`):
```kotlin
implementation("com.github.teamnewpipe:NewPipeExtractor:v0.26.4")
```
Commit perubahan tersebut agar GitHub Actions otomatis membuat APK versi terbaru.

> **Catatan:** Proyek ini hanya untuk penggunaan pribadi & edukasi. Semua konten video bersumber langsung dari YouTube.
