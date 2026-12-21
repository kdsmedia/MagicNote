# STORAGE

Folder ini adalah **dokumentasi**, bukan penyimpanan runtime aplikasi Android. Aplikasi tidak membaca atau menulis folder ini saat berjalan.

## Penyimpanan yang benar-benar dipakai aplikasi

| Data | Lokasi runtime | Sifat |
| --- | --- | --- |
| Catatan, folder, tag, sampah, pengingat | SQLite `/data/data/com.altomedia.magicnotes/databases/magicnote.db` | Lokal, persisten |
| Gambar catatan | `/data/data/com.altomedia.magicnotes/files/images/` | Lokal, persisten |
| Pengaturan kunci aplikasi | SharedPreferences `magicnote_settings` | Lokal |
| Backup pengguna | File ZIP pilihan pengguna lewat SAF | Dibuat saat pengguna menekan **Backup** |
| Profil cloud | Firestore `/users/{uid}` | Hanya metadata profil, bukan isi catatan |

Catatan **tidak disinkronkan ke akun**. Yang disinkronkan hanya metadata profil: email, nama, foto, waktu terakhir aktif, dan jumlah catatan. Isi catatan tetap berada di perangkat sampai pengguna membuat backup ZIP.

## Format backup

```
manifest.json
notes.json
images/<nama-file-gambar>
```

`notes.json` menyimpan isi catatan dan path gambar. Saat restore, path gambar ditulis ulang ke folder `files/images/` perangkat tujuan.

## Aturan folder ini

- Jangan menaruh data pengguna asli, database, gambar, atau file ZIP backup di folder ini.
- Folder ini tidak bisa menjadi tujuan langsung aplikasi Android karena sandbox aplikasi terpisah dari repository.
- Gunakan **Backup** di aplikasi untuk memindahkan data, lalu simpan ZIP di tempat yang aman.
- File selain `README.md` dan `.gitignore` diabaikan oleh Git agar data pribadi tidak ikut ter-commit.
