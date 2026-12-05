package com.todolist

import com.todolist.data.KelompokDenganKegiatan
import com.todolist.data.KonverterRutinku
import com.todolist.data.keDomain
import com.todolist.data.keEntitas
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class PemetaanDataTest {

    @Test
    fun kelompok_bolakBalikEntitas_tetapSama() {
        val asal = KelompokTugas(
            id = 5, judul = "Pagi",
            daftarKegiatan = mutableListOf(
                ItemKegiatan(2, "Olahraga", "06:00", durasiMenit = 45, hariKhusus = listOf(Calendar.MONDAY), catatan = "lari"),
                ItemKegiatan(1, "Mandi", "05:00", selesai = true, pengingatSebelumMenit = 10)
            ),
            hariPengulangan = mutableListOf(2, 3),
            isNotifAktif = true, durasiHari = 0, waktuKadaluarsa = 123L, indeksWarna = 4, urutanManual = true
        )

        val entitas = KelompokDenganKegiatan(
            asal.keEntitas(posisi = 3),
            // Urutan baris DB bisa acak: posisi yang menentukan urutan
            asal.daftarKegiatan.mapIndexed { i, k -> k.keEntitas(asal.id, i) }.reversed()
        )
        val hasil = entitas.keDomain()

        assertEquals(asal, hasil)
        assertEquals(listOf(2, 1), hasil.daftarKegiatan.map { it.id })
    }

    @Test
    fun konverterDaftarHari() {
        val k = KonverterRutinku()
        assertEquals("2,3,7", k.dariDaftar(listOf(2, 3, 7)))
        assertEquals(listOf(2, 3, 7), k.keDaftar("2,3,7"))
        assertEquals(emptyList<Int>(), k.keDaftar(""))
        assertEquals(listOf(4), k.keDaftar("4,x"))
    }
}
