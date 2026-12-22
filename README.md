# MagicNote

Aplikasi catatan **native Android Kotlin** dengan versi web statis sebagai pendamping. Tulis ide, warnai teks, sisipkan gambar dan link, lalu biarkan catatan tersimpan otomatis di perangkatmu.

Seluruh layar MagicNote dibuat dengan Kotlin dan Android Views native. Satu layar, **MagicNaskah**, memakai WebView lokal agar tampilan dan fiturnya identik dengan `MagicNaskah.html`; aset HTML, Tailwind, dan konfigurasi Firebase dibundel di dalam APK.

## Identitas aplikasi

| Item | Nilai |
| --- | --- |
| Nama aplikasi | **MagicNote** |
| Package / applicationId | `com.altomedia.magicnotes` |
| Version | `1.4.14` (versionCode `28`) |
| Android minimum | API 23 (Android 6) |
| Android target / compile | API 36 (Android 16) |
| Keystore | `android/keystore/ALTOMEDIA.jks` |
| Alias | `kdsmedia` |
| Masa berlaku sertifikat | 10.000 hari |
| Pemilik sertifikat | `CN=ALTOMEDIA, OU=Developer, O=ALTOMEDIA, L=Karawang, ST=Jawa Barat, C=ID` |

> **Catatan migrasi package:** package berubah dari `com.altomedia.magicnote` menjadi `com.altomedia.magicnotes` agar cocok dengan Firebase. Android menganggap package baru sebagai aplikasi terpisah, jadi catatan lama tidak otomatis pindah. Rilis 1.3.2 dan seterusnya memakai package baru; ekspor/impor backup untuk memindahkan catatan dari versi lama.

Sertifikat penandatangan:

- SHA-1: `2A:B4:39:CC:07:44:DF:98:36:BB:02:D7:36:17:14:D7:B9:2A:13:5F`
- SHA-256: `F3:A5:C1:EB:1D:2C:B0:C0:92:16:63:B1:19:00:02:7B:6A:A8:95:71:94:93:8F:99:3D:66:2C:C2:4D:67:C3:58`

File keystore `android/keystore/ALTOMEDIA.jks` disimpan di repository ini atas permintaan pemilik. Kata sandi keystore (`android/keystore.properties`) dan `android/local.properties` tetap tidak disimpan di Git. **Karena repository ini publik, keystore tersebut harus dianggap terekspos**; siapa pun yang mengunduhnya berpotensi menandatangani APK atas nama aplikasi ini. Untuk aplikasi produksi baru, gunakan keystore baru dan simpan di tempat aman.

## Fitur Android native

- Halaman awal berisi daftar catatan, pencarian, penyematan (pin), folder, tag, filter, dan pengurutan.
- **Tutorial langkah demi langkah** di menu **Lainnya** dan tombol **Lihat tutorial** di halaman kosong, mencakup menulis, format, link, foto, tanggal, ekspor, backup, ALTO, dan keamanan.
- Tombol **Baru** untuk membuat catatan dan **Pilih** untuk masuk mode pilih banyak.
- Mode pilih: pilih semua, edit satu catatan, pindahkan ke Sampah, atau batal.
- Sampah dengan pemulihan, hapus permanen, dan aksi **Urungkan** setelah menghapus.
- Backup semua catatan + gambar ke satu file ZIP dan restore dari ZIP.
- **Login Google** memakai tombol Google resmi dengan ikon Google untuk profil pengguna, panel admin, dan ALTO. Tombol **Profil** di halaman utama membuka nama/email akun, tombol **Keluar**, serta **Tentang Aplikasi**, **Kebijakan Privasi**, **Disclaimer**, dan **Syarat & Ketentuan**; menu **Lainnya** juga menyediakan aksi profil dan logout. Catatan tetap disimpan lokal; tidak ada Firebase Storage.
- **Panel admin di dalam aplikasi** khusus `appsidhanie@gmail.com`. Panel terbuka otomatis setelah admin login, tetapi admin tetap bisa menutupnya dan memakai MagicNote sebagai pengguna biasa.
- Panel admin dapat melihat pengguna, menonaktifkan/mengaktifkan akun, mengosongkan profil cloud, dan mengelola kunci Gemini ALTO.
- **ALTO**, asisten menulis yang membaca catatan: lanjutkan tulisan, perbaiki, ringkas, sarankan judul/tag, dan tanya jawab tentang catatan.
- **LIRIK**: tombol di editor untuk mengubah ide/teks catatan menjadi lirik lagu utuh. Isi BPM dan genre/suasana, lalu tekan **Jadikan Lirik**; ALTO memakai master lirik dengan aturan rima dan ketukan yang konsisten.
- **MagicNaskah**: studio naskah film dengan tampilan dan fitur yang sama seperti `MagicNaskah.html`. Tersedia 31 gaya visual, 50 foto referensi pemeran, thumbnail poster, gambar dan video per adegan, filter episode, riwayat proyek, chat ALTO, panel admin, serta unduhan `.TXT`. MagicNote dan MagicNaskah memakai project Firebase `magicnotes-32d73` yang sama; login Google cukup sekali dan akun/UID yang dipakai identik.
- Impor catatan dari file `.txt` atau `.md`; judul diambil dari heading Markdown, nama file, atau baris pertama.
- Pengingat catatan dengan pemilih tanggal/jam dan notifikasi lokal (WorkManager).
- Kunci aplikasi dengan biometrik atau kunci layar perangkat.
- Widget layar utama berisi tiga catatan terbaru dan tombol catatan baru.
- Catatan cepat dari widget dan terima teks dari menu **Bagikan** aplikasi lain.
- Template catatan: jurnal, rapat, belanja, ide konten, dan belajar.
- Halaman tulis dengan judul catatan dan tanggal dibuat/diperbarui otomatis.
- Ganti background kertas: 8 warna dan 4 motif (garis, kotak, titik, polos).
- Ganti font catatan: Lora, tulisan tangan, Poppins, Nunito, Merriweather, dan mesin tik.
- Warnai teks dengan 14 pilihan warna, plus tebal, miring, garis bawah, dan coret.
- Sisipkan link dengan teks tampilan sendiri; link bisa diketuk untuk membuka browser/aplikasi terkait.
- Sisipkan foto dari galeri. Gambar diperkecil otomatis agar hemat penyimpanan.
- Sisipkan tanggal hari ini ke dalam catatan.
- Iklan AdMob: banner di bagian bawah beranda dan interstitial dengan jeda minimal 3 menit setelah menutup catatan; iklan tidak muncul saat menulis.
- Ekspor catatan ke TXT, Markdown, HTML, PDF, atau Word (.doc) lewat pemilih file Android (SAF), plus bagikan lewat aplikasi lain. PDF mempertahankan judul, teks berwarna, tebal/miring, tautan, dan gambar yang sudah diperkecil agar muat di halaman.
- Ringkasan ekstraktif lokal untuk mengambil tiga kalimat terpenting.
- Checklist cepat dan blok kode monospace.
- Dikte suara ke dalam catatan lewat pengenal suara perangkat.
- Pindai teks dari gambar dengan ML Kit on-device (model dibundel, tanpa internet).
- **Pembaruan OTA** (khusus APK langsung): cek `ALTOMEDIA/latest.json`, popup **Update Aplikasi**, unduh APK, verifikasi SHA-256 + tanda tangan, lalu buka installer Android. Build Play memakai pembaruan Google Play dan tidak meminta izin pemasangan APK.
- **Panel admin** utama ada di dalam aplikasi dan hanya bisa dibuka akun admin. Panel web GitHub Pages tetap tersedia sebagai cadangan, dengan login Google yang dibatasi ke akun yang sama.
- Tersimpan otomatis tanpa tombol simpan, termasuk saat aplikasi dipindah ke background.
- Cari & ganti teks di editor dengan sorotan semua hasil, cari berikutnya, ganti, dan ganti semua.
- Statistik langsung di bawah editor: jumlah kata, karakter, dan estimasi waktu baca.
- Ekspor catatan menjadi gambar PNG 1080 px dengan judul, tanggal, kertas, font, dan isi catatan.
- Mode fokus untuk menyembunyikan judul, toolbar, dan metadata agar ruang menulis lebih lega.
- Duplikat catatan untuk membuat salinan lengkap dengan format, folder, dan tag.
- **Tanpa batas jumlah karakter.** Tidak ada `maxLength`, `LengthFilter`, atau pemotongan isi catatan. Judul dan isi disimpan sebagai `TEXT` di SQLite.
- Data disimpan di SQLite lokal dan tetap ada setelah aplikasi ditutup, di-refresh, atau dibuka kembali, sampai catatan dihapus.
- Font dibundel lokal sehingga tampilan tetap sama saat offline.
- Fitur inti bekerja offline; OCR dan font berjalan on-device. Build APK langsung memakai HTTPS ke `raw.githubusercontent.com` dan izin `REQUEST_INSTALL_PACKAGES` untuk OTA; build Play tidak memakai keduanya untuk pembaruan.

## Build Android

Prasyarat: JDK 17 atau lebih baru, Android SDK platform 36, dan build-tools 36.0.0. Buat `android/local.properties` berisi lokasi SDK:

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

Build APK langsung dan AAB Play:

```bash
cd android
./gradlew assembleRelease        # APK langsung/OTA
./gradlew bundlePlayRelease      # AAB untuk Google Play
```

Hasil build:

- `android/app/build/outputs/apk/release/app-release.apk`
- `android/app/build/outputs/bundle/playRelease/app-playRelease.aab`

Varian `playRelease` menonaktifkan OTA dan menghapus izin `REQUEST_INSTALL_PACKAGES`; varian `release` tetap memakai OTA untuk kanal langsung. Jangan mengunggah APK langsung ke Play jika AAB sudah dipakai.

Artefak rilis:

- `ALTOMEDIA/MagicNote-1.4.14.apk` — APK OTA utama yang ditandatangani (di-commit dengan `git add -f`).
- `PAKET RILIS/01-APLIKASI/MagicNote-1.4.14.aab` — AAB Play Store.
- `ALTOMEDIA/latest.json` — metadata pembaruan, termasuk URL APK utama dan cadangan.
- `ALTOMEDIA/SHA256SUMS.txt` — checksum APK OTA.
- `PAKET RILIS/` — paket rilis lengkap: APK, AAB, ikon, feature graphic, screenshot, teks listing, halaman legal, dan artikel blog.
- `ALTOMEDIA/icon-512.png` — ikon aplikasi 512×512 untuk listing Play Store.

APK universal berukuran sekitar 53 MB karena model OCR ML Kit dibundel untuk pemakaian offline; AAB sekitar 29 MB dan ukuran unduhan per perangkat lebih kecil setelah diproses Play Store.

## Ikon aplikasi

Ikon memakai adaptive icon Android: latar gradasi ungu, kertas catatan krem, dan sparkle emas. Sumber layer ada di `android/app/src/main/res/drawable-nodpi/`, sedangkan ikon 512×512 untuk listing Play Store ada di `ALTOMEDIA/icon-512.png`.

## Pembaruan OTA

Pada build APK langsung, MagicNote memeriksa:

`https://raw.githubusercontent.com/kdsmedia/MagicNote/main/ALTOMEDIA/latest.json`

Jika `versionCode` di metadata lebih baru, aplikasi menampilkan popup dengan tombol **Update Aplikasi**. Setelah ditekan, APK diunduh dari `ALTOMEDIA` (dengan asset GitHub Release sebagai cadangan), diperiksa SHA-256 dan sertifikat penandatangannya, lalu installer Android dibuka. Android tetap meminta konfirmasi pemasangan dari pengguna; ini batasan keamanan Android, bukan unduhan diam-diam.

Untuk merilis versi baru, ikuti `ALTOMEDIA/README.md`: naikkan versi, build APK bertanda tangan, salin ke `ALTOMEDIA`, perbarui `latest.json`, lalu push ke `main`. Build Play memakai `bundlePlayRelease` dan tidak menjalankan OTA; pembaruan dipasang melalui Google Play.

## Login Google dan profil cloud

MagicNote memakai Firebase Authentication dengan provider Google. Setelah pengguna masuk, aplikasi menulis profil ke Firestore `users/{uid}` (email, nama, foto, jumlah catatan, waktu aktif, status nonaktif). Data ini dipakai panel admin dan sinkronisasi status akun.

Catatan tetap disimpan lokal di SQLite dan aplikasi tetap bisa dipakai tanpa login. ALTO dapat dipakai tanpa login memakai kunci default yang tertanam; login diperlukan untuk panel admin, profil cloud, dan fitur cloud MagicNaskah. **Firebase Storage tidak dipakai**; backup catatan dilakukan lewat file ZIP lokal dari menu **Backup**.

Prasyarat Firebase:

1. Aktifkan **Authentication → Google**.
2. Aktifkan **Firestore Database**. Firebase Storage tidak diperlukan.
3. Deploy aturan keamanan dari repository:

```bash
firebase deploy --only firestore:rules
```

Aturan ada di `firestore.rules`; konfigurasi project ada di `.firebaserc` dan `firebase.json`. File `storage.rules` sudah dihapus karena fitur Storage tidak dipakai.

Admin dapat menonaktifkan akun lewat panel di aplikasi. Aplikasi akan keluar saat sinkronisasi berikutnya. Penghapusan akun Firebase Auth sepenuhnya memerlukan Admin SDK/Cloud Functions; panel hanya mengosongkan profil cloud dan menonaktifkan akun.

## Panel admin di aplikasi

- Hanya akun `appsidhanie@gmail.com` yang lolos pemeriksaan admin. Pemeriksaan dilakukan di aplikasi dan aturan Firestore; akun lain tidak melihat menu **Panel Admin** dan tidak bisa membuka activity panel.
- Setelah admin login, panel admin terbuka otomatis. Tombol **Catatan Saya** menutup panel agar admin bisa memakai aplikasi seperti pengguna biasa.
- Panel berisi daftar pengguna, status aktif/nonaktif, jumlah catatan, waktu aktif terakhir, aksi kosongkan profil/nonaktifkan, serta pengaturan ALTO (model, system prompt, dan kunci Gemini).
- Akun admin tidak bisa menonaktifkan atau menghapus datanya sendiri dari panel.
- Tidak ada Firebase Storage; panel tidak mengunduh atau menyimpan file backup.
- Panel web `https://kdsmedia.github.io/MagicNote/` tetap ada sebagai cadangan, tetapi bukan lagi panel utama.

## ALTO

ALTO adalah asisten menulis di editor. Tombol **ALTO** membuka pilihan:

- Lanjutkan tulisan
- Perbaiki tulisan
- Ringkas catatan
- Sarankan judul
- Sarankan tag
- Tanya ALTO tentang catatan ini

ALTO mengirim judul, isi catatan, dan teks yang dipilih ke Gemini. Hasil ditampilkan sebagai saran; pengguna memilih **Sisipkan**, **Ganti teks**, **Salin**, atau **Batal**. ALTO tidak mengubah catatan tanpa persetujuan.

Konfigurasi publik ALTO disimpan di Firestore `config/altoPublic`:

```json
{
  "enabled": true,
  "model": "gemini-flash-lite-latest",
  "systemPrompt": "Kamu adalah ALTO..."
}
```

Kunci Gemini disimpan terpisah di `config/altoSecrets`, yang hanya dapat dibaca dan ditulis admin:

```json
{
  "keys": [
    { "id": "...", "label": "ALTO utama", "key": "AIza...", "active": true }
  ]
}
```

`config/alto` lama tetap dipertahankan untuk kompatibilitas MagicNote 1.4.8 dan migrasi. Dokumen ini masih dapat dibaca pengguna yang login, tetapi setelah migrasi tidak lagi berisi kunci. Panel **ALTO · Kunci Gemini** menulis pengaturan publik ke `config/altoPublic` dan `config/alto`, lalu menulis kunci ke `config/altoSecrets`. Kunci aktif dipakai bergantian jika Gemini menolak permintaan (401/403/429/5xx). Setelah semua pengguna memakai 1.4.9+, akses baca `config/alto` dapat dipersempit menjadi admin-only.

Setelah deploy aturan baru, buka panel admin dan tekan **Simpan ALTO** sekali. Langkah ini memindahkan kunci lama dari `config/alto` ke `config/altoSecrets` dan menghapus kunci dari dokumen lama.

> **Peringatan keamanan:** kunci default yang tertanam di APK tetap dapat diekstrak karena aplikasi memanggil Gemini langsung. Kunci Firestore di `config/altoSecrets` tidak lagi dikirim ke pengguna biasa. Batasi kunci Gemini ke package Android/SHA-1, pantau pemakaian, dan jangan memakai kunci dengan billing tak terbatas. Untuk produksi publik, pindahkan pemanggilan Gemini ke backend proxy/Cloud Functions agar kunci tidak pernah masuk ke perangkat.

## Panel admin

Panel statis tersedia di `ALTOMEDIA/admin/index.html` dan dideploy oleh workflow GitHub Pages ke:

`https://kdsmedia.github.io/MagicNote/`

Panel memakai Firebase Authentication (Google) dan hanya menerima `appsidhanie@gmail.com` dengan email terverifikasi. Data disimpan di Firestore, bukan lagi di file JSON publik.

Fitur panel:

- **Pengguna**: daftar pengguna, jumlah catatan, waktu aktif terakhir, aktif/nonaktif.
- **Hapus profil & nonaktifkan**: mengosongkan metadata profil dan menonaktifkan akun. Catatan lokal pengguna tidak terhapus.
- **ALTO · Kunci Gemini**: tambah, edit, hapus, aktifkan/nonaktifkan kunci; atur model dan system prompt.

Aturan Firestore membatasi tulis ke email admin; pemilik profil hanya boleh memperbarui metadata profilnya sendiri dan tidak bisa mengubah status nonaktif. Panel statis tetap bukan pengganti otorisasi server untuk operasi Admin SDK; untuk menghapus akun Auth, gunakan Cloud Functions. Firebase Storage tidak dipakai.

Jalankan test native:

```bash
cd android
./gradlew testDebugUnitTest
```

Test mencakup penyimpanan SQLite, folder/tag, Sampah, pengingat, preferensi kunci aplikasi, backup/restore, parser metadata OTA, checksum SHA-256, catatan sangat panjang, serialisasi rich text termasuk blok kode, validasi link/gambar, sisip link, sisip gambar, autosave, penggantian lirik, pembukaan catatan dari widget, dan pembuatan catatan dari halaman awal. 57 test berjalan tanpa kegagalan.

Verifikasi tanda tangan:

```bash
$ANDROID_HOME/build-tools/36.0.0/apksigner verify --print-certs \
  android/app/build/outputs/apk/release/app-release.apk
```

## Menjalankan versi web

Versi web tetap tersedia untuk browser dan memakai `localStorage`:

```bash
python3 -m http.server 12000
```

Lalu buka `http://localhost:12000`.

## Struktur

- `android/` — aplikasi Android native Kotlin: `MainActivity`, `EditorActivity`, `NoteAdapter`, SQLite, editor rich text, paper drawable, font lokal, WorkManager untuk pengingat, BiometricPrompt untuk kunci aplikasi, widget layar utama, OTA updater, dan resource UI.
- `ALTOMEDIA/` — APK OTA terbaru, metadata `latest.json`, panel admin Gemini, dan panduan rilis.
- `.github/workflows/pages.yml` — deploy panel admin ke GitHub Pages.
- `index.html`, `styles.css`, `app.js` — versi web statis.
- `fonts.css`, `fonts/` — font web (woff2) beserta lisensi SIL OFL.
- `android/app/src/main/assets/fonts/` — font TTF untuk aplikasi Android.
- `manifest.webmanifest`, `icons/` — identitas PWA dan ikon web.
- `AGENTS.md` — catatan arsitektur untuk pengembangan berikutnya.

## Catatan penyimpanan

Android menyimpan catatan di database SQLite `magicnote.db` versi 2 (tabel `notes`) di penyimpanan internal aplikasi. Skema versi 2 menambahkan folder, tag, Sampah (`deleted_at`), pengingat, dan penanda catatan privat; database versi 1 dimigrasikan tanpa menghapus catatan. Gambar disimpan di `files/images/` dan direferensikan dari isi catatan. Menghapus data aplikasi atau meng-uninstal aplikasi akan menghapus catatan. Versi web menyimpan catatan di `localStorage` dengan kunci `magicnotes.v1`; data web dan data Android terpisah karena merupakan dua aplikasi berbeda.

Folder `STORAGE/` di repository hanya berisi dokumentasi dan tidak dipakai saat aplikasi berjalan. Aplikasi Android tidak bisa menulis ke folder repository; data runtime tetap berada di SQLite dan `files/images/` di sandbox aplikasi. Lihat `STORAGE/README.md` untuk rincian format backup dan batas sinkronisasi akun.
