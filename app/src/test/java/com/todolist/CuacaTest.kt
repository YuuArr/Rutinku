package com.todolist

import com.todolist.asisten.Cuaca
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CuacaTest {
    /** Dua hari × 24 jam: hujan 80% pukul 05–07 hari pertama, selebihnya 10%. */
    private val json: String = run {
        val waktu = mutableListOf<String>()
        val suhu = mutableListOf<Double>()
        val hujan = mutableListOf<Int>()
        for (t in listOf("2026-12-07", "2026-12-08")) for (j in 0..23) {
            waktu += "\"${t}T%02d:00\"".format(j)
            suhu += 20.0 + j / 2.0
            hujan += if (t == "2026-12-07" && j in 5..7) 80 else 10
        }
        """{"latitude":-6.2,"hourly_units":{"time":"iso8601"},"hourly":{"time":[${waktu.joinToString(",")}],
           "temperature_2m":[${suhu.joinToString(",")}],"precipitation_probability":[${hujan.joinToString(",")}]}}"""
    }

    @Test
    fun urai_duaHari() {
        val hasil = Cuaca.urai(json)
        assertEquals(listOf("2026-12-07", "2026-12-08"), hasil.map { it.tanggal })
        assertEquals(24, hasil[0].perJam.size)
        val jam6 = hasil[0].perJam.first { it.jam == 6 }
        assertEquals(23.0, jam6.suhu, 0.01)
        assertEquals(80, jam6.peluangHujan)
    }

    @Test
    fun urai_rusak_kosong() {
        assertTrue(Cuaca.urai("bukan json").isEmpty())
        assertTrue(Cuaca.urai("""{"hourly":{"time":["2026-12-07T00:00"]}}""").isEmpty())
        assertTrue(Cuaca.urai("").isEmpty())
    }

    @Test
    fun ringkas_rentangHujan() {
        val hari = Cuaca.urai(json)
        assertEquals("🌧 23° · hujan 05–07", Cuaca.ringkas(hari[0], 6))
        assertEquals("☀ 24° · cerah", Cuaca.ringkas(hari[1], 8))
        // Hujan sudah lewat: tidak disebut lagi
        assertEquals("☀ 25° · cerah", Cuaca.ringkas(hari[0], 10))
    }
}
