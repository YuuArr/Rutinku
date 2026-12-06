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

## Jadwal rutinitas (layar Ubah rutinitas)
- [ ] Update dari versi yang punya kegiatan bertanggal (mis. "Kerja bakti 20 Des" di rutinitas Senin):
      kegiatan itu pindah ke rutinitas baru "Kerja bakti" berjadwal 20 Des; "setiap N hari" jadi rutinitas sendiri.
- [ ] Pilihan jadwal rutinitas: Hari tertentu · Masa aktif · Tanpa batas · Tanggal · Setiap N hari.
- [ ] Tanggal: tanggal sebelum hari ini tidak bisa dipilih di kalender.
- [ ] Setiap N hari: tombol − / + berhenti di 2 dan 30; pratinjau "Berikutnya: …" berubah sesuai N dan tanggal mulai.
- [ ] Lembar Ubah kegiatan hanya punya "Setiap hari rutinitas" dan "Hari tertentu".
- [ ] Kartu rutinitas dan Detail menampilkan "20 Des" / "Tiap 3 hari".

## Perilaku harian
- [ ] Rutinitas Tanggal hanya menyala di tanggalnya (Hari ini, notifikasi, widget, alarm); hari lain mati.
- [ ] Rutinitas "Setiap 3 hari" hanya menyala di hari kemunculannya (cek beberapa hari berturut-turut).
- [ ] Detail rutinitas berjadwal yang tidak aktif: "Rutinitas ini aktif otomatis pada …".
- [ ] Rutinitas Tanggal yang tanggalnya lewat: pindah ke bagian "Sudah lewat" (pudar) di daftar rutinitas;
      ketuk → Detail, bisa ubah tanggal atau hapus.

## Perbaikan tampilan
- [ ] Hari ini: kartu Berikutnya tidak terpotong tepi header, ada jarak lega di bawah sapaan.
- [ ] Setelan: huruf baris tidak terlalu besar.
- [ ] Detail / Setelan / Ubah: saat digulir, bilah judul menjadi pekat dan tidak bertumpuk dengan isi.

## Tambah cepat (coba ketik)
- [ ] "bayar listrik tanggal 20" → chip "20 Des", tulisan "masuk rutinitas 20 Des"; masuk ke rutinitas 20 Des
      yang sudah ada, atau rutinitas baru bila belum ada.
- [ ] "arisan tgl 3 jam 4 sore" → 3 bulan depan, jam 16:00 (bukan durasi 3 jam).
- [ ] "beli bunga 14 februari jam 7 malam" → "14 Feb", 19:00.
- [ ] "cuci mobil besok" / "lusa" / "hari ini".
- [ ] "siram tanaman tiap 3 hari" → "Tiap 3 hari", selalu jadi rutinitas baru mulai hari ini.
- [ ] "baca bab 45 tanggal 45" → tidak jadi tanggal, teks tetap di nama.
