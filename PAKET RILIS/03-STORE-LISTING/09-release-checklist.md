CHECKLIST RILIS PLAY STORE — MAGICNOTE 1.4.14

STATUS PAKET
- Versi: 1.4.14
- versionCode: 28
- Package: com.altomedia.magicnotes
- Min SDK: 23
- Target/compile SDK: 36
- APK langsung: OTA aktif (REQUEST_INSTALL_PACKAGES ada).
- AAB Play: OTA dinonaktifkan dan REQUEST_INSTALL_PACKAGES dihapus.

1. VERIFIKASI ARTEFAK
[ ] Buka 01-APLIKASI/MagicNote-1.4.14.aab dan pastikan berasal dari build playRelease.
[ ] Pastikan versionCode 28 dan versionName 1.4.14.
[ ] Pastikan AAB ditandatangani dengan upload key yang benar.
[ ] Jalankan pengujian internal dari Play Console; jangan hanya memasang APK langsung.
[ ] Pastikan build Play tidak menampilkan menu Cek pembaruan dan tidak meminta izin pemasangan APK.
[ ] Simpan APK langsung untuk kanal OTA; jangan mengunggah APK ke Play jika sudah memakai AAB.

2. PLAY CONSOLE — APP CONTENT
[ ] Kebijakan Privasi: https://kdsmedia.github.io/MagicNote/privacy.html
[ ] Penghapusan Akun: https://kdsmedia.github.io/MagicNote/account-deletion.html
[ ] Iklan: Ya, aplikasi mengandung iklan.
[ ] Content rating: isi kuesioner; target 13+.
[ ] Target audiens: 13 tahun ke atas; bukan aplikasi anak.
[ ] Data safety: isi sesuai 06-data-safety.md.
[ ] App access: semua fitur inti tersedia tanpa login.
[ ] Berita: bukan aplikasi berita.
[ ] COVID-19: tidak.
[ ] Aplikasi pemerintah: tidak.
[ ] Kesehatan: tidak.
[ ] Keuangan: tidak ada fitur pinjaman/investasi.
[ ] Izin sensitif: build Play tidak meminta REQUEST_INSTALL_PACKAGES.

3. PLAY CONSOLE — STORE LISTING
[ ] Judul: MagicNote: Catatan & Naskah
[ ] Deskripsi singkat: Catatan rapi dengan format, foto, link, PDF, dan ALTO.
[ ] Deskripsi lengkap: 03-deskripsi-lengkap.txt
[ ] Ikon: 02-GRAPHICS/icon-512.png (512x512, PNG)
[ ] Feature graphic: 02-GRAPHICS/feature-graphic-1024x500.png (1024x500)
[ ] Screenshot ponsel: 5 file 1080x1920 di 02-GRAPHICS/screenshots
[ ] Urutan screenshot yang disarankan:
    1. phone-01-beranda.png — daftar catatan
    2. phone-02-tulis.png — editor dan format
    3. phone-03-fokus.png — mode fokus
    4. phone-04-pilih.png — pilih banyak catatan
    5. phone-05-tutorial.png — tutorial
[ ] What's new: 04-whats-new.txt
[ ] Kategori: Produktivitas
[ ] Tag: Catatan, Produktivitas, Menulis, Jurnal, Naskah
[ ] Email dukungan: altomediaindonesia@gmail.com
[ ] Website: https://github.com/kdsmedia/MagicNote
[ ] Kebijakan pengembalian dana: ikuti kebijakan Google Play

4. UPLOAD DAN PELUNCURAN
[ ] Buat aplikasi baru di Play Console jika belum ada.
[ ] Unggah AAB ke Internal testing.
[ ] Tambahkan tester dan pasang dari Play Store.
[ ] Uji: buat catatan, autosave, format, link, foto, tanggal, ekspor PDF/TXT, backup ZIP, tutorial, iklan, login opsional.
[ ] Uji di perangkat Android 6 (API 23) jika memungkinkan, dan di Android versi terbaru.
[ ] Selesaikan review app content.
[ ] Kirim ke review production.
[ ] Setelah disetujui, lakukan staged rollout (mis. 10% → 50% → 100%).

5. SETELAH RILIS
[ ] Tag rilis di Git, mis. v1.4.14.
[ ] Perbarui ALTOMEDIA/latest.json dan APK OTA untuk kanal langsung.
[ ] Pastikan hash SHA-256 di latest.json sama dengan APK yang diunggah.
[ ] Perbarui README/AGENTS jika ada perubahan proses rilis.
[ ] Pantau crash, ANR, dan ulasan Play Console.

6. CATATAN PENTING
- Build Play (playRelease) sengaja tidak memakai OTA self-update. Google Play mengatur pembaruan aplikasi yang dipasang dari Play.
- Build APK langsung (release) tetap memakai OTA untuk pengguna yang memasang dari GitHub.
- Jangan mencampur AAB Play dengan APK OTA dalam satu jalur distribusi.
- Jangan mengunggah keystore, keystore.properties, atau kata sandi ke repository.
- Repository ini publik dan keystore pernah tersimpan di dalamnya. Untuk Play Store, aktifkan Play App Signing dan pertimbangkan rotasi upload key.
