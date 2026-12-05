package com.todolist // JANGAN LUPA SESUAIKAN

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val idKelompok = intent.getIntExtra("ID_KELOMPOK", -1)
        if (idKelompok == -1) return

        DataTugas.muatData(context)
        val kelompok = DataTugas.daftarKelompok.find { it.id == idKelompok }

        if (kelompok != null) {
            // Mengecek apakah hari ini termasuk hari yang dicentang pengguna
            val hariIni = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)

            // Jika pengguna tidak mencentang hari apa pun (kosong), anggap tampil setiap hari
            // Jika ada hari yang dicentang, pastikan hari ini termasuk di dalamnya
            if (kelompok.hariPengulangan.isEmpty() || kelompok.hariPengulangan.contains(hariIni)) {
                DataTugas.tampilkanNotifikasiKelompok(context, idKelompok)
            }
        }
    }
}