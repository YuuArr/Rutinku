package com.todolist

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Calendar

/** Cara kegiatan berulang: hari dalam seminggu (lama), satu tanggal saja, atau setiap N hari. */
enum class JenisJadwal { MINGGUAN, TANGGAL, INTERVAL }

data class ItemKegiatan(
    val id: Int,
    var teks: String,
    var waktuJam: String = "",
    // Format lama (durasi dalam jam). Hanya dibaca saat migrasi ke durasiMenit, selalu 0 setelahnya.
    var durasiJam: Int = 0,
    var selesai: Boolean = false,
    var tidakSelesai: Boolean = false,
    // Batas waktu sebelum momen ini tidak dihitung "Terlewat" (kegiatan dibuat setelah jamnya lewat)
    var berlakuMulai: Long = 0L,
    // Pengingat tambahan N menit sebelum jam mulai (0 = hanya tepat waktu)
    var pengingatSebelumMenit: Int = 0,
    var durasiMenit: Int = 0,
    // Hari (Calendar.DAY_OF_WEEK) kegiatan ini berlaku; kosong = setiap hari kelompok aktif
    var hariKhusus: List<Int> = emptyList(),
    var catatan: String = "",
    var jenisJadwal: JenisJadwal = JenisJadwal.MINGGUAN,
    // TANGGAL: tanggal kegiatan; INTERVAL: tanggal mulai. Format "yyyy-MM-dd".
    var tanggal: String = "",
    // INTERVAL: kegiatan muncul setiap N hari sejak [tanggal]
    var intervalHari: Int = 0
) {
    /** Tanggal [tanggal] sebagai LocalDate, atau null bila kosong/rusak. */
    fun tanggalJadwal(): LocalDate? = runCatching { LocalDate.parse(tanggal) }.getOrNull()

    /** Apakah kegiatan ini muncul pada hari [hari] (aturan tunggal untuk semua jenis jadwal). */
    fun berlakuPada(hari: Calendar): Boolean = when (jenisJadwal) {
        JenisJadwal.MINGGUAN -> hariKhusus.isEmpty() || hari.get(Calendar.DAY_OF_WEEK) in hariKhusus
        JenisJadwal.TANGGAL -> tanggalJadwal() == hari.keLocalDate()
        JenisJadwal.INTERVAL -> {
            val mulai = tanggalJadwal()
            if (mulai == null || intervalHari <= 0) false
            else {
                val selisih = ChronoUnit.DAYS.between(mulai, hari.keLocalDate())
                selisih >= 0 && selisih % intervalHari == 0L
            }
        }
    }

    /** Kegiatan satu tanggal yang tanggalnya sudah lewat dari [hariIni] (disimpan tapi disembunyikan). */
    fun sudahLewat(hariIni: Calendar): Boolean {
        if (jenisJadwal != JenisJadwal.TANGGAL) return false
        val t = tanggalJadwal() ?: return false
        return t.isBefore(hariIni.keLocalDate())
    }

    /** Nama tanpa awalan "[jam] " dari data versi lama. */
    val nama: String get() = DataTugas.namaBersih(teks)
}

data class KelompokTugas(
    val id: Int,
    var judul: String,
    val daftarKegiatan: MutableList<ItemKegiatan>,
    var hariPengulangan: MutableList<Int> = mutableListOf(),
    var isNotifAktif: Boolean = false,
    var tampilDiNotifikasi: Boolean = true, // Mengatur tampil/tidaknya di panel notifikasi
    var durasiHari: Int = 0,
    var waktuKadaluarsa: Long? = null,
    var indeksWarna: Int = -1,
    // true = urutan kegiatan diatur pengguna (diseret), bukan diurutkan otomatis menurut jam
    var urutanManual: Boolean = false,
    // MINGGUAN = hari tertentu / masa aktif / tanpa batas (perilaku lama); TANGGAL / INTERVAL = jadwal sendiri
    var jenisJadwal: JenisJadwal = JenisJadwal.MINGGUAN,
    // TANGGAL: tanggal rutinitas; INTERVAL: tanggal mulai. Format "yyyy-MM-dd".
    var tanggal: String = "",
    var intervalHari: Int = 0
) {
    /** Rutinitas yang menyala/mati otomatis menurut jadwal (hari tertentu, tanggal, atau setiap N hari). */
    fun berjadwal(): Boolean = jenisJadwal != JenisJadwal.MINGGUAN || hariPengulangan.isNotEmpty()

    /** Apakah [hari] termasuk jadwal rutinitas berjadwal. Rutinitas tanpa jadwal: selalu false. */
    fun terjadwalPada(hari: Calendar): Boolean = when (jenisJadwal) {
        JenisJadwal.MINGGUAN -> hari.get(Calendar.DAY_OF_WEEK) in hariPengulangan
        else -> cocokTanggalAtauInterval(jenisJadwal, tanggal, intervalHari, hari)
    }

    /** Rutinitas satu tanggal yang tanggalnya sudah lewat dari [hariIni] (disimpan tapi disembunyikan). */
    fun sudahLewat(hariIni: Calendar): Boolean {
        if (jenisJadwal != JenisJadwal.TANGGAL) return false
        val t = parseTanggal(tanggal) ?: return false
        return t.isBefore(hariIni.keLocalDate())
    }
}

private fun parseTanggal(teks: String): LocalDate? = runCatching { LocalDate.parse(teks) }.getOrNull()

/** Aturan bersama jadwal TANGGAL (sama dengan [tanggal]) dan INTERVAL (setiap [interval] hari sejak [tanggal]). */
internal fun cocokTanggalAtauInterval(jenis: JenisJadwal, tanggal: String, interval: Int, hari: Calendar): Boolean {
    val acuan = parseTanggal(tanggal) ?: return false
    return when (jenis) {
        JenisJadwal.MINGGUAN -> false
        JenisJadwal.TANGGAL -> acuan == hari.keLocalDate()
        JenisJadwal.INTERVAL -> {
            if (interval <= 0) return false
            val selisih = ChronoUnit.DAYS.between(acuan, hari.keLocalDate())
            selisih >= 0 && selisih % interval == 0L
        }
    }
}

/** Kegiatan yang berlaku pada hari [kalender] (default: hari ini). */
fun KelompokTugas.kegiatanHariIni(kalender: Calendar = Calendar.getInstance()): List<ItemKegiatan> {
    return daftarKegiatan.filter { it.berlakuPada(kalender) }
}

/** Tanggal kalender (tanpa jam) dari [Calendar]; aman terhadap DST. */
fun Calendar.keLocalDate(): LocalDate =
    LocalDate.of(get(Calendar.YEAR), get(Calendar.MONTH) + 1, get(Calendar.DAY_OF_MONTH))

/** Ringkasan kegiatan hari ini untuk notifikasi pagi/malam. */
data class RingkasanHariIni(
    val jumlahKelompok: Int,
    val total: Int,
    val selesai: Int,
    val berikutnya: ItemKegiatan?
)
