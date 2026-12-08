package com.todolist.asisten

import com.todolist.DataTugas
import com.todolist.PrediksiRisiko
import com.todolist.Risiko
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class SumberSaran { ATURAN, AI }

/**
 * Satu saran di kartu Hari ini. [id] = "jenis:idKelompok:idKegiatan:tanggal" (untuk Abaikan).
 * [aksi] dijalankan lewat AksiRutinitas.jalankan bila pengguna menekan [labelAksi].
 */
data class Saran(val id: String, val sumber: SumberSaran, val teks: String, val aksi: AksiAsisten?, val labelAksi: String)

/** Saran berbasis aturan (tanpa internet kecuali data cuaca): hujan, panas, dan kebiasaan terlewat. */
object MesinSaran {
    /** Kata pada nama kegiatan yang dianggap di luar ruangan. */
    val KATA_LUAR_RUANG = listOf(
        "olahraga", "lari", "jogging", "joging", "sepeda", "bersepeda", "gowes", "jalan pagi", "jalan sore", "jalan kaki",
        "futsal", "sepak bola", "main bola", "badminton", "bulu tangkis", "basket", "voli", "renang", "senam",
        "berkebun", "siram tanaman", "menyiram", "jemur", "menjemur", "cuci motor", "cuci mobil", "mancing", "memancing"
    )

    private const val HUJAN_KERING = 30
    private const val SUHU_PANAS = 34.0
    private const val SUHU_NYAMAN = 31.0
    private const val MIN_TERLEWAT = 3
    private val POLA_TERLEWAT = Regex("""Terlewat (\d+) dari (\d+)""")

    fun luarRuang(nama: String): Boolean {
        val n = nama.lowercase(Locale.ROOT)
        return KATA_LUAR_RUANG.any { kata -> Regex("""(^|\W)${Regex.escape(kata)}(\W|$)""").containsMatchIn(n) }
    }

    fun susun(
        lini: List<DataTugas.KegiatanTerjadwal>,
        cuaca: PrakiraanCuaca?,
        risiko: Map<Pair<Int, Int>, Risiko>,
        diabaikan: Set<String>,
        sekarang: Calendar,
        batas: Int = 2
    ): List<Saran> {
        val tanggal = DataTugas.kunciTanggal(sekarang)
        val jamSekarang = String.format(Locale.ROOT, "%02d:%02d", sekarang.get(Calendar.HOUR_OF_DAY), sekarang.get(Calendar.MINUTE))
        val jamMin = sekarang.get(Calendar.HOUR_OF_DAY) + 1
        val cuacaHariIni = cuaca?.takeIf { it.tanggal == tanggal }
        val calon = lini.filter { t ->
            val k = t.kegiatan
            k.waktuJam.isNotEmpty() && k.waktuJam > jamSekarang && !k.selesai && !k.tidakSelesai
        }

        val dariCuaca = mutableListOf<Saran>()
        if (cuacaHariIni != null) {
            for (t in calon.filter { luarRuang(it.kegiatan.nama) }) {
                saranCuaca(t, cuacaHariIni, tanggal, jamMin, sekarang)?.let { dariCuaca += it }
            }
        }

        val dariRisiko = calon.mapNotNull { t ->
            val r = risiko[t.kelompok.id to t.kegiatan.id] ?: return@mapNotNull null
            saranRisiko(t, r, tanggal, jamSekarang)?.let { it to r.peluang }
        }.sortedByDescending { it.second }.map { it.first }

        val terpakai = mutableSetOf<Pair<Int, Int>>()
        return (dariCuaca + dariRisiko)
            .filter { it.id !in diabaikan }
            // Satu saran per kegiatan
            .filter { s -> s.aksi == null || terpakai.add(s.aksi.idKelompok to s.aksi.idKegiatan) }
            .take(batas)
    }

    private fun saranCuaca(
        t: DataTugas.KegiatanTerjadwal, p: PrakiraanCuaca, tanggal: String, jamMin: Int, sekarang: Calendar
    ): Saran? {
        val k = t.kegiatan
        val jam = k.waktuJam.substringBefore(':').toIntOrNull() ?: return null
        val menit = k.waktuJam.substringAfter(':')
        val diJam = p.perJam.find { it.jam == jam } ?: return null
        val idK = t.kelompok.id
        val calonJam = p.perJam.filter { it.jam >= jamMin }

        if (diJam.peluangHujan >= Cuaca.AMBANG_HUJAN) {
            val id = "hujan:$idK:${k.id}:$tanggal"
            val kering = calonJam.filter { it.peluangHujan < HUJAN_KERING }.minWithOrNull(compareBy({ abs(it.jam - jam) }, { it.jam }))
            if (kering != null) {
                val jamBaru = String.format(Locale.ROOT, "%02d:%s", kering.jam, menit)
                return Saran(
                    id, SumberSaran.ATURAN,
                    "Hujan ${diJam.peluangHujan}% sekitar ${k.waktuJam}. Geser \"${k.nama}\" ke $jamBaru?",
                    AksiAsisten.UbahJam(idK, k.id, tanggal, jamBaru), "Geser ke $jamBaru"
                )
            }
            val besok = DataTugas.kunciTanggal((sekarang.clone() as Calendar).apply { add(Calendar.DATE, 1) })
            return Saran(
                id, SumberSaran.ATURAN,
                "Hujan hampir seharian. Pindah \"${k.nama}\" ke besok?",
                AksiAsisten.PindahHari(idK, k.id, tanggal, besok), "Pindah ke besok"
            )
        }
        if (diJam.suhu >= SUHU_PANAS) {
            val sejuk = calonJam.filter { it.suhu < SUHU_NYAMAN && it.peluangHujan < Cuaca.AMBANG_HUJAN }
                .minWithOrNull(compareBy({ abs(it.jam - jam) }, { it.jam })) ?: return null
            val jamBaru = String.format(Locale.ROOT, "%02d:%s", sejuk.jam, menit)
            return Saran(
                "panas:$idK:${k.id}:$tanggal", SumberSaran.ATURAN,
                "Panas ${diJam.suhu.roundToInt()}° pukul ${k.waktuJam}. Geser \"${k.nama}\" ke $jamBaru?",
                AksiAsisten.UbahJam(idK, k.id, tanggal, jamBaru), "Geser ke $jamBaru"
            )
        }
        return null
    }

    private fun saranRisiko(t: DataTugas.KegiatanTerjadwal, r: Risiko, tanggal: String, jamSekarang: String): Saran? {
        if (r.peluang < PrediksiRisiko.AMBANG_RAWAN) return null
        val cocok = POLA_TERLEWAT.find(r.alasan) ?: return null
        val terlewat = cocok.groupValues[1].toInt()
        val dari = cocok.groupValues[2].toInt()
        if (terlewat < MIN_TERLEWAT || dari > 7) return null
        val k = t.kegiatan
        val (j, m) = k.waktuJam.split(':').map { it.toIntOrNull() ?: return null }
        val menitAsal = j * 60 + m
        // Pagi buta → lebih siang; selebihnya lebih awal (kecuali hasilnya sudah lewat)
        var menitBaru = if (j < 6) menitAsal + 60 else menitAsal - 60
        var jamBaru = String.format(Locale.ROOT, "%02d:%02d", menitBaru / 60, menitBaru % 60)
        if (jamBaru <= jamSekarang) {
            menitBaru = menitAsal + 60
            if (menitBaru >= 24 * 60) return null
            jamBaru = String.format(Locale.ROOT, "%02d:%02d", menitBaru / 60, menitBaru % 60)
        }
        return Saran(
            "risiko:${t.kelompok.id}:${k.id}:$tanggal", SumberSaran.ATURAN,
            "\"${k.nama}\" sering terlewat ($terlewat dari $dari). Coba geser ke $jamBaru?",
            AksiAsisten.UbahJam(t.kelompok.id, k.id, tanggal, jamBaru), "Geser ke $jamBaru"
        )
    }
}
