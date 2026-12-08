package com.todolist

import com.todolist.asisten.Pengganti
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

/** Agenda hari-hari mendatang di bawah lini waktu Hari ini. */
class AgendaTest {
    /** Selasa 2026-12-08 08:00. */
    private val sekarang: Calendar = Calendar.getInstance().apply { clear(); set(2026, 11, 8, 8, 0) }

    private fun kamis() = KelompokTugas(
        1, "Kamis", mutableListOf(ItemKegiatan(1, "Olahraga", "07:00")),
        hariPengulangan = mutableListOf(Calendar.THURSDAY)
    )

    private fun harian() = KelompokTugas(2, "Harian", mutableListOf(ItemKegiatan(1, "Minum", "09:00")), isNotifAktif = true)

    private fun ringkas(daftar: List<KelompokTugas>, pengganti: List<Pengganti> = emptyList()) =
        DataTugas.agendaMendatang(daftar, sekarang, pengganti).map { (hari, isi) ->
            DataTugas.kunciTanggal(hari) to isi.map { it.kegiatan.nama + (it.pindahanDari?.let { d -> "<$d" } ?: "") }
        }

    @Test
    fun pindahKamisKeJumat_turunKeJumat() {
        assertEquals(listOf("2026-12-10" to listOf("Olahraga")), ringkas(listOf(kamis())))
        val p = listOf(Pengganti(1, 1, "2026-12-10", "2026-12-11"))
        assertEquals(listOf("2026-12-11" to listOf("Olahraga<Kam")), ringkas(listOf(kamis()), p))
    }

    @Test
    fun ubahJamHariLain_memakaiJamBaru_danUrutMenurutJam() {
        val p = listOf(Pengganti(1, 1, "2026-12-10", "2026-12-10", "10:00"))
        val agenda = DataTugas.agendaMendatang(listOf(kamis(), harian()), sekarang, p)
        val kamis = agenda.first { DataTugas.kunciTanggal(it.first) == "2026-12-10" }.second
        assertEquals(listOf("Minum" to "09:00", "Olahraga" to "10:00"), kamis.map { it.kegiatan.nama to it.kegiatan.waktuJam })
    }

    @Test
    fun rutinitasHarian_enamHariKeDepan_mati_danKadaluarsa() {
        assertEquals(6, ringkas(listOf(harian())).size)
        // Rutinitas tanpa jadwal yang dimatikan tidak tampil
        assertEquals(0, ringkas(listOf(harian().apply { isNotifAktif = false })).size)
        // Masa aktif habis Kamis 00:00: hanya Rabu yang tampil
        val habis = Calendar.getInstance().apply { clear(); set(2026, 11, 10, 0, 0) }.timeInMillis
        assertEquals(listOf("2026-12-09"), ringkas(listOf(harian().apply { waktuKadaluarsa = habis })).map { it.first })
    }

    @Test
    fun kegiatanHariKhusus_hanyaDiHarinya() {
        val k = harian().apply { daftarKegiatan[0].hariKhusus = listOf(Calendar.FRIDAY) }
        assertEquals(listOf("2026-12-11"), ringkas(listOf(k)).map { it.first })
    }
}
