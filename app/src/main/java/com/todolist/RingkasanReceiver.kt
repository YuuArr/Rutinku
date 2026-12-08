package com.todolist

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Menampilkan ringkasan pagi (rencana hari ini) dan malam (hasil hari ini). */
class RingkasanReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pagi = intent.getBooleanExtra(EXTRA_PAGI, true)
        jalankanAsync {
            // Pastikan reset hari baru sudah berjalan sebelum menghitung rencana pagi
            // (mis. alarm 00:00 tertunda karena HP mati)
            if (pagi) AksiRutinitas.jalankanResetHarianBilaPerlu(context, dariAlarmTengahMalam = false)
            val daftar = AksiRutinitas.segarkanStatus(context)
            val aktif = if (pagi) Setelan.ringkasanPagi(context) else Setelan.ringkasanMalam(context)
            if (aktif) Notifikasi.tampilkanRingkasan(context, daftar, pagi, DatabaseRutinku.ambil(context).penggantiDao().semua())
            Penjadwal.jadwalkanRingkasanHarian(context)
        }
    }

    companion object {
        const val EXTRA_PAGI = "PAGI"
    }
}
