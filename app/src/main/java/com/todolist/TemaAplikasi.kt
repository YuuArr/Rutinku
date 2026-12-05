package com.todolist

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

/** Application: menerapkan pilihan tema sebelum layar apa pun dibuka (termasuk dari notifikasi/widget). */
class AplikasiTugas : Application() {
    override fun onCreate() {
        super.onCreate()
        TemaAplikasi.terapkan(TemaAplikasi.ambil(this))
    }
}

/** Pilihan tema: mengikuti sistem (bawaan), selalu terang, atau selalu gelap. */
object TemaAplikasi {
    const val IKUT_SISTEM = 0
    const val TERANG = 1
    const val GELAP = 2

    private const val PREFS = "SetelanTema"
    private const val KUNCI = "MODE_TEMA"

    fun ambil(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KUNCI, IKUT_SISTEM)

    /** Pindah ke pilihan berikutnya, simpan, terapkan, lalu kembalikan nama pilihannya. */
    fun pilihBerikutnya(context: Context): String {
        val baru = (ambil(context) + 1) % 3
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KUNCI, baru).apply()
        terapkan(baru)
        return nama(baru)
    }

    fun nama(mode: Int): String = when (mode) {
        TERANG -> "Tema: Terang"
        GELAP -> "Tema: Gelap"
        else -> "Tema: Ikuti sistem"
    }

    fun terapkan(mode: Int) {
        AppCompatDelegate.setDefaultNightMode(
            when (mode) {
                TERANG -> AppCompatDelegate.MODE_NIGHT_NO
                GELAP -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
    }
}
