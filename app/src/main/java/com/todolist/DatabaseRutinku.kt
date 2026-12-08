package com.todolist

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.todolist.asisten.Pengganti
import com.todolist.asisten.PenggantiDao
import com.todolist.data.FokusDao
import com.todolist.data.KegiatanEntity
import com.todolist.data.KelompokEntity
import com.todolist.data.KonverterRutinku
import com.todolist.data.RutinitasDao
import com.todolist.data.SesiFokus

/**
 * Database aplikasi.
 * v1: riwayat harian. v2: kelompok & kegiatan (sebelumnya JSON di SharedPreferences). v3: sesi fokus.
 * v4: jadwal tanggal/interval kegiatan. v5: jadwal tanggal/interval di tingkat rutinitas.
 * v6: jadwal pengganti (pindah sekali / ubah jam satu hari) dari asisten.
 * Kelas ini sengaja tetap di paket com.todolist: lokasi skema ekspor (app/schemas) memakai nama kelasnya.
 */
@Database(
    entities = [RiwayatKegiatan::class, KelompokEntity::class, KegiatanEntity::class, SesiFokus::class, Pengganti::class],
    version = 7,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5), AutoMigration(from = 5, to = 6), AutoMigration(from = 6, to = 7)]
)
@TypeConverters(KonverterRutinku::class)
abstract class DatabaseRutinku : RoomDatabase() {
    abstract fun riwayatDao(): RiwayatDao
    abstract fun rutinitasDao(): RutinitasDao
    abstract fun fokusDao(): FokusDao
    abstract fun penggantiDao(): PenggantiDao

    companion object {
        @Volatile private var instance: DatabaseRutinku? = null

        fun ambil(context: Context): DatabaseRutinku =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext, DatabaseRutinku::class.java, "rutinku.db"
                ).build().also { instance = it }
            }
    }
}
