package com.todolist

import android.content.Context
import android.widget.Toast

/**
 * Menampilkan pesan singkat (Toast) satu per satu.
 * Toast sebelumnya dibatalkan dulu, sehingga tombol yang ditekan berkali-kali
 * tidak membuat antrean pesan panjang yang terus muncul bergantian.
 */
object Pesan {
    private var toastTerakhir: Toast? = null

    fun tampil(context: Context, teks: String) {
        toastTerakhir?.cancel()
        toastTerakhir = Toast.makeText(context.applicationContext, teks, Toast.LENGTH_SHORT).also { it.show() }
    }
}
