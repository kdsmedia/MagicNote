PAKET RILIS MAGICNOTE 1.4.14
============================

Paket ini berisi artefak aplikasi, aset grafis, materi listing, halaman legal, dan artikel blog untuk rilis MagicNote ke Google Play Store.

Ringkasan versi
- Nama: MagicNote
- Versi: 1.4.14
- versionCode: 28
- Package: com.altomedia.magicnotes
- Min SDK: 23 (Android 6.0)
- Target/compile SDK: 36
- Pengembang: ALTOMEDIA
- Email: altomediaindonesia@gmail.com


ISI PAKET
---------

PAKET RILIS/
├── 01-APLIKASI/
│   ├── MagicNote-1.4.14.aab        AAB untuk diunggah ke Google Play
│   ├── MagicNote-1.4.14.apk        APK kanal langsung/OTA
│   ├── SHA256SUMS.txt              Checksum APK dan AAB
│   ├── SIGNING-CERT.txt            Fingerprint sertifikat publik
│   └── VERSION.txt                 Informasi versi dan varian
├── 02-GRAPHICS/
│   ├── icon-512.png                Ikon Play Store 512x512
│   ├── feature-graphic-1024x500.png
│   └── screenshots/
│       ├── phone-01-beranda.png
│       ├── phone-02-tulis.png
│       ├── phone-03-fokus.png
│       ├── phone-04-pilih.png
│       └── phone-05-tutorial.png
├── 03-STORE-LISTING/
│   ├── 01-judul.txt
│   ├── 02-deskripsi-singkat.txt
│   ├── 03-deskripsi-lengkap.txt
│   ├── 04-whats-new.txt
│   ├── 05-kontak-dan-url.txt
│   ├── 06-data-safety.md
│   ├── 07-content-rating.md
│   ├── 08-app-access.md
│   ├── 09-release-checklist.md
│   └── 10-catatan-teknis-play.md
├── 04-BLOG/
│   └── artikel-blog-magicnote.txt  Artikel blog panjang (2.700+ kata)
├── 05-PRIVACY/
│   ├── privacy.html                Halaman kebijakan privasi siap hosting
│   ├── privacy-policy.txt          Versi teks
│   ├── account-deletion.html       Halaman penghapusan akun
│   └── terms.html                  Syarat & ketentuan
├── 06-ADS/
│   ├── ads.txt                     Baris app-ads.txt AdMob
│   └── README.txt                  Catatan lokasi root domain
├── SHA256SUMS.txt                  Checksum seluruh isi paket
└── README.md


LANGKAH UPLOAD KE PLAY STORE
----------------------------

1. Buka Play Console dan buat aplikasi baru dengan package com.altomedia.magicnotes.
2. Unggah 01-APLIKASI/MagicNote-1.4.14.aab ke Internal testing.
3. Isi App content:
   - Kebijakan Privasi: https://kdsmedia.github.io/MagicNote/privacy.html
   - Penghapusan Akun: https://kdsmedia.github.io/MagicNote/account-deletion.html
   - Iklan: Ya.
   - Target audiens: 13+.
   - Data safety: ikuti 03-STORE-LISTING/06-data-safety.md.
   - App access: fitur inti tersedia tanpa login.
4. Isi Store listing dengan teks dari 03-STORE-LISTING dan aset dari 02-GRAPHICS.
5. Unggah screenshot dengan urutan yang disarankan di 03-STORE-LISTING/09-release-checklist.md.
6. Selesaikan content rating dan deklarasi iklan.
7. Uji dari jalur Internal testing di perangkat nyata.
8. Kirim ke review production, lalu lakukan staged rollout.

Catatan: gunakan AAB untuk Play Store. APK disediakan untuk kanal langsung/OTA dan pengujian manual, bukan untuk diunggah ke Play jika AAB sudah digunakan.


PERBEDAAN APK DAN AAB
---------------------

- MagicNote-1.4.14.apk
  - Dibangun dari varian release.
  - OTA aktif; meminta izin REQUEST_INSTALL_PACKAGES.
  - Untuk pengguna yang memasang dari GitHub atau kanal langsung.
  - Jangan diunggah ke Play Store.

- MagicNote-1.4.14.aab
  - Dibangun dari varian playRelease.
  - OTA dinonaktifkan dan izin REQUEST_INSTALL_PACKAGES dihapus.
  - Pembaruan sepenuhnya melalui Google Play.
  - Artefak yang diunggah ke Play Console.

Keduanya memakai versionCode 28 dan versionName 1.4.14. Jangan mencampur jalur distribusi.


ASET GRAFIS
-----------

- Ikon: 512x512 px, PNG, kanal alpha, di bawah 1 MB.
- Feature graphic: 1024x500 px, PNG 24-bit, tanpa alpha.
- Screenshot: 1080x1920 px, PNG 24-bit, 5 gambar.
- Screenshot diambil dari tampilan aplikasi yang sebenarnya, bukan mockup generik.

Urutan screenshot yang disarankan:
1. Beranda dan daftar catatan.
2. Editor dengan judul, tanggal, kertas bergaris, dan teks berformat.
3. Mode fokus untuk menulis.
4. Mode pilih banyak catatan.
5. Tutorial MagicNote.


HALAMAN LEGAL
-------------

File HTML di 05-PRIVACY sudah disalin ke ALTOMEDIA/admin agar dapat diterbitkan melalui GitHub Pages:
- https://kdsmedia.github.io/MagicNote/privacy.html
- https://kdsmedia.github.io/MagicNote/account-deletion.html
- https://kdsmedia.github.io/MagicNote/terms.html

Jika URL berubah, perbarui:
- 03-STORE-LISTING/05-kontak-dan-url.txt
- 03-STORE-LISTING/09-release-checklist.md
- Play Console
- Tautan di dalam aplikasi jika diperlukan.

Jangan memakai URL file:// atau halaman yang belum dapat diakses publik.


KEAMANAN
--------

- Paket ini TIDAK berisi keystore, keystore.properties, atau kata sandi.
- SIGNING-CERT.txt hanya berisi fingerprint publik.
- Repository ini publik dan keystore pernah tersimpan di dalamnya. Anggap keystore tersebut terekspos.
- Aktifkan Play App Signing dan simpan upload key di tempat aman.
- Jangan pernah mengunggah private key atau kata sandi ke repository.


CHECKSUM
--------

Lihat 01-APLIKASI/SHA256SUMS.txt.

APK:
4d933159001fed6b141fb3743f58614403f416f9d13769fc236969742dfda642

AAB:
cffdd2982d2efaef9e6a102dbbaced8a4d9659c3a87ae307ca41077c9f7728f5


BLOG
----

Artikel panjang tersedia di 04-BLOG/artikel-blog-magicnote.txt (sekitar 2.700 kata). Artikel membahas latar belakang, fitur, alur kerja, privasi, siapa yang cocok memakai MagicNote, tips, dan penutup. Artikel dapat diterbitkan di blog ALTOMEDIA atau Medium dengan penyesuaian format sesuai platform.


KONTAK
------

ALTOMEDIA
Email: altomediaindonesia@gmail.com
Repository: https://github.com/kdsmedia/MagicNote
