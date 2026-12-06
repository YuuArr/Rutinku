# Desain: UI "Kaca Neon" + jadwal kegiatan per tanggal / setiap N hari

Tanggal: 2026-12-06 · Aplikasi: Rutinku (Android, Kotlin, Jetpack Compose, Room)

## 1. Maksud dan alasan

Pemilik aplikasi menilai UI sekarang "terlalu biasa". Ia ingin tampilan yang **halus (smooth), penuh warna, dan segar**.
Ia juga butuh dua cara menjadwalkan kegiatan yang belum ada:

- kegiatan yang hanya berlaku di **satu tanggal** (contoh: "Bayar listrik, 20 Desember"), dan
- kegiatan yang berulang **setiap N hari** (contoh: "Siram tanaman setiap 3 hari").

Aplikasi ini juga menjadi portofolio GitHub pemiliknya, jadi tampilannya harus enak dilihat di screenshot.

## 2. Tujuan, bukan tujuan, dan anti-tujuan

**Tujuan**
- Semua layar memakai gaya baru yang dipilih pemilik: tata letak "A" + desain "C" (lihat §4).
- Ada gerakan halus: kartu muncul bertahap, centang memantul, cincin progres terisi, perpindahan tab meluncur.
- Kegiatan bisa dijadwalkan pada tanggal tertentu atau setiap N hari, diatur **per kegiatan**.
- Tambah cepat memahami format tanggal dan interval yang baru.

**Bukan tujuan (putaran ini)**
- Widget layar utama (Glance) dan tile tidak didesain ulang. Glance tidak mendukung blur/kaca. Widget hanya boleh menyesuaikan warna bila murah.
- Cuaca sungguhan: butuh internet dan lokasi, bertentangan dengan prinsip offline.
- Jadwal di tingkat rutinitas tidak berubah; tetap Hari tertentu / Masa aktif / Tanpa batas.

**Anti-tujuan** (gagal walau "jalan")
- Data pengguna lama hilang atau rusak setelah update (DB atau cadangan).
- Teks bertumpuk, ikon terpotong, atau kotak/artefak terlihat di sekitar efek cahaya. Pemilik sudah menolak ini di mockup.
- Elemen yang terasa "tempelan" (lencana atau ikon yang menempel asal).
- Menambah library besar atau meng-upgrade Gradle/AGP/library (aturan pemilik).
- Mengirim data ke internet.

## 3. Batasan

- minSdk 29, target/compileSdk 37, Kotlin 2.2.10, Compose BOM 2026.09.00 (material3 1.4.0). Jangan upgrade versi.
- Tanpa library UI baru. Efek kaca dibuat dengan Compose bawaan (keputusan pemilik, §5).
- Nama komponen manifest dan applicationId `com.todolist` tidak boleh berubah.
- Semua teks UI berbahasa Indonesia.
- Build harus lulus `assembleDebug testDebugUnitTest lintDebug` sebelum commit.
- Tidak push ke GitHub tanpa izin pemilik.

## 4. Desain visual (disetujui pemilik)

Mockup final: [2026-12-06-mockup-hari-ini.html](2026-12-06-mockup-hari-ini.html) (layar Hari ini, mode gelap dan terang).
File itu potongan HTML untuk alat mockup. Bila dibuka langsung di browser, tampilannya tetap terbaca.

### 4.1 Tata letak "A" (layar Hari ini)
1. **Header gradasi** setinggi ~210 dp, sudut bawah membulat (~34 dp). Gradasi diagonal cyan → ungu → merah muda yang bergeser pelan (siklus ~8 detik, bolak-balik).
   - Kiri: tanggal (kecil), sapaan besar satu baris ("Selamat pagi/siang/sore/malam"), lalu "N kegiatan tersisa".
   - Kanan: **cincin progres** dengan angka persen di tengah.
   - Teks dan cincin berada dalam satu baris (Row): teks `weight(1f)`, cincin ukuran tetap. **Tanpa ikon waktu/emoji** (pemilik meminta dihapus), dan **tanpa efek cahaya pada cincin** (menimbulkan kotak di mode gelap).
2. **Kartu "Berikutnya"** menumpuk ke atas header (offset negatif ~62 dp). Isinya: label "BERIKUTNYA · 15 MENIT LAGI", nama kegiatan, jam · rutinitas, label "Rawan terlewat" bila ada, lalu 2 tombol: "Mulai fokus" (gradasi cyan→ungu) dan "Selesai" (tonal).
3. **Chip rutinitas** yang bisa digeser horizontal: "Semua" + satu chip per rutinitas aktif hari ini. Chip menyaring lini waktu. Warnanya mengikuti warna aksen rutinitas.
   - Saringan hanya memengaruhi lini waktu. Cincin progres dan kartu Berikutnya tetap menghitung semua *(keputusan penulis)*.
   - Chip disembunyikan bila hanya ada 1 rutinitas.
4. **Lini waktu**: tiap kegiatan berupa kartu kaca. Isinya jam di kiri, garis vertikal berwarna aksen rutinitas, nama + keterangan (rutinitas · durasi, atau label status/bentrok/rawan), dan tombol centang bulat di kanan. Acara kalender tetap tampil di lini waktu dengan gaya kartu kaca yang sama dan ikon kalender.
5. **Navigasi bawah berbentuk pil yang melayang** (tinggi ~58 dp, margin 16 dp). Tab aktif berupa pil gradasi cyan→ungu berisi ikon + label; tab lain hanya ikon. 4 tab tetap: Hari ini / Rutinitas / Statistik / Setelan.

### 4.2 Desain "C" (gaya permukaan)
- **Latar**: gelap `#0D0B1A`; terang `#F4F2FF`.
- **Cahaya latar**: 3 bulatan cahaya buram (ungu `#7C3AED`, cyan `#06B6D4`, merah muda `#F43F5E`; versi terang memakai pastel `#C4B5FD` / `#67E8F9` / `#FDA4AF`). Bergerak pelan (~7 detik, bolak-balik), di belakang konten.
- **Kartu kaca**:
  - Gelap: putih 8% + garis tepi putih 16%.
  - Terang: putih 60% + garis tepi putih 90%.
  - Sudut 18–24 dp.
  - Kartu "Berikutnya" diberi bayangan berwarna ungu.
- **Aksen**: gradasi cyan `#06B6D4` → ungu `#7C3AED`. Centang selesai: cyan `#22D3EE` dengan cahaya (gelap) atau gradasi cyan→ungu (terang).
- **Rawan terlewat**: teks merah muda (`#FDA4AF` gelap / `#E11D48` terang) dengan kedip lembut.
- Mode terang dan gelap mengikuti pilihan tema di Setelan, seperti sekarang.

### 4.3 Layar lain
Semua layar memakai latar bercahaya yang sama, kartu kaca, aksen gradasi, dan navigasi pil:
- Rutinitas, Detail, Edit (+ lembar kegiatan), Statistik, Setelan, Fokus, dan layar konfigurasi widget.
- **Detail rutinitas** dan **Fokus** boleh memakai header gradasi seperti Hari ini.
- **Statistik**: batang grafik dan progress bar memakai gradasi cyan→ungu.

### 4.4 Gerakan
- Item daftar masuk bertahap (fade + geser naik ~14 dp, jeda ~80 ms per item, hanya saat layar pertama tampil).
- Cincin progres beranimasi saat nilainya berubah.
- Centang: skala memantul (spring) + warna berganti.
- Perpindahan tab dan layar: fade + geser halus.
- Hormati setelan sistem "hapus animasi" (animator scale 0): gerakan dekoratif (bulatan cahaya, gradasi bergeser) dimatikan.

### 4.5 Warna dinamis
"Ikut wallpaper" **dimatikan secara bawaan**, karena warna wallpaper akan menimpa palet neon. Tombolnya tetap ada di Setelan.
Pengguna lama yang **belum pernah** mengubah tombol itu ikut mendapat bawaan baru (mati). Yang pernah menyalakannya secara eksplisit tidak diubah, sesuai nilai yang tersimpan.

## 5. Pendekatan yang dipertimbangkan (dipilih pemilik)

| Keputusan | Opsi | Dipilih |
|---|---|---|
| Letak jadwal baru | A. per kegiatan · B. per rutinitas | **A**: fleksibel, cocok dengan tambah cepat; satu rutinitas bisa berisi kegiatan harian, interval, dan sekali jalan |
| Penyimpanan jadwal | a. 3 kolom baru · b. satu teks aturan gaya RRULE | **a**: sederhana, mudah diuji, cukup untuk kebutuhan |
| Efek kaca | a. digambar dengan Compose (gradasi bulat diburamkan + kartu semi-transparan) · b. library Haze (blur sungguhan) | **a**: tanpa dependency baru, tampilan sama di semua HP |
| Urutan kerja | a. UI dulu · b. fitur tanggal dulu | **a**: kontrol tanggal langsung dibangun dengan gaya baru |
| Kegiatan bertanggal yang sudah lewat | disimpan tapi disembunyikan · dihapus otomatis | **disimpan tapi disembunyikan** |

## 6. Fitur jadwal per kegiatan

### 6.1 Model data
`ItemKegiatan` mendapat 3 field baru (default menjaga perilaku lama):
- `jenisJadwal: JenisJadwal = MINGGUAN`, yaitu enum `MINGGUAN`, `TANGGAL`, `INTERVAL`.
- `tanggal: String = ""` (format `yyyy-MM-dd`). Untuk `TANGGAL` berisi tanggalnya; untuk `INTERVAL` berisi tanggal mulai.
- `intervalHari: Int = 0` (untuk `INTERVAL`, nilai 2–30).

`hariKhusus` tetap dipakai hanya untuk `MINGGUAN`.

### 6.2 Aturan "berlaku pada tanggal X"
Ganti `berlakuPada(hari: Int)` dengan `berlakuPada(tanggal: Calendar)`. Fungsinya murni dan diuji unit:
- `MINGGUAN`: `hariKhusus` kosong atau hari-dalam-pekan X ada di `hariKhusus` (perilaku lama).
- `TANGGAL`: X sama dengan `tanggal`.
- `INTERVAL`: X ≥ `tanggal` dan selisih hari kalender (berdasarkan tanggal saja, aman dari DST, misalnya `java.time.LocalDate`) habis dibagi `intervalHari`.
- Data tidak valid (tanggal kosong/rusak, interval < 1) dianggap **tidak berlaku**, bukan crash.

Kegiatan tetap hanya muncul bila **rutinitasnya aktif** hari itu (perilaku sama dengan `hariKhusus` sekarang).
Semua pemanggil `berlakuPada` / `kegiatanHariIni` ikut aturan baru, termasuk:
- pemasangan alarm (`Penjadwal`, sekarang memeriksa hari-dalam-pekan),
- pengecekan "terlewat" di `AksiRutinitas`,
- snapshot riwayat, notifikasi, widget, dan prediksi.

### 6.3 Kegiatan bertanggal yang sudah lewat
- `TANGGAL` dengan tanggal < hari ini disebut **sudah lewat**.
- Tidak muncul di Hari ini, notifikasi, widget, atau alarm.
- Tetap tersimpan. Di **detail rutinitas** tampil pudar di bagian bawah dengan label "Sudah lewat".
- Pengguna bisa mengubah tanggalnya (kegiatan aktif lagi) atau menghapusnya.
- Tidak ada penghapusan otomatis.

### 6.3a Kegiatan baru yang jamnya sudah lewat hari ini *(keputusan penulis)*
Perilaku lama: kegiatan seperti ini ditunda ke besok, agar tidak langsung dihitung "Terlewat".
Untuk `TANGGAL` (tanggalnya hari ini) dan `INTERVAL` (hari ini termasuk kemunculan) perilaku itu salah: besok belum tentu kemunculannya, sehingga kegiatan bisa tidak pernah muncul.
Aturannya: jenis ini **tidak ditunda**. Kegiatan tetap tampil hari ini dan bisa dicentang, tetapi **tidak dihitung terlewat** hari ini.

### 6.4 UI edit kegiatan (lembar bawah)
- Bagian "Hari" diganti pilihan jadwal (segmented/chip): **Setiap hari rutinitas · Hari tertentu · Tanggal · Setiap N hari**.
  - "Setiap hari rutinitas" = `MINGGUAN` dengan `hariKhusus` kosong.
  - "Hari tertentu" = `MINGGUAN` dengan pemilih hari yang sekarang.
- **Tanggal**: tombol yang membuka DatePicker Material 3. Tanggal sebelum hari ini tidak bisa dipilih.
- **Setiap N hari**: stepper/angka N (2–30) + tanggal mulai (DatePicker, bawaan hari ini). Tampilkan pratinjau 3 kemunculan berikutnya, misalnya "6 Des, 9 Des, 12 Des".
- **Peringatan** (tidak memblokir simpan) bila rutinitas tidak aktif pada tanggal yang dipilih / kemunculan berikutnya. Contoh: hari di luar Hari tertentu rutinitas, lewat masa aktif, atau rutinitas sedang dimatikan. Teks: "Rutinitas ini tidak aktif di tanggal tersebut, jadi kegiatan tidak akan muncul."
- Ringkasan jadwal di baris kegiatan (Edit, Detail, dan chip tambah cepat): "20 Des", "Tiap 3 hari", "Sen, Rab", atau kosong.

### 6.5 Tambah cepat
Pengurai mengenali (tanpa mengganggu pola yang sudah ada):
- "tanggal 20" / "tgl 20": tanggal 20 bulan ini; bila sudah lewat, bulan depan.
- "20 desember" / "20 des": tahun ini; bila sudah lewat, tahun depan.
- "hari ini", "besok", "lusa".
- "tiap 3 hari" / "setiap 3 hari": `INTERVAL`, mulai hari ini.

Tanggal mengalahkan nama hari bila keduanya ada. Ringkasan chip menampilkan jadwal yang terbaca.

### 6.6 Database dan cadangan
- Room DB v3 → **v4** dengan AutoMigration (kolom baru punya `defaultValue`: `'MINGGUAN'`, `''`, `0`). Hasilkan `schemas/.../4.json`. Tambah tes instrumen migrasi 3→4.
- Format cadangan naik ke **3** dan memuat field baru. Cadangan v1–v2 tetap terbaca (field baru diisi default).
- JSON lama (parse Gson di `DataTugas`) tetap terbaca.

## 7. Diputuskan oleh builder
- Struktur file komponen UI (mis. `ui/kaca/LatarBercahaya.kt`, `KartuKaca.kt`, `NavigasiPil.kt`), nama, dan pemecahan composable.
- Nilai persis durasi/easing animasi dalam kisaran §4.4, ukuran tipografi, dan jarak.
- Cara menggambar cahaya buram:
  - `Brush.radialGradient` dengan alpha menurun (jalan di semua versi), atau
  - `Modifier.blur` di Android 12+ dengan fallback radial.
  - Yang penting: tidak ada tepi kotak yang terlihat.
- Pemetaan palet baru ke `ColorScheme` Material 3 agar komponen bawaan (dialog, DatePicker, TimePicker, Switch) serasi.
- Urutan commit di dalam tiap pekerjaan. Usulan: (1) fondasi tema + komponen kaca, (2) Hari ini, (3) layar lain, (4) model + migrasi jadwal, (5) UI edit jadwal, (6) tambah cepat.

## 8. Pengujian
- Unit test:
  - `berlakuPada`: tiap jenis, batas bulan/tahun, interval melewati perubahan DST, data rusak.
  - Status "sudah lewat".
  - Pengurai tambah cepat: format tanggal/interval baru, dan semua tes lama tetap lulus.
  - Cadangan v3 dan baca ulang v1/v2.
- Tes instrumen: migrasi 3→4 mempertahankan data.
- Cek manual di HP: mode gelap/terang, sapaan panjang tidak bertumpuk dengan cincin, tidak ada kotak di sekitar cahaya, dan animasi mati saat "hapus animasi" aktif.
