package com.todolist

import com.todolist.asisten.AksiAsisten
import com.todolist.asisten.CuacaJam
import com.todolist.asisten.MesinSaran
import com.todolist.asisten.PrakiraanCuaca
import com.todolist.asisten.SumberSaran
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class MesinSaranTest {
    /** Senin 2026-12-07 06:00. */
    private val sekarang: Calendar = Calendar.getInstance().apply { clear(); set(2026, 11, 7, 6, 0) }

    private fun lini(vararg keg: ItemKegiatan): List<DataTugas.KegiatanTerjadwal> {
        val k = KelompokTugas(1, "Pagi", keg.toMutableList())
        return keg.map { DataTugas.KegiatanTerjadwal(k, it) }
    }

    private fun cuaca(hujan: (Int) -> Int = { 10 }, suhu: (Int) -> Double = { 27.0 }) =
        PrakiraanCuaca("2026-12-07", (0..23).map { CuacaJam(it, suhu(it), hujan(it)) })

    @Test
    fun hujanDiJamOlahraga_pindahKeJamKering() {
        val hasil = MesinSaran.susun(
            lini(ItemKegiatan(1, "Olahraga", "07:00")), cuaca(hujan = { if (it in 5..8) 80 else 10 }), emptyMap(), emptySet(), sekarang
        )
        assertEquals(1, hasil.size)
        assertEquals(AksiAsisten.UbahJam(1, 1, "2026-12-07", "09:00"), hasil[0].aksi)
        assertEquals("hujan:1:1:2026-12-07", hasil[0].id)
        assertEquals(SumberSaran.ATURAN, hasil[0].sumber)
        assertEquals("Geser ke 09:00", hasil[0].labelAksi)
    }

    @Test
    fun hujanSeharian_pindahBesok() {
        val hasil = MesinSaran.susun(lini(ItemKegiatan(1, "Lari pagi", "07:00")), cuaca(hujan = { 80 }), emptyMap(), emptySet(), sekarang)
        assertEquals(AksiAsisten.PindahHari(1, 1, "2026-12-07", "2026-12-08"), hasil.single().aksi)
        assertEquals("Pindah ke besok", hasil.single().labelAksi)
    }

    @Test
    fun bukanLuarRuang_tidakAdaSaran() {
        val hasil = MesinSaran.susun(lini(ItemKegiatan(1, "Baca buku", "07:00")), cuaca(hujan = { 80 }), emptyMap(), emptySet(), sekarang)
        assertTrue(hasil.isEmpty())
    }

    @Test
    fun panas_pindahPagi() {
        val suhu = { j: Int -> if (j in 10..16) 35.0 else if (j in 6..9) 28.0 else 33.0 }
        val hasil = MesinSaran.susun(lini(ItemKegiatan(1, "Bersepeda", "13:00")), cuaca(suhu = suhu), emptyMap(), emptySet(), sekarang)
        assertEquals(AksiAsisten.UbahJam(1, 1, "2026-12-07", "09:00"), hasil.single().aksi)
        assertEquals("panas:1:1:2026-12-07", hasil.single().id)
    }

    @Test
    fun risikoTinggi_geserSatuJam() {
        val risiko = mapOf((1 to 1) to Risiko(0.7, "Terlewat 4 dari 7 kali terakhir", true))
        val hasil = MesinSaran.susun(lini(ItemKegiatan(1, "Baca buku", "20:00")), null, risiko, emptySet(), sekarang)
        assertEquals(AksiAsisten.UbahJam(1, 1, "2026-12-07", "19:00"), hasil.single().aksi)
        // Risiko rendah atau jarang terlewat: tidak ada saran
        val rendah = mapOf((1 to 1) to Risiko(0.3, "Terlewat 4 dari 7 kali terakhir", true))
        assertTrue(MesinSaran.susun(lini(ItemKegiatan(1, "Baca buku", "20:00")), null, rendah, emptySet(), sekarang).isEmpty())
        val jarang = mapOf((1 to 1) to Risiko(0.7, "Terlewat 2 dari 7 kali terakhir", true))
        assertTrue(MesinSaran.susun(lini(ItemKegiatan(1, "Baca buku", "20:00")), null, jarang, emptySet(), sekarang).isEmpty())
    }

    @Test
    fun diabaikan_tidakMuncul() {
        val hasil = MesinSaran.susun(
            lini(ItemKegiatan(1, "Olahraga", "07:00")), cuaca(hujan = { 80 }), emptyMap(), setOf("hujan:1:1:2026-12-07"), sekarang
        )
        assertTrue(hasil.isEmpty())
    }

    @Test
    fun maksDua() {
        val hasil = MesinSaran.susun(
            lini(ItemKegiatan(1, "Olahraga", "07:00"), ItemKegiatan(2, "Lari", "08:00"), ItemKegiatan(3, "Futsal", "09:00")),
            cuaca(hujan = { 80 }), emptyMap(), emptySet(), sekarang
        )
        assertEquals(2, hasil.size)
        // Kegiatan selesai / jamnya sudah lewat dilewati
        val selesai = ItemKegiatan(1, "Olahraga", "07:00").apply { this.selesai = true }
        assertTrue(MesinSaran.susun(lini(selesai, ItemKegiatan(2, "Lari", "05:30")), cuaca(hujan = { 80 }), emptyMap(), emptySet(), sekarang).isEmpty())
    }
}
