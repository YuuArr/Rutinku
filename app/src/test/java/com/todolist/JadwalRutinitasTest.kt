package com.todolist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class JadwalRutinitasTest {
    private fun tgl(y: Int, m: Int, d: Int, jam: Int = 12): Calendar =
        Calendar.getInstance().apply { clear(); set(y, m - 1, d, jam, 0) }

    private fun rutTanggal(t: String, aktif: Boolean = false) =
        KelompokTugas(1, "Kerja bakti", mutableListOf(ItemKegiatan(1, "Sapu")), isNotifAktif = aktif,
            jenisJadwal = JenisJadwal.TANGGAL, tanggal = t)

    private fun rutInterval(mulai: String, n: Int, aktif: Boolean = false) =
        KelompokTugas(2, "Siram", mutableListOf(ItemKegiatan(1, "Siram")), isNotifAktif = aktif,
            jenisJadwal = JenisJadwal.INTERVAL, tanggal = mulai, intervalHari = n)

    @Test
    fun terjadwalPada_tiapJenis() {
        assertTrue(rutTanggal("2026-12-20").terjadwalPada(tgl(2026, 12, 20)))
        assertFalse(rutTanggal("2026-12-20").terjadwalPada(tgl(2026, 12, 21)))
        val siram = rutInterval("2026-12-06", 3)
        assertTrue(siram.terjadwalPada(tgl(2026, 12, 9)))
        assertFalse(siram.terjadwalPada(tgl(2026, 12, 8)))
        val senin = KelompokTugas(3, "a", mutableListOf(), mutableListOf(Calendar.MONDAY))
        assertTrue(senin.terjadwalPada(tgl(2026, 12, 7)))
        assertFalse(senin.terjadwalPada(tgl(2026, 12, 8)))
        assertTrue(senin.berjadwal())
        assertTrue(siram.berjadwal())
        assertFalse(KelompokTugas(4, "a", mutableListOf()).berjadwal())
    }

    @Test
    fun mulaiHariBaru_tanggalDanInterval() {
        val bakti = rutTanggal("2026-12-20")
        val siram = rutInterval("2026-12-06", 3, aktif = true)
        siram.daftarKegiatan[0].selesai = true
        val berubah = DataTugas.mulaiHariBaru(listOf(bakti, siram), tgl(2026, 12, 20))
        assertTrue(bakti.isNotifAktif)           // menyala di tanggalnya
        assertFalse(siram.isNotifAktif)          // 20 Des bukan hari siram (6, 9, ..., 18, 21)
        assertEquals(setOf(1, 2), berubah)

        DataTugas.mulaiHariBaru(listOf(bakti, siram), tgl(2026, 12, 21))
        assertFalse(bakti.isNotifAktif)
        assertTrue(siram.isNotifAktif)
        assertFalse(siram.daftarKegiatan[0].selesai)
    }

    @Test
    fun langsungAktif_dan_rutinitasAktifPada() {
        assertTrue(DataTugas.langsungAktif(rutTanggal("2026-12-06"), tgl(2026, 12, 6)))
        assertFalse(DataTugas.langsungAktif(rutTanggal("2026-12-20"), tgl(2026, 12, 6)))
        assertTrue(DataTugas.langsungAktif(KelompokTugas(1, "a", mutableListOf()), tgl(2026, 12, 6)))
        assertTrue(DataTugas.rutinitasAktifPada(rutInterval("2026-12-06", 3), tgl(2026, 12, 9)))
        assertFalse(DataTugas.rutinitasAktifPada(rutInterval("2026-12-06", 3), tgl(2026, 12, 10)))
    }

    @Test
    fun sudahLewat_hanyaTanggalLampau() {
        assertTrue(rutTanggal("2026-12-05").sudahLewat(tgl(2026, 12, 6)))
        assertFalse(rutTanggal("2026-12-06").sudahLewat(tgl(2026, 12, 6)))
        assertFalse(rutInterval("2020-01-01", 2).sudahLewat(tgl(2026, 12, 6)))
    }

    @Test
    fun teksJadwalKelompok_baru() {
        assertEquals("20 Des", DataTugas.teksJadwalKelompok(rutTanggal("2026-12-20")))
        assertEquals("Tiap 3 hari", DataTugas.teksJadwalKelompok(rutInterval("2026-12-06", 3)))
        assertEquals("Permanen", DataTugas.teksJadwalKelompok(KelompokTugas(1, "a", mutableListOf())))
    }

    @Test
    fun rutinitasTanggalHariIni_jamLewat_tidakDitundaKeBesok() {
        val sekarang = tgl(2026, 12, 20, 10)
        val bakti = rutTanggal("2026-12-20", aktif = true)
        bakti.daftarKegiatan[0].waktuJam = "07:00"
        assertTrue(DataTugas.tundaKegiatanYangSudahLewat(bakti, sekarang).isEmpty())
        assertFalse(DataTugas.isDitunda(bakti.daftarKegiatan[0], sekarang))
        assertEquals(1, DataTugas.liniWaktuHariIni(listOf(bakti), sekarang).size)
    }

    @Test
    fun jsonLama_tanpaFieldJadwalKelompok_jadiMingguan() {
        val k = DataTugas.parseDaftarKelompok("""[{"id":1,"judul":"Pagi","daftarKegiatan":[]}]""")!![0]
        assertEquals(JenisJadwal.MINGGUAN, k.jenisJadwal)
        assertEquals("", k.tanggal)
    }
}
