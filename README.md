# Kiru Edit

Aplikasi Android sederhana untuk mengedit foto dan video langsung di HP (Kotlin + Jetpack Compose, gratis, tanpa API berbayar).

Saat ini proyek berada di **Tahap 2**:
- **Tahap 1 — Hapus Background** (tetap utuh): pilih foto, hapus background dengan ML Kit Subject Segmentation, simpan sebagai PNG transparan ke `Pictures/KiruEdit`.
- **Tahap 2 — Perjelas Foto 2x (Offline)**: naikkan resolusi foto 2x memakai model ringan **Real-ESRGAN (`realesr-general-x4v3`, lisensi BSD-3-Clause)** via LiteRT, diproses per potongan (*tile* 128×128 dengan padding 8 px agar sambungan halus & hemat RAM), lengkap dengan **progress bar**, **tombol Batal**, dan **slider perbandingan Sebelum / Sesudah 2x**.

---

## Cara Unduh & Pasang APK dari HP (Tanpa PC)

Setiap ada pembaruan kode di branch `main`, **GitHub Actions** otomatis membangun file APK terbaru.

### Cara 1 — Paling Mudah (Halaman Releases)
1. Buka repo ini di Chrome HP: `https://github.com/kar-coding7/Apk-edit`
2. Buka bagian **Releases** → **Kiru Edit - Tahap 2 (Build Terbaru)**.
3. Ketuk **`KiruEdit-tahap2-debug.apk`** untuk langsung mengunduh (tidak perlu ekstrak zip).
4. Instal seperti biasa (bisa langsung menimpa versi Tahap 1).

### Cara 2 — Tab Actions
1. Buka tab **Actions** → pilih workflow **Build APK Kiru Edit** yang bertanda hijau.
2. Di bagian **Artifacts**, unduh **`KiruEdit-tahap2-debug-apk`**, ekstrak `.zip`, lalu instal `.apk` di dalamnya.

---

## Cara Mengetes Tahap 2 di HP
1. **Tes Perjelas 2x**:
   - Pilih foto dari galeri (coba foto yang agak kecil/buram agar perbedaannya terlihat jelas).
   - Tekan **Perjelas 2x** (bisa dicoba saat **mode pesawat / offline** karena model ~3,4 MB sudah dibundel di APK).
   - Amati progress bar (`bagian X/Y • % • GPU/CPU`).
   - Coba juga tekan **Batal** di tengah proses untuk memastikan berhenti dengan rapi tanpa crash.
   - Setelah selesai, geser garis tengah pada tab **Bandingkan** untuk melihat perbedaan **Sebelum** vs **Sesudah 2x**, lalu coba tab **Asli** dan **Hasil 2x**.
   - Tekan **Simpan Hasil 2x (PNG)** lalu cek di galeri folder `Pictures/KiruEdit`.
2. **Tes Hapus BG (Pastikan Tidak Rusak)**:
   - Tekan **Hapus BG** pada foto yang sama atau foto lain.
   - Cek tab **Asli / Transparan** (kotak-kotak) dan simpan sebagai PNG transparan.

---

## Model & Lisensi
- Model **Real-ESRGAN (`realesr-general-x4v3`)** berasal dari [xinntao/Real-ESRGAN](https://github.com/xinntao/Real-ESRGAN) (versi mobile LiteRT oleh [litert-community/real-esrgan-x4v3-litert](https://huggingface.co/litert-community/real-esrgan-x4v3-litert)).
- Lisensi: **BSD 3-Clause** — lihat [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) dan `app/src/main/assets/LICENSE_REAL_ESRGAN.txt`.
- Agar HP kelas menengah tetap aman dari memori penuh dan tidak terlalu lama, input sebelum upscale 2x dibatasi otomatis ke maks 640 / 800 / 1024 px sesuai RAM HP (hasil 2x menjadi maks 1280 / 1600 / 2048 px).
- Aplikasi otomatis mencoba akselerasi **GPU** dan berpindah ke **CPU** jika driver GPU HP tidak mendukung.

---

## Penilaian Jujur Roadmap Fitur di HP Kelas Menengah

| Tahap | Fitur | Realistis di HP? | Catatan |
| --- | --- | --- | --- |
| **1** *(selesai)* | Hapus background foto → PNG transparan | **Sangat realistis** | Cepat dan ringan. Memakai ML Kit Subject Segmentation (beta) lewat Google Play Services. |
| **2** *(selesai, siap tes)* | Naikkan kualitas foto 2x (Real-ESRGAN compact) + sebelum/sesudah | **Realistis dengan batasan** | Berjalan offline penuh dengan model 3,4 MB per tile. Jika HP memakai fallback CPU, proses bisa memakan waktu lebih lama daripada GPU. |
| **3** | Hapus background video pendek + ganti warna/gambar | **Terbatas untuk video pendek** | Disarankan maks 3–10 detik, 480p–720p. Tepi objek bergerak mungkin sedikit berkedip (*flicker*). |
| **4** | Naikkan kualitas video pendek + progress & batal | **Kurang realistis untuk AI berat** | 10 detik 30 FPS = 300 frame; memakai AI per frame di HP kelas menengah sangat lambat dan membuat HP panas. |
