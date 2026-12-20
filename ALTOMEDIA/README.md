# ALTOMEDIA

Folder ini adalah sumber pembaruan OTA MagicNote dan panel admin Gemini.

## Rilis OTA

Aplikasi memeriksa:

`https://raw.githubusercontent.com/kdsmedia/MagicNote/main/ALTOMEDIA/latest.json`

Alur rilis:

1. Naikkan `versionCode` dan `versionName` di `android/app/build.gradle`. Pastikan `compileSdk`/`targetSdk` mengikuti syarat Google Play (saat ini 36).
2. Build APK release yang ditandatangani dengan keystore ALTOMEDIA.
3. Salin APK ke folder ini dengan nama `MagicNote-<versi>.apk`. Ikon listing Play Store ada di `icon-512.png`.
4. Hitung SHA-256 APK.
5. Perbarui `latest.json`:

```json
{
  "versionCode": 6,
  "versionName": "1.3.0",
  "apkUrl": "https://raw.githubusercontent.com/kdsmedia/MagicNote/main/ALTOMEDIA/MagicNote-1.3.0.apk",
  "sha256": "<sha256-apk>",
  "size": 12345678,
  "changelog": "Perbaikan dan fitur terbaru.",
  "mandatory": false
}
```

6. Commit dan push ke `main`.

Aplikasi akan membandingkan `versionCode` dengan versi terpasang, menampilkan popup, mengunduh APK, memeriksa SHA-256 dan tanda tangan APK, lalu membuka installer Android. Android tetap meminta konfirmasi pengguna saat memasang APK; aplikasi tidak bisa memasang diam-diam tanpa izin khusus perangkat.

Hapus APK versi lama dari folder ini setelah rilis baru stabil agar repository tidak membengkak.

## Panel admin Gemini

Buka `admin/index.html` melalui GitHub Pages setelah workflow `Deploy ALTOMEDIA admin panel` berjalan:

`https://kdsmedia.github.io/MagicNote/`

Panel memakai GitHub Contents API dan membutuhkan fine-grained personal access token dengan izin **Contents: Read and write** untuk repository ini. Token disimpan hanya di `sessionStorage` tab browser.

Fitur panel:

- tambah kunci
- edit label dan nilai kunci
- hapus kunci
- aktifkan/nonaktifkan kunci
- simpan langsung ke `ALTOMEDIA/gemini-keys.json`

### Peringatan keamanan

`gemini-keys.json` berada di repository publik. Siapa pun dapat membaca kunci yang disimpan di sana. Untuk produksi, gunakan repository privat, backend proxy, atau secret manager. Jangan menyimpan kunci dengan billing tidak terbatas di repository publik.
