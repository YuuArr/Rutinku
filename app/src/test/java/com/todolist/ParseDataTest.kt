package com.todolist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParseDataTest {

    @Test
    fun jsonLengkap_terbacaUtuh() {
        val json = """
            [{"id":7,"judul":"Pagi","daftarKegiatan":[{"id":1,"teks":"Mandi","waktuJam":"05:00",
              "durasiJam":1,"selesai":true,"tidakSelesai":false}],
              "hariPengulangan":[2,3],"isNotifAktif":true,"tampilDiNotifikasi":true,
              "durasiHari":0,"indeksWarna":2}]
        """.trimIndent()

        val hasil = DataTugas.parseDaftarKelompok(json)!!

        assertEquals(1, hasil.size)
        assertEquals("Pagi", hasil[0].judul)
        assertEquals(listOf(2, 3), hasil[0].hariPengulangan)
        assertEquals("Mandi", hasil[0].daftarKegiatan[0].teks)
        assertTrue(hasil[0].daftarKegiatan[0].selesai)
    }

    @Test
    fun fieldHilang_diisiNilaiAman() {
        // Data versi lama: tanpa hariPengulangan, judul, waktuJam
        val json = """[{"id":1,"daftarKegiatan":[{"id":1,"teks":"Belajar"}, null]}, null]"""

        val hasil = DataTugas.parseDaftarKelompok(json)!!

        assertEquals(1, hasil.size)
        assertEquals("", hasil[0].judul)
        assertTrue(hasil[0].hariPengulangan.isEmpty())
        assertEquals(1, hasil[0].daftarKegiatan.size)
        assertEquals("", hasil[0].daftarKegiatan[0].waktuJam)
        // Memanggil fungsi yang memakai field tidak boleh crash
        assertEquals("Belajar", DataTugas.formatTeksKegiatan(hasil[0].daftarKegiatan[0]))
    }

    @Test
    fun durasiJamLama_dimigrasiKeMenit() {
        val json = """[{"id":1,"judul":"A","daftarKegiatan":[{"id":1,"teks":"Kerja","waktuJam":"08:00","durasiJam":2}]}]"""

        val keg = DataTugas.parseDaftarKelompok(json)!![0].daftarKegiatan[0]

        assertEquals(120, keg.durasiMenit)
        assertEquals(0, keg.durasiJam)
        assertTrue(keg.hariKhusus.isEmpty())
        assertEquals("", keg.catatan)
        assertEquals("[08:00 - 10:00] Kerja", DataTugas.formatTeksKegiatan(keg))
    }

    @Test
    fun jsonNull_menjadiDaftarKosong() {
        assertTrue(DataTugas.parseDaftarKelompok("null")!!.isEmpty())
    }

    @Test
    fun jsonRusak_mengembalikanNull() {
        assertNull(DataTugas.parseDaftarKelompok("[{\"id\": 1, \"judul\": "))
    }
}
