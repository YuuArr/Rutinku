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

    @Volatile private var temaFlow: MutableStateFlow<PilihanTema>? = null

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun prefsTema(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_TEMA, Context.MODE_PRIVATE)

    private fun alirTema(context: Context): MutableStateFlow<PilihanTema> =
        temaFlow ?: synchronized(this) {
            temaFlow ?: MutableStateFlow(
                PilihanTema(
                    prefsTema(context).getInt(KUNCI_TEMA, TEMA_IKUT_SISTEM),
                    prefs(context).getBoolean(KUNCI_WARNA_DINAMIS, true)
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

    fun ringkasanPagi(context: Context): Boolean = prefs(context).getBoolean(KUNCI_RINGKASAN_PAGI, true)
    fun ringkasanMalam(context: Context): Boolean = prefs(context).getBoolean(KUNCI_RINGKASAN_MALAM, true)

    fun aturRingkasan(context: Context, pagi: Boolean, aktif: Boolean) {
        prefs(context).edit().putBoolean(if (pagi) KUNCI_RINGKASAN_PAGI else KUNCI_RINGKASAN_MALAM, aktif).apply()
        Penjadwal.jadwalkanRingkasanHarian(context)
    }
}
