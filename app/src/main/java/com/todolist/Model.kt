package com.todolist

import java.util.Calendar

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
    var catatan: String = ""
) {
    fun berlakuPada(hari: Int): Boolean = hariKhusus.isEmpty() || hari in hariKhusus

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
    var urutanManual: Boolean = false
)

/** Kegiatan yang berlaku pada hari [kalender] (default: hari ini). */
fun KelompokTugas.kegiatanHariIni(kalender: Calendar = Calendar.getInstance()): List<ItemKegiatan> {
    val hari = kalender.get(Calendar.DAY_OF_WEEK)
    return daftarKegiatan.filter { it.berlakuPada(hari) }
}

/** Ringkasan kegiatan hari ini untuk notifikasi pagi/malam. */
data class RingkasanHariIni(
    val jumlahKelompok: Int,
    val total: Int,
    val selesai: Int,
    val berikutnya: ItemKegiatan?
)
