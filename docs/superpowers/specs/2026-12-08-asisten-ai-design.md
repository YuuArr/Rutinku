# Asisten AI Rutinku — desain

Status: menunggu persetujuan pengguna. Mockup: `2026-12-08-mockup-asisten-ai.html` (kartu Saran, perintah di
Tambah cepat, bagian Asisten di Setelan). Branch: `fitur/asisten-ai` (dari `fitur/ui-kaca-jadwal`).

## Kenapa
Pengguna ingin fitur AI yang menonjol untuk portofolio, **gratis**, dan bisa langsung dipakai orang lain yang
memasang APK tanpa membuat akun apa pun. Gemma di HP tidak diinginkan.

## Tujuan
1. **Saran harian** di Hari ini (maks. 2): dari cuaca (hujan/panas pada jam kegiatan luar ruang) dan kebiasaan
   (kegiatan yang sering terlewat). Tiap saran punya tombol aksi + Abaikan.
2. **Perintah di Tambah cepat**: "pindah olahraga ke kamis", "tunda baca 1 jam", "olahraga jam 4 sore aja",
   "selesai minum", "hapus makan". Pratinjau aksi dulu, jalan setelah ➤, selalu bisa **Urungkan**.
3. **AI online (Gemini)** memahami kalimat bebas yang tidak cocok aturan, dan menyusun/memprioritaskan saran.
4. Ringkasan pagi memuat 1 saran teratas.

## Bukan tujuan / anti-tujuan
- Bukan chatbot umum. Tidak ada percakapan bebas.
- AI **tidak pernah** mengubah data tanpa konfirmasi pengguna (pratinjau / tombol saran).
- Aplikasi tidak boleh rusak atau macet saat offline, kuota habis, atau server mati: selalu jatuh ke aturan offline.
- Tidak mengirim data pribadi (nama pengguna, catatan, lokasi tepat) ke AI.
- Tanpa Gemma / model di HP, tanpa IoT, tanpa layanan berbayar.

## Keputusan pengguna
- AI online: Gemini lewat server perantara milik pemilik aplikasi; pengguna lain langsung pakai tanpa akun.
- "Pindah ke hari lain" = **sekali saja** (minggu ini); jadwal tetap tidak berubah.
- Lokasi cuaca: izin lokasi perkiraan (`ACCESS_COARSE_LOCATION`); bila ditolak, pilih kota manual di Setelan.
- Dikerjakan di branch baru dari `fitur/ui-kaca-jadwal`.

## Pendekatan yang dipertimbangkan
| Pendekatan | Untung | Rugi | Keputusan |
|---|---|---|---|
| Aturan offline saja | gratis, privat, teruji | tidak paham kalimat bebas, kurang "AI" untuk porto | dipakai sebagai **dasar & cadangan** |
| Gemini + Cloudflare Worker | paling pintar, gratis, pengguna lain langsung pakai | kuota dibagi semua pengguna, perlu proteksi penyalahgunaan, data free tier bisa dipakai Google | **dipilih** di atas aturan |
| Gemma di HP | offline penuh | ratusan MB, lambat, HP tertentu | ditolak pengguna |

## Arsitektur
```
HP (Rutinku)                                 Cloudflare Worker (milik pemilik)      Google
 Tambah cepat ─► PenguraiPerintah (aturan) ─ cocok ─► pratinjau aksi
                         │ tidak cocok & AI aktif
                         └────────► POST /perintah {teks, kegiatan[]} ─► Gemini (JSON schema)
 MesinSaran (aturan: cuaca+Prediksi) ─► kandidat saran
                         └─ AI aktif ─► POST /saran {kandidat, kegiatan[], cuaca} ─► Gemini
 Open-Meteo (langsung dari HP, tanpa key) ◄─ lokasi perkiraan / kota manual
```
- **Key Gemini hanya ada di Cloudflare** (`wrangler secret put GEMINI_API_KEY`). Tidak ada key/token di APK maupun
  repo. URL Worker bukan rahasia: disimpan di `local.properties` → `BuildConfig.URL_ASISTEN`; kosong = AI online
  disembunyikan.
- Kode Worker ada di repo: `server/asisten/` (TypeScript, `wrangler.toml` tanpa rahasia).
- **Deploy Worker dan pembuatan akun dilakukan pengguna sendiri**; saya menyiapkan kode dan perintahnya.

## Proteksi server (karena siapa pun yang punya APK bisa memanggil Worker)
- Worker hanya menerima 2 endpoint dengan **JSON terstruktur** dan batas ukuran (teks ≤ 160 karakter,
  ≤ 40 kegiatan, nama ≤ 60 karakter). Prompt disusun **di server** → tidak bisa dipakai sebagai proxy chatbot umum.
- Batas per perangkat (ID instalasi acak, bukan data pribadi) dan per IP lewat Cloudflare Rate Limiting binding;
  plus batas harian global di bawah kuota gratis Gemini. Melewati batas → 429 → aplikasi pakai aturan offline.
- Keluaran Gemini diminta dalam JSON schema dan **divalidasi dua kali** (Worker + aplikasi): aksi harus merujuk
  kegiatan yang benar-benar ada, nilai jam/hari valid; selain itu dibuang.
- Aplikasi meng-cache saran (1x per hari, ulang bila cuaca berubah) agar hemat kuota.

## Data yang dikirim ke AI
Nama kegiatan, jam, durasi, hari jadwal, status hari ini, ringkasan cuaca per jam, teks perintah yang diketik.
**Tidak**: nama/akun pengguna, catatan kegiatan, koordinat, riwayat mentah.
Catatan: menurut ketentuan Gemini API yang saya temukan (arsip 2024), data dari layanan **gratis** dapat dipakai
Google untuk meningkatkan produk dan dibaca peninjau manusia. Ini disampaikan apa adanya di dialog persetujuan.
Ketentuan terbaru wajib dicek ulang sebelum rilis; bila aplikasi dipublikasikan ke Play Store perlu kebijakan privasi.

## Persetujuan AI online
Default **mati sampai disetujui**: saat pertama membuka Hari ini setelah update, muncul dialog satu kali
"Aktifkan AI online?" berisi data yang dikirim + catatan di atas, tombol **Aktifkan** / **Nanti**. Bisa diubah di
Setelan → Asisten. (Pengguna lain tetap "langsung pakai" tanpa akun — cukup satu ketukan persetujuan.)

## Fitur rinci
### 1. Cuaca
- Open-Meteo forecast per jam (suhu, peluang & intensitas hujan) untuk hari ini dan besok; geocoding Open-Meteo
  untuk kota manual. Cache 3 jam. Izin `INTERNET` + `ACCESS_COARSE_LOCATION` (baru).
- Gagal ambil → saran cuaca tidak muncul, yang lain tetap jalan.

### 2. Mesin saran offline (`MesinSaran`, Kotlin murni, diuji unit)
- **Cuaca**: kegiatan luar ruang (kata kunci: olahraga, lari, jogging, sepeda, jalan pagi/sore, siram, jemur,
  cuci motor/mobil, futsal, renang…) yang jamnya bertepatan hujan ≥ 60% → saran pindah ke jam kering terdekat
  hari itu (aksi: ubah jam hari ini saja) atau ke besok. Suhu ≥ 34°C di jam olahraga siang → saran jam lebih pagi/sore.
- **Kebiasaan**: memakai `Prediksi` (model logistik + riwayat) yang sudah ada. Risiko ≥ ambang rawan dan terlewat
  ≥ 3 dari 7 kali terakhir → saran geser jam (±1 jam menjauhi jam yang sering gagal) atau tambah pengingat.
  (Mockup "biasanya selesai 19:30" diganti "Geser ke 20:00?" karena jam centang belum dicatat.)
- Saran = data terstruktur `Saran(id, sumber: ATURAN|AI, teks, aksi: AksiAsisten?)`; diurutkan, ambil 2.
- Saran yang di-Abaikan tidak muncul lagi hari itu.

### 3. Perintah (`PenguraiPerintah`, Kotlin murni, diuji unit)
Awalan kata kerja dikenali dulu; bila tidak ada, Tambah cepat berperilaku seperti sekarang (tambah kegiatan).
| Kalimat | Aksi | Lingkup |
|---|---|---|
| pindah/pindahkan X ke kamis / besok / lusa | `PindahHari` | sekali saja |
| pindah X ke jam 16 / jam 4 sore; "X jam 4 sore aja" | `UbahJam` | hari ini saja |
| tunda/undur X 30 menit / 1 jam | `UbahJam` (+N) | hari ini saja |
| selesai/udah X | `Tandai` | hari ini |
| hapus X | `Hapus` | permanen, dengan dialog konfirmasi |
- X dicocokkan ke nama kegiatan (tanpa huruf besar/kecil, toleran salah ketik ringan); lebih dari satu cocok →
  pratinjau minta pilih. Tidak cocok & AI aktif → kirim ke Gemini; AI mengembalikan aksi yang sama strukturnya.

### 4. Jadwal pengganti (baru, untuk "sekali saja")
- Tabel `pengganti` (DB v6): `idKelompok, idKegiatan, tanggalAsal, tanggalBaru, jamBaru`.
- Pada `tanggalAsal` kegiatan disembunyikan; pada `tanggalBaru` tampil di lini waktu, alarm, notifikasi, widget,
  dengan label kecil "Pindahan dari Sen" — **meski rutinitasnya tidak aktif hari itu**.
- Ubah jam hari ini = pengganti dengan tanggal sama, jam baru. Riwayat dicatat di tanggal baru.
- Pengganti yang lewat dibersihkan otomatis setelah 14 hari. Ikut cadangan (format v5).
- Urungkan = hapus baris pengganti / kembalikan status sebelumnya.

### 5. UI (sesuai mockup)
- Hari ini: kartu "✦ Saran untukmu" di bawah kartu Berikutnya (cuaca kecil di pojok kartu, bukan di header).
- Tambah cepat: baris aksi ✦/biasa, indikator "Memahami kalimat…", snackbar + Urungkan.
- Setelan → Asisten: Saran cuaca · Saran dari kebiasaan · AI online (Gemini) + catatan data.
- Tanda ✦ hanya untuk hasil Gemini.

## Kendala
- Tanpa upgrade Gradle/AGP/library besar. Library baru yang mungkin: klien HTTP ringan (pakai
  `HttpURLConnection` bawaan bila cukup) dan Google Play Services Location (untuk lokasi perkiraan) — dijelaskan
  sebelum ditambahkan.
- Semua logika aturan & validasi berupa Kotlin murni dengan unit test.

## Diserahkan ke pelaksana
- Nama model Gemini (kelas "Flash", gratis) dipilih saat implementasi setelah cek dokumentasi terbaru.
- Angka batas rate limit Worker disetel dari kuota gratis yang berlaku saat deploy.
- Daftar kata kunci kegiatan luar ruang boleh diperluas.

## Risiko
- Kuota gratis dibagi semua pengguna; bila habis, fitur AI turun ke aturan offline (bukan error).
- Ketentuan paket gratis (data, wilayah) bisa berubah — cek sebelum rilis publik.
