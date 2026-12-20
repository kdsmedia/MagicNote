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
  "versionName": "1.2.3",
  "apkUrl": "https://raw.githubusercontent.com/kdsmedia/MagicNote/main/ALTOMEDIA/MagicNote-1.2.3.apk",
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

### Login admin dengan Google

Panel hanya membuka daftar kunci setelah login Google dengan akun **appsidhanie@gmail.com**. Akun Google lain ditolak, dan email harus terverifikasi. Login memakai **Firebase Authentication** dengan konfigurasi web di `admin/firebase-config.js`.

Siapkan Firebase satu kali:

1. Buka Firebase Console project **magicnotes-32d73**.
2. Buka **Authentication**, klik **Get started** jika belum aktif, lalu buka **Sign-in method**, aktifkan provider **Google**, dan isi support email.
3. Buka **Authentication → Settings → Authorized domains**, lalu tambahkan:
   - `kdsmedia.github.io`
   - `localhost` (biasanya sudah ada untuk uji lokal)
4. Pastikan konfigurasi web di `admin/firebase-config.js` cocok dengan project Firebase. API key web Firebase memang publik; keamanan data diatur lewat Auth domain, provider, dan security rules. Jika API key dibatasi, izinkan `https://kdsmedia.github.io/*` dan `http://localhost:12000/*` di Google Cloud API key restrictions.

Workflow `Deploy ALTOMEDIA admin panel` berjalan otomatis saat `ALTOMEDIA/admin/**` berubah di `main`, atau bisa dijalankan manual lewat **Actions → Deploy ALTOMEDIA admin panel → Run workflow**.

Catatan `google-services.json`: file yang ditambahkan di root memakai package Android `com.altomedia.magicnotes`, sedangkan aplikasi ini memakai `com.altomedia.magicnote`. File itu tidak dipakai panel web dan belum cocok untuk build Android. Jika ingin memakai Firebase di aplikasi Android, daftarkan ulang app Android dengan package yang benar di Firebase Console lalu letakkan `google-services.json` yang baru di `android/app/`.

Fitur panel:

- login Google khusus `appsidhanie@gmail.com`
- tambah kunci
- edit label dan nilai kunci
- hapus kunci
- aktifkan/nonaktifkan kunci
- simpan langsung ke `ALTOMEDIA/gemini-keys.json`

> Login Google di halaman statis hanya membatasi antarmuka. Penentu keamanan sebenarnya tetap GitHub token dan izin repository. Jangan membagikan token, dan gunakan token fine-grained yang hanya punya akses ke repository ini.

### Peringatan keamanan

`gemini-keys.json` berada di repository publik. Siapa pun dapat membaca kunci yang disimpan di sana. Untuk produksi, gunakan repository privat, backend proxy, atau secret manager. Jangan menyimpan kunci dengan billing tidak terbatas di repository publik.
