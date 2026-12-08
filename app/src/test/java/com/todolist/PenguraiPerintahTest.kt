package com.todolist

import com.todolist.asisten.AksiAsisten
import com.todolist.asisten.PenguraiPerintah
import com.todolist.asisten.teksPratinjau
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class PenguraiPerintahTest {
    /** Senin 7 Des 2026, 08:00. */
    private val sekarang: Calendar = Calendar.getInstance().apply { clear(); set(2026, 11, 7, 8, 0) }

    private fun pagi() = KelompokTugas(
        1, "Pagi", mutableListOf(
            ItemKegiatan(1, "Olahraga", "07:00", durasiMenit = 30),
            ItemKegiatan(2, "Baca buku", "21:00"),
            ItemKegiatan(3, "Minum")
        ), isNotifAktif = true
    )

    private fun sekolah() = KelompokTugas(
        2, "Sekolah", mutableListOf(ItemKegiatan(1, "Olahraga", "15:00")),
        hariPengulangan = mutableListOf(Calendar.MONDAY, Calendar.WEDNESDAY), isNotifAktif = true
    )

    private fun urai(teks: String, semua: List<KelompokTugas> = listOf(pagi())) =
        PenguraiPerintah.urai(teks, semua, sekarang)

    @Test
    fun pindahKeKamis() {
        assertEquals(AksiAsisten.PindahHari(1, 1, "2026-12-07", "2026-12-10"), urai("pindah olahraga ke kamis")!!.aksi)
    }

    @Test
    fun pindahKeBesok_danLusa() {
        assertEquals(AksiAsisten.PindahHari(1, 1, "2026-12-07", "2026-12-08"), urai("pindahkan olahraga ke besok")!!.aksi)
        assertEquals(AksiAsisten.PindahHari(1, 1, "2026-12-07", "2026-12-09"), urai("geser olahraga lusa")!!.aksi)
    }

    @Test
    fun pindahRutinitasBerhari_asalDariHariJadwalnya() {
        // Rutinitas Sen & Rab, dipindah pada hari Selasa: asal = Rabu (kemunculan terdekat)
        val selasa = Calendar.getInstance().apply { clear(); set(2026, 11, 8, 8, 0) }
        val k = KelompokTugas(3, "Les", mutableListOf(ItemKegiatan(1, "Les gitar", "16:00")),
            hariPengulangan = mutableListOf(Calendar.MONDAY, Calendar.WEDNESDAY))
        assertEquals(
            AksiAsisten.PindahHari(3, 1, "2026-12-09", "2026-12-11"),
            PenguraiPerintah.urai("pindah les gitar ke jumat", listOf(k), selasa)!!.aksi
        )
    }

    @Test
    fun tundaSatuJam_dan30Menit() {
        assertEquals(AksiAsisten.UbahJam(1, 1, "2026-12-07", "08:00"), urai("tunda olahraga 1 jam")!!.aksi)
        assertEquals(AksiAsisten.UbahJam(1, 2, "2026-12-07", "21:30"), urai("undur baca buku 30 menit")!!.aksi)
    }

    @Test
    fun ubahJam_polaAja_danPindahKeJam() {
        assertEquals(AksiAsisten.UbahJam(1, 1, "2026-12-07", "16:00"), urai("olahraga jam 4 sore aja")!!.aksi)
        assertEquals(AksiAsisten.UbahJam(1, 2, "2026-12-07", "19:30"), urai("pindah baca buku ke jam 19.30")!!.aksi)
    }

    @Test
    fun selesai_dan_hapus() {
        assertEquals(AksiAsisten.Tandai(1, 3), urai("selesai minum")!!.aksi)
        assertEquals(AksiAsisten.Tandai(1, 3), urai("udah minum")!!.aksi)
        assertEquals(AksiAsisten.Hapus(1, 2), urai("hapus baca buku")!!.aksi)
    }

    @Test
    fun ambigu_duaKandidat() {
        val h = urai("selesai olahraga", listOf(pagi(), sekolah()))!!
        assertNull(h.aksi)
        assertEquals(2, h.pilihan.size)
    }

    @Test
    fun salahKetik_olaraga() {
        assertEquals(AksiAsisten.Tandai(1, 1), urai("selesai olaraga")!!.aksi)
    }

    @Test
    fun bukanPerintah_null() {
        assertNull(urai("olahraga jam 6 pagi"))
        assertNull(urai("beli susu"))
        // "aja" untuk kegiatan yang belum ada: bukan perintah, biar ditambah sebagai kegiatan baru
        assertNull(urai("renang jam 4 sore aja"))
    }

    @Test
    fun kataKerjaTanpaKegiatanCocok() {
        val h = urai("pindah futsal ke kamis")!!
        assertNull(h.aksi)
        assertTrue(h.pilihan.isEmpty())
        assertTrue(h.kataKerjaDikenal)
    }

    @Test
    fun teksPratinjau() {
        val semua = listOf(pagi())
        assertEquals("Pindah \"Olahraga\" (Pagi): Senin → Kamis",
            AksiAsisten.PindahHari(1, 1, "2026-12-07", "2026-12-10").teksPratinjau(semua, sekarang))
        assertEquals("Ubah jam \"Olahraga\" hari ini: 07:00 → 16:00",
            AksiAsisten.UbahJam(1, 1, "2026-12-07", "16:00").teksPratinjau(semua, sekarang))
        assertEquals("Tandai \"Minum\" selesai", AksiAsisten.Tandai(1, 3).teksPratinjau(semua, sekarang))
        assertEquals("Hapus \"Baca buku\" dari Pagi", AksiAsisten.Hapus(1, 2).teksPratinjau(semua, sekarang))
    }

    @Test
    fun kegiatanBaruBerawalanKataKerja_bukanPerintah() {
        // "buang"/"beres" juga awal nama kegiatan sehari-hari: tanpa kegiatan yang cocok, tambah seperti biasa
        assertNull(urai("Buang sampah jam 7"))
        assertNull(urai("Beres-beres kamar jam 9 pagi"))
        assertNull(urai("hapus riwayat chat"))
        // Kegiatan yang ada tetap dikenali
        assertEquals(AksiAsisten.Hapus(1, 2), urai("hapus baca buku")?.aksi)
    }
}
