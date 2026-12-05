package com.todolist

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.todolist.data.RepoRutinitas
import kotlinx.coroutines.delay

/** Ketukan centang di notifikasi kelompok dan pemunculan ulang notifikasi yang digeser. */
class SinyalSelesaiReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val aksi = intent.getStringExtra("AKSI")
        val idKelompok = intent.getIntExtra("ID_KELOMPOK", -1)
        if (idKelompok == -1) return

        when (aksi) {
            "BANGKITKAN" -> jalankanAsync {
                RepoRutinitas.ambil(context).satu(idKelompok)?.let { Notifikasi.tampilkanKelompok(context, it) }
            }
            "CORET" -> {
                val idKegiatan = intent.getIntExtra("ID_KEGIATAN", -1)
                if (idKegiatan == -1) return
                jalankanAsync {
                    val kelompok = RepoRutinitas.ambil(context).satu(idKelompok) ?: return@jalankanAsync
                    // Animasi coret singkat dulu, baru simpan
                    Notifikasi.tampilkanKelompok(context, kelompok, idDicoret = idKegiatan)
                    delay(JEDA_CORET_MS)
                    AksiRutinitas.selesaikanDariNotifikasi(context, idKelompok, idKegiatan)
                }
            }
        }
    }

    private companion object {
        const val JEDA_CORET_MS = 1200L
    }
}
