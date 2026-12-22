CATATAN TEKNIS BUILD PLAY — MAGICNOTE 1.4.14

DUA JALUR DISTRIBUSI
MagicNote sekarang memiliki dua varian rilis:

1. release
- Untuk APK langsung/OTA.
- BuildConfig.ENABLE_OTA = true.
- Meminta izin REQUEST_INSTALL_PACKAGES.
- Memeriksa ALTOMEDIA/latest.json dan dapat membuka installer APK.
- Dibangun dengan:
  ./gradlew :app:assembleRelease

2. playRelease
- Untuk AAB yang diunggah ke Google Play.
- BuildConfig.ENABLE_OTA = false.
- Izin REQUEST_INSTALL_PACKAGES dihapus lewat manifest overlay src/playRelease/AndroidManifest.xml.
- Menu Cek pembaruan disembunyikan dan pemeriksaan OTA tidak berjalan.
- Pembaruan aplikasi sepenuhnya melalui Google Play.
- Dibangun dengan:
  ./gradlew :app:bundlePlayRelease

ARTEFAK
- APK langsung: android/app/build/outputs/apk/release/app-release.apk
- AAB Play: android/app/build/outputs/bundle/playRelease/app-playRelease.aab
- Salinan paket:
  - PAKET RILIS/01-APLIKASI/MagicNote-1.4.14.apk
  - PAKET RILIS/01-APLIKASI/MagicNote-1.4.14.aab

VERIFIKASI
- AAB Play harus tidak memiliki REQUEST_INSTALL_PACKAGES.
- BuildConfig Play harus menunjukkan ENABLE_OTA = false.
- APK langsung harus tetap memiliki REQUEST_INSTALL_PACKAGES dan ENABLE_OTA = true.
- Jangan mengunggah APK langsung ke Play jika AAB sudah dipakai.
- Jangan mengaktifkan kembali OTA pada build Play tanpa meninjau kebijakan Google Play.

CATATAN KEAMANAN
- Jangan pernah memasukkan keystore, keystore.properties, atau kata sandi ke PAKET RILIS.
- File sertifikat di paket hanya berisi fingerprint publik, bukan private key.
- Repository publik ini pernah memuat keystore. Anggap keystore tersebut terekspos dan gunakan Play App Signing.
- Simpan upload key di tempat aman dan batasi aksesnya.

CATATAN VERSI
- versionCode 28
- versionName 1.4.14
- Package com.altomedia.magicnotes
- Min SDK 23
- Target SDK 36
- Compile SDK 36
