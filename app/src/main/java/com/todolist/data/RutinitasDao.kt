package com.todolist.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RutinitasDao {
    @Transaction
    @Query("SELECT * FROM kelompok ORDER BY posisi, id")
    fun alirSemua(): Flow<List<KelompokDenganKegiatan>>

    @Transaction
    @Query("SELECT * FROM kelompok ORDER BY posisi, id")
    suspend fun semua(): List<KelompokDenganKegiatan>

    @Transaction
    @Query("SELECT * FROM kelompok WHERE id = :id")
    suspend fun satu(id: Int): KelompokDenganKegiatan?

    @Query("SELECT COALESCE(MAX(posisi), -1) FROM kelompok")
    suspend fun posisiTerakhir(): Int

    @Query("SELECT posisi FROM kelompok WHERE id = :id")
    suspend fun posisiDari(id: Int): Int?

    @Upsert
    suspend fun simpanKelompok(kelompok: KelompokEntity)

    @Insert
    suspend fun tambahKegiatan(kegiatan: List<KegiatanEntity>)

    @Query("DELETE FROM kegiatan WHERE idKelompok = :idKelompok")
    suspend fun hapusKegiatanDari(idKelompok: Int)

    @Query("DELETE FROM kelompok WHERE id = :id")
    suspend fun hapusKelompok(id: Int)

    @Query("DELETE FROM kelompok")
    suspend fun hapusSemua()

    @Query("UPDATE kelompok SET posisi = :posisi WHERE id = :id")
    suspend fun ubahPosisi(id: Int, posisi: Int)

    /** Menyimpan kelompok beserta seluruh kegiatannya (kegiatan lama diganti). */
    @Transaction
    suspend fun simpanUtuh(kelompok: KelompokEntity, kegiatan: List<KegiatanEntity>) {
        simpanKelompok(kelompok)
        hapusKegiatanDari(kelompok.id)
        tambahKegiatan(kegiatan)
    }

    @Transaction
    suspend fun gantiSemua(daftar: List<Pair<KelompokEntity, List<KegiatanEntity>>>) {
        hapusSemua()
        for ((kelompok, kegiatan) in daftar) {
            simpanKelompok(kelompok)
            tambahKegiatan(kegiatan)
        }
    }
}
