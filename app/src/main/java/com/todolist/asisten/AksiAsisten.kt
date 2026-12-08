package com.todolist.asisten

import com.todolist.DataTugas
import com.todolist.KelompokTugas
import java.util.Calendar

/**
 * Aksi yang bisa dijalankan asisten (dari perintah Tambah cepat atau tombol saran).
 * Selalu merujuk kegiatan yang sudah ada lewat [idKelompok] + [idKegiatan]; tidak pernah dijalankan tanpa pratinjau.
 */
sealed interface AksiAsisten {
    val idKelompok: Int
    val idKegiatan: Int

    /**
     * Pindah sekali saja: kegiatan tidak muncul di [tanggalAsal], muncul di [tanggalBaru]. Jadwal tetap.
     * [idKelompokTujuan] ≠ 0: di hari baru kegiatan tampil sebagai bagian rutinitas itu (label, warna, urutan).
     */
    data class PindahHari(
        override val idKelompok: Int, override val idKegiatan: Int, val tanggalAsal: String, val tanggalBaru: String,
        val idKelompokTujuan: Int = 0
    ) : AksiAsisten

    /** Ubah jam kegiatan untuk [tanggal] saja. */
    data class UbahJam(
        override val idKelompok: Int, override val idKegiatan: Int, val tanggal: String, val jamBaru: String
    ) : AksiAsisten

    data class Tandai(override val idKelompok: Int, override val idKegiatan: Int) : AksiAsisten

    /** Hapus kegiatan dari rutinitasnya (permanen; UI wajib minta konfirmasi). */
    data class Hapus(override val idKelompok: Int, override val idKegiatan: Int) : AksiAsisten
}

private val NAMA_HARI = mapOf(
    Calendar.MONDAY to "Senin", Calendar.TUESDAY to "Selasa", Calendar.WEDNESDAY to "Rabu",
    Calendar.THURSDAY to "Kamis", Calendar.FRIDAY to "Jumat", Calendar.SATURDAY to "Sabtu", Calendar.SUNDAY to "Minggu"
)

/** "Senin" dari "2026-12-07"; tanggal rusak → teks aslinya. */
fun namaHari(tanggal: String): String =
    DataTugas.parseKunciTanggal(tanggal)?.let { NAMA_HARI[it.get(Calendar.DAY_OF_WEEK)] } ?: tanggal

/** Kalimat pratinjau aksi, mis. `Pindah "Olahraga" (Pagi): Senin → Kamis`. */
fun AksiAsisten.teksPratinjau(semua: List<KelompokTugas>, sekarang: Calendar = Calendar.getInstance()): String {
    val kelompok = semua.find { it.id == idKelompok }
    val keg = kelompok?.daftarKegiatan?.find { it.id == idKegiatan }
    val nama = "\"${keg?.nama ?: "?"}\""
    return when (this) {
        is AksiAsisten.PindahHari -> {
            val tujuan = semua.find { it.id == idKelompokTujuan }
            if (idKelompokTujuan == 0 || tujuan == null) {
                "Pindah $nama (${kelompok?.judul}): ${namaHari(tanggalAsal)} → ${namaHari(tanggalBaru)}"
            } else {
                val besok = DataTugas.kunciTanggal((sekarang.clone() as Calendar).apply { add(Calendar.DATE, 1) })
                val kapan = when (tanggalBaru) {
                    DataTugas.kunciTanggal(sekarang) -> "hari ini"
                    besok -> "besok"
                    else -> namaHari(tanggalBaru)
                }
                "Pindah $nama: ${kelompok?.judul} → ${tujuan.judul} ($kapan)"
            }
        }
        is AksiAsisten.UbahJam -> {
            val kapan = if (tanggal == DataTugas.kunciTanggal(sekarang)) "hari ini" else namaHari(tanggal)
            val asal = keg?.waktuJam?.ifEmpty { "tanpa jam" } ?: "?"
            "Ubah jam $nama $kapan: $asal → $jamBaru"
        }
        is AksiAsisten.Tandai -> "Tandai $nama selesai"
        is AksiAsisten.Hapus -> "Hapus $nama dari ${kelompok?.judul}"
    }
}
