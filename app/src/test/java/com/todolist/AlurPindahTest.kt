package com.todolist

import com.todolist.asisten.AksiAsisten
import com.todolist.asisten.Pengganti
import com.todolist.asisten.PenguraiPerintah
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

/** Kalimat Tambah cepat → pengganti → lini waktu Hari ini (tanpa Android). */
class AlurPindahTest {
    /** Selasa 2026-12-08 08:00. */
    private val sekarang: Calendar = Calendar.getInstance().apply { clear(); set(2026, 11, 8, 8, 0) }

    private fun harian() = KelompokTugas(
        1, "Harian", mutableListOf(ItemKegiatan(1, "Olahraga", "07:00"), ItemKegiatan(2, "Makan", "12:00"), ItemKegiatan(3, "Baca", "20:00")),
        isNotifAktif = true
    )

    private fun keDaftar(a: AksiAsisten): Pengganti = when (a) {
        is AksiAsisten.PindahHari -> Pengganti(a.idKelompok, a.idKegiatan, a.tanggalAsal, a.tanggalBaru)
        is AksiAsisten.UbahJam -> Pengganti(a.idKelompok, a.idKegiatan, a.tanggal, a.tanggal, a.jamBaru)
        else -> error("bukan pengganti")
    }

    private fun lini(teks: String): List<Pair<String, String>> {
        val semua = listOf(harian())
        val aksi = PenguraiPerintah.urai(teks, semua, sekarang)!!.aksi!!
        return DataTugas.liniWaktuHariIni(semua, sekarang, listOf(keDaftar(aksi))).map { it.kegiatan.nama to it.kegiatan.waktuJam }
    }

    @Test
    fun ubahJam_urutanLiniIkutBerubah() {
        assertEquals(listOf("Makan" to "12:00", "Olahraga" to "16:00", "Baca" to "20:00"), lini("geser olahraga ke jam 4 sore"))
        assertEquals(listOf("Olahraga" to "07:00", "Makan" to "12:00", "Baca" to "21:00"), lini("tunda baca 1 jam"))
    }

    @Test
    fun pindahBesok_hilangDariHariIni() {
        assertEquals(listOf("Olahraga" to "07:00", "Makan" to "12:00"), lini("pindah baca ke besok"))
    }
}
