package com.todolist

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class JadwalKegiatanTest {
    private val zonaAsli: TimeZone = TimeZone.getDefault()

    @After
    fun pulihkanZona() = TimeZone.setDefault(zonaAsli)

    private fun tgl(y: Int, m: Int, d: Int, jam: Int = 12, menit: Int = 0): Calendar =
        Calendar.getInstance().apply { clear(); set(y, m - 1, d, jam, menit) }

    @Test
    fun mingguan_perilakuLama() {
        val senin = ItemKegiatan(1, "Les", hariKhusus = listOf(Calendar.MONDAY))
        assertTrue(senin.berlakuPada(tgl(2026, 12, 7)))
        assertFalse(senin.berlakuPada(tgl(2026, 12, 8)))
        assertTrue(ItemKegiatan(2, "Mandi").berlakuPada(tgl(2026, 12, 8)))
    }

    @Test
    fun tanggal_hanyaTanggalItu() {
        val k = ItemKegiatan(1, "Bayar listrik", jenisJadwal = JenisJadwal.TANGGAL, tanggal = "2026-12-20")
        assertTrue(k.berlakuPada(tgl(2026, 12, 20)))
        assertFalse(k.berlakuPada(tgl(2026, 12, 21)))
        assertFalse(k.berlakuPada(tgl(2027, 12, 20)))
    }

    @Test
    fun interval_setiap3Hari() {
        val k = ItemKegiatan(1, "Siram", jenisJadwal = JenisJadwal.INTERVAL, tanggal = "2026-12-06", intervalHari = 3)
        assertTrue(k.berlakuPada(tgl(2026, 12, 6)))
        assertTrue(k.berlakuPada(tgl(2026, 12, 9)))
        assertFalse(k.berlakuPada(tgl(2026, 12, 8)))
        assertFalse(k.berlakuPada(tgl(2026, 12, 3)))
    }

    @Test
    fun interval_melewatiTahunDanDst() {
        val k = ItemKegiatan(1, "X", jenisJadwal = JenisJadwal.INTERVAL, tanggal = "2026-12-30", intervalHari = 3)
        assertTrue(k.berlakuPada(tgl(2027, 1, 2)))
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin")) // DST mulai 29 Maret 2026
        val d = ItemKegiatan(2, "Y", jenisJadwal = JenisJadwal.INTERVAL, tanggal = "2026-03-27", intervalHari = 2)
        assertTrue(d.berlakuPada(tgl(2026, 3, 29, 0, 30)))
        assertTrue(d.berlakuPada(tgl(2026, 3, 31, 23, 30)))
        assertFalse(d.berlakuPada(tgl(2026, 3, 30)))
    }

    @Test
    fun dataRusak_tidakBerlaku() {
        val hari = tgl(2026, 12, 7)
        assertFalse(ItemKegiatan(1, "a", jenisJadwal = JenisJadwal.TANGGAL, tanggal = "").berlakuPada(hari))
        assertFalse(ItemKegiatan(1, "a", jenisJadwal = JenisJadwal.TANGGAL, tanggal = "2026-13-40").berlakuPada(hari))
        assertFalse(
            ItemKegiatan(1, "a", jenisJadwal = JenisJadwal.INTERVAL, tanggal = "2026-12-01", intervalHari = 0).berlakuPada(hari)
        )
    }

    @Test
    fun sudahLewat() {
        val k = ItemKegiatan(1, "a", jenisJadwal = JenisJadwal.TANGGAL, tanggal = "2026-12-05")
        assertTrue(k.sudahLewat(tgl(2026, 12, 6)))
        assertFalse(k.sudahLewat(tgl(2026, 12, 5)))
        assertFalse(ItemKegiatan(2, "b", hariKhusus = listOf(Calendar.MONDAY)).sudahLewat(tgl(2030, 1, 1)))
        assertFalse(
            ItemKegiatan(3, "c", jenisJadwal = JenisJadwal.INTERVAL, tanggal = "2020-01-01", intervalHari = 2).sudahLewat(tgl(2026, 1, 1))
        )
    }

    @Test
    fun tanggalHariIni_jamLewat_tidakDitundaTidakTerlewat() {
        val sekarang = tgl(2026, 12, 7, 10, 0)
        val keg = ItemKegiatan(
            1, "Bayar listrik", "07:00", durasiMenit = 30, jenisJadwal = JenisJadwal.TANGGAL, tanggal = "2026-12-07"
        )
        val k = KelompokTugas(1, "Rumah", mutableListOf(keg), isNotifAktif = true)
        assertTrue(DataTugas.tundaKegiatanYangSudahLewat(k, sekarang).isEmpty())
        assertFalse(DataTugas.isDitunda(keg, sekarang))
        assertEquals(listOf(keg), DataTugas.liniWaktuHariIni(listOf(k), sekarang).map { it.kegiatan })
        DataTugas.terapkanMasaAktifDanTerlewat(listOf(k), sekarang)
        assertFalse(keg.tidakSelesai)
    }

    @Test
    fun mingguan_jamLewat_tetapDitunda() {
        val sekarang = tgl(2026, 12, 7, 10, 0)
        val keg = ItemKegiatan(1, "Lari", "07:00", durasiMenit = 30)
        val k = KelompokTugas(1, "Pagi", mutableListOf(keg), isNotifAktif = true)
        assertEquals(listOf(keg), DataTugas.tundaKegiatanYangSudahLewat(k, sekarang))
        assertTrue(DataTugas.isDitunda(keg, sekarang))
    }

    @Test
    fun teksJadwal_tiapJenis() {
        assertEquals("20 Des", DataTugas.teksJadwal(ItemKegiatan(1, "a", jenisJadwal = JenisJadwal.TANGGAL, tanggal = "2026-12-20")))
        assertEquals("5 Mei", DataTugas.teksJadwal(ItemKegiatan(1, "a", jenisJadwal = JenisJadwal.TANGGAL, tanggal = "2027-05-05")))
        assertEquals(
            "Tiap 3 hari",
            DataTugas.teksJadwal(ItemKegiatan(1, "a", jenisJadwal = JenisJadwal.INTERVAL, tanggal = "2026-12-06", intervalHari = 3))
        )
        assertEquals("", DataTugas.teksJadwal(ItemKegiatan(1, "a")))
        assertEquals(DataTugas.teksHariKhusus(listOf(Calendar.MONDAY)), DataTugas.teksJadwal(ItemKegiatan(1, "a", hariKhusus = listOf(Calendar.MONDAY))))
    }

    @Test
    fun kemunculanBerikutnya_interval() {
        val k = ItemKegiatan(1, "Siram", jenisJadwal = JenisJadwal.INTERVAL, tanggal = "2026-12-06", intervalHari = 3)
        val hasil = DataTugas.kemunculanBerikutnya(k, tgl(2026, 12, 7)).map { DataTugas.kunciTanggal(it) }
        assertEquals(listOf("2026-12-09", "2026-12-12", "2026-12-15"), hasil)
        val lewat = ItemKegiatan(2, "x", jenisJadwal = JenisJadwal.TANGGAL, tanggal = "2026-12-01")
        assertTrue(DataTugas.kemunculanBerikutnya(lewat, tgl(2026, 12, 7)).isEmpty())
    }

    @Test
    fun peringatan_tanggalDiLuarHariRutinitas() {
        val seninJumat = listOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY)
        val k = KelompokTugas(1, "Sekolah", mutableListOf(), hariPengulangan = seninJumat.toMutableList())
        val sabtu = ItemKegiatan(1, "a", jenisJadwal = JenisJadwal.TANGGAL, tanggal = "2026-12-19")
        val jumat = ItemKegiatan(2, "b", jenisJadwal = JenisJadwal.TANGGAL, tanggal = "2026-12-18")
        val hariIni = tgl(2026, 12, 6)
        assertEquals(
            "Rutinitas ini tidak aktif di tanggal tersebut, jadi kegiatan tidak akan muncul.",
            DataTugas.peringatanJadwal(k, sabtu, hariIni)
        )
        assertEquals(null, DataTugas.peringatanJadwal(k, jumat, hariIni))
    }

    @Test
    fun rutinitasAktifPada_aturan() {
        val hari = tgl(2026, 12, 7) // Senin
        assertFalse(DataTugas.rutinitasAktifPada(KelompokTugas(1, "a", mutableListOf(), isNotifAktif = false), hari))
        assertTrue(DataTugas.rutinitasAktifPada(KelompokTugas(1, "a", mutableListOf(), isNotifAktif = true), hari))
        // Rutinitas berhari tertentu diaktifkan otomatis tiap harinya
        assertTrue(DataTugas.rutinitasAktifPada(KelompokTugas(1, "a", mutableListOf(), mutableListOf(Calendar.MONDAY)), hari))
        assertFalse(DataTugas.rutinitasAktifPada(KelompokTugas(1, "a", mutableListOf(), mutableListOf(Calendar.TUESDAY)), hari))
        val habis = KelompokTugas(1, "a", mutableListOf(), isNotifAktif = true, waktuKadaluarsa = tgl(2026, 12, 7, 0, 0).timeInMillis)
        assertFalse(DataTugas.rutinitasAktifPada(habis, hari))
    }
}
