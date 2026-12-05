package com.todolist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class LogikaWaktuTest {

    private fun jam(h: Int, m: Int = 0, hariTambah: Int = 0): Calendar =
        Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 5, h, m, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, hariTambah)
        }

    private fun kegiatan(waktu: String, durasiMenit: Int = 0) = ItemKegiatan(1, "Mandi", waktu, durasiMenit = durasiMenit)

    @Test
    fun hitungJamSelesai_melewatiTengahMalam() {
        assertEquals("01:30", DataTugas.hitungJamSelesai("23:30", 120))
        assertEquals("08:15", DataTugas.hitungJamSelesai("07:15", 60))
        assertEquals("08:00", DataTugas.hitungJamSelesai("07:15", 45))
    }

    @Test
    fun formatTeksKegiatan_denganDanTanpaDurasi() {
        assertEquals("Mandi", DataTugas.formatTeksKegiatan(kegiatan("")))
        assertEquals("[05:00] Mandi", DataTugas.formatTeksKegiatan(kegiatan("05:00")))
        assertEquals("[05:00 - 07:00] Mandi", DataTugas.formatTeksKegiatan(kegiatan("05:00", 120)))
    }

    @Test
    fun batasWaktu_tanpaJam_null() {
        assertNull(DataTugas.hitungBatasWaktu(kegiatan(""), jam(10)))
    }

    @Test
    fun terlewat_setelahJamMulaiDitambahDurasi() {
        val keg = kegiatan("08:00", 60)
        assertFalse(DataTugas.isTerlewat(keg, jam(8, 30)))   // masih dalam durasi
        assertTrue(DataTugas.isTerlewat(keg, jam(9, 1)))     // sudah lewat 09:00
    }

    @Test
    fun salinStatus_hanyaUntukKegiatanYangSama() {
        val lama = listOf(
            ItemKegiatan(1, "Mandi", "05:00", selesai = true),
            ItemKegiatan(2, "Sarapan", "06:00", tidakSelesai = true)
        )
        val baru = listOf(
            ItemKegiatan(1, " mandi ", "05:00"),  // sama (beda spasi/huruf besar)
            ItemKegiatan(2, "Sarapan", "06:30")   // jam diubah: status tidak disalin
        )

        DataTugas.salinStatusKegiatan(lama, baru)

        assertTrue(baru[0].selesai)
        assertFalse(baru[1].tidakSelesai)
    }

    @Test
    fun kegiatanDibuatSetelahJamnya_ditundaSampaiBesok() {
        val kelompok = KelompokTugas(
            id = 1, judul = "Pagi",
            daftarKegiatan = mutableListOf(kegiatan("08:00"), ItemKegiatan(2, "Tidur", "22:00"))
        )
        val sekarang = jam(20)

        val ditunda = DataTugas.tundaKegiatanYangSudahLewat(kelompok, sekarang)

        assertEquals(listOf(1), ditunda.map { it.id })            // hanya 08:00 yang ditunda
        // Switch ditekan lagi di hari yang sama: tidak ada pemberitahuan ulang
        assertTrue(DataTugas.tundaKegiatanYangSudahLewat(kelompok, jam(20, 5)).isEmpty())
        assertFalse(DataTugas.isTerlewat(kelompok.daftarKegiatan[0], jam(21)))           // hari ini aman
        assertTrue(DataTugas.isTerlewat(kelompok.daftarKegiatan[0], jam(9, hariTambah = 1))) // besok dihitung
    }
}
