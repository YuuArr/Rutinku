package com.todolist

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper

class SinyalSelesaiReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val aksi = intent.getStringExtra("AKSI")
        val idKelompok = intent.getIntExtra("ID_KELOMPOK", -1)

        if (idKelompok == -1) return
        DataTugas.muatData(context)

        if (aksi == "BANGKITKAN") {
            DataTugas.tampilkanNotifikasiKelompok(context, idKelompok)
            return
        }

        if (aksi == "CORET") {
            val idKegiatan = intent.getIntExtra("ID_KEGIATAN", -1)
            if (idKegiatan != -1) {
                DataTugas.tampilkanNotifikasiKelompok(context, idKelompok, idDicoret = idKegiatan)

                // goAsync: beri tahu sistem bahwa receiver masih bekerja selama jeda animasi coret,
                // agar proses tidak dimatikan sebelum status selesai tersimpan
                val hasilTertunda = goAsync()
                Handler(Looper.getMainLooper()).postDelayed({
                    try {
                        // Muat ulang: data bisa berubah selama jeda
                        DataTugas.muatData(context)
                        val kelompok = DataTugas.daftarKelompok.find { it.id == idKelompok }
                        if (kelompok != null) {
                            val kegiatan = kelompok.daftarKegiatan.find { it.id == idKegiatan }
                            kegiatan?.selesai = true

                            if (kelompok.daftarKegiatan.all { it.selesai || it.tidakSelesai }) {
                                kelompok.isNotifAktif = false
                                kelompok.waktuKadaluarsa = null
                            }

                            DataTugas.simpanData(context)
                            DataTugas.tampilkanNotifikasiKelompok(context, idKelompok)

                            // Kirim sinyal agar DetailKelompokActivity langsung ter-refresh
                            val intentUpdate = Intent("com.todolist.UPDATE_DETAIL").apply {
                                setPackage(context.packageName)
                                putExtra("ID_KELOMPOK", idKelompok)
                            }
                            context.sendBroadcast(intentUpdate)
                        }
                    } finally {
                        hasilTertunda.finish()
                    }
                }, 1500)
            }
        }
    }
}