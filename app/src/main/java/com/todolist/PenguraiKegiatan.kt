package com.todolist

import java.time.LocalDate
import java.util.Calendar
import java.util.Locale

/** Hasil mengurai kalimat tambah cepat. */
data class HasilUrai(
    val nama: String,
    val waktuJam: String = "",
    val durasiMenit: Int = 0,
    val hariKhusus: List<Int> = emptyList(),
    val pengingatSebelumMenit: Int = 0,
    val jenisJadwal: JenisJadwal = JenisJadwal.MINGGUAN,
    val tanggal: String = "",
    val intervalHari: Int = 0
) {
    fun keKegiatan(id: Int) = ItemKegiatan(
        id = id, teks = nama, waktuJam = waktuJam,
        durasiMenit = if (waktuJam.isEmpty()) 0 else durasiMenit,
        pengingatSebelumMenit = if (waktuJam.isEmpty()) 0 else pengingatSebelumMenit,
        // Jadwal tanggal / setiap N hari milik rutinitas (lihat AksiRutinitas.tambahKegiatan), bukan kegiatan
        hariKhusus = if (jenisJadwal == JenisJadwal.MINGGUAN) hariKhusus else emptyList()
    )

    /** Keterangan jadwal untuk pratinjau: "20 Des" / "Tiap 3 hari" / "Sen, Kam" / "". */
    fun teksJadwal(): String = when (jenisJadwal) {
        JenisJadwal.MINGGUAN -> if (hariKhusus.isEmpty()) "" else DataTugas.teksHariKhusus(hariKhusus)
        else -> DataTugas.teksJadwalKelompok(
            KelompokTugas(0, "", mutableListOf(), jenisJadwal = jenisJadwal, tanggal = tanggal, intervalHari = intervalHari)
        )
    }
}

/**
 * Pengurai kalimat bahasa Indonesia sehari-hari menjadi kegiatan, berbasis aturan (offline, tanpa model).
 * Contoh: "olahraga jam 6 pagi 30 menit tiap senin dan kamis, ingatkan 10 menit sebelumnya".
 * Urutan penting: tanggal/interval → pengingat → durasi → jam → hari, lalu sisa teks menjadi nama.
 * Tanggal diurai lebih dulu agar "tgl 3 jam 5" tidak terbaca sebagai durasi 3 jam.
 */
object PenguraiKegiatan {
    private val NAMA_HARI = mapOf(
        "senin" to Calendar.MONDAY, "selasa" to Calendar.TUESDAY, "rabu" to Calendar.WEDNESDAY,
        "kamis" to Calendar.THURSDAY, "jumat" to Calendar.FRIDAY, "sabtu" to Calendar.SATURDAY,
        "minggu" to Calendar.SUNDAY, "ahad" to Calendar.SUNDAY
    )
    private val URUTAN_HARI = listOf(
        Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY,
        Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY
    )
    private const val POLA_HARI = "senin|selasa|rabu|kamis|jumat|sabtu|minggu|ahad"
    private const val POLA_WAKTU = "pagi|siang|sore|malam|subuh|dini hari"

    private val RE_PENGINGAT = Regex("""\b(?:ingatkan|ingetin|pengingat)\s*(\d{1,3})\s*(?:menit|mnt|m)\b(?:\s*sebelum(?:nya)?)?""")
    private val RE_SETENGAH_JAM = Regex("""(?<!jam\s)\bsetengah\s+jam\b(?!\s*\d)""")
    private val RE_DURASI_JAM = Regex("""\b(?:selama\s+)?(\d{1,2}(?:[.,]\d)?)\s*(?:jam|j)\b(?:\s*(\d{1,2})\s*(?:menit|mnt)\b)?""")
    private val RE_DURASI_MENIT = Regex("""\b(?:selama\s+)?(\d{1,3})\s*(?:menit|mnt)\b(?!\s*sebelum)""")
    private val RE_JAM_KATA = Regex("""\b(?:jam|pukul|pkl\.?)\s*(setengah\s+)?(\d{1,2})(?:[:.](\d{2}))?\b(?:\s*($POLA_WAKTU))?""")
    private val RE_JAM_ANGKA = Regex("""\b(\d{1,2})[:.](\d{2})\b(?:\s*($POLA_WAKTU))?""")
    private val RE_HARI_RENTANG = Regex("""\b($POLA_HARI)\s*(?:-|–|sampai|sampe|s/d|hingga)\s*($POLA_HARI)\b""")
    private val RE_HARI_KERJA = Regex("""\b(?:hari kerja|weekday)\b""")
    private val RE_AKHIR_PEKAN = Regex("""\b(?:akhir pekan|weekend)\b""")
    private val RE_SETIAP_HARI = Regex("""\b(?:setiap|tiap)\s+hari\b(?!\s*($POLA_HARI))|\bharian\b""")
    private val RE_HARI = Regex("""\b($POLA_HARI)\b""")

    private val NAMA_BULAN = listOf(
        "januari", "februari", "maret", "april", "mei", "juni", "juli", "agustus", "september", "oktober", "november", "desember"
    )
    private val SINGKATAN_BULAN = mapOf("ags" to 8, "sept" to 9) + NAMA_BULAN.mapIndexed { i, n -> n.take(3) to i + 1 }
    private val POLA_BULAN = (NAMA_BULAN + SINGKATAN_BULAN.keys).sortedByDescending { it.length }.joinToString("|")

    private val RE_INTERVAL = Regex("""\b(?:setiap|tiap)\s+(\d{1,2})\s+hari\b""")
    private val RE_TANGGAL_KATA = Regex("""\b(?:tanggal|tgl\.?)\s*(\d{1,2})\b(?:\s+($POLA_BULAN)\b)?""")
    private val RE_TANGGAL_BULAN = Regex("""\b(\d{1,2})\s+($POLA_BULAN)\b""")
    private val RE_HARI_RELATIF = Regex("""\b(hari ini|besok|lusa)\b""")

    /** Kata pengisi yang dibuang dari awal/akhir nama setelah semua bagian dikenali. */
    private val PENGISI = setOf(
        "setiap", "tiap", "hari", "dan", "selama", "pada", "pukul", "jam", "mulai", "ingatkan",
        "sebelumnya", "sebelum", "di", "tgl", "&", "-", "–", "sampai", "s/d"
    )

    fun urai(teks: String, hariIni: Calendar = Calendar.getInstance()): HasilUrai? {
        var sisa = " " + teks.lowercase(Locale.ROOT).replace("jum'at", "jumat").replace(Regex("\\s+"), " ") + " "

        fun ambil(re: Regex): MatchResult? {
            val m = re.find(sisa) ?: return null
            sisa = sisa.removeRange(m.range).let { " $it " }
            return m
        }

        /** Seperti [ambil], tetapi teks hanya dibuang bila [ubah] berhasil (mis. tanggal valid). */
        fun <T : Any> ambilBila(re: Regex, ubah: (MatchResult) -> T?): T? {
            val m = re.find(sisa) ?: return null
            val hasil = ubah(m) ?: return null
            sisa = sisa.removeRange(m.range).let { " $it " }
            return hasil
        }

        val tgl0 = hariIni.keLocalDate()
        var jenis = JenisJadwal.MINGGUAN
        var tanggal: LocalDate? = null
        var interval = 0
        ambilBila(RE_INTERVAL) { m -> m.groupValues[1].toIntOrNull()?.takeIf { it >= 1 } }?.let { n ->
            // "tiap 1 hari" = setiap hari: cukup dibuang dari nama
            if (n >= 2) {
                jenis = JenisJadwal.INTERVAL
                interval = n.coerceAtMost(30)
                tanggal = tgl0
            }
        }
        if (jenis == JenisJadwal.MINGGUAN) {
            tanggal = ambilBila(RE_TANGGAL_KATA) { m ->
                val bulan = m.groupValues[2].takeIf { it.isNotEmpty() }?.let { bulanDari(it) }
                if (bulan != null) tanggalBerikutnya(m.groupValues[1].toInt(), bulan, tgl0)
                else tanggalBulanBerikutnya(m.groupValues[1].toInt(), tgl0)
            } ?: ambilBila(RE_TANGGAL_BULAN) { m ->
                bulanDari(m.groupValues[2])?.let { tanggalBerikutnya(m.groupValues[1].toInt(), it, tgl0) }
            } ?: ambilBila(RE_HARI_RELATIF) { m ->
                when (m.groupValues[1]) {
                    "besok" -> tgl0.plusDays(1)
                    "lusa" -> tgl0.plusDays(2)
                    else -> tgl0
                }
            }
            if (tanggal != null) jenis = JenisJadwal.TANGGAL
        }

        val pengingat = ambil(RE_PENGINGAT)?.groupValues?.get(1)?.toIntOrNull() ?: 0

        var durasi = 0
        if (ambil(RE_SETENGAH_JAM) != null) durasi = 30
        ambil(RE_DURASI_JAM)?.let { m ->
            val jam = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: 0.0
            durasi += (jam * 60).toInt() + (m.groupValues[2].toIntOrNull() ?: 0)
        }
        if (durasi == 0) ambil(RE_DURASI_MENIT)?.let { durasi = it.groupValues[1].toIntOrNull() ?: 0 }

        val jam = ambil(RE_JAM_KATA)?.let { m ->
            keJam(m.groupValues[2].toInt(), m.groupValues[3].toIntOrNull() ?: 0, m.groupValues[1].isNotEmpty(), m.groupValues[4])
        } ?: ambil(RE_JAM_ANGKA)?.let { m ->
            keJam(m.groupValues[1].toInt(), m.groupValues[2].toInt(), false, m.groupValues[3])
        } ?: ""

        val hari = mutableSetOf<Int>()
        while (true) {
            val m = ambil(RE_HARI_RENTANG) ?: break
            val a = URUTAN_HARI.indexOf(NAMA_HARI.getValue(m.groupValues[1]))
            val b = URUTAN_HARI.indexOf(NAMA_HARI.getValue(m.groupValues[2]))
            if (a <= b) hari += URUTAN_HARI.subList(a, b + 1) else hari += URUTAN_HARI.subList(a, 7) + URUTAN_HARI.subList(0, b + 1)
        }
        if (ambil(RE_HARI_KERJA) != null) hari += URUTAN_HARI.subList(0, 5)
        if (ambil(RE_AKHIR_PEKAN) != null) hari += URUTAN_HARI.subList(5, 7)
        ambil(RE_SETIAP_HARI)
        while (true) {
            val m = ambil(RE_HARI) ?: break
            hari += NAMA_HARI.getValue(m.groupValues[1])
        }

        val kata = sisa.replace(",", " ").trim().split(" ").filter { it.isNotBlank() }.toMutableList()
        while (kata.isNotEmpty() && kata.first() in PENGISI) kata.removeAt(0)
        while (kata.isNotEmpty() && kata.last() in PENGISI) kata.removeAt(kata.lastIndex)
        if (kata.isEmpty()) return null
        val nama = kata.joinToString(" ").replaceFirstChar { it.titlecase(Locale.ROOT) }

        return HasilUrai(
            nama = nama,
            waktuJam = jam,
            durasiMenit = if (jam.isEmpty()) 0 else durasi.coerceIn(0, 24 * 60),
            // Tanggal/interval mengalahkan nama hari (nama hari tetap dibuang dari nama kegiatan)
            hariKhusus = if (jenis != JenisJadwal.MINGGUAN || hari.size == 7) emptyList() else URUTAN_HARI.filter { it in hari },
            pengingatSebelumMenit = if (jam.isEmpty()) 0 else pengingat,
            jenisJadwal = jenis,
            tanggal = tanggal?.toString().orEmpty(),
            intervalHari = interval
        )
    }

    private fun bulanDari(teks: String): Int? =
        NAMA_BULAN.indexOf(teks).takeIf { it >= 0 }?.plus(1) ?: SINGKATAN_BULAN[teks]

    /** Tanggal [hari] terdekat mulai [dari]: bulan ini, atau bulan berikutnya yang punya tanggal itu. */
    private fun tanggalBulanBerikutnya(hari: Int, dari: LocalDate): LocalDate? {
        if (hari !in 1..31) return null
        var bulan = dari.withDayOfMonth(1)
        repeat(13) {
            if (hari <= bulan.lengthOfMonth()) {
                val t = bulan.withDayOfMonth(hari)
                if (!t.isBefore(dari)) return t
            }
            bulan = bulan.plusMonths(1)
        }
        return null
    }

    /** Tanggal [hari]/[bulan] terdekat mulai [dari]: tahun ini, atau tahun berikutnya yang valid (mis. 29 Feb). */
    private fun tanggalBerikutnya(hari: Int, bulan: Int, dari: LocalDate): LocalDate? {
        if (hari !in 1..31) return null
        for (tambah in 0..8) {
            val t = runCatching { LocalDate.of(dari.year + tambah, bulan, hari) }.getOrNull() ?: continue
            if (!t.isBefore(dari)) return t
        }
        return null
    }

    /** Jam 12 jam + keterangan waktu ("sore", "malam", ...) menjadi "HH:MM", atau "" bila tidak valid. */
    private fun keJam(jamMentah: Int, menitMentah: Int, setengah: Boolean, waktu: String): String {
        var jam = jamMentah
        var menit = menitMentah
        if (setengah) { // "setengah 8" = 07:30
            jam -= 1
            menit = 30
            if (jam < 0) jam = 23
        }
        when (waktu) {
            "pagi", "subuh" -> if (jam == 12) jam = 0
            "siang" -> if (jam in 1..10) jam += 12
            "sore" -> if (jam in 1..11) jam += 12
            "malam" -> when (jam) {
                12 -> jam = 0
                in 6..11 -> jam += 12
            }
        }
        if (jam !in 0..23 || menit !in 0..59) return ""
        return String.format(Locale.ROOT, "%02d:%02d", jam, menit)
    }
}
