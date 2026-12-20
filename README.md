# MagicNotes

Aplikasi catatan sederhana yang berjalan sepenuhnya di browser. Tulis ide, warnai teks, sisipkan gambar dan link, lalu biarkan catatan tersimpan otomatis di perangkatmu.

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
- Ekspor catatan menjadi file `.txt` yang bisa diunduh.
- Tersimpan otomatis tanpa tombol simpan, termasuk saat berpindah halaman atau menutup aplikasi.
- Data disimpan di `localStorage` dan tetap ada setelah refresh maupun aplikasi ditutup, sampai catatan dihapus.

## Menjalankan

Tidak perlu build atau instalasi. Jalankan server statis dari folder ini:

```bash
python3 -m http.server 12000
```

Lalu buka `http://localhost:12000`.

## Struktur

- `index.html` — halaman awal dan halaman tulis.
- `styles.css` — tampilan kertas bergaris, kartu catatan, toolbar, dialog, dan layout responsif.
- `app.js` — penyimpanan lokal, autosave, routing, editor, format teks, link, gambar, background, tanggal, dan ekspor.

## Catatan penyimpanan

Catatan disimpan di browser dengan kunci `magicnotes.v1`. Karena memakai `localStorage`, data hanya ada di browser dan perangkat yang sama; menghapus data situs akan menghapus catatan. Gambar disimpan sebagai data URL yang sudah dikompresi, dan aplikasi akan menampilkan peringatan jika ruang penyimpanan penuh.
