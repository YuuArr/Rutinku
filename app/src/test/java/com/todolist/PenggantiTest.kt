package com.todolist

import com.todolist.asisten.Pengganti
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class PenggantiTest {
    private fun tgl(d: Int, jam: Int = 8, menit: Int = 0): Calendar =
        Calendar.getInstance().apply { clear(); set(2026, 11, d, jam, menit) }

    /** Rutinitas Senin saja (7 Des = Senin, 10 Des = Kamis). */
    private fun senin(aktif: Boolean) = KelompokTugas(
        1, "Senin", mutableListOf(ItemKegiatan(1, "Olahraga", "07:00", durasiMenit = 30), ItemKegiatan(2, "Makan")),
        hariPengulangan = mutableListOf(Calendar.MONDAY), isNotifAktif = aktif
    )

    private val pindahKeKamis = Pengganti(1, 1, "2026-12-07", "2026-12-10")

    @Test
    fun pindahSenKeKam_hilangDiSenin_munculDiKamis_walauRutinitasMati() {
        val diSenin = DataTugas.liniWaktuHariIni(listOf(senin(true)), tgl(7), listOf(pindahKeKamis))
        assertEquals(listOf("Makan"), diSenin.map { it.kegiatan.nama })

        val diKamis = DataTugas.liniWaktuHariIni(listOf(senin(false)), tgl(10), listOf(pindahKeKamis))
        assertEquals(listOf("Olahraga"), diKamis.map { it.kegiatan.nama })
        assertEquals("Sen", diKamis[0].pindahanDari)
    }

    @Test
    fun ubahJamHariIni_jamBaruDipakai_tidakTerlewat() {
        val k = senin(true)
        val ubah = listOf(Pengganti(1, 1, "2026-12-07", "2026-12-07", "16:00"))
        val lini = DataTugas.liniWaktuHariIni(listOf(k), tgl(7, 10), ubah)
        assertEquals("16:00", lini.single { it.kegiatan.id == 1 }.kegiatan.waktuJam)
        assertEquals(null, lini.single { it.kegiatan.id == 1 }.pindahanDari)

        DataTugas.terapkanMasaAktifDanTerlewat(listOf(k), tgl(7, 10), ubah)
        assertFalse(k.daftarKegiatan[0].tidakSelesai)
        DataTugas.terapkanMasaAktifDanTerlewat(listOf(k), tgl(7, 17), ubah)
        assertTrue(k.daftarKegiatan[0].tidakSelesai)
    }

    @Test
    fun dipindahPergi_tidakDitandaiTerlewatDiHariAsal() {
        val k = senin(true)
        DataTugas.terapkanMasaAktifDanTerlewat(listOf(k), tgl(7, 10), listOf(pindahKeKamis))
        assertFalse(k.daftarKegiatan[0].tidakSelesai)
    }

    @Test
    fun ringkasan_dan_snapshotRiwayat_ikutPengganti() {
        val ringkasSenin = DataTugas.hitungRingkasanHariIni(listOf(senin(true)), tgl(7, 6), listOf(pindahKeKamis))
        assertEquals(1, ringkasSenin.total)
        val ringkasKamis = DataTugas.hitungRingkasanHariIni(listOf(senin(false)), tgl(10, 6), listOf(pindahKeKamis))
        assertEquals(1, ringkasKamis.total)

        val k = senin(false)
        k.daftarKegiatan[0].selesai = true
        val snap = DataTugas.buatSnapshotRiwayat(listOf(k), "2026-12-10", listOf(pindahKeKamis))
        assertEquals(listOf("Olahraga" to true), snap.map { it.namaKegiatan to it.selesai })
        val snapSenin = DataTugas.buatSnapshotRiwayat(listOf(senin(true)), "2026-12-07", listOf(pindahKeKamis))
        assertEquals(listOf("Makan"), snapSenin.map { it.namaKegiatan })
    }

    @Test
    fun bersihkan_lewat14Hari_danKegiatanHilang() {
        val semua = listOf(senin(true))
        val daftar = listOf(
            pindahKeKamis,
            Pengganti(1, 1, "2026-11-01", "2026-11-02"),   // lewat > 14 hari
            Pengganti(1, 9, "2026-12-07", "2026-12-08"),   // kegiatan tidak ada
            Pengganti(5, 1, "2026-12-07", "2026-12-08")    // rutinitas tidak ada
        )
        assertEquals(listOf(pindahKeKamis), DataTugas.bersihkanPengganti(semua, daftar, tgl(8)))
    }
}
