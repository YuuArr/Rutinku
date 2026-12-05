package com.todolist

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.todolist.data.KegiatanEntity
import com.todolist.data.KelompokEntity
import com.todolist.data.KonverterRutinku
import com.todolist.data.RutinitasDao

/**
 * Database aplikasi.
 * v1: riwayat harian. v2: kelompok & kegiatan (sebelumnya JSON di SharedPreferences).
 * Kelas ini sengaja tetap di paket com.todolist: lokasi skema ekspor (app/schemas) memakai nama kelasnya.
 */
@Database(
    entities = [RiwayatKegiatan::class, KelompokEntity::class, KegiatanEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)]
)
@TypeConverters(KonverterRutinku::class)
abstract class DatabaseRutinku : RoomDatabase() {
    abstract fun riwayatDao(): RiwayatDao
    abstract fun rutinitasDao(): RutinitasDao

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
