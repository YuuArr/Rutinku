package com.todolist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class RiwayatTest {

    @Test
    fun streak_menghitungHariTuntasBerturut() {
        assertEquals(0, RepoRiwayat.hitungStreak(emptyList(), tuntasHariIni = false))
        assertEquals(1, RepoRiwayat.hitungStreak(emptyList(), tuntasHariIni = true))
        assertEquals(2, RepoRiwayat.hitungStreak(listOf(true, true, false, true), tuntasHariIni = false))
        assertEquals(3, RepoRiwayat.hitungStreak(listOf(true, true, false), tuntasHariIni = true))
        assertEquals(0, RepoRiwayat.hitungStreak(listOf(false, true), tuntasHariIni = false))
    }

    @Test
    fun snapshot_hanyaKelompokAktif_danLewatiKegiatanYangDitunda() {
        val ditundaHariItu = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 4, 20, 0, 0) }.timeInMillis
        val aktif = KelompokTugas(
            id = 1, judul = "Pagi", isNotifAktif = true,
            daftarKegiatan = mutableListOf(
                ItemKegiatan(1, "Mandi", "05:00", selesai = true),
                ItemKegiatan(2, "Olahraga", "06:00"),
                ItemKegiatan(3, "Sarapan", "07:00", berlakuMulai = ditundaHariItu)
            )
        )
        val nonaktif = KelompokTugas(id = 2, judul = "Libur", daftarKegiatan = mutableListOf(ItemKegiatan(1, "Tidur")))

        val hasil = DataTugas.buatSnapshotRiwayat(listOf(aktif, nonaktif), "2026-12-04")

        assertEquals(listOf(1, 2), hasil.map { it.idKegiatan })
        assertTrue(hasil.all { it.idKelompok == 1 && it.tanggal == "2026-12-04" })
        assertEquals(listOf(true, false), hasil.map { it.selesai })
    }
}
