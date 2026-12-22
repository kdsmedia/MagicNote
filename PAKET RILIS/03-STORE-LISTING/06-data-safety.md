PANDUAN DATA SAFETY — MAGICNOTE 1.4.14

Dokumen ini adalah panduan pengisian, bukan jawaban resmi yang otomatis benar. Cocokkan kembali dengan SDK yang benar-benar ada di AAB dan kebijakan Google Play yang berlaku saat submit.

RINGKASAN
- Aplikasi menyimpan catatan secara lokal.
- Login Google bersifat opsional.
- Aplikasi menampilkan iklan AdMob.
- Fitur AI mengirim teks ke Google Gemini hanya saat pengguna memilih ALTO/LIRIK.
- MagicNaskah dapat menyimpan proyek ke Firebase Firestore jika pengguna memilih fitur cloud.
- Aplikasi tidak menjual data pribadi.

DATA YANG DIKUMPULKAN ATAU DIBAGIKAN

1. Informasi pribadi
- Nama: dikumpulkan jika pengguna login Google; digunakan untuk menampilkan profil. Opsional.
- Alamat email: dikumpulkan jika pengguna login Google; digunakan untuk identitas akun dan dukungan. Opsional.
- ID pengguna: dikumpulkan jika pengguna login Google; digunakan untuk mengaitkan profil/cloud. Opsional.

2. Aktivitas aplikasi
- Interaksi di aplikasi: dapat dikumpulkan oleh SDK iklan untuk pengukuran dan pencegahan penyalahgunaan. Wajib untuk iklan.
- Konten yang dibuat pengguna: catatan disimpan lokal dan tidak dikirim ke server ALTOMEDIA. Teks dapat dikirim ke Gemini hanya saat pengguna memakai ALTO/LIRIK. Proyek MagicNaskah dapat disimpan ke Firestore jika pengguna memilih cloud. Opsional.
- Riwayat pencarian: tidak dikirim ke server ALTOMEDIA; pencarian dilakukan lokal.

3. Lokasi
- Perkiraan lokasi: dapat dikumpulkan oleh SDK iklan dari alamat IP. Bukan lokasi presisi. Wajib untuk iklan.
- Lokasi presisi: tidak diminta oleh aplikasi.

4. Informasi keuangan
- Tidak ada pembelian dalam aplikasi dan tidak ada data pembayaran yang dikumpulkan oleh MagicNote.

5. Kesehatan dan kebugaran
- Tidak ada data kesehatan yang dikumpulkan.

6. Pesan
- Tidak ada akses ke SMS/MMS atau email pengguna.

7. Foto dan video
- Foto: hanya diakses saat pengguna memilih gambar untuk disisipkan. Gambar disimpan lokal. Jika pengguna memasukkan gambar ke proyek MagicNaskah cloud, gambar dapat disimpan di Firebase. Opsional.
- Video: fitur MagicNaskah dapat menerima video per adegan jika pengguna memilihnya. Opsional.

8. File dan dokumen
- Catatan dan lampiran disimpan lokal. Ekspor/cadangan dibuat hanya saat pengguna memilihnya. Proyek cloud dapat disimpan di Firestore. Opsional.

9. Audio
- Dikte suara memakai pengenal suara perangkat dan hanya aktif setelah pengguna menekan tombol. Aplikasi tidak merekam audio di background.

10. Kontak
- Tidak ada akses ke kontak.

11. Kalender
- Tidak ada akses ke kalender.

12. ID perangkat atau lainnya
- ID iklan dan ID perangkat dapat dikumpulkan oleh Google AdMob untuk iklan dan analitik. Wajib untuk iklan.

13. Diagnostik
- SDK Google/Firebase/AdMob dapat mengumpulkan log crash, performa, dan diagnostik teknis. Wajib untuk layanan pihak ketiga.

TUJUAN PEMROSESAN
- Fungsi aplikasi: akun, profil, cloud, AI, ekspor, cadangan.
- Analitik: memahami performa dan stabilitas.
- Iklan atau pemasaran: menayangkan dan mengukur iklan.
- Pencegahan penipuan dan keamanan: melindungi layanan dan iklan.
- Dukungan pelanggan: menanggapi permintaan pengguna.

PRAKTIK KEAMANAN
- Data dalam perjalanan: Ya, koneksi HTTPS untuk layanan yang memerlukan internet.
- Data saat istirahat: catatan lokal berada di penyimpanan aplikasi Android; tidak ada enkripsi tambahan khusus dari MagicNote. Gunakan kunci layar dan Kunci Aplikasi.
- Pengguna dapat meminta penghapusan data: Ya, melalui halaman account-deletion.html dan email dukungan.
- Data dienkripsi saat transit: Ya untuk Firebase, Gemini, AdMob, dan pembaruan.

OPSI PENGHAPUSAN
- Catatan lokal: hapus catatan, kosongkan Sampah, atau hapus data aplikasi.
- Akun/cloud: minta penghapusan melalui halaman account-deletion.html.
- Data iklan: atur personalisasi iklan di pengaturan Google.

CATATAN PENTING
- Play Console akan menanyakan apakah data "dibagikan" ke pihak ketiga. Google Firebase, AdMob, dan Gemini adalah penyedia layanan pihak ketiga. Jawab sesuai definisi Play Console dan dokumentasi SDK yang berlaku.
- Jika Anda menambahkan SDK baru, perbarui Data Safety dan kebijakan privasi sebelum rilis.
- Jangan menyatakan "tidak ada data yang dikumpulkan" karena AdMob dan login Google dapat mengumpulkan data.
- Jangan menyatakan "semua data dienkripsi" jika catatan lokal tidak memakai enkripsi tambahan.
