# MagicNote

Aplikasi catatan sederhana yang berjalan di browser dan Android. Tulis ide, warnai teks, sisipkan gambar dan link, lalu biarkan catatan tersimpan otomatis di perangkatmu.

## Identitas aplikasi

| Item | Nilai |
| --- | --- |
| Nama aplikasi | **MagicNote** |
| Package / applicationId | `com.altomedia.magicnote` |
| Version | `1.0.0` (versionCode `1`) |
| Android minimum | API 23 (Android 6) |
| Android target / compile | API 35 (Android 15) |
| Keystore | `android/keystore/ALTOMEDIA.jks` |
| Alias | `kdsmedia` |
| Masa berlaku sertifikat | 10.000 hari |
| Pemilik sertifikat | `CN=ALTOMEDIA, OU=Developer, O=ALTOMEDIA, L=Karawang, ST=Jawa Barat, C=ID` |

Sertifikat penandatangan:

- SHA-1: `2A:B4:39:CC:07:44:DF:98:36:BB:02:D7:36:17:14:D7:B9:2A:13:5F`
- SHA-256: `F3:A5:C1:EB:1D:2C:B0:C0:92:16:63:B1:19:00:02:7B:6A:A8:95:71:94:93:8F:99:3D:66:2C:C2:4D:67:C3:58`

Keystore dan kata sandinya **tidak disimpan di Git**. File `android/keystore/`, `android/keystore.properties`, dan `android/local.properties` diabaikan oleh `.gitignore`. Simpan salinan keystore di tempat aman; kehilangan file ini membuat aplikasi tidak bisa diperbarui dengan tanda tangan yang sama.

## Fitur

- Daftar catatan di halaman awal, lengkap dengan pencarian.
- Tombol **Baru** untuk membuat catatan dan **Pilih** untuk memilih catatan yang akan diedit atau dihapus.
- Halaman tulis dengan judul catatan dan tanggal otomatis.
- Ganti background kertas: 8 warna dan 4 motif (garis, kotak, titik, polos).
- Ganti font catatan: Lora, tulisan tangan, Poppins, Nunito, Merriweather, dan mesin tik.
- Warnai teks dengan 12 pilihan warna, plus tebal, miring, garis bawah, coret, dan daftar butir.
- Sisipkan link dengan teks tampilan sendiri.
- Sisipkan foto lewat unggah, tempel (paste), atau seret dan lepas (drag & drop). Gambar diperkecil otomatis agar hemat penyimpanan.
- Sisipkan tanggal hari ini ke dalam catatan.
- Ekspor catatan menjadi file `.txt`. Di browser file diunduh; di Android pengguna memilih lokasi penyimpanan.
- Tersimpan otomatis tanpa tombol simpan, termasuk saat berpindah halaman atau menutup aplikasi.
- Data disimpan di `localStorage` dan tetap ada setelah refresh maupun aplikasi ditutup, sampai catatan dihapus.
- Font dibundel lokal sehingga aplikasi tetap tampil sama saat offline.

## Menjalankan versi web

Tidak perlu build atau instalasi. Jalankan server statis dari folder ini:

```bash
python3 -m http.server 12000
```

Lalu buka `http://localhost:12000`.

## Build Android

Prasyarat: JDK 17 atau lebih baru, Android SDK platform 35, dan build-tools 35.0.0. Buat `android/local.properties` berisi lokasi SDK:

```properties
sdk.dir=/path/ke/Android/Sdk
```

Siapkan signing lokal (file ini diabaikan Git):

```properties
# android/keystore.properties
storeFile=keystore/ALTOMEDIA.jks
storePassword=...
keyAlias=kdsmedia
keyPassword=...
storeType=JKS
```

Build APK dan AAB release:

```bash
cd android
./gradlew assembleRelease bundleRelease
```

Hasil build:

- `android/app/build/outputs/apk/release/app-release.apk`
- `android/app/build/outputs/bundle/release/app-release.aab`

Verifikasi tanda tangan:

```bash
$ANDROID_HOME/build-tools/35.0.0/apksigner verify --print-certs \
  android/app/build/outputs/apk/release/app-release.apk
```

## Struktur

- `index.html` — halaman awal dan halaman tulis.
- `styles.css` — tampilan kertas bergaris, kartu catatan, toolbar, dialog, dan layout responsif.
- `app.js` — penyimpanan lokal, autosave, routing, editor, format teks, link, gambar, background, tanggal, dan ekspor.
- `fonts.css`, `fonts/` — font yang dibundel lokal beserta lisensi SIL OFL.
- `manifest.webmanifest`, `icons/` — identitas PWA dan ikon aplikasi.
- `android/` — proyek Android WebView, resource, ikon launcher, dan konfigurasi signing lokal yang tidak di-commit.
- `AGENTS.md` — catatan arsitektur untuk pengembangan berikutnya.

## Catatan penyimpanan

Catatan disimpan di browser dengan kunci `magicnotes.v1`. Di Android, WebView memakai origin `https://magicnote.local` dan penyimpanan aplikasi, sehingga data tetap ada setelah aplikasi ditutup atau diperbarui. Menghapus data aplikasi atau meng-uninstal aplikasi akan menghapus catatan. Gambar disimpan sebagai data URL yang sudah dikompresi, dan aplikasi akan menampilkan peringatan jika ruang penyimpanan penuh.
