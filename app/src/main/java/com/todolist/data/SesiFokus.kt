package com.todolist.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query

/** Satu sesi mode fokus: rencana (menit) vs waktu fokus sebenarnya. */
@Entity(tableName = "sesi_fokus")
data class SesiFokus(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tanggal: String,          // yyyy-MM-dd saat sesi dimulai
    val idKelompok: Int,
    val judulKelompok: String,
    val idKegiatan: Int,
    val namaKegiatan: String,
    val mulai: Long,
    val selesai: Long,
    val rencanaMenit: Int,
    val detikFokus: Long,         // tanpa waktu jeda
    val tuntas: Boolean           // kegiatan ditandai selesai di akhir sesi
)

/** Rekap rencana vs realisasi per kegiatan. */
data class RekapFokus(
    val namaKegiatan: String,
    val judulKelompok: String,
    val jumlahSesi: Int,
    val rencanaMenit: Int,
    val detikFokus: Long
) {
    /** Rata-rata menit fokus per sesi. */
    val rataRataMenit: Int get() = if (jumlahSesi == 0) 0 else (detikFokus / 60 / jumlahSesi).toInt()

    /** Realisasi terhadap rencana dalam persen (100 = sesuai rencana), null bila tanpa rencana. */
    val persenRealisasi: Int? get() = if (rencanaMenit <= 0) null else (detikFokus * 100 / (rencanaMenit * 60L)).toInt()
}

@Dao
interface FokusDao {
    @Insert
    suspend fun simpan(sesi: SesiFokus)

    @Insert
    suspend fun simpanSemua(daftar: List<SesiFokus>)

    @Query(
        "SELECT namaKegiatan, judulKelompok, COUNT(*) AS jumlahSesi, SUM(rencanaMenit) AS rencanaMenit, " +
            "SUM(detikFokus) AS detikFokus FROM sesi_fokus WHERE tanggal >= :dari " +
            "GROUP BY idKelompok, namaKegiatan ORDER BY detikFokus DESC"
    )
    suspend fun rekapSejak(dari: String): List<RekapFokus>

    @Query("SELECT COALESCE(SUM(detikFokus), 0) FROM sesi_fokus WHERE tanggal = :tanggal")
    suspend fun detikPadaTanggal(tanggal: String): Long

    @Query("SELECT * FROM sesi_fokus ORDER BY mulai")
    suspend fun semua(): List<SesiFokus>

    @Query("DELETE FROM sesi_fokus")
    suspend fun hapusSemua()
}
