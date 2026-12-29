# Dynamic Island

[![Build APK](https://github.com/constreii/dynamic/actions/workflows/build.yml/badge.svg)](https://github.com/constreii/dynamic/actions/workflows/build.yml)

Kapsul mengambang ala Dynamic Island untuk Android, dibuat dengan Kotlin dan Jetpack Compose.

## Fitur

- Kontrol musik: sampul album, judul, artis, sebelumnya, putar/jeda, berikutnya
- Notifikasi masuk tampil di kapsul
- Aktivitas berjalan: timer, stopwatch, panggilan, navigasi, unduhan
- Status daya, baterai lemah, mode senyap dan getar
- Memanjang otomatis, lalu kembali ringkas
- Warna aksen mengikuti sampul album atau ikon aplikasi
- Posisi dan ukuran kapsul bisa diatur

## Gestur

| Gestur | Aksi |
| --- | --- |
| Ketuk | Buka aplikasi terkait |
| Tahan | Lebarkan atau kecilkan |
| Geser ke samping | Tutup |

## Izin

| Izin | Kegunaan |
| --- | --- |
| Tampil di atas aplikasi lain | Menampilkan kapsul |
| Akses notifikasi | Membaca notifikasi dan sesi media |
| Aksesibilitas | Agar kapsul bisa disentuh di area status bar. Isi layar tidak dibaca |

## Pemasangan

1. Unduh APK dari halaman [Releases](https://github.com/constreii/dynamic/releases).
2. Pasang, lalu berikan ketiga izin di atas. Jika terkunci, buka Info aplikasi, menu ⋮, lalu **Izinkan setelan terbatas**.
3. Nyalakan Island dari aplikasi.

Play Protect atau Pemblokir Otomatis (Samsung) bisa memblokir pemasangan karena aplikasi meminta izin sensitif.

## Build

Setiap push di-build oleh GitHub Actions dan APK-nya tersedia di Artifacts.

## Keterbatasan

- Area tepat di lubang kamera bisa jadi tidak peka sentuhan
- Panggilan hanya ditampilkan, belum bisa diangkat atau ditolak dari kapsul
- Perilaku bisa berbeda antar merek HP

## Lisensi

[MIT](LICENSE)
