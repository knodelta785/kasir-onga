# ADR-0001: Transaksi & mutasi hidup di subcollection, bukan array dokumen utama

Status: diterima (build -83, 5 Des 2026).

## Konteks

Semua transaksi sebuah toko tadinya tersimpan sebagai satu array di dokumen
utama Firestore. Dokumen Firestore berplafon 1 MiB — sekitar 2.900 transaksi
per toko — dan setiap penjualan menulis ulang dokumen yang makin besar.

## Keputusan

Transaksi dan mutasi stok dipindah ke subcollection `toko/{uid}/transaksi`
dan `toko/{uid}/mutasi`, satu dokumen per item, dengan penanda `settings.txV = 2`.
Migrasi (`migrateTxV2`) berjalan otomatis, idempoten, dan terverifikasi jumlah
sebelum dokumen utama dikosongkan. Selama migrasi belum selesai, aplikasi
menulis cara lama (fallback array) agar tidak ada penjualan yang hilang.
Produk sudah lebih dulu memakai pola yang sama.

## Konsekuensi

- Plafon transaksi per toko praktis hilang; penulisan per penjualan kecil.
- Rules harus mengizinkan subcollection (deploy rules adalah bagian dari
  keputusan ini — tanpa rules baru, migrasi tertunda tapi data tetap aman
  lewat fallback).
- Sinkronisasi menjadi berbasis selisih terhadap basis (txBase/moveBase).
