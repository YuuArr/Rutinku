package com.todolist.asisten

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Jadwal pengganti "sekali saja": kegiatan [idKegiatan] milik rutinitas [idKelompok] tidak muncul di [tanggalAsal]
 * dan muncul di [tanggalBaru] (jam [jamBaru], kosong = jam aslinya). Tanggal asal = baru berarti ubah jam hari itu saja.
 * Jadwal rutinitas sendiri tidak berubah.
 */
@Entity(tableName = "pengganti", primaryKeys = ["idKelompok", "idKegiatan", "tanggalAsal"])
data class Pengganti(
    val idKelompok: Int,
    val idKegiatan: Int,
    val tanggalAsal: String,
    val tanggalBaru: String,
    val jamBaru: String = "",
    /** ≠ 0: di [tanggalBaru] kegiatan tampil sebagai bagian rutinitas ini (label, warna, saringan). */
    @ColumnInfo(defaultValue = "0") val idKelompokTampil: Int = 0
)

@Dao
interface PenggantiDao {
    @Query("SELECT * FROM pengganti ORDER BY tanggalBaru")
    suspend fun semua(): List<Pengganti>

    @Query("SELECT * FROM pengganti ORDER BY tanggalBaru")
    fun alirSemua(): Flow<List<Pengganti>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun simpan(p: Pengganti)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun simpanSemua(daftar: List<Pengganti>)

    @Query("DELETE FROM pengganti WHERE idKelompok = :idKelompok AND idKegiatan = :idKegiatan AND tanggalAsal = :tanggalAsal")
    suspend fun hapus(idKelompok: Int, idKegiatan: Int, tanggalAsal: String)

    @Query("DELETE FROM pengganti")
    suspend fun hapusSemua()
}
