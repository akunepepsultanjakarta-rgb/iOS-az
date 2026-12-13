# Glass Launcher

Launcher Android berbasis Kotlin dengan tampilan terinspirasi iOS 26: ikon squircle, dock kaca, wallpaper pilihan, efek tekan, animasi buka/tutup, Control Center, Dynamic Island, bar status, dan banner notifikasi.

## Build APK di GitHub

1. Unggah seluruh isi proyek ini ke root repository pada branch `main`.
2. Buka tab **Actions** dan pilih workflow **Build APK**.
3. Setelah workflow berstatus hijau, buka hasil run dan unduh artifact **GlassLauncher-debug**.
4. Ekstrak ZIP artifact, lalu pasang `app-debug.apk` di perangkat Android.

Workflow berjalan otomatis pada setiap push ke `main` atau `master`, dan juga dapat dijalankan manual melalui **Run workflow**.

## Pengaturan setelah dipasang

1. Buka **Glass Settings** dari daftar aplikasi.
2. Pilih wallpaper, atur ikon, efek tekan, animasi, Control Center, Dynamic Island, bar status, banner notifikasi, dan efek RGB sesuai kebutuhan.
3. Pilih Glass Launcher sebagai aplikasi Home/launcher utama.
4. Untuk bar status dan Dynamic Island, aktifkan layanan aksesibilitas Glass Launcher.
5. Untuk banner dan ringkasan notifikasi di Dynamic Island, berikan akses notifikasi.
6. Untuk slider kecerahan Control Center, Android dapat meminta izin **Modify system settings**.

## Cara membuka Control Center

Saat berada di layar utama Glass Launcher, usap turun dari pojok kanan atas. Tekan area gelap di luar panel atau tombol silang untuk menutupnya.

## Batasan Android yang perlu diketahui

- Launcher pihak ketiga tidak dapat mengganti seluruh antarmuka sistem. Quick Settings Wi-Fi/Bluetooth/jaringan membuka panel resmi Android; Android membatasi aplikasi biasa untuk mengubah radio secara langsung.
- Bar status dan Dynamic Island digambar sebagai overlay aksesibilitas. Ikon status asli Android tidak dapat dihilangkan secara universal tanpa dukungan sistem/perangkat.
- Banner notifikasi adalah tampilan tambahan; notifikasi asli Android tetap dikelola sistem.
- Beberapa izin khusus perlu diaktifkan manual di Pengaturan Android.
- Wallpaper dipilih dari galeri dan disimpan sebagai URI yang diizinkan Android.
- Visual adalah desain orisinal yang terinspirasi gaya iOS, bukan komponen sistem Apple dan tidak menjanjikan salinan identik iOS 26.
