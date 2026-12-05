package com.todolist

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.todolist.data.keDomain
import com.todolist.data.keEntitas
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseRutinkuTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        DatabaseRutinku::class.java
    )

    @Test
    fun migrasi1ke2_riwayatTetapAda() = runBlocking {
        helper.createDatabase(NAMA_DB, 1).apply {
            execSQL(
                "INSERT INTO riwayat_kegiatan (tanggal, idKelompok, judulKelompok, idKegiatan, namaKegiatan, selesai) " +
                    "VALUES ('2026-12-01', 1, 'Pagi', 1, 'Mandi', 1)"
            )
            close()
        }
        helper.runMigrationsAndValidate(NAMA_DB, 2, true).close()

        val db = Room.databaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext, DatabaseRutinku::class.java, NAMA_DB
        ).build()
        assertEquals(1, db.riwayatDao().semua().size)
        db.close()
    }

    @Test
    fun hapusKelompok_ikutMenghapusKegiatan() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext, DatabaseRutinku::class.java
        ).build()
        val dao = db.rutinitasDao()
        val k = KelompokTugas(1, "Pagi", mutableListOf(ItemKegiatan(1, "Mandi", "05:00")))

        dao.simpanUtuh(k.keEntitas(0), k.daftarKegiatan.map { it.keEntitas(1, 0) })
        assertEquals(k, dao.satu(1)!!.keDomain())

        dao.hapusKelompok(1)
        assertNull(dao.satu(1))
        db.close()
    }

    private companion object {
        const val NAMA_DB = "uji-migrasi.db"
    }
}
