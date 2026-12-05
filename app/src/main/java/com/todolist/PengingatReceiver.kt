package com.todolist

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.todolist.data.RepoRutinitas

class PengingatReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val jenis = intent.getStringExtra("TIPE_ALARM") ?: Penjadwal.ALARM_MULAI
        val idKelompok = intent.getIntExtra("ID_KELOMPOK", -1)
        val idKegiatan = intent.getIntExtra("ID_KEGIATAN", -1)
        val nama = intent.getStringExtra("NAMA_KEGIATAN").orEmpty()
        if (idKelompok == -1) return

        when (jenis) {
            Penjadwal.AKSI_TUNDA -> {
                Notifikasi.batalkan(context, Notifikasi.idNotifPengingat(idKelompok, idKegiatan))
                Penjadwal.tundaPengingat(context, idKelompok, idKegiatan, nama)
                Pesan.tampil(context, "Diingatkan lagi ${Penjadwal.MENIT_TUNDA} menit lagi")
            }
            Penjadwal.AKSI_SELESAI -> jalankanAsync {
                AksiRutinitas.selesaikanDariNotifikasi(context, idKelompok, idKegiatan)
            }
            // Batas waktu lewat: tandai terlewat & perbarui notifikasi kelompok
            Penjadwal.ALARM_KADALUARSA -> jalankanAsync {
                AksiRutinitas.segarkanStatus(context)
                RepoRutinitas.ambil(context).satu(idKelompok)?.let { Notifikasi.tampilkanKelompok(context, it) }
            }
            // MULAI / SEBELUM / MENJELANG: abaikan alarm sisa untuk kelompok yang sudah dihapus/dimatikan
            // atau kegiatan yang sudah selesai
            else -> jalankanAsync {
                val kelompok = RepoRutinitas.ambil(context).satu(idKelompok)
                if (kelompok == null || !kelompok.isNotifAktif) return@jalankanAsync
                val kegiatan = kelompok.daftarKegiatan.find { it.id == idKegiatan }
                if (idKegiatan != -1 && (kegiatan == null || kegiatan.selesai || kegiatan.tidakSelesai)) return@jalankanAsync
                Notifikasi.tampilkanPengingat(context, kelompok, kegiatan, nama.ifEmpty { "Waktunya bertugas!" }, jenis)
                if (jenis == Penjadwal.ALARM_MULAI) Notifikasi.tampilkanKelompok(context, kelompok)
            }
        }
    }
}
