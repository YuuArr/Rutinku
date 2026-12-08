package com.todolist

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Pilihan tampilan: mode terang/gelap dan warna dinamis (ikut wallpaper, Android 12+). */
data class PilihanTema(val mode: Int, val warnaDinamis: Boolean)

/** Pilihan pengguna yang disimpan di SharedPreferences (bukan data rutinitas). */
object Setelan {
    const val TEMA_IKUT_SISTEM = 0
    const val TEMA_TERANG = 1
    const val TEMA_GELAP = 2

    // Nama & kunci lama dipertahankan agar pilihan tema pengguna tidak hilang
    private const val PREFS_TEMA = "SetelanTema"
    private const val KUNCI_TEMA = "MODE_TEMA"
    private const val PREFS = "SetelanRutinku"
    private const val KUNCI_RINGKASAN_PAGI = "RINGKASAN_PAGI"
    private const val KUNCI_RINGKASAN_MALAM = "RINGKASAN_MALAM"
    private const val KUNCI_WARNA_DINAMIS = "WARNA_DINAMIS"
    private const val KUNCI_KALENDER = "TAMPIL_KALENDER"
    private const val KUNCI_SARAN_CUACA = "SARAN_CUACA"
    private const val KUNCI_SARAN_KEBIASAAN = "SARAN_KEBIASAAN"
    private const val KUNCI_AI_ONLINE = "AI_ONLINE"
    private const val KUNCI_PERSETUJUAN_AI = "PERSETUJUAN_AI_DITANYA"
    private const val KUNCI_KOTA = "KOTA_MANUAL"
    private const val KUNCI_LAT = "KOTA_LAT"
    private const val KUNCI_LON = "KOTA_LON"
    private const val KUNCI_ID_INSTALASI = "ID_INSTALASI"
    private const val KUNCI_SARAN_DIABAIKAN = "SARAN_DIABAIKAN"

    @Volatile private var temaFlow: MutableStateFlow<PilihanTema>? = null
    @Volatile private var kalenderFlow: MutableStateFlow<Boolean>? = null

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun prefsTema(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_TEMA, Context.MODE_PRIVATE)

    private fun alirTema(context: Context): MutableStateFlow<PilihanTema> =
        temaFlow ?: synchronized(this) {
            temaFlow ?: MutableStateFlow(
                PilihanTema(
                    prefsTema(context).getInt(KUNCI_TEMA, TEMA_IKUT_SISTEM),
                    prefs(context).getBoolean(KUNCI_WARNA_DINAMIS, false)
                )
            ).also { temaFlow = it }
        }

    fun tema(context: Context): StateFlow<PilihanTema> = alirTema(context).asStateFlow()

    fun aturTema(context: Context, mode: Int) {
        prefsTema(context).edit().putInt(KUNCI_TEMA, mode).apply()
        alirTema(context).let { it.value = it.value.copy(mode = mode) }
    }

    fun aturWarnaDinamis(context: Context, aktif: Boolean) {
        prefs(context).edit().putBoolean(KUNCI_WARNA_DINAMIS, aktif).apply()
        alirTema(context).let { it.value = it.value.copy(warnaDinamis = aktif) }
    }

    fun namaTema(mode: Int): String = when (mode) {
        TEMA_TERANG -> "Terang"
        TEMA_GELAP -> "Gelap"
        else -> "Ikuti sistem"
    }

    private fun alirKalender(context: Context): MutableStateFlow<Boolean> =
        kalenderFlow ?: synchronized(this) {
            kalenderFlow ?: MutableStateFlow(prefs(context).getBoolean(KUNCI_KALENDER, false)).also { kalenderFlow = it }
        }

    /** Tampilkan acara kalender HP di Hari ini (bawaan: mati; butuh izin READ_CALENDAR). */
    fun kalender(context: Context): StateFlow<Boolean> = alirKalender(context).asStateFlow()

    fun aturKalender(context: Context, aktif: Boolean) {
        prefs(context).edit().putBoolean(KUNCI_KALENDER, aktif).apply()
        alirKalender(context).value = aktif
    }

    /** Asisten: saran dari cuaca (bawaan nyala; tetap butuh lokasi atau kota manual). */
    fun saranCuaca(context: Context): Boolean = prefs(context).getBoolean(KUNCI_SARAN_CUACA, true)
    fun aturSaranCuaca(context: Context, aktif: Boolean) = prefs(context).edit().putBoolean(KUNCI_SARAN_CUACA, aktif).apply()

    /** Asisten: saran dari kebiasaan (riwayat di HP). */
    fun saranKebiasaan(context: Context): Boolean = prefs(context).getBoolean(KUNCI_SARAN_KEBIASAAN, true)
    fun aturSaranKebiasaan(context: Context, aktif: Boolean) = prefs(context).edit().putBoolean(KUNCI_SARAN_KEBIASAAN, aktif).apply()

    /** Asisten: AI daring (Gemini lewat server). Bawaan mati sampai pengguna setuju. */
    fun aiOnline(context: Context): Boolean = prefs(context).getBoolean(KUNCI_AI_ONLINE, false)
    fun aturAiOnline(context: Context, aktif: Boolean) = prefs(context).edit().putBoolean(KUNCI_AI_ONLINE, aktif).apply()

    /** Dialog persetujuan AI sudah pernah ditampilkan (dijawab apa pun). */
    fun persetujuanAiDitanya(context: Context): Boolean = prefs(context).getBoolean(KUNCI_PERSETUJUAN_AI, false)
    fun aturPersetujuanAiDitanya(context: Context) = prefs(context).edit().putBoolean(KUNCI_PERSETUJUAN_AI, true).apply()

    /** Nama kota cuaca manual ("" = pakai lokasi HP). */
    fun kotaManual(context: Context): String = prefs(context).getString(KUNCI_KOTA, "").orEmpty()

    fun koordinatManual(context: Context): Pair<Double, Double>? {
        val p = prefs(context)
        if (kotaManual(context).isEmpty() || !p.contains(KUNCI_LAT)) return null
        return p.getFloat(KUNCI_LAT, 0f).toDouble() to p.getFloat(KUNCI_LON, 0f).toDouble()
    }

    /** [nama] kosong = hapus kota manual. */
    fun aturKotaManual(context: Context, nama: String, lat: Double = 0.0, lon: Double = 0.0) {
        val e = prefs(context).edit()
        if (nama.isEmpty()) e.remove(KUNCI_KOTA).remove(KUNCI_LAT).remove(KUNCI_LON)
        else e.putString(KUNCI_KOTA, nama).putFloat(KUNCI_LAT, lat.toFloat()).putFloat(KUNCI_LON, lon.toFloat())
        e.apply()
    }

    /** ID acak per pemasangan (untuk batas pemakaian di server); bukan data pribadi. */
    fun idInstalasi(context: Context): String {
        val p = prefs(context)
        p.getString(KUNCI_ID_INSTALASI, null)?.let { return it }
        val baru = java.util.UUID.randomUUID().toString()
        p.edit().putString(KUNCI_ID_INSTALASI, baru).apply()
        return baru
    }

    /** ID saran yang diabaikan pengguna (lihat MesinSaran); disimpan apa adanya, disaring per tanggal saat dipakai. */
    fun saranDiabaikan(context: Context): Set<String> = prefs(context).getStringSet(KUNCI_SARAN_DIABAIKAN, emptySet()).orEmpty().toSet()

    fun abaikanSaran(context: Context, id: String, hariIni: String) {
        // Hanya simpan id hari ini & sesudahnya agar set tidak terus membesar
        val sisa = saranDiabaikan(context).filter { it.substringAfterLast(':') >= hariIni }.toSet() + id
        prefs(context).edit().putStringSet(KUNCI_SARAN_DIABAIKAN, sisa).apply()
    }

    fun ringkasanPagi(context: Context): Boolean = prefs(context).getBoolean(KUNCI_RINGKASAN_PAGI, true)
    fun ringkasanMalam(context: Context): Boolean = prefs(context).getBoolean(KUNCI_RINGKASAN_MALAM, true)

    fun aturRingkasan(context: Context, pagi: Boolean, aktif: Boolean) {
        prefs(context).edit().putBoolean(if (pagi) KUNCI_RINGKASAN_PAGI else KUNCI_RINGKASAN_MALAM, aktif).apply()
        Penjadwal.jadwalkanRingkasanHarian(context)
    }
}
