package com.todolist

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import java.util.Calendar
import java.util.concurrent.Executors

/** Hasil satu kegiatan pada satu tanggal. Dicatat saat reset harian, sebelum status dihapus. */
@Entity(tableName = "riwayat_kegiatan", primaryKeys = ["tanggal", "idKelompok", "idKegiatan"])
data class RiwayatKegiatan(
    val tanggal: String,          // yyyy-MM-dd
    val idKelompok: Int,
    val judulKelompok: String,
    val idKegiatan: Int,
    val namaKegiatan: String,
    val selesai: Boolean
)

data class RingkasanHari(val tanggal: String, val selesai: Int, val total: Int)

data class KegiatanTerlewat(val namaKegiatan: String, val judulKelompok: String, val jumlah: Int)

data class HariKelompok(val tanggal: String, val idKelompok: Int, val tuntas: Boolean)

@Dao
interface RiwayatDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun simpanSemua(daftar: List<RiwayatKegiatan>)

    @Query(
        "SELECT tanggal, SUM(selesai) AS selesai, COUNT(*) AS total FROM riwayat_kegiatan " +
            "WHERE tanggal >= :dari GROUP BY tanggal ORDER BY tanggal"
    )
    suspend fun ringkasanPerHari(dari: String): List<RingkasanHari>

    @Query(
        "SELECT namaKegiatan, judulKelompok, COUNT(*) AS jumlah FROM riwayat_kegiatan " +
            "WHERE selesai = 0 AND tanggal >= :dari GROUP BY idKelompok, namaKegiatan " +
            "ORDER BY jumlah DESC LIMIT :batas"
    )
    suspend fun palingSeringTerlewat(dari: String, batas: Int): List<KegiatanTerlewat>

    @Query(
        "SELECT tanggal, idKelompok, (SUM(selesai) = COUNT(*)) AS tuntas FROM riwayat_kegiatan " +
            "GROUP BY tanggal, idKelompok ORDER BY tanggal DESC"
    )
    suspend fun hariPerKelompok(): List<HariKelompok>

    @Query("SELECT * FROM riwayat_kegiatan ORDER BY tanggal")
    fun semua(): List<RiwayatKegiatan>

    @Query("DELETE FROM riwayat_kegiatan")
    fun hapusSemua()
}

@Database(entities = [RiwayatKegiatan::class], version = 1, exportSchema = true)
abstract class DatabaseRutinku : RoomDatabase() {
    abstract fun riwayatDao(): RiwayatDao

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

object RepoRiwayat {
    // Satu thread latar untuk penulisan agar urutan tulis terjaga & tidak di main thread
    private val penulis = Executors.newSingleThreadExecutor()

    fun simpanLatar(context: Context, daftar: List<RiwayatKegiatan>, setelahSelesai: () -> Unit = {}) {
        if (daftar.isEmpty()) {
            setelahSelesai()
            return
        }
        val appContext = context.applicationContext
        penulis.execute {
            try {
                DatabaseRutinku.ambil(appContext).riwayatDao().simpanSemua(daftar)
            } finally {
                setelahSelesai()
            }
        }
    }

    /**
     * Streak = jumlah hari tercatat berturut-turut (terbaru dulu) yang semua kegiatannya selesai,
     * ditambah 1 bila hari ini sudah tuntas. Hari ini yang belum tuntas tidak memutus streak.
     */
    fun hitungStreak(tuntasTerbaruDulu: List<Boolean>, tuntasHariIni: Boolean): Int {
        val berturut = tuntasTerbaruDulu.takeWhile { it }.size
        return berturut + if (tuntasHariIni) 1 else 0
    }

    /**
     * Deret [jumlahHari] hari berakhir di [hariTerakhir] (urut lama -> baru).
     * Hari tanpa catatan bernilai null agar grafik tetap menampilkan celahnya.
     */
    fun deretHarian(ringkasan: List<RingkasanHari>, hariTerakhir: Calendar, jumlahHari: Int): List<Pair<Calendar, RingkasanHari?>> {
        val peta = ringkasan.associateBy { it.tanggal }
        return (jumlahHari - 1 downTo 0).map { mundur ->
            val hari = (hariTerakhir.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -mundur) }
            hari to peta[DataTugas.kunciTanggal(hari)]
        }
    }

    /** Persentase selesai dari sekumpulan ringkasan harian, atau null bila belum ada data. */
    fun persenSelesai(ringkasan: List<RingkasanHari>): Int? {
        val total = ringkasan.sumOf { it.total }
        if (total == 0) return null
        return ringkasan.sumOf { it.selesai } * 100 / total
    }

    /** Peta idKelompok -> streak, dari data riwayat dan status hari ini. */
    suspend fun petaStreak(context: Context, kelompokHariIni: List<KelompokTugas>): Map<Int, Int> {
        val perKelompok = DatabaseRutinku.ambil(context).riwayatDao().hariPerKelompok().groupBy { it.idKelompok }
        return kelompokHariIni.associate { k ->
            val riwayat = perKelompok[k.id].orEmpty().map { it.tuntas }
            val tuntasHariIni = k.isNotifAktif && k.kegiatanHariIni().let { h -> h.isNotEmpty() && h.all { it.selesai } }
            k.id to hitungStreak(riwayat, tuntasHariIni)
        }
    }
}
