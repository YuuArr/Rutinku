package com.todolist

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class PengingatReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val tipeAlarm = intent.getStringExtra("TIPE_ALARM") ?: "MULAI"
        val idKelompok = intent.getIntExtra("ID_KELOMPOK", -1)

        if (tipeAlarm == "KADALUARSA") {
            if (idKelompok != -1) {
                DataTugas.muatData(context)
                DataTugas.tampilkanNotifikasiKelompok(context, idKelompok)

                val intentUpdate = Intent("com.todolist.UPDATE_DETAIL").apply {
                    setPackage(context.packageName)
                    putExtra("ID_KELOMPOK", idKelompok)
                }
                context.sendBroadcast(intentUpdate)
            }
            return
        }

        val namaKegiatan = intent.getStringExtra("NAMA_KEGIATAN") ?: "Waktunya bertugas!"

        // Abaikan alarm sisa untuk kelompok yang sudah dihapus/dimatikan atau kegiatan yang sudah selesai
        DataTugas.muatData(context)
        val kelompok = DataTugas.daftarKelompok.find { it.id == idKelompok }
        if (kelompok == null || !kelompok.isNotifAktif) return
        val idKegiatan = intent.getIntExtra("ID_KEGIATAN", -1)
        val kegiatan = kelompok.daftarKegiatan.find { it.id == idKegiatan }
        if (idKegiatan != -1 && (kegiatan == null || kegiatan.selesai || kegiatan.tidakSelesai)) return

        DataTugas.tampilkanPengingatMulai(context, kelompok, kegiatan, namaKegiatan)
        DataTugas.tampilkanNotifikasiKelompok(context, idKelompok)
    }
}
