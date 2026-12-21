# RCX Driver Assistant — MVP 1.0.0

Aplikasi Android native: Kotlin + Jetpack Compose.

## Fitur
- Dashboard sporty hitam-merah.
- Tanpa login; berjalan lokal.
- Floating button RCX yang dapat digeser dan membuka panel mini.
- Form catat order manual: harga, jarak perjalanan, jarak penjemputan, lokasi, tujuan, catatan.
- Kalkulasi tarif per kilometer.
- Filter preferensi tarif minimum dan jarak penjemputan maksimum.
- Riwayat order disimpan lokal (maksimal 500 catatan).
- Hapus seluruh riwayat dengan konfirmasi.
- Pengaturan preferensi tersimpan di perangkat.

## Build
1. Ekstrak ZIP dan buka folder `RCX_Driver_Assistant` di Android Studio.
2. Gunakan JDK 17 dan Android SDK 35.
3. Tunggu Gradle Sync.
4. Pilih Build > Build Bundle(s) / APK(s) > Build APK(s).
5. APK debug ada di `app/build/outputs/apk/debug/app-debug.apk`.

## Uji floating control
1. Jalankan aplikasi.
2. Buka Beranda atau Assistant dan tekan AKTIFKAN.
3. Berikan izin "Tampil di atas aplikasi lain" jika diminta.
4. Kembali ke aplikasi lalu tekan AKTIFKAN sekali lagi.
5. Geser tombol RCX; ketuk untuk membuka panel mini.
6. Matikan dari dashboard sebelum keluar.

## Catatan penting
- Ini MVP source project, belum APK yang sudah dikompilasi dan diuji pada perangkat fisik.
- Order harus dimasukkan manual berdasarkan informasi yang pengguna lihat/bagikan.
- Tidak ada integrasi resmi inDrive, pembacaan layar, akses akun, auto-click, atau auto-accept.
- Data disimpan lokal pada SharedPreferences; uninstall atau hapus data aplikasi dapat menghapus catatan.
- Untuk distribusi publik, lakukan pengujian perangkat, audit keamanan, dan konfigurasi signing release.
