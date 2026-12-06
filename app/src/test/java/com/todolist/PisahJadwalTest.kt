package com.todolist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class PisahJadwalTest {
    private val hariIni: Calendar = Calendar.getInstance().apply { clear(); set(2026, 11, 6, 12, 0) }

    private fun senin() = KelompokTugas(
        1, "Senin", mutableListOf(
            ItemKegiatan(1, "Olahraga", "05:00"),
            ItemKegiatan(2, "Kerja bakti", "07:00", jenisJadwal = JenisJadwal.TANGGAL, tanggal = "2026-12-20"),
            ItemKegiatan(3, "Siram", jenisJadwal = JenisJadwal.INTERVAL, tanggal = "2026-12-06", intervalHari = 3),
            ItemKegiatan(4, "Bayar iuran", jenisJadwal = JenisJadwal.TANGGAL, tanggal = "2026-12-20")
        ), mutableListOf(Calendar.MONDAY), indeksWarna = 2
    )

    @Test
    fun tanpaKegiatanBerjadwal_tidakBerubah() {
        val daftar = listOf(KelompokTugas(1, "Pagi", mutableListOf(ItemKegiatan(1, "Mandi"))))
        assertEquals(null, DataTugas.pisahkanKegiatanBerjadwal(daftar, hariIni))
    }

    @Test
    fun tanggalDigabung_intervalBaru() {
        val hasil = DataTugas.pisahkanKegiatanBerjadwal(listOf(senin()), hariIni)!!
        assertEquals(3, hasil.size)
        assertEquals(listOf("Olahraga"), hasil[0].daftarKegiatan.map { it.nama })

        val bakti = hasil.single { it.jenisJadwal == JenisJadwal.TANGGAL }
        assertEquals("Kerja bakti", bakti.judul)
        assertEquals("2026-12-20", bakti.tanggal)
        assertEquals(listOf("Kerja bakti", "Bayar iuran"), bakti.daftarKegiatan.map { it.nama })
        assertEquals(listOf(1, 2), bakti.daftarKegiatan.map { it.id })
        assertTrue(bakti.daftarKegiatan.all { it.jenisJadwal == JenisJadwal.MINGGUAN && it.tanggal.isEmpty() })
        assertEquals("07:00", bakti.daftarKegiatan[0].waktuJam)
        assertFalse(bakti.isNotifAktif)

        val siram = hasil.single { it.jenisJadwal == JenisJadwal.INTERVAL }
        assertEquals(3, siram.intervalHari)
        assertEquals("2026-12-06", siram.tanggal)
        assertTrue(siram.isNotifAktif) // hari ini hari siram
        assertEquals(3, hasil.map { it.id }.toSet().size)
    }

    @Test
    fun tanggalMasukKeRutinitasTanggalYangSudahAda() {
        val ada = KelompokTugas(
            7, "Desember", mutableListOf(ItemKegiatan(1, "Rapat")),
            jenisJadwal = JenisJadwal.TANGGAL, tanggal = "2026-12-20"
        )
        val hasil = DataTugas.pisahkanKegiatanBerjadwal(listOf(senin(), ada), hariIni)!!
        assertEquals(3, hasil.size) // Senin, Desember, Siram
        assertEquals(listOf("Rapat", "Kerja bakti", "Bayar iuran"), hasil.single { it.id == 7 }.daftarKegiatan.map { it.nama })
    }

    @Test
    fun idempoten() {
        val sekali = DataTugas.pisahkanKegiatanBerjadwal(listOf(senin()), hariIni)!!
        assertEquals(null, DataTugas.pisahkanKegiatanBerjadwal(sekali, hariIni))
    }
}
