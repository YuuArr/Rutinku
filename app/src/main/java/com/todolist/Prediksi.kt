package com.todolist

import com.todolist.data.RekapFokus
import java.util.Calendar
import java.util.Locale
import kotlin.math.exp
import kotlin.math.min

/** Risiko satu kegiatan hari ini terlewat. */
data class Risiko(val peluang: Double, val alasan: String, val dariModel: Boolean)

/** Ringkasan kualitas model untuk ditampilkan apa adanya. */
data class InfoModel(
    val jumlahSampel: Int,
    val akurasiUji: Int?,      // persen pada 20% data terbaru, null bila data belum cukup
    val akurasiDasar: Int?,    // tebakan "selalu kelas mayoritas" pada data uji yang sama
    val aktif: Boolean         // false = memakai rumus sederhana
)

data class HasilPrediksi(
    val risiko: Map<Pair<Int, Int>, Risiko>,  // (idKelompok, idKegiatan) -> risiko
    val saran: List<String>,
    val info: InfoModel
)

/**
 * Prediksi kegiatan yang rawan terlewat, sepenuhnya di perangkat.
 * Regresi logistik kecil (gradient descent, regularisasi L2) dilatih dari riwayat pengguna sendiri.
 * Fitur suatu hari hanya memakai data SEBELUM hari itu, sehingga tidak ada kebocoran label.
 */
object PrediksiRisiko {
    const val MIN_KEMUNCULAN = 3
    const val MIN_SAMPEL_MODEL = 20
    const val MIN_SAMPEL_UJI = 30
    const val AMBANG_RAWAN = 0.5
    const val JUMLAH_FITUR = 8

    data class Sampel(val tanggal: String, val fitur: DoubleArray, val terlewat: Boolean)

    class ModelLogistik(val bobot: DoubleArray) {
        fun peluang(x: DoubleArray): Double {
            var z = bobot[0]
            for (i in x.indices) z += bobot[i + 1] * x[i]
            return 1.0 / (1.0 + exp(-z))
        }
    }

    /** Full-batch gradient descent; deterministik sehingga bisa diuji. */
    fun latih(data: List<Sampel>, epoch: Int = 400, laju: Double = 0.5, l2: Double = 0.01): ModelLogistik {
        val n = data.first().fitur.size
        val w = DoubleArray(n + 1)
        val model = ModelLogistik(w)
        repeat(epoch) {
            val grad = DoubleArray(n + 1)
            for (s in data) {
                val galat = model.peluang(s.fitur) - if (s.terlewat) 1.0 else 0.0
                grad[0] += galat
                for (i in 0 until n) grad[i + 1] += galat * s.fitur[i]
            }
            for (j in w.indices) {
                val reg = if (j == 0) 0.0 else l2 * w[j]
                w[j] -= laju * (grad[j] / data.size + reg)
            }
        }
        return model
    }

    private fun laplace(terlewat: Int, total: Int) = (terlewat + 1.0) / (total + 2.0)

    /**
     * Fitur satu kegiatan pada satu hari dari riwayat sebelumnya ([sebelum], urut lama → baru, true = terlewat).
     */
    fun fitur(
        sebelum: List<Boolean>, sebelumHariSama: List<Boolean>, menitMulai: Int?, durasiMenit: Int, kemarinAdaTerlewat: Boolean
    ): DoubleArray {
        val baru = sebelum.takeLast(5)
        return doubleArrayOf(
            laplace(sebelum.count { it }, sebelum.size),
            laplace(baru.count { it }, baru.size),
            laplace(sebelumHariSama.count { it }, sebelumHariSama.size),
            (menitMulai ?: 720) / 1440.0,
            if (menitMulai != null && menitMulai < 6 * 60) 1.0 else 0.0,
            if (menitMulai != null && menitMulai >= 21 * 60) 1.0 else 0.0,
            min(durasiMenit / 120.0, 2.0),
            if (kemarinAdaTerlewat) 1.0 else 0.0
        )
    }

    /** Kunci kegiatan lintas hari: ID kegiatan versi lama bisa berganti saat diedit, nama lebih stabil. */
    fun kunci(idKelompok: Int, nama: String) = idKelompok to nama.trim().lowercase(Locale.ROOT)

    private fun hariDari(tanggal: String) = DataTugas.parseKunciTanggal(tanggal)?.get(Calendar.DAY_OF_WEEK) ?: 0

    private fun menitMulai(k: ItemKegiatan?) = k?.let { DataTugas.parseJam(it.waktuJam) }?.let { it.first * 60 + it.second }

    private fun kemarin(tanggal: String): String {
        val c = DataTugas.parseKunciTanggal(tanggal) ?: return ""
        c.add(Calendar.DAY_OF_YEAR, -1)
        return DataTugas.kunciTanggal(c)
    }

    /** Pasangan (idKelompok, tanggal) yang punya kegiatan terlewat. */
    private fun hariBerterlewat(riwayat: List<RiwayatKegiatan>) =
        riwayat.filter { !it.selesai }.map { it.idKelompok to it.tanggal }.toSet()

    /** Dataset latih: satu sampel per catatan riwayat yang punya cukup riwayat sebelumnya. */
    fun bangunDataset(riwayat: List<RiwayatKegiatan>, konfigurasi: Map<Pair<Int, String>, ItemKegiatan>): List<Sampel> {
        val terlewatKelompok = hariBerterlewat(riwayat)
        val hasil = mutableListOf<Sampel>()
        for ((k, baris) in riwayat.groupBy { kunci(it.idKelompok, it.namaKegiatan) }) {
            val urut = baris.sortedBy { it.tanggal }
            val keg = konfigurasi[k]
            for (i in MIN_KEMUNCULAN until urut.size) {
                val r = urut[i]
                val sebelum = urut.subList(0, i)
                val hari = hariDari(r.tanggal)
                hasil += Sampel(
                    r.tanggal,
                    fitur(
                        sebelum.map { !it.selesai },
                        sebelum.filter { hariDari(it.tanggal) == hari }.map { !it.selesai },
                        menitMulai(keg), keg?.durasiMenit ?: 0,
                        (r.idKelompok to kemarin(r.tanggal)) in terlewatKelompok
                    ),
                    !r.selesai
                )
            }
        }
        return hasil.sortedBy { it.tanggal }
    }

    private fun duaKelas(data: List<Sampel>) = data.any { it.terlewat } && data.any { !it.terlewat }

    /** Akurasi pada 20% data terbaru (model dilatih dari 80% sebelumnya) dan akurasi tebakan mayoritas. */
    fun evaluasi(data: List<Sampel>): Pair<Int, Int>? {
        if (data.size < MIN_SAMPEL_UJI) return null
        val batas = (data.size * 0.8).toInt()
        val latihan = data.subList(0, batas)
        val uji = data.subList(batas, data.size)
        if (!duaKelas(latihan) || uji.isEmpty()) return null
        val model = latih(latihan)
        val benar = uji.count { (model.peluang(it.fitur) >= AMBANG_RAWAN) == it.terlewat }
        val mayoritasTerlewat = latihan.count { it.terlewat } * 2 > latihan.size
        val benarDasar = uji.count { it.terlewat == mayoritasTerlewat }
        return benar * 100 / uji.size to benarDasar * 100 / uji.size
    }

    /** Risiko setiap kegiatan [hariIni] dan info model. */
    fun prediksi(
        riwayat: List<RiwayatKegiatan>, lini: List<DataTugas.KegiatanTerjadwal>, hariIni: Calendar
    ): Pair<Map<Pair<Int, Int>, Risiko>, InfoModel> {
        val konfigurasi = lini.associate { kunci(it.kelompok.id, it.kegiatan.nama) to it.kegiatan }
        val dataset = bangunDataset(riwayat, konfigurasi)
        val model = if (dataset.size >= MIN_SAMPEL_MODEL && duaKelas(dataset)) latih(dataset) else null
        val evaluasi = if (model != null) evaluasi(dataset) else null

        val perKunci = riwayat.groupBy { kunci(it.idKelompok, it.namaKegiatan) }.mapValues { (_, v) -> v.sortedBy { it.tanggal } }
        val terlewatKelompok = hariBerterlewat(riwayat)
        val tanggalKemarin = kemarin(DataTugas.kunciTanggal(hariIni))
        val hari = hariIni.get(Calendar.DAY_OF_WEEK)
        val hasil = mutableMapOf<Pair<Int, Int>, Risiko>()
        for (item in lini) {
            val sebelum = perKunci[kunci(item.kelompok.id, item.kegiatan.nama)].orEmpty()
                .filter { it.tanggal < DataTugas.kunciTanggal(hariIni) }
            if (sebelum.size < MIN_KEMUNCULAN) continue
            val terlewat = sebelum.map { !it.selesai }
            val x = fitur(
                terlewat, sebelum.filter { hariDari(it.tanggal) == hari }.map { !it.selesai },
                menitMulai(item.kegiatan), item.kegiatan.durasiMenit,
                (item.kelompok.id to tanggalKemarin) in terlewatKelompok
            )
            val peluang = model?.peluang(x) ?: (0.6 * x[1] + 0.4 * x[0])
            val terakhir = terlewat.takeLast(7)
            hasil[item.kelompok.id to item.kegiatan.id] = Risiko(
                peluang, "Terlewat ${terakhir.count { it }} dari ${terakhir.size} kali terakhir", model != null
            )
        }
        return hasil to InfoModel(dataset.size, evaluasi?.first, evaluasi?.second, model != null)
    }

    /**
     * Saran perbaikan jadwal berbasis aturan dari riwayat 30 hari dan rekap fokus. Maksimal [batas] saran.
     */
    fun saran(
        riwayat: List<RiwayatKegiatan>, kelompok: List<KelompokTugas>, rekapFokus: List<RekapFokus>, batas: Int = 4
    ): List<String> {
        val konfigurasi = kelompok.flatMap { k -> k.daftarKegiatan.map { kunci(k.id, it.nama) to it } }.toMap()
        val kandidat = mutableListOf<Pair<Double, String>>()
        for ((k, baris) in riwayat.groupBy { kunci(it.idKelompok, it.namaKegiatan) }) {
            val keg = konfigurasi[k] ?: continue // kegiatan sudah dihapus
            if (baris.size < 5) continue
            val laju = baris.count { !it.selesai }.toDouble() / baris.size
            if (laju < 0.4) continue
            val persen = (laju * 100).toInt()
            val nama = keg.nama
            val menit = menitMulai(keg)
            val perHari = baris.groupBy { hariDari(it.tanggal) }
                .mapValues { (_, v) -> v.count { !it.selesai } to v.size }
            val hariBuruk = perHari.filter { (_, v) -> v.second >= 2 && v.first.toDouble() / v.second >= 0.7 }.keys
            val teks = when {
                menit != null && menit < 6 * 60 ->
                    "\"$nama\" terlewat $persen% — jam ${keg.waktuJam} mungkin terlalu pagi. Coba geser 30 menit lebih siang."
                menit != null && menit >= 22 * 60 ->
                    "\"$nama\" terlewat $persen% — jam ${keg.waktuJam} mungkin terlalu larut. Coba majukan."
                hariBuruk.isNotEmpty() && hariBuruk.size <= 2 && perHari.size > hariBuruk.size ->
                    "\"$nama\" paling sering terlewat hari ${DataTugas.teksHariKhusus(hariBuruk.toList())}. " +
                        "Pertimbangkan atur hari khusus untuk kegiatan ini."
                menit != null && keg.pengingatSebelumMenit == 0 ->
                    "Tambahkan pengingat 10 menit sebelum \"$nama\" (terlewat $persen%)."
                keg.durasiMenit >= 60 ->
                    "\"$nama\" terlewat $persen%. Coba pecah jadi sesi lebih pendek dari ${DataTugas.teksDurasi(keg.durasiMenit)}."
                else -> "\"$nama\" terlewat $persen% dalam 30 hari terakhir. Pindahkan ke waktu yang lebih longgar?"
            }
            kandidat += laju to teks
        }
        for (r in rekapFokus) {
            val p = r.persenRealisasi ?: continue
            if (r.jumlahSesi < 2 || p >= 70) continue
            val rataRencana = r.rencanaMenit / r.jumlahSesi
            kandidat += (1.0 - p / 100.0) * 0.8 to
                "Fokus \"${r.namaKegiatan}\" rata-rata ${DataTugas.teksDurasi(r.rataRataMenit)} dari rencana " +
                "${DataTugas.teksDurasi(rataRencana)}. Rencana yang lebih pendek lebih mudah dituntaskan."
        }
        return kandidat.sortedByDescending { it.first }.take(batas).map { it.second }
    }
}
