package com.todolist

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar

class JadwalHarianReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        DataTugas.muatData(context)

        val hariIni = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        var adaPerubahan = false

        for (kelompok in DataTugas.daftarKelompok) {
            if (kelompok.hariPengulangan.contains(hariIni)) {
                // Reset status kegiatan untuk hari baru & aktifkan notifikasi
                for (keg in kelompok.daftarKegiatan) {
                    keg.selesai = false
                    keg.tidakSelesai = false
                }
                kelompok.isNotifAktif = true
                adaPerubahan = true

                DataTugas.tampilkanNotifikasiKelompok(context, kelompok.id)
                for (kegiatan in kelompok.daftarKegiatan) {
                    DataTugas.aturAlarmKegiatan(context, kelompok.id, kegiatan)
                }
            } else if (kelompok.hariPengulangan.isNotEmpty() && kelompok.isNotifAktif) {
                // Matikan kelompok terjadwal yang bukan jadwal hari ini
                kelompok.isNotifAktif = false
                DataTugas.batalkanAlarmKelompok(context, kelompok)
                androidx.core.app.NotificationManagerCompat.from(context).cancel(kelompok.id)
                adaPerubahan = true
            }
        }

        if (adaPerubahan) {
            DataTugas.simpanData(context)
        }

        // Jadwalkan kembali pengecekan untuk pukul 00:00 besok
        DataTugas.jadwalkanPengecekanTengahMalam(context)
    }
}