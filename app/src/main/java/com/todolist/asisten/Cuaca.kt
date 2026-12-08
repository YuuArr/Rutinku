package com.todolist.asisten

import com.google.gson.JsonParser
import java.util.Locale
import kotlin.math.roundToInt

/** Prakiraan satu jam. [jam] 0..23 waktu lokal lokasi. */
data class CuacaJam(val jam: Int, val suhu: Double, val peluangHujan: Int)

/** Prakiraan per jam untuk satu [tanggal] (yyyy-MM-dd). [diambil] = waktu unduh (millis). */
data class PrakiraanCuaca(val tanggal: String, val perJam: List<CuacaJam>, val diambil: Long = 0L)

/** Mengurai & meringkas data Open-Meteo (tanpa Android, bisa diuji). */
object Cuaca {
    /** Peluang hujan (%) yang dianggap "akan hujan". */
    const val AMBANG_HUJAN = 60

    /** Jawaban `hourly` Open-Meteo → prakiraan per tanggal, urut. JSON rusak / tidak lengkap → kosong. */
    fun urai(json: String, diambil: Long = 0L): List<PrakiraanCuaca> = try {
        val hourly = JsonParser.parseString(json).asJsonObject.getAsJsonObject("hourly")
        val waktu = hourly.getAsJsonArray("time")
        val suhu = hourly.getAsJsonArray("temperature_2m")
        val hujan = hourly.getAsJsonArray("precipitation_probability")
        if (waktu == null || suhu == null || hujan == null || waktu.size() != suhu.size() || waktu.size() != hujan.size()) {
            emptyList()
        } else {
            val perTanggal = linkedMapOf<String, MutableList<CuacaJam>>()
            for (i in 0 until waktu.size()) {
                // "2026-12-07T05:00"; nilai null (data belum ada) dilewati
                if (suhu[i].isJsonNull || hujan[i].isJsonNull) continue
                val t = waktu[i].asString
                val jam = t.substringAfter('T').substringBefore(':').toInt()
                perTanggal.getOrPut(t.substringBefore('T')) { mutableListOf() } +=
                    CuacaJam(jam, suhu[i].asDouble, hujan[i].asInt)
            }
            perTanggal.map { (tgl, daftar) -> PrakiraanCuaca(tgl, daftar, diambil) }
        }
    } catch (_: Exception) {
        emptyList()
    }

    /**
     * Ringkasan untuk kartu, mis. "🌧 24° · hujan 05–07": suhu pada [jam] dan rentang hujan pertama
     * yang belum selesai (dari [jam] ke depan). Tanpa hujan → "☀ 24° · cerah".
     */
    fun ringkas(p: PrakiraanCuaca, jam: Int): String {
        val sekarang = p.perJam.minByOrNull { kotlin.math.abs(it.jam - jam) } ?: return ""
        val suhu = "${sekarang.suhu.roundToInt()}°"
        val rentang = rentangHujan(p, jam) ?: return "☀ $suhu · cerah"
        return "🌧 $suhu · hujan %02d–%02d".format(Locale.ROOT, rentang.first, rentang.last)
    }

    /** Rentang jam hujan (≥ [AMBANG_HUJAN]) pertama yang berakhir pada/sesudah [jam]; null bila tidak ada. */
    fun rentangHujan(p: PrakiraanCuaca, jam: Int): IntRange? {
        val basah = p.perJam.sortedBy { it.jam }.filter { it.peluangHujan >= AMBANG_HUJAN }.map { it.jam }
        var i = 0
        while (i < basah.size) {
            var j = i
            while (j + 1 < basah.size && basah[j + 1] == basah[j] + 1) j++
            if (basah[j] >= jam) return basah[i]..basah[j]
            i = j + 1
        }
        return null
    }
}
