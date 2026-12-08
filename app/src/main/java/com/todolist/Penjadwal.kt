package com.todolist

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar
import java.util.Objects
import kotlin.math.abs

/** Semua alarm aplikasi: pengingat kegiatan, reset tengah malam, ringkasan harian. */
object Penjadwal {
    // Jenis alarm / aksi yang ditangani PengingatReceiver
    const val ALARM_MULAI = "MULAI"
    const val ALARM_SEBELUM = "SEBELUM"
    const val ALARM_MENJELANG = "MENJELANG"
    const val ALARM_KADALUARSA = "KADALUARSA"
    const val ALARM_TUNDA = "TUNDA"
    const val AKSI_TUNDA = "AKSI_TUNDA"
    const val AKSI_SELESAI = "AKSI_SELESAI"
    const val AKSI_SELESAI_BERIKUTNYA = "AKSI_SELESAI_BERIKUTNYA"

    const val MENIT_TUNDA = 10
    const val MENIT_MENJELANG_BATAS = 15

    const val AKSI_TENGAH_MALAM = "com.todolist.AKSI_TENGAH_MALAM"
    const val JAM_RINGKASAN_PAGI = 7
    const val JAM_RINGKASAN_MALAM = 21

    private const val OFFSET_ALARM_KADALUARSA = 500000
    private const val KODE_TENGAH_MALAM = 99999
    private const val KODE_RINGKASAN_PAGI = 99990
    private const val KODE_RINGKASAN_MALAM = 99991

    private fun alarmManager(context: Context) = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    // Kode lama dipertahankan agar alarm yang dipasang versi sebelumnya tetap bisa dibatalkan
    private fun kodeAlarm(idKelompok: Int, idKegiatan: Int): Int = abs((idKelompok * 100) + idKegiatan)

    /** Request code PendingIntent per jenis alarm/aksi per kegiatan (tidak bertabrakan antar jenis). */
    fun kodeJenis(jenis: String, idKelompok: Int, idKegiatan: Int): Int = Objects.hash(jenis, idKelompok, idKegiatan)

    fun intentPengingat(context: Context, jenis: String, idKelompok: Int, idKegiatan: Int, nama: String) =
        Intent(context, PengingatReceiver::class.java).apply {
            putExtra("TIPE_ALARM", jenis)
            putExtra("ID_KELOMPOK", idKelompok)
            putExtra("ID_KEGIATAN", idKegiatan)
            putExtra("NAMA_KEGIATAN", nama)
        }

    private fun pending(context: Context, kode: Int, intent: Intent): PendingIntent =
        PendingIntent.getBroadcast(context, kode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun pasangPresisi(context: Context, waktuMillis: Long, pendingIntent: PendingIntent) {
        val am = alarmManager(context)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, waktuMillis, pendingIntent)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, waktuMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, waktuMillis, pendingIntent)
        }
    }

    /** Alarm mulai, kadaluarsa, pengingat sebelum mulai, dan peringatan menjelang batas untuk satu kegiatan. */
    fun aturAlarmKegiatan(context: Context, idKelompok: Int, kegiatan: ItemKegiatan, hanyaHariIni: Boolean = false) {
        val sekarang = Calendar.getInstance()
        val mulai = DataTugas.hitungWaktuMulai(kegiatan, sekarang) ?: return
        if (hanyaHariIni) {
            // Kegiatan pengganti: hanya berlaku hari ini, tanpa cek jadwal asli
            if (mulai.before(sekarang)) return
        } else {
            if (mulai.before(sekarang)) mulai.add(Calendar.DATE, 1)
            // Kegiatan khusus hari tertentu: tidak perlu alarm di hari lain (dipasang ulang setiap reset harian)
            if (!kegiatan.berlakuPada(mulai)) return
        }

        val nama = DataTugas.formatTeksKegiatan(kegiatan)
        val kode = kodeAlarm(idKelompok, kegiatan.id)
        pasangPresisi(context, mulai.timeInMillis,
            pending(context, kode, intentPengingat(context, ALARM_MULAI, idKelompok, kegiatan.id, nama)))

        val batas = mulai.timeInMillis + kegiatan.durasiMenit.coerceAtLeast(0) * 60_000L + 60_000L
        pasangPresisi(context, batas,
            pending(context, kode + OFFSET_ALARM_KADALUARSA, intentPengingat(context, ALARM_KADALUARSA, idKelompok, kegiatan.id, nama)))

        val kini = sekarang.timeInMillis
        if (kegiatan.pengingatSebelumMenit > 0) {
            val waktu = mulai.timeInMillis - kegiatan.pengingatSebelumMenit * 60_000L
            if (waktu > kini) pasangPresisi(context, waktu,
                pending(context, kodeJenis(ALARM_SEBELUM, idKelompok, kegiatan.id),
                    intentPengingat(context, ALARM_SEBELUM, idKelompok, kegiatan.id, nama)))
        }
        if (kegiatan.durasiMenit >= 2 * MENIT_MENJELANG_BATAS) {
            val waktu = mulai.timeInMillis + (kegiatan.durasiMenit - MENIT_MENJELANG_BATAS) * 60_000L
            if (waktu > kini) pasangPresisi(context, waktu,
                pending(context, kodeJenis(ALARM_MENJELANG, idKelompok, kegiatan.id),
                    intentPengingat(context, ALARM_MENJELANG, idKelompok, kegiatan.id, nama)))
        }
    }

    /** Pasang alarm semua kegiatan kelompok aktif yang belum beres. */
    fun aturAlarmKelompok(context: Context, kelompok: KelompokTugas, lewati: Set<Int> = emptySet()) {
        if (!kelompok.isNotifAktif) return
        for (keg in kelompok.daftarKegiatan) {
            if (keg.id !in lewati && !keg.selesai && !keg.tidakSelesai) aturAlarmKegiatan(context, kelompok.id, keg)
        }
    }

    /** Membatalkan semua alarm (mulai, kadaluarsa, pengingat, tunda) milik kegiatan di kelompok ini. */
    fun batalkanAlarmKelompok(context: Context, kelompok: KelompokTugas) {
        val am = alarmManager(context)
        for (kegiatan in kelompok.daftarKegiatan) {
            val kode = kodeAlarm(kelompok.id, kegiatan.id)
            val semuaKode = intArrayOf(
                kode, kode + OFFSET_ALARM_KADALUARSA,
                kodeJenis(ALARM_SEBELUM, kelompok.id, kegiatan.id),
                kodeJenis(ALARM_MENJELANG, kelompok.id, kegiatan.id),
                kodeJenis(ALARM_TUNDA, kelompok.id, kegiatan.id)
            )
            for (requestCode in semuaKode) {
                // PendingIntent dicocokkan lewat requestCode + komponen (extra diabaikan)
                val p = PendingIntent.getBroadcast(
                    context, requestCode, Intent(context, PengingatReceiver::class.java),
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                ) ?: continue
                am.cancel(p)
                p.cancel()
            }
        }
    }

    /** Pasang pengingat ulang [MENIT_TUNDA] menit dari sekarang (tombol "Tunda" di notifikasi). */
    fun tundaPengingat(context: Context, idKelompok: Int, idKegiatan: Int, nama: String) {
        pasangPresisi(
            context, System.currentTimeMillis() + MENIT_TUNDA * 60_000L,
            pending(context, kodeJenis(ALARM_TUNDA, idKelompok, idKegiatan),
                intentPengingat(context, ALARM_MULAI, idKelompok, idKegiatan, nama))
        )
    }

    fun jadwalkanPengecekanTengahMalam(context: Context) {
        val intent = Intent(context, JadwalHarianReceiver::class.java).apply { action = AKSI_TENGAH_MALAM }
        val kalender = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 5)
            set(Calendar.MILLISECOND, 0)
        }
        pasangPresisi(context, kalender.timeInMillis, pending(context, KODE_TENGAH_MALAM, intent))
    }

    /** Alarm ringkasan pagi & malam berikutnya (yang dimatikan di Setelan dibatalkan). Tidak perlu presisi. */
    fun jadwalkanRingkasanHarian(context: Context) {
        val am = alarmManager(context)
        val daftar = listOf(
            Triple(true, JAM_RINGKASAN_PAGI, Setelan.ringkasanPagi(context)),
            Triple(false, JAM_RINGKASAN_MALAM, Setelan.ringkasanMalam(context))
        )
        for ((pagi, jam, aktif) in daftar) {
            val intent = Intent(context, RingkasanReceiver::class.java).apply { putExtra(RingkasanReceiver.EXTRA_PAGI, pagi) }
            val p = pending(context, if (pagi) KODE_RINGKASAN_PAGI else KODE_RINGKASAN_MALAM, intent)
            if (!aktif) {
                am.cancel(p)
                continue
            }
            val kalender = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, jam)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (!kalender.after(Calendar.getInstance())) kalender.add(Calendar.DATE, 1)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, kalender.timeInMillis, p)
        }
    }

    fun bisaAlarmPresisi(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager(context).canScheduleExactAlarms()
}
