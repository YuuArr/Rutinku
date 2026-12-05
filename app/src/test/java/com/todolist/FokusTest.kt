package com.todolist

import com.todolist.data.RekapFokus
import com.todolist.data.SesiFokus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FokusTest {
    private val awal = 1_000_000L
    private fun sesi(target: Int = 25) = KeadaanFokus(1, "Pagi", 2, "Belajar", target, mulaiPertama = awal)

    @Test
    fun waktuBerjalanDanSisa() {
        val k = sesi()
        assertEquals(10 * 60_000L, k.msFokus(awal + 10 * 60_000L))
        assertEquals(15 * 60_000L, k.msSisa(awal + 10 * 60_000L))
        assertEquals(awal + 25 * 60_000L, k.waktuHabis())
    }

    @Test
    fun jedaMenghentikanWaktu_lanjutMenyambung() {
        val dijeda = sesi().jeda(awal + 5 * 60_000L)
        assertTrue(dijeda.dijeda)
        assertNull(dijeda.waktuHabis())
        // 10 menit dijeda tidak dihitung
        assertEquals(5 * 60_000L, dijeda.msFokus(awal + 15 * 60_000L))

        val lanjut = dijeda.lanjut(awal + 15 * 60_000L)
        assertEquals(7 * 60_000L, lanjut.msFokus(awal + 17 * 60_000L))
        // Target tercapai 20 menit setelah dilanjutkan (25 - 5 yang sudah terkumpul)
        assertEquals(awal + 35 * 60_000L, lanjut.waktuHabis())
    }

    @Test
    fun lewatTarget_sisaNegatif_danTambahMenit() {
        val k = sesi(10)
        assertEquals(-2 * 60_000L, k.msSisa(awal + 12 * 60_000L))
        assertEquals("+02:00", Fokus.teksDurasiJam(k.msSisa(awal + 12 * 60_000L)))
        assertEquals(3 * 60_000L, k.tambahMenit(5).msSisa(awal + 12 * 60_000L))
        assertEquals("03:00", Fokus.teksDurasiJam(3 * 60_000L))
    }

    @Test
    fun rekapRencanaVsRealisasi() {
        val r = RekapFokus("Belajar", "Malam", jumlahSesi = 2, rencanaMenit = 60, detikFokus = 48 * 60)
        assertEquals(24, r.rataRataMenit)
        assertEquals(80, r.persenRealisasi)
        assertNull(r.copy(rencanaMenit = 0).persenRealisasi)
    }

    @Test
    fun cadanganV2_menyimpanSesiFokus_v1TetapTerbaca() {
        val data = DataCadangan(
            tanggal = "2026-12-05", kelompok = emptyList(), riwayat = emptyList(),
            sesiFokus = listOf(SesiFokus(7, "2026-12-05", 1, "Pagi", 2, "Belajar", 1L, 2L, 25, 1500, true))
        )
        val dibaca = Cadangan.dariJson(Cadangan.keJson(data))
        assertNotNull(dibaca)
        assertEquals(1, dibaca!!.sesiFokus.size)
        assertEquals(0L, dibaca.sesiFokus[0].id) // ID dibuat ulang oleh database
        assertEquals(1500L, dibaca.sesiFokus[0].detikFokus)

        val v1 = """{"aplikasi":"Rutinku","versi":1,"tanggal":"2026-12-01","kelompok":[],"riwayat":[]}"""
        assertEquals(emptyList<SesiFokus>(), Cadangan.dariJson(v1)!!.sesiFokus)
    }
}
