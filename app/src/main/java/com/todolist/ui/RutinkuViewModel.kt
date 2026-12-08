package com.todolist.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.todolist.AcaraKalender
import com.todolist.AksiRutinitas
import com.todolist.Cadangan
import com.todolist.DataTugas
import com.todolist.DatabaseRutinku
import com.todolist.DataCadangan
import com.todolist.HasilUrai
import com.todolist.ItemKegiatan
import com.todolist.Kalender
import com.todolist.KelompokTugas
import com.todolist.PrediksiRisiko
import com.todolist.RepoRiwayat
import com.todolist.Risiko
import com.todolist.Setelan
import com.todolist.asisten.AksiAsisten
import com.todolist.asisten.Cuaca
import com.todolist.asisten.KlienAsisten
import com.todolist.asisten.MesinSaran
import com.todolist.asisten.Pengganti
import com.todolist.asisten.Saran
import com.todolist.asisten.SumberCuaca
import com.todolist.asisten.teksPratinjau
import com.todolist.data.RepoRutinitas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Calendar

/** Isi kartu Saran: daftar saran (maks 2) dan ringkasan cuaca untuk pojok kartu. */
data class KeadaanSaran(val saran: List<Saran> = emptyList(), val cuaca: String? = null)

/** State & aksi bersama untuk layar Hari ini, Rutinitas, Detail, dan Setelan. */
@OptIn(ExperimentalCoroutinesApi::class)
class RutinkuViewModel(app: Application) : AndroidViewModel(app) {
    private val konteks get() = getApplication<Application>()
    private val repo = RepoRutinitas.ambil(app)

    /** null = masih memuat. */
    val daftar: StateFlow<List<KelompokTugas>?> =
        repo.alirSemua().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Pindahan sekali & ubah jam satu hari (lihat [Pengganti]). */
    val pengganti: StateFlow<List<Pengganti>> = DatabaseRutinku.ambil(app).penggantiDao().alirSemua()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Waktu sekarang, diperbarui tiap 30 detik agar status "berlangsung/terlewat" ikut berubah. */
    val sekarang: StateFlow<Calendar> = flow {
        while (true) {
            emit(Calendar.getInstance())
            delay(30_000)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Calendar.getInstance())

    /** idKelompok -> streak hari berturut-turut. */
    val streak: StateFlow<Map<Int, Int>> = daftar.filterNotNull()
        .mapLatest { RepoRiwayat.petaStreak(konteks, it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /**
     * Risiko terlewat per (idKelompok, idKegiatan) hari ini, dari model di perangkat.
     * Dihitung ulang saat data berubah atau hari berganti.
     */
    val risiko: StateFlow<Map<Pair<Int, Int>, Risiko>> = combine(
        daftar.filterNotNull(),
        sekarang.map { DataTugas.kunciTanggal(it) }.distinctUntilChanged(),
        pengganti
    ) { kelompok, _, p -> kelompok to p }
        .mapLatest { (kelompok, p) ->
            val dari = DataTugas.kunciTanggal(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -90) })
            val riwayat = DatabaseRutinku.ambil(konteks).riwayatDao().sejak(dari)
            withContext(Dispatchers.Default) {
                val hariIni = Calendar.getInstance()
                PrediksiRisiko.prediksi(riwayat, DataTugas.liniWaktuHariIni(kelompok, hariIni, p), hariIni).first
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val segarAcara = MutableStateFlow(0)
    private val segarSaran = MutableStateFlow(0)

    /** Hasil AI terakhir: kunci (tanggal + id kandidat) → saran. Gagal pun disimpan agar tidak diulang tiap 5 menit. */
    private var cacheAi: Pair<String, List<Saran>>? = null

    /**
     * Saran hari ini: aturan di HP (cuaca + kebiasaan), lalu disempurnakan AI bila tersedia.
     * Dihitung ulang saat data berubah, tiap 5 menit, atau setelah saran diabaikan / setelan diubah.
     */
    val saran: StateFlow<KeadaanSaran> = combine(
        daftar.filterNotNull(), pengganti, risiko,
        sekarang.map { DataTugas.kunciTanggal(it) + (it.get(Calendar.HOUR_OF_DAY) * 12 + it.get(Calendar.MINUTE) / 5) }
            .distinctUntilChanged(),
        segarSaran
    ) { k, p, r, _, _ -> Triple(k, p, r) }
        .mapLatest { (k, p, r) -> susunSaran(k, p, r) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KeadaanSaran())

    private suspend fun susunSaran(
        kelompok: List<KelompokTugas>, pengganti: List<Pengganti>, risiko: Map<Pair<Int, Int>, Risiko>
    ): KeadaanSaran {
        val s = Calendar.getInstance()
        val lini = DataTugas.liniWaktuHariIni(kelompok, s, pengganti)
        val cuaca = if (Setelan.saranCuaca(konteks)) SumberCuaca.ambil(konteks) else null
        val diabaikan = Setelan.saranDiabaikan(konteks)
        val aturan = MesinSaran.susun(lini, cuaca, if (Setelan.saranKebiasaan(konteks)) risiko else emptyMap(), diabaikan, s)
        var hasil = aturan
        if (lini.isNotEmpty() && KlienAsisten.tersedia(konteks)) {
            val kunci = DataTugas.kunciTanggal(s) + aturan.joinToString(",") { it.id }
            val ai = cacheAi?.takeIf { it.first == kunci }?.second
                ?: (KlienAsisten.saran(konteks, lini, kelompok, cuaca, aturan, s) ?: emptyList()).also { cacheAi = kunci to it }
            val aiTampil = ai.filter { it.id !in diabaikan }
            if (aiTampil.isNotEmpty()) hasil = aiTampil
        }
        return KeadaanSaran(hasil, cuaca?.let { Cuaca.ringkas(it, s.get(Calendar.HOUR_OF_DAY)) })
    }

    fun abaikanSaran(s: Saran) {
        Setelan.abaikanSaran(konteks, s.id, DataTugas.kunciTanggal(Calendar.getInstance()))
        segarSaran.value++
    }

    fun jalankanSaran(s: Saran) {
        s.aksi?.let { jalankanPerintah(it) }
        abaikanSaran(s)
    }

    /** Setelan asisten berubah: susun ulang saran (cache AI dibuang). */
    fun segarkanSaran() {
        cacheAi = null
        segarSaran.value++
    }

    /** Pesan + cara mengurungkan setelah perintah asisten dijalankan (snackbar "Urungkan"). */
    private val _urungan = MutableSharedFlow<Pair<String, AksiRutinitas.Urungan>>(extraBufferCapacity = 4)
    val urungan: SharedFlow<Pair<String, AksiRutinitas.Urungan>> = _urungan.asSharedFlow()

    fun jalankanPerintah(aksi: AksiAsisten) = viewModelScope.launch {
        val teks = aksi.teksPratinjau(repo.semua())
        val u = AksiRutinitas.jalankan(konteks, aksi)
        if (u == null) kabari("Kegiatan tidak ditemukan") else _urungan.tryEmit(teks to u)
    }

    /** Kalimat bebas → aksi lewat AI; null bila AI tidak tersedia / tidak paham. */
    suspend fun pahamiDenganAi(teks: String): AksiAsisten? =
        KlienAsisten.perintah(konteks, teks, repo.semua(), Calendar.getInstance())

    fun aiTersedia(): Boolean = KlienAsisten.tersedia(konteks)

    /** Dialog persetujuan AI sedang ditampilkan. */
    private val _mintaPersetujuanAi = MutableStateFlow(false)
    val mintaPersetujuanAi: StateFlow<Boolean> = _mintaPersetujuanAi.asStateFlow()

    /** Server ada tetapi pengguna belum pernah ditanya. */
    fun perluPersetujuanAi(): Boolean = KlienAsisten.adaServer && !Setelan.persetujuanAiDitanya(konteks)

    fun tampilkanPersetujuanAi() {
        _mintaPersetujuanAi.value = true
    }

    fun jawabPersetujuanAi(setuju: Boolean) {
        Setelan.aturPersetujuanAiDitanya(konteks)
        Setelan.aturAiOnline(konteks, setuju)
        _mintaPersetujuanAi.value = false
        segarkanSaran()
    }

    /** Acara kalender hari ini (kosong bila fitur dimatikan / izin tidak ada). Dibaca ulang tiap 5 menit. */
    val acara: StateFlow<List<AcaraKalender>> = combine(
        Setelan.kalender(app),
        sekarang.map { it.get(Calendar.DAY_OF_YEAR) * 1000 + it.get(Calendar.HOUR_OF_DAY) * 12 + it.get(Calendar.MINUTE) / 5 }
            .distinctUntilChanged(),
        segarAcara
    ) { aktif, _, _ -> aktif }
        .mapLatest { aktif -> if (aktif) Kalender.acaraPada(konteks, Calendar.getInstance()) else emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _pesan = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val pesan: SharedFlow<String> = _pesan.asSharedFlow()

    /** Kegiatan yang ditunda ke besok setelah aksi terakhir (ditampilkan sebagai dialog). */
    private val _ditunda = MutableStateFlow<List<ItemKegiatan>>(emptyList())
    val ditunda: StateFlow<List<ItemKegiatan>> = _ditunda.asStateFlow()

    /** Cadangan yang sudah dibaca dan menunggu konfirmasi pengguna. */
    private val _cadanganMenunggu = MutableStateFlow<DataCadangan?>(null)
    val cadanganMenunggu: StateFlow<DataCadangan?> = _cadanganMenunggu.asStateFlow()

    private fun kabari(teks: String) {
        _pesan.tryEmit(teks)
    }

    fun tutupDialogDitunda() {
        _ditunda.value = emptyList()
    }

    fun pemeliharaan() = viewModelScope.launch {
        segarAcara.value++
        AksiRutinitas.pemeliharaan(konteks)
    }

    fun urungkan(u: AksiRutinitas.Urungan) = viewModelScope.launch { AksiRutinitas.urungkan(konteks, u) }

    fun tandai(idKelompok: Int, idKegiatan: Int, selesai: Boolean) = viewModelScope.launch {
        AksiRutinitas.tandaiKegiatan(konteks, idKelompok, idKegiatan, selesai)
    }

    /** Tambah cepat dari kalimat; [idKelompok] null = buat rutinitas "Kegiatan harian". */
    fun tambahCepat(idKelompok: Int?, hasil: HasilUrai) = viewModelScope.launch {
        val (kelompok, ditunda) = AksiRutinitas.tambahKegiatan(konteks, idKelompok, hasil) ?: return@launch
        kabari(
            "\"${hasil.nama}\" ditambahkan ke ${kelompok.judul}" +
                if (ditunda) " (mulai besok, jamnya sudah lewat)" else ""
        )
    }

    fun aturAktif(id: Int, aktif: Boolean) = viewModelScope.launch {
        val ditunda = AksiRutinitas.aturAktif(konteks, id, aktif)
        if (ditunda.isNotEmpty()) _ditunda.value = ditunda
        else kabari(if (aktif) "Rutinitas diaktifkan" else "Rutinitas dimatikan")
    }

    fun aturTampilNotif(id: Int, tampil: Boolean) = viewModelScope.launch {
        AksiRutinitas.aturTampilNotif(konteks, id, tampil)
        kabari(if (tampil) "Ditampilkan di panel notifikasi" else "Disembunyikan dari panel notifikasi")
    }

    fun reset(id: Int) = viewModelScope.launch {
        val ditunda = AksiRutinitas.resetKelompok(konteks, id)
        if (ditunda.isNotEmpty()) _ditunda.value = ditunda else kabari("Progres hari ini diulang")
    }

    fun hapus(id: Int) = viewModelScope.launch {
        AksiRutinitas.hapus(konteks, id)
        kabari("Rutinitas dihapus")
    }

    fun duplikat(id: Int) = viewModelScope.launch {
        if (AksiRutinitas.duplikat(konteks, id) != null) kabari("Disalin (nonaktif). Nyalakan bila siap.")
    }

    /** Menggeser kartu satu posisi ke atas (-1) atau ke bawah (+1). */
    fun pindah(id: Int, arah: Int) = viewModelScope.launch {
        val ids = repo.semua().map { it.id }.toMutableList()
        val i = ids.indexOf(id)
        val j = i + arah
        if (i < 0 || j !in ids.indices) return@launch
        ids[i] = ids[j].also { ids[j] = ids[i] }
        AksiRutinitas.urutkanUlang(konteks, ids)
    }

    fun ekspor(uri: Uri) = viewModelScope.launch {
        val hasil = withContext(Dispatchers.IO) {
            runCatching {
                val data = AksiRutinitas.buatCadangan(konteks)
                konteks.contentResolver.openOutputStream(uri, "wt")?.use {
                    it.write(Cadangan.keJson(data).toByteArray(Charsets.UTF_8))
                } ?: error("File tidak bisa dibuka")
                data
            }
        }
        hasil.onSuccess { kabari("Cadangan tersimpan: ${it.kelompok.size} rutinitas, ${it.riwayat.size} catatan riwayat") }
            .onFailure { kabari("Gagal menyimpan cadangan") }
    }

    fun bacaCadangan(uri: Uri) = viewModelScope.launch {
        val data = withContext(Dispatchers.IO) {
            runCatching {
                konteks.contentResolver.openInputStream(uri)?.use { masukan ->
                    // Batasi ukuran agar file salah pilih yang besar tidak menghabiskan memori
                    val byte = masukan.bacaMaksimal(BATAS_UKURAN_CADANGAN + 1)
                    if (byte.size > BATAS_UKURAN_CADANGAN) null else Cadangan.dariJson(String(byte, Charsets.UTF_8))
                }
            }.getOrNull()
        }
        if (data == null) kabari("File ini bukan cadangan Rutinku yang valid") else _cadanganMenunggu.value = data
    }

    fun batalCadangan() {
        _cadanganMenunggu.value = null
    }

    fun terapkanCadangan() = viewModelScope.launch {
        val data = _cadanganMenunggu.value ?: return@launch
        _cadanganMenunggu.value = null
        AksiRutinitas.terapkanCadangan(konteks, data)
        kabari("Data dipulihkan")
    }

    private fun InputStream.bacaMaksimal(batas: Int): ByteArray {
        val keluaran = ByteArrayOutputStream()
        val penampung = ByteArray(8192)
        while (keluaran.size() < batas) {
            val n = read(penampung, 0, minOf(penampung.size, batas - keluaran.size()))
            if (n < 0) break
            keluaran.write(penampung, 0, n)
        }
        return keluaran.toByteArray()
    }

    private companion object {
        const val BATAS_UKURAN_CADANGAN = 5 * 1024 * 1024
    }
}
