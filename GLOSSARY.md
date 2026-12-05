# GLOSSARY.md — Bahasa bersama Kasir Onga

Satu konteks (single-context). Istilah di sini adalah arti resmi di proyek ini;
pakai persis ejaan dan makna ini di kode, dokumen, dan percakapan.

## Produk & peran

- **Kasir Onga** — aplikasi point-of-sale (Android + web) untuk toko ritel Indonesia.
- **Toko** — satu akun = satu toko. Data antar-toko terpisah total di Firestore.
- **Pemilik (owner)** — pengguna akun toko; akses semua fitur.
- **Mode Kasir** — mode peran per perangkat di akun yang sama (bukan akun terpisah):
  navigasi hanya Kasir + Produk lihat-saja; keluar wajib PIN pemilik.
- **Admin** — akun `knodelta785@gmail.com` (wajib email terverifikasi): menyetujui
  langganan, mengatur harga paket & voucher, melihat semua toko.

## Langganan

- **planUntil** — cap waktu (ms) berakhirnya masa aktif toko, di `settings`.
  Hanya admin yang boleh mengubahnya di server (dijaga firestore.rules).
- **createdAt** — cap waktu lahir toko di `settings`; dasar hitung trial 14 hari.
  Sama seperti planUntil: pemilik tidak boleh mengubahnya.
- **subRequest** — permintaan langganan yang diajukan pemilik dari aplikasi
  (paket + harga final + voucher), menunggu persetujuan admin.
- **Paywall** — kunci penuh aplikasi saat masa aktif berakhir.
- **Voucher** — kode diskon (persen/Rp) yang dikelola admin di `config/pricing`.

## Data & sinkronisasi

- **Dokumen utama** — `toko/{uid}`: settings + data operasional selain produk/
  transaksi/mutasi.
- **txV** — penanda versi format transaksi di `settings`. `txV = 2` berarti
  transaksi & mutasi sudah hidup di subcollection, bukan array dokumen utama.
- **Migrasi (migrateTxV2)** — pemindahan satu kali transaksi & mutasi dari array
  dokumen utama ke subcollection `transaksi`/`mutasi`; idempoten, terverifikasi
  jumlah, gagal = coba lagi (login berikutnya / saat online / tombol Periksa).
- **txLive** — keadaan sesi: subcollection sudah aktif dipakai baca/tulis.
  Selama `txLive` false, transaksi ditulis cara lama (array dokumen utama).
- **txBase / moveBase / prodBase** — salinan terakhir yang diketahui dari server;
  push hanya menulis selisih terhadap basis, dan basis hanya maju sesudah
  penulisan berhasil.
- **Tombstone (tombs)** — penanda penghapusan agar data yang terhapus di satu
  perangkat tidak hidup lagi saat penggabungan dari perangkat lain.
- **Epoch** — penanda generasi data di `settings`; epoch server lebih besar =
  data lokal dianggap basi dan diganti (dipakai alur reset/hapus akun).
- **Mutasi** — catatan pergerakan stok (masuk/keluar/penjualan/koreksi),
  satu dokumen per catatan di subcollection `mutasi`.
- **Piutang** — penjualan belum lunas; cicilannya dicatat sebagai `payments`
  pada transaksi (gabungan per cap waktu saat penggabungan dua versi).
- **Arsip produk** — produk disembunyikan dari operasional (`p.archived`) tanpa
  dihapus; bisa diaktifkan lagi. Pengganti penghapusan massal (lihat ADR-0002).

## Rilis

- **Build** — nomor versi web `YYYYMMDD-NN`; hidup serentak di `APP_BUILD`
  (index.html) dan `webBuild` (version.json). Web yang live dibaca dari
  `webBuild`, bukan dari ingatan.
- **ZIP build** — paket isi repo tanpa folder induk untuk di-push pemilik dari
  Termux; nama file selalu kata khas baru.
- **APK release** — APK resmi bertanda tangan keystore pemilik (bukan APK debug
  yang tanda tangannya berubah tiap build CI).
