package com.todolist

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.text.Html
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.util.Calendar
import java.util.Objects
import kotlin.math.abs

/** Semua notifikasi aplikasi: kartu kelompok (berkelanjutan), pengingat, dan ringkasan harian. */
object Notifikasi {
    const val CHANNEL_ID_PRIORITAS = "tugas_kilat_prioritas_v2"
    const val CHANNEL_ID_PENGINGAT = "pengingat_jam_mulai"
    const val CHANNEL_ID_RINGKASAN = "ringkasan_harian"

    /** Extra intent pembuka aplikasi: kelompok yang ingin langsung dibuka. */
    const val EXTRA_ID_KELOMPOK = "ID_KELOMPOK"

    private const val ID_NOTIF_RINGKASAN = 99992
    private const val KODE_BUKA_RINGKASAN = 99980

    fun pastikanSaluran(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        // Hapus saluran lama jika masih ada agar sistem memakai saluran prioritas tertinggi yang baru
        manager.deleteNotificationChannel("tugas_kilat_channel")
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID_PRIORITAS, "Tugas Prioritas Utama", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Menampilkan daftar tugas di posisi paling atas panel notifikasi"
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                setShowBadge(true)
            }
        )
        // Saluran terpisah untuk pengingat jam mulai: muncul sebagai heads-up dengan suara & getar
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID_PENGINGAT, "Pengingat Jam Mulai", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Memberi tahu saat jam mulai sebuah kegiatan tiba"
                enableVibration(true)
            }
        )
        // Ringkasan pagi & malam: tidak perlu heads-up
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID_RINGKASAN, "Ringkasan Harian", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Ringkasan rencana pagi hari dan hasil malam hari"
            }
        )
    }

    fun boleh(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** ID notifikasi pengingat satu kegiatan: pengingat berikutnya menggantikan yang lama. */
    fun idNotifPengingat(idKelompok: Int, idKegiatan: Int): Int = Objects.hash("pengingat", idKelompok, idKegiatan)

    fun batalkan(context: Context, id: Int) = NotificationManagerCompat.from(context).cancel(id)

    /** Intent membuka aplikasi (opsional langsung ke detail kelompok). */
    fun intentBuka(context: Context, idKelompok: Int?, kode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (idKelompok != null) putExtra(EXTRA_ID_KELOMPOK, idKelompok)
        }
        return PendingIntent.getActivity(context, kode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun broadcast(context: Context, kode: Int, intent: Intent): PendingIntent =
        PendingIntent.getBroadcast(context, kode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /**
     * Notifikasi kelompok berkelanjutan dengan daftar kegiatan hari ini yang bisa dicentang.
     * Dibatalkan bila kelompok nonaktif, disembunyikan, atau semua kegiatannya sudah beres.
     * [idDicoret] = kegiatan yang sedang dianimasikan tercoret (belum tersimpan).
     */
    fun tampilkanKelompok(context: Context, kelompok: KelompokTugas, idDicoret: Int = -1) {
        pastikanSaluran(context)
        val manager = NotificationManagerCompat.from(context)
        val idKelompok = kelompok.id
        if (!kelompok.tampilDiNotifikasi || !kelompok.isNotifAktif || !boleh(context)) {
            manager.cancel(idKelompok)
            return
        }
        val sekarang = Calendar.getInstance()
        val kegiatanHariIni = kelompok.kegiatanHariIni(sekarang).filter { !DataTugas.isDitunda(it, sekarang) }
        val kegiatanAktif = kegiatanHariIni.filter { !it.selesai && !it.tidakSelesai }
        // Semua kegiatan hari ini beres: sembunyikan notifikasi saja; kelompok tetap aktif untuk besok
        if (kegiatanAktif.isEmpty()) {
            manager.cancel(idKelompok)
            return
        }

        val jumlahSelesai = kegiatanHariIni.count { it.selesai }
        val jumlahTidakSelesai = kegiatanHariIni.count { it.tidakSelesai }
        val persenSelesai = jumlahSelesai * 100 / kegiatanHariIni.size

        val ringkas = RemoteViews(context.packageName, R.layout.layout_notifikasi_ringkas).apply {
            setTextViewText(R.id.teksJudulRingkas, kelompok.judul)
            setTextViewText(
                R.id.teksRingkasanTugas,
                "${kegiatanAktif.size} tersisa • $jumlahSelesai selesai • $jumlahTidakSelesai terlewat"
            )
            setProgressBar(R.id.progresNotifRingkas, 100, persenSelesai, false)
        }
        val penuh = RemoteViews(context.packageName, R.layout.layout_wadah_notifikasi).apply {
            removeAllViews(R.id.wadahTugas)
            setTextViewText(R.id.teksJudulWadah, kelompok.judul)
            setProgressBar(R.id.progresNotifPenuh, 100, persenSelesai, false)
        }
        for (kegiatan in kegiatanAktif) {
            val baris = RemoteViews(context.packageName, R.layout.layout_notifikasi_kustom)
            val teks = DataTugas.formatTeksKegiatan(kegiatan)
            if (kegiatan.id == idDicoret) {
                baris.setImageViewResource(R.id.ikonCheckbox, R.drawable.ic_bulat_centang)
                baris.setTextViewText(R.id.teksTugasNotifikasi, Html.fromHtml("<s>${Html.escapeHtml(teks)}</s>", Html.FROM_HTML_MODE_LEGACY))
            } else {
                baris.setImageViewResource(R.id.ikonCheckbox, R.drawable.ic_bulat_kosong)
                baris.setTextViewText(R.id.teksTugasNotifikasi, teks)
                val intentCoret = Intent(context, SinyalSelesaiReceiver::class.java).apply {
                    putExtra("AKSI", "CORET")
                    putExtra("ID_KELOMPOK", idKelompok)
                    putExtra("ID_KEGIATAN", kegiatan.id)
                }
                baris.setOnClickPendingIntent(R.id.ikonCheckbox, broadcast(context, abs(idKelompok * 100 + kegiatan.id), intentCoret))
            }
            penuh.addView(R.id.wadahTugas, baris)
        }

        // Notifikasi digeser hilang: munculkan lagi selama masih ada kegiatan
        val intentBangkit = Intent(context, SinyalSelesaiReceiver::class.java).apply {
            putExtra("AKSI", "BANGKITKAN")
            putExtra("ID_KELOMPOK", idKelompok)
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID_PRIORITAS)
            .setSmallIcon(R.drawable.ic_tile_rutinku)
            .setCustomContentView(ringkas)
            .setCustomBigContentView(penuh)
            .setContentIntent(intentBuka(context, idKelompok, idKelompok + 10000))
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setSortKey("0000")
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setDeleteIntent(broadcast(context, idKelompok, intentBangkit))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        // Tombol cepat: tandai kegiatan berikutnya (paling atas yang belum beres) sebagai selesai
        kegiatanAktif.firstOrNull { it.id != idDicoret }?.let { berikutnya ->
            val pending = broadcast(
                context, Penjadwal.kodeJenis(Penjadwal.AKSI_SELESAI_BERIKUTNYA, idKelompok, 0),
                Penjadwal.intentPengingat(context, Penjadwal.AKSI_SELESAI, idKelompok, berikutnya.id, berikutnya.nama)
            )
            builder.addAction(0, "Selesai: ${berikutnya.nama.take(24)}", pending)
        }
        try {
            manager.notify(idKelompok, builder.build())
        } catch (_: SecurityException) { }
    }

    /**
     * Notifikasi heads-up pengingat kegiatan: saat jam mulai, N menit sebelumnya,
     * atau menjelang batas waktu. Dilengkapi tombol "Tunda" dan "Selesai".
     */
    fun tampilkanPengingat(
        context: Context, kelompok: KelompokTugas, kegiatan: ItemKegiatan?, namaKegiatan: String, jenis: String
    ) {
        pastikanSaluran(context)
        if (!boleh(context)) return
        val idKegiatan = kegiatan?.id ?: 0
        val idNotif = idNotifPengingat(kelompok.id, idKegiatan)
        val judul = when (jenis) {
            Penjadwal.ALARM_SEBELUM -> "${kegiatan?.pengingatSebelumMenit ?: 0} menit lagi: $namaKegiatan"
            Penjadwal.ALARM_MENJELANG -> "${Penjadwal.MENIT_MENJELANG_BATAS} menit lagi berakhir: $namaKegiatan"
            else -> "Waktunya: $namaKegiatan"
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID_PENGINGAT)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(judul)
            .setContentText(kelompok.judul)
            .setContentIntent(intentBuka(context, kelompok.id, idNotif))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)

        if (kegiatan != null) {
            if (jenis != Penjadwal.ALARM_MENJELANG) {
                builder.addAction(
                    0, "Tunda ${Penjadwal.MENIT_TUNDA} menit",
                    broadcast(
                        context, Penjadwal.kodeJenis(Penjadwal.AKSI_TUNDA, kelompok.id, idKegiatan),
                        Penjadwal.intentPengingat(context, Penjadwal.AKSI_TUNDA, kelompok.id, idKegiatan, namaKegiatan)
                    )
                )
            }
            builder.addAction(
                0, "Selesai",
                broadcast(
                    context, Penjadwal.kodeJenis(Penjadwal.AKSI_SELESAI, kelompok.id, idKegiatan),
                    Penjadwal.intentPengingat(context, Penjadwal.AKSI_SELESAI, kelompok.id, idKegiatan, namaKegiatan)
                )
            )
        }
        try {
            NotificationManagerCompat.from(context).notify(idNotif, builder.build())
        } catch (_: SecurityException) { }
    }

    /** Ringkasan pagi/malam; tidak tampil bila tidak ada yang perlu dilaporkan. */
    fun tampilkanRingkasan(
        context: Context, daftar: List<KelompokTugas>, pagi: Boolean,
        pengganti: List<com.todolist.asisten.Pengganti> = emptyList(), saran: String? = null
    ) {
        pastikanSaluran(context)
        if (!boleh(context)) return
        val (judul, isiDasar) = DataTugas.teksRingkasan(
            DataTugas.hitungRingkasanHariIni(daftar, Calendar.getInstance(), pengganti), pagi
        ) ?: return
        val isi = if (saran.isNullOrEmpty()) isiDasar else "$isiDasar\nSaran: $saran"
        val notifikasi = NotificationCompat.Builder(context, CHANNEL_ID_RINGKASAN)
            .setSmallIcon(android.R.drawable.ic_menu_agenda)
            .setContentTitle(judul)
            .setContentText(isi)
            .setStyle(NotificationCompat.BigTextStyle().bigText(isi))
            .setContentIntent(intentBuka(context, null, KODE_BUKA_RINGKASAN))
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(ID_NOTIF_RINGKASAN, notifikasi)
        } catch (_: SecurityException) { }
    }
}
