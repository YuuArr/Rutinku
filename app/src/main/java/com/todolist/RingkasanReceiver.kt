package com.todolist

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Menampilkan ringkasan pagi (rencana hari ini) dan malam (hasil hari ini). */
class RingkasanReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pagi = intent.getBooleanExtra(EXTRA_PAGI, true)

        // Pastikan reset hari baru sudah berjalan sebelum menghitung rencana pagi
        // (mis. alarm 00:00 tertunda karena HP mati)
        val riwayat = if (pagi) {
            DataTugas.jalankanResetHarianBilaPerlu(context, dariAlarmTengahMalam = false)
        } else emptyList()

        DataTugas.tampilkanRingkasanHarian(context, pagi)
        DataTugas.jadwalkanRingkasanHarian(context)

        if (riwayat.isNotEmpty()) {
            val hasilTertunda = goAsync()
            RepoRiwayat.simpanLatar(context, riwayat) { hasilTertunda.finish() }
        }
    }

    companion object {
        const val EXTRA_PAGI = "PAGI"
    }
}
