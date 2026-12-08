# Asisten AI — rencana implementasi

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans atau superpowers:subagent-driven-development.

**Goal:** Saran harian (cuaca + kebiasaan), perintah di Tambah cepat dengan Urungkan, dan AI online Gemini lewat
Cloudflare Worker — dengan aturan offline sebagai dasar dan cadangan.

**Spec:** `docs/superpowers/specs/2026-12-08-asisten-ai-design.md` (mockup: `2026-12-08-mockup-asisten-ai.html`)

**Tech:** Kotlin 2.2.10, Compose M3, Room 2.8.5 (→ DB v6), Gson, `HttpURLConnection`, `LocationManager`;
Worker: JavaScript ES module + `node:test` (tanpa dependensi npm; `npx wrangler` hanya untuk deploy oleh pengguna).

## Global Constraints
- Tidak ada API key / token / rahasia di APK maupun repo. Key Gemini hanya `wrangler secret`.
- `URL_ASISTEN` dibaca dari `local.properties` (key `asisten.url`) → `BuildConfig.URL_ASISTEN`; kosong = AI online tersembunyi.
- Tanpa library baru, tanpa upgrade versi. UI & teks berbahasa Indonesia.
- Tanggal `yyyy-MM-dd`, jam `HH:mm`. Koordinat dibulatkan 2 desimal sebelum dikirim ke Open-Meteo.
- AI tidak pernah mengubah data tanpa pratinjau/tombol; setiap aksi bisa diurungkan (kecuali Hapus yang memakai dialog).
- Semua kegagalan jaringan/kuota → jatuh ke aturan offline tanpa pesan galat yang mengganggu.

## Review Focus
1. Nama kegiatan ambigu ("olahraga" ada di 2 rutinitas) → pratinjau minta pilih, tidak menebak.
2. Pindah sekali ke hari ketika rutinitas asal tidak aktif → kegiatan tetap tampil, alarm tetap berbunyi.
3. Respons Gemini berisi id kegiatan palsu / jam tidak valid → dibuang, tidak crash.
4. Offline / 429 / timeout → Tambah cepat tetap bisa menambah kegiatan seperti sekarang.
5. Pengganti untuk kegiatan yang kemudian dihapus → diabaikan & dibersihkan.

---

### Task 1: Model aksi + PenguraiPerintah (aturan)
**Files:** Create `app/src/main/java/com/todolist/asisten/AksiAsisten.kt`, `asisten/PenguraiPerintah.kt`;
Test `app/src/test/java/com/todolist/PenguraiPerintahTest.kt`
**Produces:**
- `sealed interface AksiAsisten { idKelompok: Int; idKegiatan: Int }` dengan
  `PindahHari(idKelompok, idKegiatan, tanggalAsal: String, tanggalBaru: String)`,
  `UbahJam(idKelompok, idKegiatan, tanggal: String, jamBaru: String)`,
  `Tandai(idKelompok, idKegiatan)`, `Hapus(idKelompok, idKegiatan)`.
- `fun AksiAsisten.teksPratinjau(semua: List<KelompokTugas>): String` — mis. `Pindah "Olahraga" (Pagi): Senin → Kamis`.
- `data class HasilPerintah(val aksi: AksiAsisten?, val pilihan: List<AksiAsisten>, val kataKerjaDikenal: Boolean)`.
- `PenguraiPerintah.urai(teks: String, semua: List<KelompokTugas>, sekarang: Calendar): HasilPerintah?`
  null bila kalimat tidak diawali kata kerja perintah (pindah/pindahkan/geser/tunda/undur/selesai/udah/hapus)
  dan tidak berpola "X jam N … aja".
- `PenguraiPerintah.cocokkan(nama: String, semua): List<Pair<KelompokTugas, ItemKegiatan>>` — sama persis →
  awalan → jarak edit ≤ 1 untuk kata ≥ 4 huruf.
- Tanggal asal PindahHari = hari terdekat dalam [hari ini, +6] di mana kegiatan muncul
  (`kelompok.berjadwal()` ? `terjadwalPada` : hari ini) dan `berlakuPada`.
**Tests (nilai pasti, hari ini Senin 2026-12-07 08:00):**
- `pindahKeKamis` → `PindahHari(1, 1, "2026-12-07", "2026-12-10")`
- `pindahKeBesok`, `tundaSatuJam` (07:00 → `UbahJam(…, "2026-12-07", "08:00")`), `jamEmpatSoreAja` → "16:00"
- `selesai`, `hapus`, `ambigu_duaKandidat` (aksi null, pilihan.size == 2), `salahKetik_olaraga`
- `bukanPerintah_null` ("olahraga jam 6 pagi" → null), `kataKerjaTanpaKegiatanCocok` (aksi null, pilihan kosong, kataKerjaDikenal true)
**Gate:** `testDebugUnitTest --tests com.todolist.PenguraiPerintahTest`

### Task 2: Jadwal pengganti (logika + penyimpanan)
**Files:** Create `asisten/Pengganti.kt`; Modify `Model.kt` (KegiatanTerjadwal), `DataTugas.kt`, `data/Entitas.kt`,
`data/PenggantiDao.kt` (baru), `DatabaseRutinku.kt` (v6, AutoMigration 5→6), `Cadangan.kt` (v5), `data/RepoRutinitas.kt`;
Test `PenggantiTest.kt`, `CadanganTest.kt`; androidTest `migrasi5ke6`.
**Produces:**
- `data class Pengganti(val idKelompok: Int, val idKegiatan: Int, val tanggalAsal: String, val tanggalBaru: String, val jamBaru: String = "")`
- `DataTugas.KegiatanTerjadwal` + `val pindahanDari: String? = null` (teks hari asal, mis. "Sen").
- `DataTugas.liniWaktuHariIni(daftar, sekarang, pengganti: List<Pengganti> = emptyList())`:
  sembunyikan kegiatan dengan `tanggalAsal == hari ini && tanggalBaru != hari ini`; tambahkan kegiatan dengan
  `tanggalBaru == hari ini` (salinan dengan `waktuJam = jamBaru.ifEmpty { asli }`) walau kelompok tidak aktif.
- Sama untuk `hitungRingkasanHariIni` dan `buatSnapshotRiwayat` (parameter `pengganti` default kosong).
- `DataTugas.bersihkanPengganti(daftar, pengganti, hariIni): List<Pengganti>` — buang yang > 14 hari lewat atau kegiatannya hilang.
- Room `PenggantiEntity` (PK idKelompok+idKegiatan+tanggalAsal), DAO `semua/alir/simpan/hapus`.
**Tests:** `pindahSenKeKam_hilangDiSenin_munculDiKamis_walauRutinitasMati`, `ubahJamHariIni`,
`snapshotRiwayat_dicatatDiTanggalBaru`, `bersihkan_lewat14Hari_danKegiatanHilang`, `cadanganV5_penggantiBolakBalik`,
`cadanganV4_tanpaPengganti`.

### Task 3: Menjalankan aksi + Urungkan + alarm
**Files:** Modify `AksiRutinitas.kt`, `Penjadwal.kt`, `Notifikasi.kt`, `WidgetTugasProvider.kt`, `ui/RutinkuViewModel.kt`;
Test `JalankanAksiTest.kt` (bagian murni).
**Produces:**
- `suspend fun AksiRutinitas.jalankan(context, aksi: AksiAsisten): Urungan?` ;
  `sealed interface Urungan` (HapusPengganti / KembalikanKelompok(snapshot)) ; `suspend fun urungkan(context, u: Urungan)`.
- PindahHari/UbahJam → simpan Pengganti (ganti yang sama kuncinya). Tandai → `tandaiKegiatan`. Hapus → hapus kegiatan
  (snapshot kelompok untuk Urungan, dipanggil setelah dialog konfirmasi di UI).
- Penjadwal memasang alarm untuk kegiatan pindahan pada tanggal barunya dan melewati kegiatan yang dipindah pergi.
- Pure helper diuji: `DataTugas.kegiatanBeralarmHariIni(daftar, pengganti, sekarang)`.

### Task 4: Cuaca (Open-Meteo)
**Files:** Create `asisten/Cuaca.kt`, `asisten/SumberCuaca.kt`; Modify `AndroidManifest.xml`
(`INTERNET`, `ACCESS_COARSE_LOCATION`), `Setelan.kt`; Test `CuacaTest.kt` (fixture JSON di test).
**Produces:**
- `data class CuacaJam(val jam: Int, val suhu: Double, val peluangHujan: Int)`;
  `data class PrakiraanCuaca(val tanggal: String, val perJam: List<CuacaJam>, val diambil: Long)`.
- `Cuaca.urai(json: String): List<PrakiraanCuaca>` (hari ini & besok; JSON rusak → kosong).
- `Cuaca.ringkas(p: PrakiraanCuaca, jam: Int): String` → "🌧 24° · hujan 05–07" untuk kartu.
- `SumberCuaca.ambil(context): PrakiraanCuaca?` — lokasi `LocationManager.getLastKnownLocation`
  (NETWORK lalu PASSIVE) atau kota manual (geocoding Open-Meteo, disimpan lat/lon); cache prefs 3 jam;
  semua galat → null. URL forecast:
  `https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f&hourly=temperature_2m,precipitation_probability&timezone=auto&forecast_days=2`.
- Setelan: `saranCuaca`, `saranKebiasaan`, `aiOnline`, `persetujuanAiDitanya`, `kotaManual`(+lat/lon), `idInstalasi` (UUID acak).
**Tests:** `urai_duaHari`, `urai_rusak_kosong`, `ringkas_rentangHujan`.

### Task 5: MesinSaran (aturan)
**Files:** Create `asisten/MesinSaran.kt`; Test `MesinSaranTest.kt`.
**Produces:**
- `enum class SumberSaran { ATURAN, AI }`;
  `data class Saran(val id: String, val sumber: SumberSaran, val teks: String, val aksi: AksiAsisten?, val labelAksi: String)`.
- `MesinSaran.susun(lini: List<DataTugas.KegiatanTerjadwal>, cuaca: PrakiraanCuaca?, risiko: Map<Pair<Int, Int>, Risiko>,
  diabaikan: Set<String>, sekarang: Calendar, batas: Int = 2): List<Saran>`.
- Aturan: luar ruang (`KATA_LUAR_RUANG`) + hujan ≥ 60% di jam kegiatan → UbahJam ke jam kering terdekat hari ini
  (≥ jam sekarang+1, peluang < 30%); tidak ada → PindahHari besok. Suhu ≥ 34 → UbahJam ke jam terdekat < 31°C.
  Risiko ≥ `PrediksiRisiko.AMBANG_RAWAN` dan alasan "Terlewat ≥3 dari 7" → UbahJam ±60 menit (pagi < 06:00 → +60, malam ≥ 21:00 → −60, lainnya −60).
  `id` = "jenis:idKelompok:idKegiatan:tanggal" (dipakai untuk Abaikan).
- Urutan: cuaca dulu, lalu risiko tertinggi; kegiatan selesai/terlewat/sudah lewat jamnya dilewati.
**Tests:** `hujanDiJamOlahraga_pindahKeJamKering`, `hujanSeharian_pindahBesok`, `bukanLuarRuang_tidakAdaSaran`,
`panas_pindahPagi`, `risikoTinggi_geserSatuJam`, `diabaikan_tidakMuncul`, `maksDua`.

### Task 6: Worker Cloudflare
**Files:** Create `server/asisten/src/index.js`, `src/validasi.js`, `src/prompt.js`, `test/validasi.test.js`,
`wrangler.toml` (tanpa rahasia; binding `PEMBATAS_PERANGKAT` & `PEMBATAS_IP` jenis ratelimit), `package.json`
(`"test": "node --test"`), `README.md` (langkah deploy untuk pengguna); `.gitignore` (`.dev.vars`, `.wrangler/`).
**Produces (kontrak HTTP):**
- `POST /perintah` body `{idInstalasi, teks, hariIni, kegiatan:[{k,i,nama,jam,hari,rutinitas}]}` →
  `{aksi: {jenis:"PINDAH_HARI"|"UBAH_JAM"|"TANDAI"|"HAPUS", k, i, tanggal?, tanggalBaru?, jamBaru?} | null}`.
- `POST /saran` body `{idInstalasi, hariIni, jamSekarang, cuaca:[{jam,suhu,hujan}], kegiatan:[…], kandidat:[{id,teks}]}` →
  `{saran:[{id?, teks, aksi?}]}` (maks 2).
- 400 untuk body tidak valid (ukuran: teks ≤160, kegiatan ≤40, nama ≤60, body ≤16 KB), 429 bila dibatasi, 502 bila Gemini gagal.
- Gemini dipanggil dengan `responseMimeType: application/json` + `responseSchema`; keluaran divalidasi `validasiAksi`
  terhadap daftar `k/i` di permintaan.
**Tests (node:test):** body valid/invalid, aksi dengan id tak dikenal dibuang, jam "25:00" dibuang, teks kepanjangan ditolak.
**Gate:** `node --test` di `server/asisten`.

### Task 7: KlienAsisten (aplikasi ↔ Worker)
**Files:** Create `asisten/KlienAsisten.kt`; Modify `app/build.gradle.kts` (`buildConfig = true`,
`buildConfigField("String","URL_ASISTEN", …)` dari `local.properties`); Test `KlienAsistenTest.kt` (bagian murni).
**Produces:**
- `KlienAsisten.tersedia(context): Boolean` (URL tidak kosong && aiOnline && persetujuan).
- `suspend fun perintah(context, teks, semua, sekarang): AksiAsisten?` ; `suspend fun saran(context, …): List<Saran>?`
  (timeout 8 s, IO dispatcher, galat → null).
- Murni & diuji: `KlienAsisten.bodyPerintah(...)`, `KlienAsisten.keAksi(json, semua): AksiAsisten?` (validasi id/jam/tanggal).

### Task 8: UI — kartu Saran, Tambah cepat perintah, Setelan Asisten, persetujuan, ringkasan pagi
**Files:** Create `ui/KartuSaran.kt`, `ui/DialogPersetujuanAi.kt`; Modify `ui/LayarHariIni.kt`, `ui/TambahCepat.kt`,
`ui/RutinkuViewModel.kt`, `ui/LayarSetelan.kt`, `ui/AplikasiRutinku.kt` (snackbar + Urungkan), `Notifikasi.kt` (ringkasan pagi).
**Produces (sesuai mockup):**
- VM: `saran: StateFlow<List<Saran>>` (dari MesinSaran, lalu disusun ulang AI bila tersedia; cache per hari),
  `abaikan(id)`, `jalankanSaran(s)`, `jalankanPerintah(aksi)`, `urungkan()`, `pratinjauPerintah(teks): StateFlow<HasilPratinjau>`.
- Tambah cepat: `PenguraiPerintah` dulu → baris aksi; null → `PenguraiKegiatan` (perilaku lama); kata kerja dikenal tetapi
  tidak cocok + AI tersedia → "Memahami kalimat…" lalu aksi ✦ / "Tidak paham, coba tulis nama kegiatannya".
  Hapus → dialog konfirmasi. Setelah jalan → snackbar "… · URUNGKAN".
- Kartu Saran di bawah Berikutnya; tidak tampil bila kosong; chip cuaca di pojok; ✦ untuk sumber AI.
- Lini waktu: label kecil "Pindahan dari Sen".
- Setelan → Asisten: 3 sakelar + catatan data + kota manual (bila izin lokasi ditolak). Izin lokasi diminta saat
  sakelar Saran cuaca dinyalakan.
- Dialog persetujuan AI sekali (hanya bila `URL_ASISTEN` tidak kosong).
- Ringkasan pagi: tambah "Saran: …" (saran aturan teratas, tanpa jaringan di receiver).
**Gate:** `compileDebugKotlin` + unit test.

### Task 9: Verifikasi & dokumen
- `assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest` + `node --test`.
- Perbarui daftar cek perangkat (bagian Asisten) dan README server (langkah: buat key AI Studio, `npx wrangler login`,
  `npx wrangler secret put GEMINI_API_KEY`, `npx wrangler deploy`, isi `asisten.url` di `local.properties`).
- Grep rahasia: tidak ada key/URL pribadi ter-commit.
