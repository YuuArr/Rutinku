# Jadwal rutinitas + rapikan UI — rencana

**Spec:** `docs/superpowers/specs/2026-12-06-jadwal-rutinitas-dan-rapikan-ui-design.md`
**Gate per tugas:** `testDebugUnitTest` (logika) / `compileDebugKotlin` (UI). Build penuh + lint di akhir.

## Global
- Tanpa upgrade library. Bahasa UI Indonesia. Tanggal disimpan "yyyy-MM-dd".

## Tugas
1. **Model & logika jadwal rutinitas** (`Model.kt`, `DataTugas.kt`, test `JadwalRutinitasTest`)
   - `KelompokTugas.jenisJadwal/tanggal/intervalHari`; `KelompokTugas.berjadwal()`,
     `terjadwalPada(Calendar)`, `sudahLewat(Calendar)`; aturan jadwal bersama `cocokJadwal(...)`.
   - `mulaiHariBaru(daftar, hari: Calendar)`, `langsungAktif(k, hari: Calendar)`, `rutinitasAktifPada`,
     `teksJadwalKelompok` ("20 Des" / "Tiap 3 hari"), normalisasi Gson null untuk field kelompok.
   - Test: tanggal menyala hanya di harinya, interval tiap N hari, rutinitas lewat, teks.
2. **Pemindahan data lama** (`DataTugas.pisahkanKegiatanBerjadwal`, test)
   - Bertanggal → rutinitas Tanggal sama (yang sudah ada atau dibuat, digabung); interval → rutinitas baru.
   - Kegiatan yang dipindah jadi MINGGUAN tanpa hariKhusus. Idempoten.
3. **Penyimpanan** — `KelompokEntity` + mapper, DB v5 AutoMigration 4→5, schema 5.json, test migrasi androidTest,
   Cadangan v4 (+ pemindahan saat impor), `AksiRutinitas.pemeliharaan` menjalankan pemindahan.
4. **Tambah cepat** — `AksiRutinitas.tambahKegiatan` mengarahkan TANGGAL/INTERVAL ke rutinitas sendiri;
   `HasilUrai.keKegiatan` selalu MINGGUAN; pratinjau tetap menampilkan jadwal; pilihan tujuan disembunyikan.
5. **UI jadwal** — Ubah rutinitas: mode Tanggal & Setiap N hari (chip, kalender, stepper, pratinjau).
   Lembar kegiatan: hapus Tanggal/N hari + peringatan. Detail: hapus bagian "Sudah lewat" kegiatan.
   Daftar rutinitas: bagian "Sudah lewat" pudar. Widget: aturan aktif lewat `terjadwalPada`.
6. **Rapikan UI** — header/kartu Berikutnya, huruf Setelan, bilah judul pekat saat digulir.
7. **Verifikasi** — build penuh, unit test, lint, assembleAndroidTest; perbarui daftar cek perangkat.
