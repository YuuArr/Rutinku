package com.todolist

import com.todolist.ui.BarisLini
import com.todolist.ui.saringLini
import com.todolist.ui.sapaan
import org.junit.Assert.assertEquals
import org.junit.Test

class HariIniTest {
    @Test
    fun sapaan_rentangJam() {
        assertEquals("Selamat pagi", sapaan(4))
        assertEquals("Selamat pagi", sapaan(10))
        assertEquals("Selamat siang", sapaan(11))
        assertEquals("Selamat siang", sapaan(14))
        assertEquals("Selamat sore", sapaan(17))
        assertEquals("Selamat malam", sapaan(18))
        assertEquals("Selamat malam", sapaan(3))
    }

    private fun baris(): List<BarisLini> {
        val k1 = KelompokTugas(1, "Pagi", mutableListOf(ItemKegiatan(1, "Lari", "05:00")))
        val k2 = KelompokTugas(2, "Sekolah", mutableListOf(ItemKegiatan(1, "Belajar", "19:00")))
        val acara = AcaraKalender(9, "Rapat", 0L, 1L, false, "Pribadi", 0)
        return listOf(
            BarisLini.Kegiatan(DataTugas.KegiatanTerjadwal(k1, k1.daftarKegiatan[0]), null),
            BarisLini.Acara(acara, 0L),
            BarisLini.Kegiatan(DataTugas.KegiatanTerjadwal(k2, k2.daftarKegiatan[0]), null)
        )
    }

    @Test
    fun saringLini_pertahankanAcaraKalender() {
        val hasil = saringLini(baris(), 1)
        assertEquals(listOf("k-1-1", "a-9-0"), hasil.map { it.kunci })
    }

    @Test
    fun saringLini_null_semua() {
        assertEquals(3, saringLini(baris(), null).size)
    }
}
