package com.todolist

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class JadwalHarianReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            // Alarm 00:00 (action null = alarm yang dipasang versi lama aplikasi)
            Penjadwal.AKSI_TENGAH_MALAM, null -> jalankanAsync {
                AksiRutinitas.jalankanResetHarianBilaPerlu(context, dariAlarmTengahMalam = true)
                jadwalkanUlang(context)
            }
            // HP menyala ulang / aplikasi diperbarui / jam atau zona waktu diubah:
            // jangan reset progres, cukup kejar reset yang terlewat lalu pulihkan notifikasi & alarm
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> jalankanAsync {
                AksiRutinitas.jalankanResetHarianBilaPerlu(context, dariAlarmTengahMalam = false)
                AksiRutinitas.segarkanStatus(context)
                AksiRutinitas.pulihkan(context)
                Fokus.segarkan(context)
                jadwalkanUlang(context)
            }
        }
    }

    private fun jadwalkanUlang(context: Context) {
        Penjadwal.jadwalkanPengecekanTengahMalam(context)
        Penjadwal.jadwalkanRingkasanHarian(context)
    }
}
