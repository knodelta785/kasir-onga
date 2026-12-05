# AGENTS.md — Kasir Onga

Panduan untuk agen AI yang bekerja di repo ini. Aturan keras proyek ada di
bagian atas; konfigurasi skill Pocock ada di bagian "Agent skills".

## Aturan keras proyek

- Satu file aplikasi: `docs/index.html` (web) dibungkus WebView Android
  (`app/`). Web adalah sumber kebenaran — pembaruan web mencapai APK tanpa
  rilis APK baru.
- Setiap build web menaikkan `APP_BUILD` di `docs/index.html` DAN `webBuild`
  di `docs/version.json` ke nilai BARU yang SAMA (format `YYYYMMDD-NN`).
- Setiap rilis APK menaikkan `minVersionCode` di `docs/version.json` ke
  versionCode terbaru, dan `apkUrl` selalu URL aset langsung berversi
  (`releases/download/vX.Y.Z/kasir-onga.apk`), tidak pernah `releases/latest`.
- Nama file ZIP tiap build SELALU kata khas baru, tidak pernah dipakai ulang.
- Setiap pembaruan: audit + evaluasi + tes dulu; ZIP dibagikan sesudah bersih.
  Tes harus menguji keluaran nyata, bukan rintisan (stub) semata.
- Angka di aplikasi tidak pernah disingkat — selalu nilai Rp penuh persis.
- Tidak memakai simbol ± di teks aplikasi; tulis kata biasa.
- Teks di aplikasi seminimal mungkin (judul + tombol; deskripsi sebaris).
- Kertas printer bawaan 58 mm di semua tempat. Jalur cetak Bluetooth tidak
  diubah tanpa permintaan eksplisit pemilik.
- Data: satu akun = satu toko; Firestore `toko/{uid}` + subcollection
  `produk`, `transaksi`, `mutasi`. Lihat GLOSSARY.md dan docs/adr/.

## Agent skills

### Issue tracker

Issues live in this repo's GitHub Issues. See `docs/agents/issue-tracker.md`.

### Triage labels

Default Pocock vocabulary (needs-triage, needs-info, ready-for-agent, ready-for-human, wontfix). See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: one `GLOSSARY.md` at the repo root plus `docs/adr/`. See `docs/agents/domain.md`.
