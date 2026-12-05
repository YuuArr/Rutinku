package com.todolist

import android.content.BroadcastReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Cakupan coroutine aplikasi untuk pekerjaan latar singkat (receiver, ubin, widget). */
val cakupanAplikasi = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/**
 * Menjalankan [blok] di latar sambil menjaga receiver tetap hidup (goAsync) sampai selesai.
 * Batas sistem ~10 detik; pekerjaan di sini hanya baca/tulis database kecil.
 */
fun BroadcastReceiver.jalankanAsync(blok: suspend () -> Unit) {
    val hasil = goAsync()
    cakupanAplikasi.launch {
        try {
            blok()
        } finally {
            hasil.finish()
        }
    }
}
