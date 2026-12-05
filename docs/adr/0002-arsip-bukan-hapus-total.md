# ADR-0002: Tidak ada hapus massal — arsip produk + hapus pilihan bergerbang

Status: diterima (build -84, 5 Des 2026; keputusan pemilik).

## Konteks

Fitur "Mulai dari Nol" (reset total) dan gagasan hapus produk massal dinilai
terlalu berbahaya: satu ketukan bisa menghapus produk yang tidak seharusnya,
dan proyek ini sudah dua kali mengalami kehilangan data (29–30 Nov 2026).

## Keputusan

- Reset Data total dihapus dari aplikasi. Zona Bahaya hanya berisi
  Hapus Akun & Data.
- Penggantinya dua mekanisme: **arsip produk** (dapat dibatalkan, produk
  hilang dari operasional tapi data tetap) dan **hapus pilihan** (mode pilih
  per produk → layar periksa berisi jumlah + nama → kata sandi pemilik →
  hanya yang dicentang yang terhapus).

## Konsekuensi

Prinsip tetap untuk fitur destruktif berikutnya: tawarkan yang dapat
dibatalkan lebih dulu, dan selalu tunjukkan persis apa yang akan terhapus
sebelum penghapusan terjadi.
