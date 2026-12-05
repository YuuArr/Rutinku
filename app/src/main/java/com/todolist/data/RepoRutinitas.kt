package com.todolist.data

import android.content.Context
import com.todolist.DataTugas
import com.todolist.DatabaseRutinku
import com.todolist.KelompokTugas
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Satu-satunya pintu baca/tulis kelompok & kegiatan.
 * Semua penulisan diserialkan dengan [kunci] agar pola baca-ubah-tulis dari layar,
 * notifikasi, widget, dan alarm tidak saling menimpa.
 */
class RepoRutinitas private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val dao = DatabaseRutinku.ambil(appContext).rutinitasDao()
    private val kunci = Mutex()
    @Volatile private var sudahMigrasi = false

    /** Dipanggil setelah setiap penulisan (mis. untuk memperbarui widget & ubin). */
    var saatBerubah: ((Context) -> Unit)? = null

    fun alirSemua(): Flow<List<KelompokTugas>> = flow {
        pastikanMigrasi()
        emitAll(dao.alirSemua().map { daftar -> daftar.map { it.keDomain() } })
    }

    suspend fun semua(): List<KelompokTugas> {
        pastikanMigrasi()
        return dao.semua().map { it.keDomain() }
    }

    suspend fun satu(id: Int): KelompokTugas? {
        pastikanMigrasi()
        return dao.satu(id)?.keDomain()
    }

    /** Menyimpan kelompok baru/diubah. Kelompok baru ditaruh di urutan terakhir. */
    suspend fun simpan(kelompok: KelompokTugas) = tulis {
        val posisi = dao.posisiDari(kelompok.id) ?: (dao.posisiTerakhir() + 1)
        simpanTanpaKunci(kelompok, posisi)
    }

    /** Baca-ubah-tulis satu kelompok. Mengembalikan kelompok setelah diubah, atau null bila tidak ada. */
    suspend fun ubah(id: Int, aksi: (KelompokTugas) -> Unit): KelompokTugas? = tulis {
        val posisi = dao.posisiDari(id) ?: return@tulis null
        val kelompok = dao.satu(id)?.keDomain() ?: return@tulis null
        aksi(kelompok)
        simpanTanpaKunci(kelompok, posisi)
        kelompok
    }

    /**
     * Baca-ubah-tulis seluruh daftar (mis. reset harian). [aksi] mengembalikan ID kelompok yang berubah;
     * hanya kelompok itu yang ditulis ulang. Mengembalikan daftar setelah diubah dan ID yang berubah.
     */
    suspend fun ubahSemua(aksi: (List<KelompokTugas>) -> Set<Int>): Pair<List<KelompokTugas>, Set<Int>> = tulis {
        val daftar = dao.semua().map { it.keDomain() }
        val berubah = aksi(daftar)
        daftar.forEachIndexed { i, k -> if (k.id in berubah) simpanTanpaKunci(k, i) }
        daftar to berubah
    }

    suspend fun hapus(id: Int) = tulis { dao.hapusKelompok(id) }

    suspend fun gantiSemua(daftar: List<KelompokTugas>) = tulis { gantiSemuaTanpaKunci(daftar) }

    /** Menyimpan urutan kartu sesuai [idTerurut]. */
    suspend fun urutkanUlang(idTerurut: List<Int>) = tulis {
        idTerurut.forEachIndexed { posisi, id -> dao.ubahPosisi(id, posisi) }
    }

    private suspend fun simpanTanpaKunci(kelompok: KelompokTugas, posisi: Int) {
        dao.simpanUtuh(
            kelompok.keEntitas(posisi),
            kelompok.daftarKegiatan.mapIndexed { i, keg -> keg.keEntitas(kelompok.id, i) }
        )
    }

    private suspend fun gantiSemuaTanpaKunci(daftar: List<KelompokTugas>) {
        dao.gantiSemua(daftar.mapIndexed { posisi, k ->
            k.keEntitas(posisi) to k.daftarKegiatan.mapIndexed { i, keg -> keg.keEntitas(k.id, i) }
        })
    }

    private suspend fun <T> tulis(blok: suspend () -> T): T {
        pastikanMigrasi()
        val hasil = kunci.withLock { blok() }
        saatBerubah?.invoke(appContext)
        return hasil
    }

    /**
     * Migrasi sekali jalan dari JSON lama (SharedPreferences) ke Room.
     * JSON asli disimpan di kunci cadangan, tidak langsung dihapus.
     */
    private suspend fun pastikanMigrasi() {
        if (sudahMigrasi) return
        kunci.withLock {
            if (sudahMigrasi) return
            val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (!prefs.getBoolean(KUNCI_SELESAI, false)) {
                val json = prefs.getString(KUNCI_JSON_LAMA, null)
                val daftar = json?.let { DataTugas.parseDaftarKelompok(it) }
                if (daftar != null && daftar.isNotEmpty() && dao.semua().isEmpty()) {
                    gantiSemuaTanpaKunci(daftar)
                }
                prefs.edit().apply {
                    if (json != null) {
                        putString(KUNCI_JSON_CADANGAN, json)
                        remove(KUNCI_JSON_LAMA)
                    }
                    putBoolean(KUNCI_SELESAI, true)
                }.commit()
            }
            sudahMigrasi = true
        }
    }

    companion object {
        private const val PREFS = "TugasPrefs"
        private const val KUNCI_JSON_LAMA = "DATA_KELOMPOK"
        private const val KUNCI_JSON_CADANGAN = "DATA_KELOMPOK_PRA_ROOM"
        private const val KUNCI_SELESAI = "MIGRASI_ROOM_SELESAI"

        @Volatile private var instance: RepoRutinitas? = null

        fun ambil(context: Context): RepoRutinitas =
            instance ?: synchronized(this) {
                instance ?: RepoRutinitas(context).also { instance = it }
            }
    }
}
