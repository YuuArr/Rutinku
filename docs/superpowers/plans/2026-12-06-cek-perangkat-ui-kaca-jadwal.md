# Daftar cek di perangkat — UI Kaca Neon + jadwal tanggal

Pasang APK debug di HP (update di atas versi lama, jangan uninstall dulu), lalu centang satu per satu.

## Pembaruan & data
- [ ] Update di atas APK lama: semua rutinitas, kegiatan, riwayat, dan sesi fokus masih ada.
- [ ] Kegiatan lama tetap muncul di hari yang sama seperti sebelumnya (jadwal lama = "Setiap hari rutinitas" / "Hari tertentu").
- [ ] Ekspor cadangan lalu impor lagi: kegiatan bertanggal dan "setiap N hari" tetap sama.

## Tampilan
- [ ] Mode gelap dan terang: latar bercahaya, kartu kaca, navigasi pil terbaca jelas.
- [ ] Tidak ada kotak/bingkai di sekitar cahaya, cincin progres, atau persen (terutama mode gelap).
- [ ] Lebar sempit (±320 dp, mis. ukuran tampilan "Besar"): sapaan tidak menumpuk dengan cincin.
- [ ] Setelan HP → Aksesibilitas → "Hapus animasi" aktif: tidak ada animasi berjalan, aplikasi tetap normal.
- [ ] Transisi antar layar dan munculnya baris terasa halus, tidak patah-patah.

## Jadwal kegiatan (lembar Ubah kegiatan)
- [ ] Empat pilihan jadwal tampil: Setiap hari rutinitas · Hari tertentu · Tanggal · Setiap N hari.
- [ ] Tanggal: tanggal sebelum hari ini tidak bisa dipilih di kalender.
- [ ] Setiap N hari: tombol − / + berhenti di 2 dan 30; pratinjau "Berikutnya: …" berubah sesuai N dan tanggal mulai.
- [ ] Pilih tanggal di luar hari rutinitas (mis. Sabtu untuk rutinitas Sen–Jum): muncul peringatan merah
      "Rutinitas ini tidak aktif di tanggal tersebut, jadi kegiatan tidak akan muncul." Simpan tetap bisa.
- [ ] Ringkasan kegiatan di layar Ubah dan Detail menampilkan "20 Des" / "Tiap 3 hari".

## Perilaku harian
- [ ] Kegiatan bertanggal hari ini yang jamnya sudah lewat saat dibuat: tetap tampil di Hari ini, bisa dicentang,
      tidak ditandai "Terlewat", tidak ada dialog "ditunda ke besok".
- [ ] Kegiatan "setiap 3 hari" hanya muncul di hari kemunculannya (cek beberapa hari berturut-turut).
- [ ] Kegiatan bertanggal yang tanggalnya sudah lewat: hilang dari Hari ini, notifikasi, widget;
      muncul pudar di Detail bagian "Sudah lewat"; ketuk → layar Ubah, bisa ganti tanggal atau hapus.
- [ ] Alarm/notifikasi kegiatan bertanggal berbunyi hanya di tanggal itu.

## Tambah cepat (coba ketik)
- [ ] "bayar listrik tanggal 20" → chip "20 Des".
- [ ] "arisan tgl 3 jam 4 sore" → 3 bulan depan, jam 16:00 (bukan durasi 3 jam).
- [ ] "beli bunga 14 februari jam 7 malam" → "14 Feb", 19:00.
- [ ] "cuci mobil besok" / "lusa" / "hari ini".
- [ ] "siram tanaman tiap 3 hari" → "Tiap 3 hari".
- [ ] "baca bab 45 tanggal 45" → tidak jadi tanggal, teks tetap di nama.
