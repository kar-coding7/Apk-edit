# Kiru Edit

Aplikasi Android sederhana untuk mengedit foto dan video langsung di HP (Kotlin + Jetpack Compose, gratis, tanpa API berbayar).

Saat ini proyek berada di **Tahap 1**:
- Pilih foto dari galeri HP.
- Hapus background otomatis menggunakan **ML Kit Subject Segmentation** (Google).
- Lihat pratinjau **Asli** vs **Transparan** (latar kotak-kotak).
- Simpan hasil sebagai **PNG transparan** ke folder `Pictures/KiruEdit`.

---

## Cara Unduh & Pasang APK dari HP (Tanpa PC)

Setiap ada pembaruan kode di branch `main`, **GitHub Actions** akan otomatis membuat file APK.

### Cara 1 — Paling Mudah (Lewat Halaman Releases)
1. Buka repo ini di browser HP (Chrome): `https://github.com/kar-coding7/Apk-edit`
2. Gulir ke bawah sampai menemukan menu **Releases** (atau buka tab **Releases**).
3. Buka rilis **Kiru Edit - Tahap 1 (Build Terbaru)**.
4. Ketuk file **`KiruEdit-tahap1-debug.apk`** untuk langsung mengunduh (tidak perlu ekstrak zip).
5. Buka file APK yang sudah terunduh. Jika HP meminta izin **Instal aplikasi tidak dikenal**, aktifkan sementara untuk Chrome/File Manager, lalu tekan **Instal**.

### Cara 2 — Lewat Tab Actions
1. Buka tab **Actions** di repo GitHub.
2. Pilih workflow **Build APK Kiru Edit** yang bertanda centang hijau.
3. Gulir ke bagian **Artifacts**, lalu unduh **`KiruEdit-tahap1-debug-apk`**.
4. File ini berbentuk `.zip` — ekstrak dulu di File Manager HP, lalu instal file `.apk` di dalamnya.

---

## Catatan Pertama Kali Memakai Aplikasi
- Model AI **ML Kit Subject Segmentation** berukuran kecil di APK karena file modelnya dikelola oleh **Google Play Services**.
- Saat **pertama kali** menekan **Hapus BG**, HP perlu terhubung ke internet sekali saja agar Google Play Services mengunduh model AI.
- Setelah terunduh, penghapusan background berjalan **langsung di HP (offline)** tanpa kuota dan tanpa mengirim foto ke server.
- Aplikasi otomatis mengecilkan foto beresolusi sangat besar (ke maks 1280–2048 px sesuai RAM HP) supaya HP kelas menengah tetap ringan dan tidak crash karena memori penuh.

---

## Penilaian Jujur Roadmap Fitur di HP Kelas Menengah

| Tahap | Fitur | Realistis di HP? | Catatan |
| --- | --- | --- | --- |
| **1** *(selesai, siap tes)* | Hapus background foto → PNG transparan | **Sangat realistis** | Cepat dan ringan. Catatan: library ML Kit Subject Segmentation masih berstatus `beta` dan butuh Google Play Services. |
| **2** | Naikkan kualitas foto 2x (model ringan) + sebelum/sesudah | **Realistis dengan batasan** | Model Real-ESRGAN ukuran penuh terlalu berat di HP. Nanti dipakai model ringan (compact) atau pemrosesan per petak (*tiling*) dengan batas resolusi input (mis. maks 512–720 px). |
| **3** | Hapus background video pendek + ganti warna/gambar | **Terbatas untuk video pendek** | ML Kit Subject Segmentation khusus foto diam, jadi video harus diproses frame per frame (disarankan maks 3–10 detik, 480p–720p). Di tepi rambut atau gerakan cepat mungkin terlihat sedikit berkedip (*flicker*). |
| **4** | Naikkan kualitas video pendek + progress & batal | **Kurang realistis untuk AI berat** | Video 10 detik 30 FPS = 300 frame. Memakai AI berat per frame di HP kelas menengah bisa memakan waktu belasan menit, HP panas, dan boros baterai. Solusi realistis nanti: batasi durasi/resolusi kecil atau gunakan filter GPU/upscale ringan. |
