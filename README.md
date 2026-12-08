# Rutinku

Aplikasi Android pengingat rutinitas harian dengan asisten: ketik perintah biasa
("pindah tidur ke jumat", "tunda olahraga 30 menit") dan dapatkan saran dari cuaca serta kebiasaanmu sendiri.

<p align="center">
  <img src="docs/gambar/hari-ini.jpg" width="200" alt="Hari ini">
  <img src="docs/gambar/pindah-urungkan.jpg" width="200" alt="Perintah pindah dengan Urungkan">
  <img src="docs/gambar/rutinitas.jpg" width="200" alt="Daftar rutinitas">
</p>
<p align="center">
  <img src="docs/gambar/rutinitas-baru.jpg" width="200" alt="Rutinitas baru">
  <img src="docs/gambar/statistik.jpg" width="200" alt="Statistik">
  <img src="docs/gambar/setelan-asisten.jpg" width="200" alt="Setelan asisten">
</p>

## Fitur

- **Rutinitas fleksibel** — hari tertentu, masa aktif N hari, tanpa batas, satu tanggal, atau setiap N hari.
- **Hari ini** — lini waktu semua kegiatan, kartu "Berikutnya", acara kalender HP (opsional) dan penanda bentrok jadwal.
- **Tambah cepat** — kalimat biasa langsung jadi kegiatan: `futsal jam 4 sore 30 menit tiap senin dan kamis`.
- **Perintah asisten** — pindah sekali ke hari / rutinitas lain, tunda, ubah jam, tandai selesai, hapus;
  selalu ada pratinjau dan tombol **Urungkan**. Berjalan offline; kalimat yang tidak dikenali bisa dibantu AI (opsional).
- **Saran untukmu** — mis. hujan di jam lari → "Geser ke 19:00?"; kegiatan yang sering terlewat → geser satu jam.
- **Prediksi risiko terlewat** — regresi logistik kecil yang dilatih di HP dari riwayat pengguna sendiri.
- **Pengingat andal** — alarm tepat waktu, tunda dari notifikasi, reset harian yang tahan HP mati/restart.
- **Mode fokus**, statistik & streak, widget layar utama, ubin Quick Settings, ringkasan pagi/malam.
- **Cadangan JSON** — ekspor/impor semua data.

## Teknologi

| Bagian | Pilihan |
|---|---|
| Bahasa & UI | Kotlin 2.2, Jetpack Compose (Material 3), tema kaca/neon |
| Data | Room (skema bermigrasi otomatis v1 → v7), Flow, ViewModel |
| Latar | AlarmManager, BroadcastReceiver, Glance (widget), TileService |
| Cuaca | [Open-Meteo](https://open-meteo.com) — tanpa kunci API, lokasi perkiraan (bukan GPS) |
| AI (opsional) | Gemini lewat proxy Cloudflare Worker ([`server/asisten`](server/asisten)) |
| Uji | JUnit (logika murni: pengurai, jadwal, saran, prediksi), uji migrasi Room, `node:test` untuk Worker |

## Arsitektur singkat

```
app/src/main/java/com/todolist/
├── DataTugas.kt          logika murni: jadwal, status harian, lini waktu, ringkasan (diuji tanpa Android)
├── AksiRutinitas.kt      satu pintu untuk mengubah data + efek samping (alarm, notifikasi, riwayat)
├── PenguraiKegiatan.kt   kalimat → kegiatan baru
├── Prediksi.kt           model risiko terlewat di perangkat
├── asisten/              perintah, pengganti "sekali saja", cuaca, mesin saran, klien AI
├── data/                 repositori Room
└── ui/                   layar Compose
server/asisten/           Cloudflare Worker: validasi masukan & keluaran, pembatas laju, panggilan Gemini
```

AI tidak pernah wajib: semua perintah dasar dan saran berjalan dengan aturan di HP. AI daring hanya aktif
setelah pengguna menyetujui dialog yang menjelaskan data apa yang dikirim, dan setiap jawaban AI divalidasi
(hanya boleh menunjuk kegiatan yang ada, jam/tanggal harus valid) sebelum ditampilkan sebagai pratinjau.

## Menjalankan

Butuh Android Studio terbaru (JDK 17), Android 10+ (minSdk 29).

```
./gradlew assembleDebug        # APK debug
./gradlew testDebugUnitTest    # uji unit
```

Fitur AI daring opsional: deploy Worker mengikuti [`server/asisten/README.md`](server/asisten/README.md), lalu isi
`asisten.url=https://…workers.dev` di `local.properties` (tidak di-commit). Tanpa itu, sakelar AI tidak tampil.

## Privasi

- Data rutinitas & riwayat hanya disimpan di HP.
- Cuaca memakai lokasi perkiraan atau kota yang diisi manual.
- AI daring mengirim kalimat yang diketik, nama & jam kegiatan, dan ringkasan cuaca — hanya setelah disetujui.

## Lisensi

[MIT](LICENSE) © 2026 YuuArr
