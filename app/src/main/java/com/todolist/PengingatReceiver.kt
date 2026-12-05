package com.todolist

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat

class PengingatReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val tipeAlarm = intent.getStringExtra("TIPE_ALARM") ?: DataTugas.ALARM_MULAI
        val idKelompok = intent.getIntExtra("ID_KELOMPOK", -1)
        val idKegiatan = intent.getIntExtra("ID_KEGIATAN", -1)
        if (idKelompok == -1) return

        when (tipeAlarm) {
            DataTugas.ALARM_KADALUARSA -> {
                DataTugas.muatData(context)
                DataTugas.tampilkanNotifikasiKelompok(context, idKelompok)
                kirimSinyalPerbarui(context, idKelompok)
                return
            }
            DataTugas.AKSI_TUNDA -> {
                NotificationManagerCompat.from(context)
                    .cancel(DataTugas.idNotifPengingat(idKelompok, idKegiatan))
                val nama = intent.getStringExtra("NAMA_KEGIATAN") ?: ""
                DataTugas.tundaPengingat(context, idKelompok, idKegiatan, nama)
                Pesan.tampil(context, "Diingatkan lagi ${DataTugas.MENIT_TUNDA} menit lagi")
                return
            }
            DataTugas.AKSI_SELESAI -> {
                NotificationManagerCompat.from(context)
                    .cancel(DataTugas.idNotifPengingat(idKelompok, idKegiatan))
                DataTugas.muatData(context)
                val kegiatan = DataTugas.daftarKelompok.find { it.id == idKelompok }
                    ?.daftarKegiatan?.find { it.id == idKegiatan } ?: return
                if (!kegiatan.tidakSelesai && !kegiatan.selesai) {
                    kegiatan.selesai = true
                    DataTugas.simpanData(context)
                }
                DataTugas.tampilkanNotifikasiKelompok(context, idKelompok)
                kirimSinyalPerbarui(context, idKelompok)
                return
            }
        }

        // MULAI / SEBELUM / MENJELANG: abaikan alarm sisa untuk kelompok yang sudah dihapus/dimatikan
        // atau kegiatan yang sudah selesai
        val namaKegiatan = intent.getStringExtra("NAMA_KEGIATAN") ?: "Waktunya bertugas!"
        DataTugas.muatData(context)
        val kelompok = DataTugas.daftarKelompok.find { it.id == idKelompok }
        if (kelompok == null || !kelompok.isNotifAktif) return
        val kegiatan = kelompok.daftarKegiatan.find { it.id == idKegiatan }
        if (idKegiatan != -1 && (kegiatan == null || kegiatan.selesai || kegiatan.tidakSelesai)) return

        DataTugas.tampilkanPengingat(context, kelompok, kegiatan, namaKegiatan, tipeAlarm)
        if (tipeAlarm == DataTugas.ALARM_MULAI) {
            DataTugas.tampilkanNotifikasiKelompok(context, idKelompok)
        }
    }

    private fun kirimSinyalPerbarui(context: Context, idKelompok: Int) {
        // Agar DetailKelompokActivity yang sedang terbuka langsung ter-refresh
        val intentUpdate = Intent("com.todolist.UPDATE_DETAIL").apply {
            setPackage(context.packageName)
            putExtra("ID_KELOMPOK", idKelompok)
        }
        context.sendBroadcast(intentUpdate)
    }
}
