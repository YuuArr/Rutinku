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
    fun migrasi2ke3_tabelSesiFokusDitambahkan() = runBlocking {
        helper.createDatabase(NAMA_DB_3, 2).apply {
            execSQL(
                "INSERT INTO kelompok (id, posisi, judul, hariPengulangan, isNotifAktif, tampilDiNotifikasi, " +
                    "durasiHari, waktuKadaluarsa, indeksWarna, urutanManual) VALUES (1, 0, 'Pagi', '', 1, 1, 0, NULL, 0, 0)"
            )
            close()
        }
        helper.runMigrationsAndValidate(NAMA_DB_3, 3, true).close()

        val db = Room.databaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext, DatabaseRutinku::class.java, NAMA_DB_3
        ).build()
        assertEquals("Pagi", db.rutinitasDao().satu(1)!!.kelompok.judul)
        assertEquals(0L, db.fokusDao().detikPadaTanggal("2026-12-05"))
        db.close()
    }

    @Test
    fun migrasi3ke4_pertahankanKegiatan() = runBlocking {
        helper.createDatabase(NAMA_DB_4, 3).apply {
            execSQL(
                "INSERT INTO kelompok (id, posisi, judul, hariPengulangan, isNotifAktif, tampilDiNotifikasi, " +
                    "durasiHari, waktuKadaluarsa, indeksWarna, urutanManual) VALUES (1, 0, 'Pagi', '', 1, 1, 0, NULL, 0, 0)"
            )
            execSQL(
                "INSERT INTO kegiatan (idKelompok, id, posisi, teks, waktuJam, durasiMenit, selesai, tidakSelesai, " +
                    "berlakuMulai, pengingatSebelumMenit, hariKhusus, catatan) " +
                    "VALUES (1, 1, 0, 'Mandi', '05:00', 30, 0, 0, 0, 5, '2,3', 'air hangat')"
            )
            close()
        }
        helper.runMigrationsAndValidate(NAMA_DB_4, 4, true).close()

        val db = Room.databaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext, DatabaseRutinku::class.java, NAMA_DB_4
        ).build()
        val keg = db.rutinitasDao().satu(1)!!.keDomain().daftarKegiatan.single()
        assertEquals(JenisJadwal.MINGGUAN, keg.jenisJadwal)
        assertEquals("", keg.tanggal)
        assertEquals(0, keg.intervalHari)
        assertEquals("Mandi", keg.teks)
        assertEquals(30, keg.durasiMenit)
        assertEquals(listOf(2, 3), keg.hariKhusus)
        assertEquals("air hangat", keg.catatan)
        db.close()
    }

    @Test
    fun migrasi5ke6_tabelPenggantiBaru() = runBlocking {
        helper.createDatabase(NAMA_DB_6, 5).close()
        helper.runMigrationsAndValidate(NAMA_DB_6, 6, true).close()
        val db = Room.databaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext, DatabaseRutinku::class.java, NAMA_DB_6
        ).build()
        val p = com.todolist.asisten.Pengganti(1, 1, "2026-12-07", "2026-12-10", "16:00")
        db.penggantiDao().simpan(p)
        assertEquals(listOf(p), db.penggantiDao().semua())
        db.close()
    }

    @Test
    fun migrasi6ke7_penggantiLamaTanpaRutinitasTampil() = runBlocking {
        helper.createDatabase(NAMA_DB_7, 6).apply {
            execSQL("INSERT INTO pengganti (idKelompok, idKegiatan, tanggalAsal, tanggalBaru, jamBaru) VALUES (1, 2, '2026-12-07', '2026-12-10', '')")
            close()
        }
        helper.runMigrationsAndValidate(NAMA_DB_7, 7, true).close()
        val db = Room.databaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext, DatabaseRutinku::class.java, NAMA_DB_7
        ).build()
        assertEquals(listOf(com.todolist.asisten.Pengganti(1, 2, "2026-12-07", "2026-12-10")), db.penggantiDao().semua())
        db.close()
    }

    @Test
    fun migrasi4ke5_rutinitasLamaJadiMingguan() = runBlocking {
        helper.createDatabase(NAMA_DB_5, 4).apply {
            execSQL(
                "INSERT INTO kelompok (id, posisi, judul, hariPengulangan, isNotifAktif, tampilDiNotifikasi, " +
                    "durasiHari, waktuKadaluarsa, indeksWarna, urutanManual) VALUES (1, 0, 'Senin', '2', 1, 1, 0, NULL, 0, 0)"
            )
            close()
        }
        helper.runMigrationsAndValidate(NAMA_DB_5, 5, true).close()

        val db = Room.databaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext, DatabaseRutinku::class.java, NAMA_DB_5
        ).build()
        val k = db.rutinitasDao().satu(1)!!.keDomain()
        assertEquals(JenisJadwal.MINGGUAN, k.jenisJadwal)
        assertEquals("", k.tanggal)
        assertEquals(0, k.intervalHari)
        assertEquals(listOf(2), k.hariPengulangan)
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
        const val NAMA_DB_3 = "uji-migrasi-3.db"
        const val NAMA_DB_4 = "uji-migrasi-4.db"
        const val NAMA_DB_5 = "uji-migrasi-5.db"
        const val NAMA_DB_6 = "uji-migrasi-6.db"
        const val NAMA_DB_7 = "uji-migrasi-7.db"
    }
}
