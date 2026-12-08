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

    @Test
    fun cadanganV4_jadwalRutinitasBolakBalik() {
        val data = DataCadangan(
            tanggal = "2026-12-06",
            kelompok = listOf(
                KelompokTugas(1, "Kerja bakti", mutableListOf(ItemKegiatan(1, "Sapu")), jenisJadwal = JenisJadwal.TANGGAL, tanggal = "2026-12-20"),
                KelompokTugas(2, "Siram", mutableListOf(ItemKegiatan(1, "Siram")), jenisJadwal = JenisJadwal.INTERVAL, tanggal = "2026-12-06", intervalHari = 3)
            ),
            riwayat = emptyList()
        )
        val json = Cadangan.keJson(data)
        assertTrue(Regex("\"versi\":\\s*5").containsMatchIn(json))
        val k = Cadangan.dariJson(json)!!.kelompok
        assertEquals(JenisJadwal.TANGGAL, k[0].jenisJadwal)
        assertEquals("2026-12-20", k[0].tanggal)
        assertEquals(JenisJadwal.INTERVAL, k[1].jenisJadwal)
        assertEquals(3, k[1].intervalHari)
    }

    @Test
    fun cadanganV5_penggantiBolakBalik() {
        val p = com.todolist.asisten.Pengganti(1, 1, "2026-12-07", "2026-12-10", "16:00")
        val data = contoh().copy(pengganti = listOf(p))
        assertEquals(listOf(p), Cadangan.dariJson(Cadangan.keJson(data))!!.pengganti)
    }

    @Test
    fun cadanganV4_tanpaPengganti_danBarisRusakDibuang() {
        val json = """
            {"aplikasi":"Rutinku","versi":5,"tanggal":"2026-12-06","kelompok":[],"riwayat":[],
             "pengganti":[{"idKelompok":1,"idKegiatan":1,"tanggalAsal":"2026-12-07","tanggalBaru":"2026-12-10"},
                          {"idKelompok":1}, 7]}
        """.trimIndent()
        val hasil = Cadangan.dariJson(json)!!
        assertEquals(1, hasil.pengganti.size)
        assertEquals("", hasil.pengganti[0].jamBaru)
        assertTrue(Cadangan.dariJson("""{"aplikasi":"Rutinku","versi":4,"tanggal":"","kelompok":[]}""")!!.pengganti.isEmpty())
    }

    @Test
    fun cadanganV3_kegiatanBertanggal_dipindahKeRutinitasSendiri() {
        val json = """
            {"aplikasi":"Rutinku","versi":3,"tanggal":"2026-12-06",
             "kelompok":[{"id":1,"judul":"Senin","hariPengulangan":[2],"daftarKegiatan":[
               {"id":1,"teks":"Olahraga"},
               {"id":2,"teks":"Kerja bakti","jenisJadwal":"TANGGAL","tanggal":"2026-12-20"}]}],
             "riwayat":[]}
        """.trimIndent()
        val k = Cadangan.dariJson(json)!!.kelompok
        assertEquals(2, k.size)
        assertEquals(listOf("Olahraga"), k[0].daftarKegiatan.map { it.nama })
        assertEquals(JenisJadwal.TANGGAL, k[1].jenisJadwal)
        assertEquals("Kerja bakti", k[1].judul)
    }

    @Test
    fun cadanganV2_tanpaFieldJadwal_jadiMingguan() {
        val json = """
            {"aplikasi":"Rutinku","versi":2,"tanggal":"2026-12-05",
             "kelompok":[{"id":1,"judul":"Pagi","daftarKegiatan":[{"id":1,"teks":"Mandi","waktuJam":"05:00"}]}],
             "riwayat":[]}
        """.trimIndent()
        val keg = Cadangan.dariJson(json)!!.kelompok[0].daftarKegiatan[0]
        assertEquals(JenisJadwal.MINGGUAN, keg.jenisJadwal)
        assertEquals("", keg.tanggal)
        assertEquals(0, keg.intervalHari)
    }
}
