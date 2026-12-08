package com.todolist.asisten

import com.todolist.DataTugas
import com.todolist.ItemKegiatan
import com.todolist.JenisJadwal
import com.todolist.KelompokTugas
import java.util.Calendar
import java.util.Locale

/**
 * Hasil urai perintah. [aksi] terisi bila tepat satu kegiatan cocok; [pilihan] berisi aksi untuk tiap kandidat
 * bila nama ambigu. [kataKerjaDikenal] = kalimat jelas sebuah perintah walau kegiatannya tidak ditemukan.
 */
data class HasilPerintah(val aksi: AksiAsisten?, val pilihan: List<AksiAsisten>, val kataKerjaDikenal: Boolean)

/**
 * Pengurai perintah berbasis aturan (offline): pindah / tunda / ubah jam / selesai / hapus.
 * Mengembalikan null bila kalimat bukan perintah, sehingga Tambah cepat menambah kegiatan seperti biasa.
 */
object PenguraiPerintah {
    private val KATA_PINDAH = setOf("pindah", "pindahkan", "geser", "geserkan")
    private val KATA_TUNDA = setOf("tunda", "tundakan", "undur", "mundurkan")
    private val KATA_SELESAI = setOf("selesai", "udah", "sudah", "beres")
    private val KATA_HAPUS = setOf("hapus", "buang")

    private val HARI = mapOf(
        "senin" to Calendar.MONDAY, "selasa" to Calendar.TUESDAY, "rabu" to Calendar.WEDNESDAY,
        "kamis" to Calendar.THURSDAY, "jumat" to Calendar.FRIDAY, "sabtu" to Calendar.SATURDAY,
        "minggu" to Calendar.SUNDAY, "ahad" to Calendar.SUNDAY
    )
    private const val POLA_WAKTU = "pagi|siang|sore|malam"
    private const val POLA_JAM = """(?:(?:jam|pukul)\s*)?(\d{1,2})(?:[.:](\d{2}))?(?:\s*($POLA_WAKTU))?"""
    private val RE_TARGET_HARI = Regex("""\s+(?:ke\s+)?(besok|lusa|${HARI.keys.joinToString("|")})$""")
    private val RE_TARGET_JAM = Regex("""\s+(?:ke\s+)?(?:jam|pukul)\s*(\d{1,2})(?:[.:](\d{2}))?(?:\s*($POLA_WAKTU))?$|\s+(?:ke\s+)?(\d{1,2})[.:](\d{2})(?:\s*($POLA_WAKTU))?$""")
    private val RE_DELTA = Regex("""\s+(\d{1,3})\s*(menit|mnt|jam)$""")
    private val RE_AJA = Regex("""^(.+?)\s+$POLA_JAM\s+(?:aja|saja)$""")

    fun urai(teks: String, semua: List<KelompokTugas>, sekarang: Calendar): HasilPerintah? {
        val t = teks.lowercase(Locale.ROOT).replace("jum'at", "jumat")
            .replace(Regex("""[^a-z0-9:.\s]"""), " ").replace(Regex("""\s+"""), " ").trim().trimEnd('.')
        if (t.isEmpty()) return null
        val kata = t.substringBefore(' ')
        val sisa = t.substringAfter(' ', "").trim()
        val hariIni = DataTugas.kunciTanggal(sekarang)

        return when (kata) {
            in KATA_PINDAH -> {
                RE_TARGET_HARI.find(sisa)?.let { m ->
                    val kataHari = m.groupValues[1]
                    val namaKeg = sisa.substring(0, m.range.first)
                    pindahKeRutinitas(namaKeg, kataHari, semua, sekarang)?.let { return it }
                    val tujuan = tanggalTujuan(kataHari, sekarang)
                    hasil(namaKeg, semua) { k, keg ->
                        val asal = tanggalAsal(k, keg, sekarang) ?: return@hasil null
                        if (asal == tujuan) null else AksiAsisten.PindahHari(k.id, keg.id, asal, tujuan)
                    }
                } ?: RE_TARGET_JAM.find(sisa)?.let { m ->
                    val g = m.groupValues
                    val jam = if (g[1].isNotEmpty()) keJam(g[1], g[2], g[3]) else keJam(g[4], g[5], g[6])
                    jam?.let {
                        hasil(sisa.substring(0, m.range.first), semua) { k, keg -> AksiAsisten.UbahJam(k.id, keg.id, hariIni, jam) }
                    }
                } ?: HasilPerintah(null, emptyList(), true)
            }
            in KATA_TUNDA -> {
                val m = RE_DELTA.find(sisa) ?: return HasilPerintah(null, emptyList(), true)
                val menit = m.groupValues[1].toInt() * if (m.groupValues[2] == "jam") 60 else 1
                hasil(sisa.substring(0, m.range.first), semua) { k, keg ->
                    if (keg.waktuJam.isEmpty()) null
                    else AksiAsisten.UbahJam(k.id, keg.id, hariIni, DataTugas.hitungJamSelesai(keg.waktuJam, menit))
                }
            }
            // "Buang sampah", "Beres-beres kamar": juga nama kegiatan sehari-hari. Tanpa kegiatan yang cocok,
            // kalimat dianggap kegiatan baru (null), bukan perintah yang tidak dipahami.
            in KATA_SELESAI -> if (cocokkan(sisa, semua).isEmpty()) null else hasil(sisa, semua) { k, keg -> AksiAsisten.Tandai(k.id, keg.id) }
            in KATA_HAPUS -> if (cocokkan(sisa, semua).isEmpty()) null else hasil(sisa, semua) { k, keg -> AksiAsisten.Hapus(k.id, keg.id) }
            else -> {
                // "olahraga jam 4 sore aja": hanya perintah bila kegiatannya sudah ada
                val m = RE_AJA.find(t) ?: return null
                val jam = keJam(m.groupValues[2], m.groupValues[3], m.groupValues[4]) ?: return null
                if (cocokkan(m.groupValues[1], semua).isEmpty()) return null
                hasil(m.groupValues[1], semua) { k, keg -> AksiAsisten.UbahJam(k.id, keg.id, hariIni, jam) }
            }
        }
    }

    private fun hasil(
        nama: String, semua: List<KelompokTugas>, buat: (KelompokTugas, ItemKegiatan) -> AksiAsisten?
    ): HasilPerintah {
        val aksi = cocokkan(nama, semua).mapNotNull { (k, keg) -> buat(k, keg) }
        return HasilPerintah(aksi.singleOrNull(), if (aksi.size > 1) aksi else emptyList(), true)
    }

    /** Kegiatan yang namanya cocok: sama persis → awalan → salah ketik 1 huruf (nama ≥ 4 huruf). */
    fun cocokkan(nama: String, semua: List<KelompokTugas>): List<Pair<KelompokTugas, ItemKegiatan>> {
        val q = nama.trim().removePrefix("ke ").trim()
        if (q.isEmpty()) return emptyList()
        val semuaKeg = semua.flatMap { k -> k.daftarKegiatan.map { k to it } }
        fun n(keg: ItemKegiatan) = keg.nama.lowercase(Locale.ROOT).trim()
        return semuaKeg.filter { n(it.second) == q }.ifEmpty {
            semuaKeg.filter { n(it.second).startsWith("$q ") }
        }.ifEmpty {
            if (q.length >= 4) semuaKeg.filter { jarak(n(it.second), q) <= 1 } else emptyList()
        }
    }

    /**
     * "pindah tidur ke jumat" dengan rutinitas bernama "Jumat" (atau, bila tidak ada, rutinitas berjadwal hari Jumat):
     * pindah sekali ke rutinitas itu, pada hari terdekat (mulai hari asal) rutinitas itu menyala.
     * null = tidak ada rutinitas tujuan lain → pindah tanggal biasa.
     */
    private fun pindahKeRutinitas(namaKeg: String, kataHari: String, semua: List<KelompokTugas>, sekarang: Calendar): HasilPerintah? {
        val hariMinggu = HARI[kataHari] ?: return null
        fun normal(s: String) = s.lowercase(Locale.ROOT).replace("jum'at", "jumat").trim()
        val tujuan = semua.filter { normal(it.judul) == kataHari }.ifEmpty {
            semua.filter { it.jenisJadwal == JenisJadwal.MINGGUAN && hariMinggu in it.hariPengulangan }
        }
        if (tujuan.isEmpty()) return null
        val cocok = cocokkan(namaKeg, semua)
        // Kegiatan yang rutinitasnya sendiri sudah rutinitas tujuan: cukup pindah tanggal
        if (cocok.isEmpty() || cocok.any { (k, _) -> tujuan.any { it.id == k.id } }) return null
        val aksi = cocok.flatMap { (k, keg) ->
            val asal = tanggalAsal(k, keg, sekarang) ?: return@flatMap emptyList()
            tujuan.mapNotNull { t ->
                hariAktif(t, asal, sekarang)?.let { baru -> AksiAsisten.PindahHari(k.id, keg.id, asal, baru, t.id) }
            }
        }
        if (aksi.isEmpty()) return null
        return HasilPerintah(aksi.singleOrNull(), if (aksi.size > 1) aksi else emptyList(), true)
    }

    /** Tanggal terdekat mulai [dari] (s.d. +6) saat rutinitas [k] menyala. */
    private fun hariAktif(k: KelompokTugas, dari: String, sekarang: Calendar): String? {
        val hari = DataTugas.parseKunciTanggal(dari)?.apply { set(Calendar.HOUR_OF_DAY, 12) } ?: return null
        repeat(7) {
            if (menyalaPada(k, hari, sekarang)) return DataTugas.kunciTanggal(hari)
            hari.add(Calendar.DATE, 1)
        }
        return null
    }

    /**
     * Rutinitas tampil pada [hari]: hari ini = status menyala sekarang (termasuk rutinitas berjadwal yang
     * dinyalakan manual); hari lain = jadwalnya (tanpa jadwal: selama menyala).
     */
    private fun menyalaPada(k: KelompokTugas, hari: Calendar, sekarang: Calendar): Boolean =
        if (DataTugas.kunciTanggal(hari) == DataTugas.kunciTanggal(sekarang)) k.isNotifAktif
        else if (k.berjadwal()) k.terjadwalPada(hari) else k.isNotifAktif

    /** Hari terdekat (hari ini s.d. +6) di mana kegiatan muncul di rutinitasnya. */
    private fun tanggalAsal(k: KelompokTugas, keg: ItemKegiatan, sekarang: Calendar): String? {
        val hari = (sekarang.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 12) }
        repeat(7) {
            if (menyalaPada(k, hari, sekarang) && keg.berlakuPada(hari)) return DataTugas.kunciTanggal(hari)
            hari.add(Calendar.DATE, 1)
        }
        return null
    }

    private fun tanggalTujuan(kata: String, sekarang: Calendar): String {
        val hari = (sekarang.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 12) }
        when (kata) {
            "besok" -> hari.add(Calendar.DATE, 1)
            "lusa" -> hari.add(Calendar.DATE, 2)
            else -> {
                val target = HARI.getValue(kata)
                do hari.add(Calendar.DATE, 1) while (hari.get(Calendar.DAY_OF_WEEK) != target)
            }
        }
        return DataTugas.kunciTanggal(hari)
    }

    private fun keJam(jamTeks: String, menitTeks: String, waktu: String): String? {
        var jam = jamTeks.toIntOrNull() ?: return null
        val menit = menitTeks.toIntOrNull() ?: 0
        when (waktu) {
            "siang" -> if (jam in 1..10) jam += 12
            "sore" -> if (jam in 1..11) jam += 12
            "malam" -> if (jam in 5..11) jam += 12 else if (jam == 12) jam = 0
            "pagi" -> if (jam == 12) jam = 0
        }
        if (jam !in 0..23 || menit !in 0..59) return null
        return String.format(Locale.ROOT, "%02d:%02d", jam, menit)
    }

    private fun jarak(a: String, b: String): Int {
        val d = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var kiriAtas = d[0]
            d[0] = i
            for (j in 1..b.length) {
                val sementara = d[j]
                d[j] = minOf(d[j] + 1, d[j - 1] + 1, kiriAtas + if (a[i - 1] == b[j - 1]) 0 else 1)
                kiriAtas = sementara
            }
        }
        return d[b.length]
    }
}
