# ADR-0003: Langganan lewat permintaan + persetujuan admin via WhatsApp

Status: diterima (27 Nov 2026). Catatan: belum kompatibel dengan kebijakan
penagihan Google Play — keputusan billing untuk rilis Play masih terbuka.

## Konteks

Kasir Onga dijual sebagai langganan (trial 14 hari; 1 bln Rp50.000,
6 bln Rp250.000, 1 thn Rp450.000). Infrastruktur pembayaran otomatis belum
ada, dan aplikasi harus bisa mulai dijual segera.

## Keputusan

Model REQUEST + PANEL ADMIN: pemilik mengetuk paket → permintaan tersimpan
di `settings.subRequest` beserta petunjuk bayar → bukti dikirim ke WhatsApp
admin → admin menyetujui dari tab Admin → persetujuan menulis
`settings.planUntil`. Harga paket dan voucher dikelola admin di
`config/pricing`. firestore.rules menjamin pemilik tidak bisa mengubah
planUntil/createdAt miliknya sendiri.

## Konsekuensi

- Penjualan bisa berjalan tanpa payment gateway; persetujuan manual.
- Masa berakhir: tidak aktif 1 bulan → peringatan; +10 hari → data toko
  dihapus (total 40 hari) — ditegakkan admin secara manual.
- Untuk Google Play, model ini harus dipilih ulang: Play Billing, billing
  alternatif dengan deklarasi, atau rilis etalase tanpa langganan berbayar.
