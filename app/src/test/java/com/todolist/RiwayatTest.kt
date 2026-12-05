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
    fun deretHarian_mengisiHariKosong() {
        val akhir = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 5, 12, 0, 0) }
        val data = listOf(RingkasanHari("2026-12-03", 2, 4), RingkasanHari("2026-12-05", 3, 3))

        val deret = RepoRiwayat.deretHarian(data, akhir, 3)

        assertEquals(listOf("2026-12-03", "2026-12-04", "2026-12-05"), deret.map { DataTugas.kunciTanggal(it.first) })
        assertEquals(listOf(2, null, 3), deret.map { it.second?.selesai })
    }

    @Test
    fun persenSelesai_gabunganBeberapaHari() {
        assertEquals(null, RepoRiwayat.persenSelesai(emptyList()))
        assertEquals(71, RepoRiwayat.persenSelesai(listOf(RingkasanHari("a", 2, 4), RingkasanHari("b", 3, 3))))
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
