# Rutinku

**Pengingat rutinitas harian untuk Android dengan asisten bahasa Indonesia.**
Ketik perintah seperti biasa — *"pindah tidur ke jumat"*, *"tunda olahraga 30 menit"* — lalu lihat pratinjaunya
dan urungkan kalau keliru. Rutinku juga memberi saran dari prakiraan cuaca dan kebiasaanmu sendiri.
Semua fungsi inti berjalan offline di HP; AI daring hanya pelengkap opsional.

![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-10%2B%20(API%2029)-3DDC84?logo=android&logoColor=white)
![Tes](https://img.shields.io/badge/tes-164%20lulus-success)
![Lisensi](https://img.shields.io/badge/lisensi-MIT-blue)

<p align="center">
  <img src="docs/gambar/hari-ini.jpg" width="200" alt="Lini waktu Hari ini">
  <img src="docs/gambar/pindah-urungkan.jpg" width="200" alt="Perintah pindah dengan tombol Urungkan">
  <img src="docs/gambar/rutinitas.jpg" width="200" alt="Daftar rutinitas dengan progres">
</p>
<p align="center">
  <img src="docs/gambar/rutinitas-baru.jpg" width="200" alt="Membuat rutinitas baru">
  <img src="docs/gambar/statistik.jpg" width="200" alt="Statistik, fokus dan saran">
  <img src="docs/gambar/setelan-asisten.jpg" width="200" alt="Setelan asisten dan privasi">
</p>

## Masalah yang diselesaikan

Aplikasi to-do biasa memperlakukan tiap tugas sebagai daftar statis. Padahal rutinitas harian sering berubah
*sekali saja*: hujan di jam lari, acara mendadak, jadwal tidur yang bergeser satu hari. Rutinku membuat perubahan
seperti itu cukup satu kalimat — tanpa merusak jadwal aslinya — dan tetap mengingatkan tepat waktu walau HP sempat mati.

## Fitur

| | |
|---|---|
| **Rutinitas fleksibel** | Hari tertentu, masa aktif N hari, tanpa batas, satu tanggal, atau setiap N hari. Warna, urutan, duplikat. |
| **Hari ini** | Lini waktu semua kegiatan aktif, kartu "Berikutnya", acara kalender HP (opsional, hanya baca) dan penanda bentrok jadwal. |
| **Tambah cepat** | Kalimat biasa langsung jadi kegiatan: `futsal jam 4 sore 30 menit tiap senin dan kamis`. |
| **Perintah asisten** | Pindah sekali ke hari / rutinitas lain, tunda, ubah jam, tandai selesai, hapus. Selalu ada pratinjau dan tombol **Urungkan**. |
| **Saran untukmu** | Hujan di jam lari → "Geser ke 19:00?"; kegiatan yang sering terlewat → tawarkan geser satu jam. Bisa diterima atau diabaikan. |
| **Prediksi risiko terlewat** | Regresi logistik kecil yang dilatih *di HP* dari riwayat pengguna sendiri (aktif setelah 20 data). |
| **Pengingat andal** | Alarm tepat waktu, tunda dari notifikasi, reset harian yang tetap benar setelah HP mati atau restart. |
| **Lainnya** | Mode fokus, statistik & streak, widget layar utama, ubin Quick Settings, ringkasan pagi/malam, tema terang/gelap/warna wallpaper. |
| **Cadangan** | Ekspor/impor semua data ke file JSON. |

## Sorotan teknis

- **Logika murni terpisah dari Android.** Jadwal, status harian, lini waktu, pengurai kalimat dan mesin saran
  ditulis sebagai fungsi Kotlin murni dengan waktu sebagai parameter, sehingga diuji cepat di JVM tanpa emulator.
- **Satu pintu untuk perubahan data.** `AksiRutinitas` menjalankan setiap aksi beserta efek sampingnya (alarm,
  notifikasi, riwayat) dan mengembalikan objek `Urungan`, sehingga semua perintah bisa dibatalkan dengan konsisten.
- **Perubahan "sekali saja" tanpa merusak jadwal.** Pemindahan disimpan sebagai *pengganti* untuk satu tanggal;
  rutinitas asli tidak diubah, dan pengganti dibersihkan otomatis saat reset harian.
- **Pengurai bahasa Indonesia berbasis aturan.** Mengenali jam ("jam 4 sore", "19.30"), durasi, hari, "besok/lusa"
  dan nama rutinitas, serta membedakan perintah dari kegiatan baru ("Buang sampah jam 7" tetap jadi kegiatan, bukan perintah hapus).
- **AI yang aman dipakai.** Kunci Gemini hanya ada di server (Cloudflare Worker). Keluaran AI dibatasi skema lalu
  divalidasi dua kali, di server dan di aplikasi: hanya boleh menunjuk kegiatan yang ada, jam/tanggal harus valid.
  Ada pembatas laju per perangkat dan per IP. Jika server gagal, aplikasi kembali ke aturan lokal.
- **Database yang berevolusi dengan aman.** Room dengan migrasi otomatis v1 → v7; skema setiap versi di-commit
  dan migrasinya diuji di perangkat.

## Kualitas

| Jenis tes | Jumlah | Cakupan |
|---|---|---|
| Unit (JVM) | 145 | pengurai kalimat & perintah, jadwal, lini waktu, alarm pengganti, saran, prediksi, cuaca, cadangan, klien AI |
| Instrumentasi | 7 | migrasi database Room antarversi |
| Worker (`node:test`) | 12 | validasi masukan/keluaran, pembatas laju, alur endpoint |

```
./gradlew testDebugUnitTest          # tes unit aplikasi
cd server/asisten && node --test     # tes Worker
```

## Teknologi

| Bagian | Pilihan |
|---|---|
| Bahasa & UI | Kotlin 2.2, Jetpack Compose (Material 3), tema kaca/neon dengan warna dinamis |
| Data | Room 2.8 + KSP, Flow, ViewModel, Gson (cadangan) |
| Latar | AlarmManager (alarm tepat waktu), BroadcastReceiver, widget, TileService |
| Cuaca | [Open-Meteo](https://open-meteo.com) — tanpa kunci API, lokasi perkiraan (bukan GPS) |
| AI (opsional) | Gemini lewat proxy Cloudflare Worker ([`server/asisten`](server/asisten)) |
| Build | Gradle (Kotlin DSL), AGP 9, minSdk 29, targetSdk 37 |

## Arsitektur

```
app/src/main/java/com/todolist/
├── DataTugas.kt          logika murni: jadwal, status harian, lini waktu, ringkasan
├── AksiRutinitas.kt      satu pintu untuk mengubah data + efek samping + urungan
├── PenguraiKegiatan.kt   kalimat → kegiatan baru
├── Prediksi.kt           model risiko terlewat di perangkat
├── asisten/              pengurai perintah, pengganti "sekali saja", cuaca, mesin saran, klien AI
├── data/                 repositori Room
└── ui/                   layar Compose (Hari ini, Rutinitas, Statistik, Setelan)
server/asisten/           Cloudflare Worker: validasi, pembatas laju, panggilan Gemini
```

Alur sebuah perintah:

```
kalimat ─→ PenguraiPerintah (lokal) ──tidak dikenali & AI aktif──→ Worker → Gemini → validasi
                  │                                                                     │
                  └────────→ AksiAsisten → pratinjau → AksiRutinitas → Urungan ←────────┘
```

## Menjalankan

Butuh Android Studio terbaru (JDK 17) dan HP/emulator Android 10+.

```
./gradlew assembleDebug        # APK debug
./gradlew testDebugUnitTest    # tes unit
```

AI daring bersifat opsional: deploy Worker mengikuti [`server/asisten/README.md`](server/asisten/README.md), lalu isi
`asisten.url=https://…workers.dev` di `local.properties` (tidak di-commit). Tanpa itu sakelar AI tidak tampil dan
semua fitur lain tetap berjalan.

## Privasi

- Data rutinitas & riwayat hanya disimpan di HP; tidak ada akun dan tidak ada analitik.
- Cuaca memakai lokasi perkiraan atau kota yang diisi manual, bukan GPS.
- AI daring mati secara bawaan. Sebelum dinyalakan, dialog menjelaskan data yang dikirim
  (kalimat yang diketik, nama & jam kegiatan, ringkasan cuaca).

## Batasan saat ini

- Notifikasi grup dan widget belum menampilkan kegiatan yang dipindahkan dari hari lain.
- Jalur AI baru mendukung pindah tanggal, belum pindah ke rutinitas lain.
- Saran cuaca baru membaca hujan dan suhu, belum badai/petir.

## Lisensi

[MIT](LICENSE) © 2026 YuuArr
