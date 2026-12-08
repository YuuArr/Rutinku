package com.todolist

import com.todolist.asisten.Pengganti
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class AlarmPenggantiTest {
    private fun tgl(d: Int): Calendar = Calendar.getInstance().apply { clear(); set(2026, 11, d, 8, 0) }

    private fun senin() = KelompokTugas(
        1, "Senin", mutableListOf(ItemKegiatan(1, "Olahraga", "07:00"), ItemKegiatan(2, "Makan", "12:00")),
        hariPengulangan = mutableListOf(Calendar.MONDAY), isNotifAktif = false
    )

    @Test
    fun lewatiAlarm_kegiatanBerpenggantiDiHariAsal() {
        val p = listOf(Pengganti(1, 1, "2026-12-07", "2026-12-10"), Pengganti(1, 2, "2026-12-07", "2026-12-07", "13:00"))
        assertEquals(setOf(1, 2), DataTugas.lewatiAlarm(senin(), p, tgl(7)))
        assertEquals(emptySet<Int>(), DataTugas.lewatiAlarm(senin(), p, tgl(8)))
    }

    @Test
    fun alarmPengganti_hariBaru_walauRutinitasMati_jamBaru() {
        val p = listOf(Pengganti(1, 1, "2026-12-07", "2026-12-10", "16:00"), Pengganti(1, 2, "2026-12-07", "2026-12-11"))
        val hasil = DataTugas.alarmPengganti(listOf(senin()), p, tgl(10))
        assertEquals(listOf(1 to "16:00"), hasil.map { it.first to it.second.waktuJam })
    }

    @Test
    fun alarmPengganti_kegiatanSelesai_dilewati() {
        val k = senin().apply { daftarKegiatan[0].selesai = true }
        assertEquals(0, DataTugas.alarmPengganti(listOf(k), listOf(Pengganti(1, 1, "2026-12-07", "2026-12-10")), tgl(10)).size)
    }

    @Test
    fun pindahKegiatanTerlewat_statusTerlewatDihapus() {
        val k = senin().apply { daftarKegiatan[0].tidakSelesai = true }
        // Dipindah dari hari ini: tanda terlewat dibuang agar tampil & berbunyi di hari barunya
        assertEquals(true, DataTugas.siapkanPengganti(k, Pengganti(1, 1, "2026-12-07", "2026-12-08"), tgl(7)))
        assertEquals(false, k.daftarKegiatan[0].tidakSelesai)
        // Pengganti untuk hari lain tidak mengubah status hari ini
        val k2 = senin().apply { daftarKegiatan[1].tidakSelesai = true }
        assertEquals(false, DataTugas.siapkanPengganti(k2, Pengganti(1, 2, "2026-12-14", "2026-12-15"), tgl(7)))
        assertEquals(true, k2.daftarKegiatan[1].tidakSelesai)
    }
}
