# ADR-0004: Freemium satu aplikasi, pembayaran di luar aplikasi

Status: Diterima — 5 Des 2026 (keputusan pemilik, chat)
Berlaku mulai: build 20261206-87

## Konteks

Model lama: trial otomatis 14 hari lalu PAYWALL penuh. Analisa review
Kasir Pintar (2,5 juta install, 10 tahun) menunjukkan model yang
terbukti: Free permanen terbatas + kesempatan mencicipi Pro + Pro
berbayar, dalam SATU aplikasi. Pemilik juga mempertimbangkan dua
aplikasi terpisah (Free dan Pro) dan pendaftaran nomor telepon.

## Keputusan

1. **Freemium campuran, satu aplikasi.** Bukan dua aplikasi: yang
   membedakan Free dan Pro adalah status akun di server (planUntil),
   bukan aplikasi yang dipasang. Dua aplikasi hanya menggandakan
   listing, uji tertutup, dan kebingungan pengguna tanpa menambah
   perlindungan apa pun.
   - Free: dasar permanen (transaksi tanpa batas; riwayat tampil 100
     terakhir; maks 100 produk; Tunai + QRIS; struk ber-watermark;
     1 pengguna). Matriks lengkap di
     ~/workspace/launch-fix/ANALISA-FREEMIUM-87.md.
   - Cicip Pro: 14 hari fitur penuh, diaktifkan sendiri oleh pengguna,
     1× per akun, ditawarkan di titik batas.
   - Sesudah cicip habis atau trial lama berakhir: turun ke Free,
     BUKAN paywall. Data tidak dihapus; Pro membuka lagi semuanya.
2. **Pembayaran tetap di luar aplikasi** (web Kasir Onga / WhatsApp,
   persetujuan admin menulis planUntil) — melanjutkan ADR-0003.
   Aplikasi Android dari Play Store tidak memuat tawaran/tautan
   pembelian; menu Langganan di web adalah jalur penjualan. Aktivasi
   selalu server-side per akun, berlaku di semua perangkat.
3. **Kebijakan hapus data 40 hari DICABUT.** Kebijakan lama
   (build -18: berakhir 1 bulan → peringatan; +10 hari → data toko
   dihapus) dinyatakan tergantikan oleh keputusan ini. Data akun Free
   dipertahankan mengikuti jendela retensi Kasir Pintar: tahun
   berjalan + tahun lalu. Implementasi pembersihan data lama adalah
   pekerjaan terpisah, belum dijadwalkan.

## Konsekuensi

- Paywall layar-penuh hanya tersisa untuk gerbang verifikasi email.
- Panel admin tidak lagi menandai tanggal hapus 40 hari.
- Penegakan tier di klien untuk tahap ini (sama seperti paywall lama);
  pengerasan rules Tahap 2 tetap di backlog.
- Pendaftaran nomor telepon/WA: dibahas terpisah, belum diputuskan
  dalam ADR ini.
