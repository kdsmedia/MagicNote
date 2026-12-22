# ALTOMEDIA

Folder ini adalah sumber pembaruan OTA MagicNote dan panel admin Firebase.

## Rilis OTA

Aplikasi memeriksa:

`https://raw.githubusercontent.com/kdsmedia/MagicNote/main/ALTOMEDIA/latest.json`

Alur rilis:

1. Naikkan `versionCode` dan `versionName` di `android/app/build.gradle`. Pastikan `compileSdk`/`targetSdk` mengikuti syarat Google Play (saat ini 36).
2. Build APK release yang ditandatangani dengan keystore ALTOMEDIA.
3. Salin APK ke folder ini dengan nama `MagicNote-<versi>.apk`, lalu commit dengan `git add -f` karena `*.apk` diabaikan Git. Unggah APK yang sama sebagai asset GitHub Release untuk URL cadangan. Ikon listing Play Store ada di `icon-512.png`.
4. Hitung SHA-256 APK.
5. Perbarui `latest.json`:

```json
{
  "versionCode": 23,
  "versionName": "1.4.9",
  "apkUrl": "https://raw.githubusercontent.com/kdsmedia/MagicNote/main/ALTOMEDIA/MagicNote-1.4.9.apk",
  "apkUrlFallback": "https://github.com/kdsmedia/MagicNote/raw/main/ALTOMEDIA/MagicNote-1.4.9.apk",
  "sha256": "8f05fd2448b1557ccfe1456d435895443a9e73b54f4f97e443270cf6c51bb510",
  "size": 53093335,
  "changelog": "Profil pengguna memiliki Tentang Aplikasi, Kebijakan Privasi, Disclaimer, dan Syarat & Ketentuan; perbaikan penyimpanan, pengingat, gambar, dan privasi.",
  "mandatory": true
}
```

6. Commit dan push ke `main`.

Aplikasi akan membandingkan `versionCode` dengan versi terpasang, menampilkan popup, mengunduh APK, memeriksa SHA-256 dan tanda tangan APK, lalu membuka installer Android. Android tetap meminta konfirmasi pengguna saat memasang APK; aplikasi tidak bisa memasang diam-diam tanpa izin khusus perangkat.

Hapus APK versi lama dari folder ini setelah rilis baru stabil agar repository tidak membengkak.

## Panel admin Firebase

Buka `admin/index.html` melalui GitHub Pages setelah workflow `Deploy ALTOMEDIA admin panel` berjalan:

`https://kdsmedia.github.io/MagicNote/`

Panel memakai Firebase Authentication (Google) dan Firestore dari project `magicnotes-32d73`, sama dengan aplikasi Android dan MagicNaskah. Tidak ada token GitHub yang disimpan di browser.

### Login admin dengan Google

Panel hanya membuka data setelah login Google dengan akun **appsidhanie@gmail.com**. Akun Google lain ditolak, dan email harus terverifikasi. Login memakai **Firebase Authentication** dengan konfigurasi web di `admin/firebase-config.js`.

Siapkan Firebase satu kali:

1. Buka Firebase Console project **magicnotes-32d73**.
2. Buka **Authentication**, klik **Get started** jika belum aktif, lalu buka **Sign-in method**, aktifkan provider **Google**, dan isi support email.
3. Buka **Authentication → Settings → Authorized domains**, lalu tambahkan:
   - `kdsmedia.github.io`
   - `localhost` (biasanya sudah ada untuk uji lokal)
4. Aktifkan **Firestore Database**. Firebase Storage tidak dipakai.
5. Deploy aturan dari root repository:

```bash
firebase deploy --only firestore:rules
```

6. Pastikan konfigurasi web di `admin/firebase-config.js` cocok dengan project Firebase. API key web Firebase memang publik; keamanan data diatur lewat Auth domain, provider, dan security rules.

Workflow `Deploy ALTOMEDIA admin panel` berjalan otomatis saat `ALTOMEDIA/admin/**` berubah di `main`, atau bisa dijalankan manual lewat **Actions → Deploy ALTOMEDIA admin panel → Run workflow**.

### Login Google Android

`android/app/google-services.json` harus memuat OAuth client Android untuk package `com.altomedia.magicnotes` dengan SHA-1 rilis:

`2A:B4:39:CC:07:44:DF:98:36:BB:02:D7:36:17:14:D7:B9:2A:13:5F`

Tambahkan SHA-1 tersebut di Firebase Console → Project settings → Android app, lalu unduh ulang `google-services.json`. Untuk build debug, tambahkan juga SHA-1 debug perangkat pengembangan.

### Fitur panel

- **Pengguna**: daftar email, nama, jumlah catatan, waktu aktif terakhir, status aktif/nonaktif.
- **Hapus profil & nonaktifkan**: mengosongkan metadata profil dan menonaktifkan akun di aplikasi. Catatan lokal pengguna tidak terhapus.
- **ALTO · Kunci Gemini**: tambah/edit/hapus kunci, aktifkan/nonaktifkan, atur model dan system prompt. Pengaturan publik disimpan di `config/altoPublic`; kunci disimpan di `config/altoSecrets` yang hanya dapat dibaca admin.

### ALTO

ALTO memakai `config/altoPublic` untuk pengaturan publik dan `config/altoSecrets` untuk kunci Gemini, lalu memanggil Gemini dari aplikasi. Kunci aktif dicoba bergantian jika Gemini menolak permintaan. Kunci Firestore tidak lagi dapat dibaca pengguna biasa; kunci default yang tertanam di APK tetap harus dibatasi ke package Android/SHA-1, dipantau pemakaiannya, dan untuk produksi sebaiknya dipindahkan ke backend proxy/Cloud Functions.

Tidak ada Firebase Storage. Backup catatan dilakukan lewat file ZIP lokal dari menu **Backup** di aplikasi.

### Peringatan keamanan

Jangan commit service-account JSON, private key, GitHub token, atau kunci produksi. Untuk aplikasi publik, pindahkan pemanggilan Gemini ke backend agar kunci tidak pernah masuk ke perangkat.
