package com.todolist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar.FRIDAY
import java.util.Calendar.MONDAY
import java.util.Calendar.SATURDAY
import java.util.Calendar.SUNDAY
import java.util.Calendar.THURSDAY
import java.util.Calendar.TUESDAY
import java.util.Calendar.WEDNESDAY

class PenguraiKegiatanTest {
    private fun urai(teks: String) = PenguraiKegiatan.urai(teks)!!

    @Test
    fun jamPagiDanDurasiMenit() {
        assertEquals(HasilUrai("Olahraga", "06:00", 30), urai("olahraga jam 6 pagi 30 menit"))
    }

    @Test
    fun keteranganWaktuSiangSoreMalam() {
        assertEquals("13:00", urai("rapat jam 1 siang").waktuJam)
        assertEquals("12:00", urai("makan jam 12 siang").waktuJam)
        assertEquals("17:00", urai("mengaji jam 5 sore").waktuJam)
        assertEquals("22:00", urai("tidur jam 10 malam").waktuJam)
        assertEquals("00:00", urai("cek server jam 12 malam").waktuJam)
        assertEquals("02:00", urai("tahajud jam 2 malam").waktuJam)
        assertEquals("08:00", urai("berangkat jam 8").waktuJam)
    }

    @Test
    fun formatJamAngkaDanSetengah() {
        assertEquals(HasilUrai("Belajar matematika", "19:30", 60), urai("Belajar matematika pukul 19.30 selama 1 jam"))
        assertEquals("21:00", urai("minum obat 21:00").waktuJam)
        assertEquals("19:30", urai("baca buku jam setengah 8 malam").waktuJam)
    }

    @Test
    fun variasiDurasi() {
        assertEquals(90, urai("les jam 4 sore 1,5 jam").durasiMenit)
        assertEquals(150, urai("main jam 9 2 jam 30 menit").durasiMenit)
        assertEquals(30, urai("tidur siang jam 1 siang setengah jam").durasiMenit)
        assertEquals(45, urai("jogging 05.30 45 mnt").durasiMenit)
    }

    @Test
    fun hariTertentu() {
        assertEquals(listOf(MONDAY, THURSDAY), urai("futsal jam 4 sore tiap senin dan kamis").hariKhusus)
        assertEquals(listOf(MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY), urai("sekolah jam 7 hari kerja").hariKhusus)
        assertEquals(listOf(SATURDAY, SUNDAY), urai("bersih-bersih akhir pekan").hariKhusus)
        assertEquals(listOf(MONDAY, TUESDAY, WEDNESDAY), urai("kursus senin sampai rabu jam 3 sore").hariKhusus)
        assertEquals(listOf(FRIDAY), urai("sholat jum'at jam 12 siang").hariKhusus)
        assertEquals(emptyList<Int>(), urai("jalan pagi setiap hari jam 5").hariKhusus)
        assertEquals("Jalan pagi", urai("jalan pagi setiap hari jam 5").nama)
    }

    @Test
    fun pengingatSebelum() {
        val h = urai("minum obat 21:00 ingatkan 10 menit sebelumnya")
        assertEquals(HasilUrai("Minum obat", "21:00", 0, emptyList(), 10), h)
    }

    @Test
    fun tanpaJam_durasiDanPengingatDiabaikan() {
        assertEquals(HasilUrai("Baca buku"), urai("baca buku 30 menit"))
    }

    @Test
    fun hanyaWaktuTanpaNama_null() {
        assertNull(PenguraiKegiatan.urai("jam 6 pagi"))
        assertNull(PenguraiKegiatan.urai("   "))
    }

    @Test
    fun jamTidakValidDiabaikan() {
        assertEquals("", urai("tugas jam 25").waktuJam)
    }

    private fun hari(y: Int, m: Int, d: Int) = java.util.Calendar.getInstance().apply { clear(); set(y, m - 1, d, 9, 0) }
    private val hariIni = hari(2026, 12, 6)

    @Test
    fun tanggalAngka() {
        val h = PenguraiKegiatan.urai("bayar listrik tanggal 20", hariIni)!!
        assertEquals("Bayar listrik", h.nama)
        assertEquals(JenisJadwal.TANGGAL, h.jenisJadwal)
        assertEquals("2026-12-20", h.tanggal)
    }

    @Test
    fun tanggalSudahLewat_bulanDepan() {
        assertEquals("2027-01-03", PenguraiKegiatan.urai("arisan tgl 3", hariIni)!!.tanggal)
    }

    @Test
    fun tanggalNamaBulan() {
        val h = PenguraiKegiatan.urai("beli bunga 14 februari jam 7 malam", hariIni)!!
        assertEquals("2027-02-14", h.tanggal)
        assertEquals("19:00", h.waktuJam)
        assertEquals("Beli bunga", h.nama)
        assertEquals("2026-12-20", PenguraiKegiatan.urai("rapat 20 des", hariIni)!!.tanggal)
    }

    @Test
    fun besokLusaHariIni() {
        assertEquals("2026-12-07", PenguraiKegiatan.urai("cuci mobil besok", hariIni)!!.tanggal)
        assertEquals("2026-12-08", PenguraiKegiatan.urai("cuci mobil lusa", hariIni)!!.tanggal)
        val h = PenguraiKegiatan.urai("cuci mobil hari ini", hariIni)!!
        assertEquals("2026-12-06", h.tanggal)
        assertEquals("Cuci mobil", h.nama)
    }

    @Test
    fun interval() {
        val h = PenguraiKegiatan.urai("siram tanaman tiap 3 hari", hariIni)!!
        assertEquals(JenisJadwal.INTERVAL, h.jenisJadwal)
        assertEquals(3, h.intervalHari)
        assertEquals("2026-12-06", h.tanggal)
        assertEquals("Siram tanaman", h.nama)
        // Jadwal milik rutinitas: kegiatannya sendiri mingguan biasa
        assertEquals(JenisJadwal.MINGGUAN, h.keKegiatan(1).jenisJadwal)
        assertEquals("Tiap 3 hari", h.teksJadwal())
    }

    @Test
    fun tanggalMengalahkanNamaHari() {
        val h = PenguraiKegiatan.urai("rapat senin tanggal 20", hariIni)!!
        assertEquals(JenisJadwal.TANGGAL, h.jenisJadwal)
        assertEquals(emptyList<Int>(), h.hariKhusus)
        assertEquals("Rapat", h.nama)
    }

    @Test
    fun tanggalTidakValid_tidakDiurai() {
        val h = PenguraiKegiatan.urai("baca bab 45 tanggal 45", hariIni)!!
        assertEquals(JenisJadwal.MINGGUAN, h.jenisJadwal)
    }

    @Test
    fun tanggal31_bulanBerikutnyaYangPunya31() {
        assertEquals("2027-05-31", PenguraiKegiatan.urai("bayar kos tgl 31", hari(2027, 4, 5))!!.tanggal)
    }

    @Test
    fun tanggalDenganJam_bukanDurasi() {
        val h = PenguraiKegiatan.urai("arisan tgl 3 jam 4 sore", hariIni)!!
        assertEquals("2027-01-03", h.tanggal)
        assertEquals("16:00", h.waktuJam)
        assertEquals(0, h.durasiMenit)
    }
}
