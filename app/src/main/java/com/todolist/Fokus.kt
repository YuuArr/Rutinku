package com.todolist

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.todolist.data.SesiFokus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar

/**
 * Sesi fokus yang sedang berjalan. Waktu dihitung dari stempel waktu (bukan penghitung di memori),
 * sehingga tetap benar walau proses aplikasi dimatikan sistem.
 */
data class KeadaanFokus(
    val idKelompok: Int,
    val judulKelompok: String,
    val idKegiatan: Int,
    val namaKegiatan: String,
    val targetMenit: Int,
    val mulaiPertama: Long,
    /** Waktu fokus yang sudah terkumpul sebelum putaran berjalan sekarang. */
    val akumulasiMs: Long = 0L,
    /** Awal putaran berjalan sekarang; 0 = sedang dijeda. */
    val berjalanSejak: Long = mulaiPertama,
    val pakaiDnd: Boolean = false
) {
    val dijeda get() = berjalanSejak == 0L

    fun msFokus(sekarang: Long): Long = akumulasiMs + if (dijeda) 0L else (sekarang - berjalanSejak).coerceAtLeast(0L)

    /** Sisa waktu (negatif = lewat target). */
    fun msSisa(sekarang: Long): Long = targetMenit * 60_000L - msFokus(sekarang)

    fun jeda(sekarang: Long) = if (dijeda) this else copy(akumulasiMs = msFokus(sekarang), berjalanSejak = 0L)
    fun lanjut(sekarang: Long) = if (dijeda) copy(berjalanSejak = sekarang) else this
    fun tambahMenit(menit: Int) = copy(targetMenit = targetMenit + menit)

    /** Waktu jam dinding target tercapai bila terus berjalan; null saat dijeda. */
    fun waktuHabis(): Long? = if (dijeda) null else berjalanSejak + targetMenit * 60_000L - akumulasiMs
}

object Fokus {
    const val CHANNEL_FOKUS = "mode_fokus"
    const val EXTRA_BUKA_FOKUS = "BUKA_FOKUS"
    const val MENIT_BAWAAN = 25
    private const val ID_NOTIF = 99970
    private const val ID_NOTIF_HABIS = 99971
    private const val KODE_ALARM = 99972
    private const val PREFS = "Fokus"
    private const val KUNCI_FILTER_SEBELUM = "FILTER_SEBELUM"

    private var aliran: MutableStateFlow<KeadaanFokus?>? = null

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun aliran(context: Context): MutableStateFlow<KeadaanFokus?> =
        aliran ?: synchronized(this) { aliran ?: MutableStateFlow(baca(prefs(context))).also { aliran = it } }

    fun keadaan(context: Context): StateFlow<KeadaanFokus?> = aliran(context).asStateFlow()
    fun sekarang(context: Context): KeadaanFokus? = aliran(context).value

    private fun baca(p: SharedPreferences): KeadaanFokus? {
        if (!p.contains("ID_KELOMPOK")) return null
        return KeadaanFokus(
            idKelompok = p.getInt("ID_KELOMPOK", -1),
            judulKelompok = p.getString("JUDUL", "").orEmpty(),
            idKegiatan = p.getInt("ID_KEGIATAN", -1),
            namaKegiatan = p.getString("NAMA", "").orEmpty(),
            targetMenit = p.getInt("TARGET", MENIT_BAWAAN),
            mulaiPertama = p.getLong("MULAI", 0L),
            akumulasiMs = p.getLong("AKUMULASI", 0L),
            berjalanSejak = p.getLong("BERJALAN", 0L),
            pakaiDnd = p.getBoolean("DND", false)
        )
    }

    private fun tulis(context: Context, k: KeadaanFokus?) {
        val edit = prefs(context).edit()
        if (k == null) {
            listOf("ID_KELOMPOK", "JUDUL", "ID_KEGIATAN", "NAMA", "TARGET", "MULAI", "AKUMULASI", "BERJALAN", "DND")
                .forEach { edit.remove(it) }
        } else {
            edit.putInt("ID_KELOMPOK", k.idKelompok).putString("JUDUL", k.judulKelompok)
                .putInt("ID_KEGIATAN", k.idKegiatan).putString("NAMA", k.namaKegiatan)
                .putInt("TARGET", k.targetMenit).putLong("MULAI", k.mulaiPertama)
                .putLong("AKUMULASI", k.akumulasiMs).putLong("BERJALAN", k.berjalanSejak)
                .putBoolean("DND", k.pakaiDnd)
        }
        edit.apply()
        aliran(context).value = k
    }

    // ---------- Aksi ----------

    fun mulai(context: Context, kelompok: KelompokTugas, kegiatan: ItemKegiatan, targetMenit: Int, pakaiDnd: Boolean) {
        val kini = System.currentTimeMillis()
        val k = KeadaanFokus(
            idKelompok = kelompok.id, judulKelompok = kelompok.judul,
            idKegiatan = kegiatan.id, namaKegiatan = kegiatan.nama,
            targetMenit = targetMenit.coerceIn(1, 600), mulaiPertama = kini, pakaiDnd = pakaiDnd && bisaDnd(context)
        )
        tulis(context, k)
        if (k.pakaiDnd) nyalakanDnd(context)
        segarkan(context)
    }

    fun jeda(context: Context) = ubah(context) { it.jeda(System.currentTimeMillis()) }
    fun lanjut(context: Context) = ubah(context) { it.lanjut(System.currentTimeMillis()) }
    fun tambahMenit(context: Context, menit: Int) {
        NotificationManagerCompat.from(context).cancel(ID_NOTIF_HABIS)
        ubah(context) { it.tambahMenit(menit) }
    }

    private fun ubah(context: Context, aksi: (KeadaanFokus) -> KeadaanFokus) {
        val k = sekarang(context) ?: return
        tulis(context, aksi(k))
        segarkan(context)
    }

    /**
     * Mengakhiri sesi: dicatat ke riwayat fokus, dan kegiatan ditandai selesai bila [tandaiSelesai].
     * Sesi kurang dari 1 menit tidak dicatat.
     */
    suspend fun selesai(context: Context, tandaiSelesai: Boolean) {
        val k = sekarang(context) ?: return
        val kini = System.currentTimeMillis()
        akhiri(context)
        val ms = k.msFokus(kini)
        if (ms >= 60_000L) {
            DatabaseRutinku.ambil(context).fokusDao().simpan(
                SesiFokus(
                    tanggal = DataTugas.kunciTanggal(Calendar.getInstance().apply { timeInMillis = k.mulaiPertama }),
                    idKelompok = k.idKelompok, judulKelompok = k.judulKelompok,
                    idKegiatan = k.idKegiatan, namaKegiatan = k.namaKegiatan,
                    mulai = k.mulaiPertama, selesai = kini, rencanaMenit = k.targetMenit,
                    detikFokus = ms / 1000, tuntas = tandaiSelesai
                )
            )
        }
        if (tandaiSelesai) AksiRutinitas.tandaiKegiatan(context, k.idKelompok, k.idKegiatan, true)
    }

    /** Membatalkan sesi tanpa mencatat. */
    fun batal(context: Context) = akhiri(context)

    private fun akhiri(context: Context) {
        val k = sekarang(context)
        tulis(context, null)
        if (k?.pakaiDnd == true) pulihkanDnd(context)
        batalkanAlarm(context)
        NotificationManagerCompat.from(context).cancel(ID_NOTIF)
        NotificationManagerCompat.from(context).cancel(ID_NOTIF_HABIS)
    }

    /** Menyamakan notifikasi berjalan & alarm waktu habis dengan keadaan sekarang. */
    fun segarkan(context: Context) {
        val k = sekarang(context) ?: return
        batalkanAlarm(context)
        k.waktuHabis()?.takeIf { it > System.currentTimeMillis() }?.let { pasangAlarm(context, it) }
        tampilkanNotifikasi(context, k)
    }

    // ---------- Jangan Ganggu ----------

    fun bisaDnd(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted

    private fun nyalakanDnd(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (!nm.isNotificationPolicyAccessGranted) return
        prefs(context).edit().putInt(KUNCI_FILTER_SEBELUM, nm.currentInterruptionFilter).apply()
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
    }

    private fun pulihkanDnd(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (!nm.isNotificationPolicyAccessGranted) return
        val sebelum = prefs(context).getInt(KUNCI_FILTER_SEBELUM, NotificationManager.INTERRUPTION_FILTER_ALL)
        // Jangan menimpa bila pengguna sudah mengubah mode Jangan Ganggu sendiri selama sesi
        if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) nm.setInterruptionFilter(sebelum)
    }

    // ---------- Notifikasi & alarm ----------

    private fun pendingAksi(context: Context, aksi: String, kode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, kode, Intent(context, FokusReceiver::class.java).setAction(aksi),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun pendingBuka(context: Context): PendingIntent = PendingIntent.getActivity(
        context, ID_NOTIF,
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_BUKA_FOKUS, true)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun pastikanSaluran(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_FOKUS, "Mode fokus", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Penghitung waktu sesi fokus yang sedang berjalan"
            }
        )
    }

    private fun tampilkanNotifikasi(context: Context, k: KeadaanFokus) {
        if (!Notifikasi.boleh(context)) return
        pastikanSaluran(context)
        val kini = System.currentTimeMillis()
        val b = NotificationCompat.Builder(context, CHANNEL_FOKUS)
            .setSmallIcon(R.drawable.ic_tile_rutinku)
            .setContentTitle("Fokus: ${k.namaKegiatan}")
            .setContentIntent(pendingBuka(context))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
        if (k.dijeda) {
            b.setContentText("Dijeda · sisa ${teksDurasiJam(k.msSisa(kini))}").setShowWhen(false)
            b.addAction(0, "Lanjut", pendingAksi(context, FokusReceiver.AKSI_LANJUT, 1))
        } else {
            b.setContentText(k.judulKelompok).setUsesChronometer(true).setChronometerCountDown(true)
                .setWhen(k.waktuHabis() ?: kini).setShowWhen(true)
            b.addAction(0, "Jeda", pendingAksi(context, FokusReceiver.AKSI_JEDA, 2))
        }
        b.addAction(0, "Selesai", pendingAksi(context, FokusReceiver.AKSI_SELESAI, 3))
        try {
            NotificationManagerCompat.from(context).notify(ID_NOTIF, b.build())
        } catch (_: SecurityException) { }
    }

    /** Dipanggil alarm saat target tercapai. */
    fun waktuHabis(context: Context) {
        val k = sekarang(context) ?: return
        if (k.dijeda || k.msSisa(System.currentTimeMillis()) > 30_000L) return // alarm basi
        if (!Notifikasi.boleh(context)) return
        Notifikasi.pastikanSaluran(context)
        val n = NotificationCompat.Builder(context, Notifikasi.CHANNEL_ID_PENGINGAT)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Waktu fokus habis")
            .setContentText("${k.namaKegiatan} · ${k.targetMenit} menit")
            .setContentIntent(pendingBuka(context))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(0, "Selesai", pendingAksi(context, FokusReceiver.AKSI_SELESAI, 4))
            .addAction(0, "+5 menit", pendingAksi(context, FokusReceiver.AKSI_TAMBAH_5, 5))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(ID_NOTIF_HABIS, n)
        } catch (_: SecurityException) { }
    }

    private fun pasangAlarm(context: Context, waktu: Long) =
        Penjadwal.pasangPresisi(context, waktu, pendingAksi(context, FokusReceiver.AKSI_HABIS, KODE_ALARM))

    private fun batalkanAlarm(context: Context) =
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pendingAksi(context, FokusReceiver.AKSI_HABIS, KODE_ALARM))

    /** "12:05" atau "-01:30" (lewat target) dari milidetik. */
    fun teksDurasiJam(ms: Long): String {
        val negatif = ms < 0
        val detik = kotlin.math.abs(ms) / 1000
        val teks = "%02d:%02d".format(java.util.Locale.ROOT, detik / 60, detik % 60)
        return if (negatif) "+$teks" else teks
    }
}

/** Tombol di notifikasi fokus & alarm waktu habis. */
class FokusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            AKSI_JEDA -> Fokus.jeda(context)
            AKSI_LANJUT -> Fokus.lanjut(context)
            AKSI_TAMBAH_5 -> Fokus.tambahMenit(context, 5)
            AKSI_HABIS -> Fokus.waktuHabis(context)
            AKSI_SELESAI -> jalankanAsync { Fokus.selesai(context, tandaiSelesai = true) }
        }
    }

    companion object {
        const val AKSI_JEDA = "com.todolist.fokus.JEDA"
        const val AKSI_LANJUT = "com.todolist.fokus.LANJUT"
        const val AKSI_SELESAI = "com.todolist.fokus.SELESAI"
        const val AKSI_HABIS = "com.todolist.fokus.HABIS"
        const val AKSI_TAMBAH_5 = "com.todolist.fokus.TAMBAH_5"
    }
}
