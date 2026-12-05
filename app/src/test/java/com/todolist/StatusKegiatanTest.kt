package com.todolist

import com.todolist.DataTugas.StatusKegiatan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class StatusKegiatanTest {
    private fun pada(jam: Int, menit: Int): Calendar = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 7, jam, menit, 0) // Senin
        set(Calendar.MILLISECOND, 0)
    }

    @Test
    fun statusMengikutiJamDanDurasi() {
        val keg = ItemKegiatan(1, "Belajar", "08:00", durasiMenit = 60)
        assertEquals(StatusKegiatan.MENUNGGU, DataTugas.statusKegiatan(keg, pada(7, 59)))
        assertEquals(StatusKegiatan.BERLANGSUNG, DataTugas.statusKegiatan(keg, pada(8, 30)))
        // Batas + 1 menit masih berlangsung (sama seperti alarm kadaluarsa)
        assertEquals(StatusKegiatan.BERLANGSUNG, DataTugas.statusKegiatan(keg, pada(9, 0)))
        assertEquals(StatusKegiatan.TERLEWAT, DataTugas.statusKegiatan(keg, pada(9, 1)))
    }

    @Test
    fun statusTersimpanDidahulukan() {
        val selesai = ItemKegiatan(1, "A", "08:00", selesai = true)
        val terlewat = ItemKegiatan(2, "B", "23:00", tidakSelesai = true)
        val tanpaJam = ItemKegiatan(3, "C")
        assertEquals(StatusKegiatan.SELESAI, DataTugas.statusKegiatan(selesai, pada(12, 0)))
        assertEquals(StatusKegiatan.TERLEWAT, DataTugas.statusKegiatan(terlewat, pada(12, 0)))
        assertEquals(StatusKegiatan.MENUNGGU, DataTugas.statusKegiatan(tanpaJam, pada(12, 0)))
    }

    @Test
    fun kegiatanDitundaKeBesok() {
        val sekarang = pada(10, 0)
        val keg = ItemKegiatan(1, "Lari", "06:00", durasiMenit = 30, berlakuMulai = sekarang.timeInMillis)
        assertEquals(StatusKegiatan.DITUNDA, DataTugas.statusKegiatan(keg, sekarang))
    }

    @Test
    fun berikutnya_utamakanYangBerlangsungLaluJamTerdekat() {
        val k = KelompokTugas(
            1, "Pagi", mutableListOf(
                ItemKegiatan(1, "Tanpa jam"),
                ItemKegiatan(2, "Sarapan", "07:00", durasiMenit = 30),
                ItemKegiatan(3, "Berangkat", "07:45")
            ), isNotifAktif = true
        )
        val lini = DataTugas.liniWaktuHariIni(listOf(k), pada(7, 10))
        assertEquals(2, DataTugas.kegiatanBerikutnya(lini, pada(7, 10))?.kegiatan?.id)
        assertEquals(3, DataTugas.kegiatanBerikutnya(lini, pada(7, 40))?.kegiatan?.id)

        k.daftarKegiatan.forEach { it.selesai = true }
        assertNull(DataTugas.kegiatanBerikutnya(DataTugas.liniWaktuHariIni(listOf(k), pada(8, 0)), pada(8, 0)))
    }

    @Test
    fun idBaru_kecilDanTidakBentrok() {
        assertEquals(1, AksiRutinitas.idBaru(emptyList()))
        val ada = listOf(KelompokTugas(3, "a", mutableListOf()), KelompokTugas(1_700_000_000, "lama", mutableListOf()))
        assertEquals(4, AksiRutinitas.idBaru(ada))
    }

    @Test
    fun widget_pilihKelompokOtomatisBisaDigeser() {
        val senin = Calendar.MONDAY
        val a = KelompokTugas(1, "A", mutableListOf(), hariPengulangan = mutableListOf(senin))
        val b = KelompokTugas(2, "B", mutableListOf(), isNotifAktif = true)
        val c = KelompokTugas(3, "C", mutableListOf(), hariPengulangan = mutableListOf(Calendar.FRIDAY))
        val semua = listOf(a, b, c)

        assertEquals(1 to 2, WidgetPrefs.pilihKelompok(semua, true, -1, 0, senin).let { it.first?.id to it.second })
        assertEquals(2, WidgetPrefs.pilihKelompok(semua, true, -1, 1, senin).first?.id)
        assertEquals(2, WidgetPrefs.pilihKelompok(semua, true, -1, -1, senin).first?.id)
        assertEquals(3, WidgetPrefs.pilihKelompok(semua, false, 3, 0, senin).first?.id)
        // Kelompok tetap yang sudah dihapus: jatuh ke kelompok pertama
        assertEquals(1, WidgetPrefs.pilihKelompok(semua, false, 99, 0, senin).first?.id)
        assertNull(WidgetPrefs.pilihKelompok(emptyList(), true, -1, 0, senin).first)
    }
}
