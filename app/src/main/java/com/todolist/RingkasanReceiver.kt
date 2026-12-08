package com.todolist

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.todolist.asisten.MesinSaran
import com.todolist.asisten.Pengganti
import com.todolist.asisten.SumberCuaca
import java.util.Calendar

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
            if (aktif) {
                val pengganti = DatabaseRutinku.ambil(context).penggantiDao().semua()
                Notifikasi.tampilkanRingkasan(context, daftar, pagi, pengganti, if (pagi) saranPagi(context, daftar, pengganti) else null)
            }
            Penjadwal.jadwalkanRingkasanHarian(context)
        }
    }

    /** Saran aturan teratas untuk ringkasan pagi, hanya dari cuaca yang sudah tersimpan (tanpa jaringan). */
    private suspend fun saranPagi(context: Context, daftar: List<KelompokTugas>, pengganti: List<Pengganti>): String? {
        if (!Setelan.saranCuaca(context)) return null
        val sekarang = Calendar.getInstance()
        val cuaca = SumberCuaca.ambil(context, bolehUnduh = false) ?: return null
        val lini = DataTugas.liniWaktuHariIni(daftar, sekarang, pengganti)
        return MesinSaran.susun(lini, cuaca, emptyMap(), Setelan.saranDiabaikan(context), sekarang, batas = 1).firstOrNull()?.teks
    }

    companion object {
        const val EXTRA_PAGI = "PAGI"
    }
}
