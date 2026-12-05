package com.todolist

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast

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

        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(1500, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            vibrator.vibrate(1500)
        }

        Toast.makeText(context, "⏰ $namaKegiatan", Toast.LENGTH_LONG).show()

        if (idKelompok != -1) {
            DataTugas.muatData(context)
            DataTugas.tampilkanNotifikasiKelompok(context, idKelompok)
        }
    }
}