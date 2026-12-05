package com.todolist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CadanganTest {

    private fun contoh() = DataCadangan(
        tanggal = "2026-12-05",
        kelompok = listOf(
            KelompokTugas(
                id = 1, judul = "Pagi", isNotifAktif = true,
                daftarKegiatan = mutableListOf(
                    ItemKegiatan(1, "Mandi", "05:00", durasiMenit = 30, selesai = true, catatan = "air hangat")
                )
            )
        ),
        riwayat = listOf(RiwayatKegiatan("2026-12-04", 1, "Pagi", 1, "Mandi", true))
    )

    @Test
    fun ekspor_laluImpor_hasilSama() {
        val hasil = Cadangan.dariJson(Cadangan.keJson(contoh()))!!

        assertEquals("2026-12-05", hasil.tanggal)
        assertEquals(1, hasil.kelompok.size)
        val keg = hasil.kelompok[0].daftarKegiatan[0]
        assertEquals(30, keg.durasiMenit)
        assertEquals("air hangat", keg.catatan)
        assertTrue(keg.selesai)
        assertEquals(contoh().riwayat, hasil.riwayat)
    }

    @Test
    fun fileLain_ditolak() {
        assertNull(Cadangan.dariJson("bukan json {"))
        assertNull(Cadangan.dariJson("""[{"id":1}]"""))                       // data mentah, bukan cadangan
        assertNull(Cadangan.dariJson("""{"aplikasi":"Lain","versi":1,"kelompok":[]}"""))
        assertNull(Cadangan.dariJson("""{"aplikasi":"Rutinku","versi":99,"kelompok":[]}""")) // versi masa depan
    }

    @Test
    fun riwayatRusak_dibuang() {
        val json = """
            {"aplikasi":"Rutinku","versi":1,"tanggal":"2026-12-05","kelompok":[],
             "riwayat":[{"tanggal":"2026-12-01","idKelompok":1,"idKegiatan":1,"selesai":true},
                        {"idKelompok":2}, 5]}
        """.trimIndent()

        val hasil = Cadangan.dariJson(json)!!

        assertEquals(1, hasil.riwayat.size)
        assertEquals("", hasil.riwayat[0].namaKegiatan)
    }

    @Test
    fun statusDibersihkan_bilaCadanganDariHariLain() {
        val data = contoh()
        Cadangan.bersihkanStatusBila(data.kelompok, data.tanggal, "2026-12-05")
        assertTrue(data.kelompok[0].daftarKegiatan[0].selesai)       // hari yang sama: tetap

        Cadangan.bersihkanStatusBila(data.kelompok, data.tanggal, "2026-12-06")
        assertFalse(data.kelompok[0].daftarKegiatan[0].selesai)
    }
}
