package com.todolist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class RingkasanTest {

    private val pukul7 = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 5, 7, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private fun kelompok(id: Int, aktif: Boolean, vararg keg: ItemKegiatan) =
        KelompokTugas(id, "K$id", keg.toMutableList(), isNotifAktif = aktif)

    @Test
    fun ringkasan_hanyaKelompokAktif_danAbaikanYangDitunda() {
        val besok = pukul7.timeInMillis + 24 * 3600_000L
        val daftar = listOf(
            kelompok(
                1, true,
                ItemKegiatan(1, "Mandi", "06:00", selesai = true),
                ItemKegiatan(2, "Olahraga", "08:00"),
                ItemKegiatan(3, "Baca", "07:30"),
                ItemKegiatan(4, "Ditunda", "06:30", berlakuMulai = besok)
            ),
            kelompok(2, false, ItemKegiatan(1, "Nonaktif", "09:00"))
        )

        val hasil = DataTugas.hitungRingkasanHariIni(daftar, pukul7)

        assertEquals(1, hasil.jumlahKelompok)
        assertEquals(3, hasil.total)
        assertEquals(1, hasil.selesai)
        assertEquals("Baca", hasil.berikutnya?.teks)
    }

    @Test
    fun teksRingkasan_pagiDanMalam() {
        val r = RingkasanHariIni(jumlahKelompok = 2, total = 4, selesai = 3, berikutnya = null)

        val (judulPagi, isiPagi) = DataTugas.teksRingkasan(r, pagi = true)!!
        assertTrue(judulPagi.contains("Rencana"))
        assertTrue(isiPagi.startsWith("1 kegiatan di 2 kelompok"))

        val (_, isiMalam) = DataTugas.teksRingkasan(r, pagi = false)!!
        assertEquals("Selesai 3 dari 4 kegiatan (75%). 1 belum selesai.", isiMalam)
    }

    @Test
    fun teksRingkasan_tidakAdaKegiatan_null() {
        assertNull(DataTugas.teksRingkasan(RingkasanHariIni(0, 0, 0, null), pagi = false))
        // Pagi tanpa sisa kegiatan tidak perlu notifikasi
        assertNull(DataTugas.teksRingkasan(RingkasanHariIni(1, 2, 2, null), pagi = true))
    }
}
