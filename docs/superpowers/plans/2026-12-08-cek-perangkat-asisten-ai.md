# Daftar cek di perangkat — Asisten AI

Pasang APK debug di atas versi sebelumnya. Bagian "AI daring" hanya bisa dicek setelah Worker di-deploy
dan `asisten.url` diisi di `local.properties` (lihat `server/asisten/README.md`), lalu APK di-build ulang.

## Pembaruan & data
- [ ] Update di atas APK lama: rutinitas, riwayat, dan sesi fokus tetap ada (database v6).
- [ ] Ekspor cadangan lalu impor: kegiatan yang dipindah sekali (pengganti) ikut kembali.

## Perintah di Tambah cepat (tanpa internet)
- [ ] "pindah olahraga ke kamis" → baris pratinjau `Pindah "Olahraga" (…): Senin → Kamis` + tombol Jalankan.
- [ ] Setelah Jalankan: snackbar dengan URUNGKAN; Olahraga hilang dari hari asal dan muncul di Kamis
      dengan keterangan "· Pindahan dari Sen"; jadwal rutinitas tidak berubah.
- [ ] URUNGKAN mengembalikan seperti semula.
- [ ] "geser olahraga ke jam 4 sore" / "tunda olahraga 30 menit" / "olahraga jam 5 sore aja" → jam hari ini saja berubah.
- [ ] "udah minum" → Minum tercentang; URUNGKAN membatalkan centang.
- [ ] "hapus baca buku" → dialog konfirmasi; setelah Hapus, URUNGKAN mengembalikan kegiatan.
- [ ] Nama yang ada di dua rutinitas → "Maksudnya yang mana?" dengan pilihan.
- [ ] Kalimat kegiatan biasa tetap menambah kegiatan: "Buang sampah jam 7", "Beres-beres kamar jam 9 pagi".
- [ ] Alarm: kegiatan yang dipindah tidak berbunyi di hari asal, berbunyi di hari baru (juga bila rutinitasnya
      tidak aktif hari itu); jam yang diubah berbunyi di jam baru.
- [ ] "pindah olahraga ke besok" setelah jamnya lewat (sudah ditandai terlewat): besok tampil normal dan berbunyi.

## Saran
- [ ] Setelan → Asisten → Saran cuaca dinyalakan: izin lokasi perkiraan diminta; bila ditolak, dialog kota muncul.
- [ ] Kota manual (mis. "Bandung") tersimpan; kosongkan = kembali ke lokasi HP.
- [ ] Kegiatan luar ruang (Olahraga/Lari/Sepeda) saat prakiraan hujan ≥ 60%: kartu "SARAN UNTUKMU" di bawah
      Berikutnya, chip cuaca di pojok, tombol "Geser ke …" / "Pindah ke besok" + Abaikan.
- [ ] Abaikan: saran hilang dan tidak muncul lagi hari itu. Jalankan: aksi berjalan + URUNGKAN.
- [ ] Tidak ada saran → kartu tidak tampil sama sekali.
- [ ] Mode pesawat: kartu tetap bisa muncul dari cache cuaca (≤ 3 jam); aplikasi tidak macet.
- [ ] Ringkasan pagi menyertakan "Saran: …" bila ada saran cuaca.

## AI daring (setelah deploy)
- [ ] Tanpa `asisten.url`: sakelar "AI daring" tidak tampil sama sekali.
- [ ] Kalimat dengan kata kerja dikenal tapi nama tak cocok (mis. "geser latihan fisik ke sore") → "Tidak paham…
      Nyalakan" → dialog persetujuan sekali.
- [ ] Setelah setuju: "Memahami kalimat…" lalu pratinjau bertanda ✦; Jalankan + URUNGKAN berfungsi.
- [ ] Tolak persetujuan: aplikasi tetap jalan dengan aturan di HP; bisa dinyalakan lagi dari Setelan.
- [ ] Saran dari AI bertanda ✦; offline / server gagal → kembali ke saran aturan tanpa pesan galat.
