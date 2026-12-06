# Jadwal di tingkat rutinitas + rapikan UI — desain singkat

Disetujui pengguna 2026-12-06 (perbaikan setelah uji di HP).

## Kenapa
Kegiatan "tanggal tertentu" atau "setiap N hari" tidak masuk akal berada di dalam rutinitas mingguan
(rutinitas "Senin" berisi "Kerja bakti 20 Des"). Jadwal semacam itu milik rutinitas sendiri.
Tampilan juga masih bermasalah di HP: kartu Berikutnya terpotong tepi header, huruf Setelan terlalu besar,
judul Detail bertumpuk dengan isi yang digulir.

## Keputusan pengguna
- Jenis rutinitas baru: **Tanggal** (satu tanggal saja) dan **Setiap N hari** (2–30, ada tanggal mulai).
- Pilihan Tanggal / Setiap N hari **dihapus** dari lembar Ubah kegiatan.
- Data lama dipindah otomatis: kegiatan bertanggal → rutinitas Tanggal dengan tanggal sama (dibuat bila belum ada);
  kegiatan setiap N hari → selalu rutinitas baru.
- Tambah cepat: kalimat bertanggal masuk ke rutinitas dengan tanggal sama (atau baru); kalimat "tiap N hari"
  selalu rutinitas baru dimulai hari ini.

## Rancangan
- `KelompokTugas` mendapat `jenisJadwal`, `tanggal`, `intervalHari` (enum `JenisJadwal` dipakai ulang).
  MINGGUAN = perilaku lama (hari tertentu / masa aktif / tanpa batas).
- Rutinitas Tanggal/Interval menyala otomatis di harinya dan mati di hari lain (seperti rutinitas hari tertentu).
- Rutinitas Tanggal yang tanggalnya lewat: disimpan, tampil pudar di bagian "Sudah lewat" daftar rutinitas.
- Database v5 (AutoMigration 4→5, kolom baru di `kelompok`); format cadangan v4.
  Kolom jadwal di `kegiatan` dibiarkan (tidak dihapus) agar migrasi aman; selalu MINGGUAN setelah pemindahan.
- Pemindahan data lama: fungsi murni `DataTugas.pisahkanKegiatanBerjadwal`, dijalankan saat pemeliharaan
  (aplikasi dibuka / receiver) dan saat impor cadangan.

## UI
- Hari ini: header lebih tinggi, kartu Berikutnya menumpuk lebih sedikit dan pekat penuh agar tepi header
  tidak terlihat menembus kartu.
- Setelan: judul baris bodyMedium, keterangan bodySmall.
- Bilah judul (Detail, Ubah, Setelan, dll.): latar pekat saat isi digulir di bawahnya.

## Diserahkan ke pelaksana
Nama rutinitas hasil pemindahan = nama kegiatan; warna = warna berikutnya.
