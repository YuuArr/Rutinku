package com.todolist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class KegiatanFleksibelTest {

    // 2026-12-07 = Senin, 2026-12-08 = Selasa
    private fun tanggal(hari: Int): Calendar = Calendar.getInstance().apply {
        clear()
        set(2026, Calendar.DECEMBER, hari, 12, 0, 0)
    }

    private val kelompok = KelompokTugas(
        id = 1, judul = "Rutin", isNotifAktif = true,
        daftarKegiatan = mutableListOf(
            ItemKegiatan(1, "Mandi", "05:00"),
            ItemKegiatan(2, "Olahraga", "06:00", hariKhusus = listOf(Calendar.MONDAY))
        )
    )

    @Test
    fun kegiatanHariIni_menyaringHariKhusus() {
        assertEquals(listOf(1, 2), kelompok.kegiatanHariIni(tanggal(7)).map { it.id })
        assertEquals(listOf(1), kelompok.kegiatanHariIni(tanggal(8)).map { it.id })
    }

    @Test
    fun snapshot_tidakMencatatKegiatanDiLuarHarinya() {
        val selasa = DataTugas.buatSnapshotRiwayat(listOf(kelompok), "2026-12-08")
        assertEquals(listOf(1), selasa.map { it.idKegiatan })
        val senin = DataTugas.buatSnapshotRiwayat(listOf(kelompok), "2026-12-07")
        assertEquals(2, senin.size)
    }

    @Test
    fun terlewat_hanyaDicekPadaHariBerlaku() {
        val k = KelompokTugas(
            1, "X", mutableListOf(ItemKegiatan(1, "Olahraga", "06:00", hariKhusus = listOf(Calendar.MONDAY)))
        )
        val selasaSiang = tanggal(8)
        assertTrue(DataTugas.tundaKegiatanYangSudahLewat(k, selasaSiang).isEmpty())
    }

    @Test
    fun teksDurasi_dalamJamDanMenit() {
        assertEquals("45 mnt", DataTugas.teksDurasi(45))
        assertEquals("1 jam", DataTugas.teksDurasi(60))
        assertEquals("1 jam 30 mnt", DataTugas.teksDurasi(90))
    }

    @Test
    fun teksHariKhusus() {
        assertEquals("Setiap hari", DataTugas.teksHariKhusus(emptyList()))
        assertEquals("Sen, Rab", DataTugas.teksHariKhusus(listOf(Calendar.WEDNESDAY, Calendar.MONDAY)))
    }

    @Test
    fun duplikat_statusBersih_danTidakBerbagiObjek() {
        kelompok.daftarKegiatan[0].selesai = true
        val salinan = DataTugas.duplikatKelompok(kelompok, idBaru = 99, indeksWarna = 3)

        assertEquals(99, salinan.id)
        assertEquals("Rutin (salinan)", salinan.judul)
        assertFalse(salinan.isNotifAktif)
        assertFalse(salinan.daftarKegiatan[0].selesai)
        // Mengubah salinan tidak mengubah kelompok asal
        salinan.daftarKegiatan[0].teks = "Diubah"
        assertNotEquals("Diubah", kelompok.daftarKegiatan[0].teks)
        salinan.daftarKegiatan.removeAt(1)
        assertEquals(2, kelompok.daftarKegiatan.size)
    }
}
