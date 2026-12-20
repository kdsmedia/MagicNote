# MagicNote

Aplikasi catatan **native Android Kotlin** dengan versi web statis sebagai pendamping. Tulis ide, warnai teks, sisipkan gambar dan link, lalu biarkan catatan tersimpan otomatis di perangkatmu.

Aplikasi Android **bukan WebView**. Seluruh layar, editor, penyimpanan, dan ekspor dibuat dengan Kotlin dan Android Views native.

## Identitas aplikasi

| Item | Nilai |
| --- | --- |
| Nama aplikasi | **MagicNote** |
| Package / applicationId | `com.altomedia.magicnote` |
| Version | `1.1.0` (versionCode `2`) |
| Android minimum | API 23 (Android 6) |
| Android target / compile | API 35 (Android 15) |
| Keystore | `android/keystore/ALTOMEDIA.jks` |
| Alias | `kdsmedia` |
| Masa berlaku sertifikat | 10.000 hari |
| Pemilik sertifikat | `CN=ALTOMEDIA, OU=Developer, O=ALTOMEDIA, L=Karawang, ST=Jawa Barat, C=ID` |

Sertifikat penandatangan:

- SHA-1: `2A:B4:39:CC:07:44:DF:98:36:BB:02:D7:36:17:14:D7:B9:2A:13:5F`
- SHA-256: `F3:A5:C1:EB:1D:2C:B0:C0:92:16:63:B1:19:00:02:7B:6A:A8:95:71:94:93:8F:99:3D:66:2C:C2:4D:67:C3:58`

File keystore `android/keystore/ALTOMEDIA.jks` disimpan di repository ini atas permintaan pemilik. Kata sandi keystore (`android/keystore.properties`) dan `android/local.properties` tetap tidak disimpan di Git. **Karena repository ini publik, keystore tersebut harus dianggap terekspos**; siapa pun yang mengunduhnya berpotensi menandatangani APK atas nama aplikasi ini. Untuk aplikasi produksi baru, gunakan keystore baru dan simpan di tempat aman.

## Fitur Android native

- Halaman awal berisi daftar catatan, pencarian, penyematan (pin), folder, tag, filter, dan pengurutan.
- Tombol **Baru** untuk membuat catatan dan **Pilih** untuk masuk mode pilih banyak.
- Mode pilih: pilih semua, edit satu catatan, pindahkan ke Sampah, atau batal.
- Sampah dengan pemulihan, hapus permanen, dan aksi **Urungkan** setelah menghapus.
- Backup semua catatan + gambar ke satu file ZIP dan restore dari ZIP.
- Pengingat catatan dengan pemilih tanggal/jam dan notifikasi lokal (WorkManager).
- Kunci aplikasi dengan biometrik atau kunci layar perangkat.
- Widget layar utama berisi tiga catatan terbaru dan tombol catatan baru.
- Catatan cepat dari widget dan terima teks dari menu **Bagikan** aplikasi lain.
- Template catatan: jurnal, rapat, belanja, ide konten, dan belajar.
- Halaman tulis dengan judul catatan dan tanggal dibuat/diperbarui otomatis.
- Ganti background kertas: 8 warna dan 4 motif (garis, kotak, titik, polos).
- Ganti font catatan: Lora, tulisan tangan, Poppins, Nunito, Merriweather, dan mesin tik.
- Warnai teks dengan 14 pilihan warna, plus tebal, miring, garis bawah, dan coret.
- Sisipkan link dengan teks tampilan sendiri.
- Sisipkan foto dari galeri. Gambar diperkecil otomatis agar hemat penyimpanan.
- Sisipkan tanggal hari ini ke dalam catatan.
- Ekspor catatan ke TXT, Markdown, HTML, PDF, atau Word (.doc) lewat pemilih file Android (SAF), plus bagikan lewat aplikasi lain.
- Ringkasan ekstraktif lokal untuk mengambil tiga kalimat terpenting.
- Checklist cepat dan blok kode monospace.
- Dikte suara ke dalam catatan lewat pengenal suara perangkat.
- Pindai teks dari gambar dengan ML Kit on-device (model dibundel, tanpa internet).
- Tersimpan otomatis tanpa tombol simpan, termasuk saat aplikasi dipindah ke background.
- **Tanpa batas jumlah karakter.** Tidak ada `maxLength`, `LengthFilter`, atau pemotongan isi catatan. Judul dan isi disimpan sebagai `TEXT` di SQLite.
- Data disimpan di SQLite lokal dan tetap ada setelah aplikasi ditutup, di-refresh, atau dibuka kembali, sampai catatan dihapus.
- Font dibundel lokal sehingga tampilan tetap sama saat offline.
- Tidak meminta izin internet. Aplikasi bekerja sepenuhnya offline; OCR dan font berjalan on-device.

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

Artefak rilis di `dist/`:

- `dist/MagicNote-1.1.0.apk`
- `dist/MagicNote-1.1.0.aab`
- `dist/SHA256SUMS.txt`

APK universal berukuran sekitar 47 MB karena model OCR ML Kit dibundel untuk pemakaian offline; AAB sekitar 23 MB dan ukuran unduhan per perangkat lebih kecil setelah diproses Play Store.

Jalankan test native:

```bash
cd android
./gradlew testDebugUnitTest
```

Test mencakup penyimpanan SQLite, folder/tag, Sampah, pengingat, preferensi kunci aplikasi, backup/restore, catatan sangat panjang, serialisasi rich text termasuk blok kode, sisip link, sisip gambar, autosave, dan pembuatan catatan dari halaman awal.

Verifikasi tanda tangan:

```bash
$ANDROID_HOME/build-tools/35.0.0/apksigner verify --print-certs \
  android/app/build/outputs/apk/release/app-release.apk
```

## Menjalankan versi web

Versi web tetap tersedia untuk browser dan memakai `localStorage`:

```bash
python3 -m http.server 12000
```

Lalu buka `http://localhost:12000`.

## Struktur

- `android/` — aplikasi Android native Kotlin: `MainActivity`, `EditorActivity`, `NoteAdapter`, SQLite, editor rich text, paper drawable, font lokal, WorkManager untuk pengingat, BiometricPrompt untuk kunci aplikasi, widget layar utama, dan resource UI.
- `index.html`, `styles.css`, `app.js` — versi web statis.
- `fonts.css`, `fonts/` — font web (woff2) beserta lisensi SIL OFL.
- `android/app/src/main/assets/fonts/` — font TTF untuk aplikasi Android.
- `manifest.webmanifest`, `icons/` — identitas PWA dan ikon web.
- `AGENTS.md` — catatan arsitektur untuk pengembangan berikutnya.

## Catatan penyimpanan

Android menyimpan catatan di database SQLite `magicnote.db` versi 2 (tabel `notes`) di penyimpanan internal aplikasi. Skema versi 2 menambahkan folder, tag, Sampah (`deleted_at`), pengingat, dan penanda catatan privat; database versi 1 dimigrasikan tanpa menghapus catatan. Gambar disimpan di `files/images/` dan direferensikan dari isi catatan. Menghapus data aplikasi atau meng-uninstal aplikasi akan menghapus catatan. Versi web menyimpan catatan di `localStorage` dengan kunci `magicnotes.v1`; data web dan data Android terpisah karena merupakan dua aplikasi berbeda.
