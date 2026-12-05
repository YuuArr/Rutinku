package com.todolist

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class JadwalHarianReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val riwayat = when (intent.action) {
            // Alarm 00:00 (action null = alarm yang dipasang versi lama aplikasi)
            DataTugas.AKSI_TENGAH_MALAM, null -> {
                DataTugas.jalankanResetHarianBilaPerlu(context, dariAlarmTengahMalam = true)
            }
            // HP menyala ulang / aplikasi diperbarui / jam atau zona waktu diubah:
            // jangan reset progres, cukup kejar reset yang terlewat lalu pulihkan notifikasi & alarm
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val hasil = DataTugas.jalankanResetHarianBilaPerlu(context, dariAlarmTengahMalam = false)
                DataTugas.pulihkanNotifikasiDanAlarm(context)
                hasil
            }
            else -> return
        }

        // Jadwalkan kembali pengecekan untuk pukul 00:00 berikutnya
        DataTugas.jadwalkanPengecekanTengahMalam(context)
        DataTugas.jadwalkanRingkasanHarian(context)

        // Simpan riwayat hari sebelumnya ke database di thread latar;
        // goAsync menjaga proses tetap hidup sampai penulisan selesai
        if (riwayat.isNotEmpty()) {
            val hasilTertunda = goAsync()
            RepoRiwayat.simpanLatar(context, riwayat) { hasilTertunda.finish() }
        }
    }
}
