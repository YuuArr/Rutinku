package com.todolist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class KalenderTest {
    private val hari: Calendar = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 7, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private fun pada(jam: Int, menit: Int = 0) = (hari.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, jam); set(Calendar.MINUTE, menit)
    }.timeInMillis

    private fun acara(judul: String, mulai: Long, selesai: Long, seharian: Boolean = false) =
        AcaraKalender(1, judul, mulai, selesai, seharian, "Pribadi", 0)

    @Test
    fun kegiatanBerdurasi_bentrokBilaTumpangTindih() {
        val belajar = ItemKegiatan(1, "Belajar", "19:00", durasiMenit = 60)
        val rapat = acara("Rapat", pada(19, 30), pada(20, 30))
        assertEquals("Rapat", Kalender.cariBentrok(belajar, listOf(rapat), hari)?.judul)
    }

    @Test
    fun bersebelahan_tidakBentrok() {
        val belajar = ItemKegiatan(1, "Belajar", "19:00", durasiMenit = 60)
        val setelahnya = acara("Makan", pada(20), pada(21))
        val sebelumnya = acara("Les", pada(18), pada(19))
        assertNull(Kalender.cariBentrok(belajar, listOf(setelahnya, sebelumnya), hari))
    }

    @Test
    fun acaraSeharianDanKegiatanTanpaJam_diabaikan() {
        val libur = acara("Libur", pada(0), pada(0) + 86_400_000L, seharian = true)
        assertNull(Kalender.cariBentrok(ItemKegiatan(1, "Lari", "06:00", durasiMenit = 30), listOf(libur), hari))
        assertNull(Kalender.cariBentrok(ItemKegiatan(2, "Baca"), listOf(acara("X", pada(0), pada(23))), hari))
    }

    @Test
    fun kegiatanTanpaDurasi_dianggapSatuMenit() {
        val obat = ItemKegiatan(1, "Minum obat", "21:00")
        assertEquals("Nonton", Kalender.cariBentrok(obat, listOf(acara("Nonton", pada(20, 30), pada(22))), hari)?.judul)
        assertNull(Kalender.cariBentrok(obat, listOf(acara("Telepon", pada(21, 1), pada(21, 30))), hari))
    }
}
