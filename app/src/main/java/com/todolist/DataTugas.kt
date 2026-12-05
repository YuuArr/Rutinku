package com.todolist

import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.text.Html
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.reflect.TypeToken
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

data class ItemKegiatan(
    val id: Int,
    var teks: String,
    var waktuJam: String = "",
    // Format lama (durasi dalam jam). Hanya dibaca saat migrasi ke durasiMenit, selalu 0 setelahnya.
    var durasiJam: Int = 0,
    var selesai: Boolean = false,
    var tidakSelesai: Boolean = false,
    // Batas waktu sebelum momen ini tidak dihitung "Terlewat" (kegiatan dibuat setelah jamnya lewat)
    var berlakuMulai: Long = 0L,
    // Pengingat tambahan N menit sebelum jam mulai (0 = hanya tepat waktu)
    var pengingatSebelumMenit: Int = 0,
    var durasiMenit: Int = 0,
    // Hari (Calendar.DAY_OF_WEEK) kegiatan ini berlaku; kosong = setiap hari kelompok aktif
    var hariKhusus: List<Int> = emptyList(),
    var catatan: String = ""
) {
    fun berlakuPada(hari: Int): Boolean = hariKhusus.isEmpty() || hari in hariKhusus
}

/** Kegiatan yang berlaku pada hari [kalender] (default: hari ini). */
fun KelompokTugas.kegiatanHariIni(kalender: Calendar = Calendar.getInstance()): List<ItemKegiatan> {
    val hari = kalender.get(Calendar.DAY_OF_WEEK)
    return daftarKegiatan.filter { it.berlakuPada(hari) }
}

/** Ringkasan kegiatan hari ini untuk notifikasi pagi/malam. */
data class RingkasanHariIni(
    val jumlahKelompok: Int,
    val total: Int,
    val selesai: Int,
    val berikutnya: ItemKegiatan?
)

data class KelompokTugas(
    val id: Int,
    var judul: String,
    val daftarKegiatan: MutableList<ItemKegiatan>,
    var hariPengulangan: MutableList<Int> = mutableListOf(),
    var isNotifAktif: Boolean = false,
    var tampilDiNotifikasi: Boolean = true, // Mengatur tampil/tidaknya di panel notifikasi
    var durasiHari: Int = 0,
    var waktuKadaluarsa: Long? = null,
    var indeksWarna: Int = -1,
    // true = urutan kegiatan diatur pengguna (diseret), bukan diurutkan otomatis menurut jam
    var urutanManual: Boolean = false
)

object DataTugas {
    var daftarKelompok = mutableListOf<KelompokTugas>()
    const val CHANNEL_ID_PRIORITAS = "tugas_kilat_prioritas_v2"
    const val CHANNEL_ID_PENGINGAT = "pengingat_jam_mulai"
    const val CHANNEL_ID_RINGKASAN = "ringkasan_harian"

    // Jenis alarm / aksi yang ditangani PengingatReceiver
    const val ALARM_MULAI = "MULAI"
    const val ALARM_SEBELUM = "SEBELUM"
    const val ALARM_MENJELANG = "MENJELANG"
    const val ALARM_KADALUARSA = "KADALUARSA"
    const val ALARM_TUNDA = "TUNDA"
    const val AKSI_TUNDA = "AKSI_TUNDA"
    const val AKSI_SELESAI = "AKSI_SELESAI"
    private const val AKSI_SELESAI_BERIKUTNYA = "AKSI_SELESAI_BERIKUTNYA"

    const val MENIT_TUNDA = 10
    const val MENIT_MENJELANG_BATAS = 15
    val PILIHAN_PENGINGAT_SEBELUM = intArrayOf(0, 5, 10, 15, 30)

    private val paletWarnaKartuTerang = listOf(
        "#F5D5F5", // 0: Lavender Pink
        "#B5C9FF", // 1: Biru Periwinkle
        "#FFF176", // 2: Kuning Cerah
        "#2E9E66", // 3: Hijau Zamrud
        "#F7B5E8", // 4: Merah Muda Cerah
        "#C5EFE0"  // 5: Hijau Mint
    )

    private val paletLatarGelap = listOf(
        "#1E162B", // 0: Ungu Gelap
        "#10232A", // 1: Biru Laut Gelap
        "#252612", // 2: Zaitun Gelap
        "#112620", // 3: Zamrud Gelap
        "#2B1420", // 4: Magenta Gelap
        "#292212"  // 5: Amber Gelap
    )

    private val paletGarisNeon = listOf(
        "#D500F9", // 0: Neon Purple
        "#00E5FF", // 1: Electric Cyan
        "#C6FF00", // 2: Neon Lime
        "#00E676", // 3: Neon Green
        "#FF1744", // 4: Neon Pink/Red
        "#FFEA00"  // 5: Neon Yellow
    )

    // Mode gelap di dalam aplikasi (mengikuti tombol tema aplikasi)
    fun isModeGelap(context: Context): Boolean {
        val warnaLatar = ContextCompat.getColor(context, R.color.latar_aplikasi)
        val tingkatKecerahan = ColorUtils.calculateLuminance(warnaLatar)
        return tingkatKecerahan < 0.5
    }

    // Mode gelap khusus Widget (mengikuti pengaturan sistem HP)
    fun isModeGelapSistem(context: Context): Boolean {
        val nightModeFlags = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return nightModeFlags == Configuration.UI_MODE_NIGHT_YES
    }

    fun ambilIndeksWarnaAcak(): Int {
        val warnaKartuTerakhir = daftarKelompok.lastOrNull()?.indeksWarna ?: -1
        val kandidat = (paletWarnaKartuTerang.indices).filter { it != warnaKartuTerakhir }
        return kandidat.random()
    }

    private fun ambilIndeksAman(kelompok: KelompokTugas): Int {
        return if (kelompok.indeksWarna in paletWarnaKartuTerang.indices) {
            kelompok.indeksWarna
        } else {
            abs(kelompok.id) % paletWarnaKartuTerang.size
        }
    }

    fun ambilWarnaKartu(context: Context, kelompok: KelompokTugas): Int {
        val indeks = ambilIndeksAman(kelompok)
        val kodeHex = if (isModeGelap(context)) paletLatarGelap[indeks] else paletWarnaKartuTerang[indeks]
        return Color.parseColor(kodeHex)
    }

    fun ambilWarnaKartuWidget(context: Context, kelompok: KelompokTugas): Int {
        val indeks = ambilIndeksAman(kelompok)
        val kodeHex = if (isModeGelapSistem(context)) paletLatarGelap[indeks] else paletWarnaKartuTerang[indeks]
        return Color.parseColor(kodeHex)
    }

    fun ambilWarnaNeon(kelompok: KelompokTugas): Int {
        val indeks = ambilIndeksAman(kelompok)
        return Color.parseColor(paletGarisNeon[indeks])
    }

    fun isWarnaGelap(context: Context, kelompok: KelompokTugas): Boolean {
        if (isModeGelap(context)) return true
        return ambilIndeksAman(kelompok) == 3
    }

    fun isWarnaGelapWidget(context: Context, kelompok: KelompokTugas): Boolean {
        if (isModeGelapSistem(context)) return true
        return ambilIndeksAman(kelompok) == 3
    }

    fun formatTeksKegiatan(kegiatan: ItemKegiatan): String {
        val namaBersih = kegiatan.teks.replace(Regex("^\\[.*?\\]\\s*"), "")
        if (kegiatan.waktuJam.isEmpty()) return namaBersih

        return if (kegiatan.durasiMenit > 0) {
            val jamSelesai = hitungJamSelesai(kegiatan.waktuJam, kegiatan.durasiMenit)
            "[${kegiatan.waktuJam} - $jamSelesai] $namaBersih"
        } else {
            "[${kegiatan.waktuJam}] $namaBersih"
        }
    }

    fun terapkanWarnaSistemBar(activity: Activity) {
        val warnaLatar = ContextCompat.getColor(activity, R.color.latar_aplikasi)
        val gelap = isModeGelap(activity)

        // Android 15+ selalu edge-to-edge: warna bar diabaikan sistem, latar layout yang terlihat.
        // Untuk Android 10-14 warna bar tetap diatur manual.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            @Suppress("DEPRECATION")
            activity.window.statusBarColor = warnaLatar
            @Suppress("DEPRECATION")
            activity.window.navigationBarColor = warnaLatar
        }

        val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        controller.isAppearanceLightStatusBars = !gelap
        controller.isAppearanceLightNavigationBars = !gelap
    }

    fun hitungJamSelesai(jamMulai: String, durasiMenit: Int): String {
        val parts = jamMulai.split(":")
        if (parts.size != 2) return jamMulai
        val jam = parts[0].toIntOrNull() ?: return jamMulai
        val menit = parts[1].toIntOrNull() ?: return jamMulai

        val totalAkhir = (jam * 60 + menit + durasiMenit) % (24 * 60)
        return String.format(Locale.ROOT, "%02d:%02d", totalAkhir / 60, totalAkhir % 60)
    }

    /** "45 mnt", "1 jam", "1 jam 30 mnt". */
    fun teksDurasi(menit: Int): String {
        val j = menit / 60
        val m = menit % 60
        return when {
            j == 0 -> "$m mnt"
            m == 0 -> "$j jam"
            else -> "$j jam $m mnt"
        }
    }

    val PILIHAN_DURASI_MENIT = intArrayOf(0, 15, 30, 45, 60, 90, 120, 180, 240, 300, 360)

    /** Urutan hari Senin..Minggu dengan nama pendeknya. */
    val HARI_SEPEKAN = listOf(
        Calendar.MONDAY to "Sen", Calendar.TUESDAY to "Sel", Calendar.WEDNESDAY to "Rab",
        Calendar.THURSDAY to "Kam", Calendar.FRIDAY to "Jum", Calendar.SATURDAY to "Sab",
        Calendar.SUNDAY to "Min"
    )

    /**
     * Salinan kelompok dengan ID baru: status kegiatan dikosongkan dan kelompok dalam keadaan
     * nonaktif agar tidak langsung memunculkan notifikasi/alarm.
     */
    fun duplikatKelompok(asal: KelompokTugas, idBaru: Int, indeksWarna: Int): KelompokTugas =
        asal.copy(
            id = idBaru,
            judul = "${asal.judul} (salinan)",
            daftarKegiatan = asal.daftarKegiatan.map {
                it.copy(selesai = false, tidakSelesai = false, berlakuMulai = 0L, hariKhusus = it.hariKhusus.toList())
            }.toMutableList(),
            hariPengulangan = asal.hariPengulangan.toMutableList(),
            isNotifAktif = false,
            waktuKadaluarsa = null,
            indeksWarna = indeksWarna
        )

    fun teksHariKhusus(hari: List<Int>): String =
        if (hari.isEmpty() || hari.size == 7) "Setiap hari"
        else HARI_SEPEKAN.filter { it.first in hari }.joinToString(", ") { it.second }

    fun simpanData(context: Context) {
        val prefs = context.getSharedPreferences("TugasPrefs", Context.MODE_PRIVATE)
        val jsonText = Gson().toJson(daftarKelompok)
        prefs.edit().putString("DATA_KELOMPOK", jsonText).apply()
        perbaruiSemuaWidget(context)
    }

    fun muatData(context: Context) {
        val prefs = context.getSharedPreferences("TugasPrefs", Context.MODE_PRIVATE)
        val jsonText = prefs.getString("DATA_KELOMPOK", null) ?: return
        val hasil = parseDaftarKelompok(jsonText)
        if (hasil == null) {
            // Data rusak: cadangkan teks aslinya agar tidak hilang, lalu mulai dari daftar kosong
            Log.w("DataTugas", "Data tugas tidak bisa dibaca, dicadangkan ke DATA_KELOMPOK_RUSAK")
            prefs.edit()
                .putString("DATA_KELOMPOK_RUSAK", jsonText)
                .remove("DATA_KELOMPOK")
                .apply()
            daftarKelompok = mutableListOf()
            return
        }
        daftarKelompok = hasil
        cekSemuaMasaAktif(context)
    }

    /**
     * Membaca data tersimpan TANPA mengganti [daftarKelompok].
     * Dipakai widget: kalau widget memanggil muatData(), objek yang sedang dipegang layar
     * aplikasi menjadi basi dan klik berikutnya tidak berpengaruh.
     */
    fun bacaDaftarTersimpan(context: Context): List<KelompokTugas> {
        val prefs = context.getSharedPreferences("TugasPrefs", Context.MODE_PRIVATE)
        val jsonText = prefs.getString("DATA_KELOMPOK", null) ?: return emptyList()
        return parseDaftarKelompok(jsonText).orEmpty()
    }

    /**
     * Mengubah JSON tersimpan menjadi daftar kelompok.
     * Mengembalikan null bila JSON rusak. Field yang hilang (data versi lama)
     * diisi nilai aman karena Gson bisa mengisi properti non-null Kotlin dengan null.
     */
    fun parseDaftarKelompok(jsonText: String): MutableList<KelompokTugas>? {
        val tipeData = object : TypeToken<List<KelompokTugas?>>() {}.type
        val mentah: List<KelompokTugas?>? = try {
            Gson().fromJson(jsonText, tipeData)
        } catch (_: JsonParseException) {
            return null
        }
        return mentah.orEmpty().mapNotNull { normalisasiKelompok(it) }.toMutableList()
    }

    private fun normalisasiKelompok(kelompok: KelompokTugas?): KelompokTugas? {
        if (kelompok == null) return null
        val kegiatanMentah: List<ItemKegiatan?>? = kelompok.daftarKegiatan
        val hariMentah: List<Int?>? = kelompok.hariPengulangan
        val judulMentah: String? = kelompok.judul
        val kegiatanBersih = kegiatanMentah.orEmpty().filterNotNull().map { keg ->
            val teks: String? = keg.teks
            val jam: String? = keg.waktuJam
            val hari: List<Int?>? = keg.hariKhusus
            val catatan: String? = keg.catatan
            // Migrasi data lama: durasi dalam jam -> menit
            val durasi = if (keg.durasiMenit <= 0 && keg.durasiJam > 0) keg.durasiJam * 60 else keg.durasiMenit
            keg.copy(
                teks = teks.orEmpty(), waktuJam = jam.orEmpty(),
                durasiJam = 0, durasiMenit = durasi,
                hariKhusus = hari.orEmpty().filterNotNull(), catatan = catatan.orEmpty()
            )
        }
        return kelompok.copy(
            judul = judulMentah.orEmpty(),
            daftarKegiatan = kegiatanBersih.toMutableList(),
            hariPengulangan = hariMentah.orEmpty().filterNotNull().toMutableList()
        )
    }

    fun perbaruiSemuaWidget(context: Context) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val componentName = ComponentName(context, WidgetTugasProvider::class.java)
        val ids = appWidgetManager.getAppWidgetIds(componentName)
        if (ids.isNotEmpty()) {
            val intentUpdate = Intent(context, WidgetTugasProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intentUpdate)
            appWidgetManager.notifyAppWidgetViewDataChanged(ids, R.id.listWidgetKegiatan)
        }
    }

    fun cekSemuaMasaAktif(context: Context) {
        val sekarang = Calendar.getInstance()
        val sekarangMillis = sekarang.timeInMillis
        var adaPerubahan = false
        val notificationManager = NotificationManagerCompat.from(context)

        for (kelompok in daftarKelompok) {
            if (kelompok.isNotifAktif) {
                if (kelompok.waktuKadaluarsa != null && sekarangMillis >= kelompok.waktuKadaluarsa!!) {
                    kelompok.isNotifAktif = false
                    kelompok.waktuKadaluarsa = null
                    notificationManager.cancel(kelompok.id)
                    adaPerubahan = true
                    continue
                }

                for (kegiatan in kelompok.kegiatanHariIni(sekarang)) {
                    if (!kegiatan.selesai && !kegiatan.tidakSelesai && isTerlewat(kegiatan, sekarang)) {
                        kegiatan.tidakSelesai = true
                        adaPerubahan = true
                    }
                }
            }
        }
        if (adaPerubahan) {
            simpanData(context)
        }
    }

    /** Batas waktu kegiatan pada tanggal [acuan] (jam mulai + durasi), atau null bila tanpa jam. */
    fun hitungBatasWaktu(kegiatan: ItemKegiatan, acuan: Calendar): Calendar? {
        val parts = kegiatan.waktuJam.split(":")
        if (parts.size != 2) return null
        val jam = parts[0].toIntOrNull() ?: return null
        val menit = parts[1].toIntOrNull() ?: return null
        return (acuan.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, jam)
            set(Calendar.MINUTE, menit)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MINUTE, kegiatan.durasiMenit)
        }
    }

    /** Kegiatan dianggap terlewat bila batas waktunya hari ini sudah lewat dan batas itu masih berlaku. */
    fun isTerlewat(kegiatan: ItemKegiatan, sekarang: Calendar): Boolean {
        val batas = hitungBatasWaktu(kegiatan, sekarang) ?: return false
        return sekarang.after(batas) && batas.timeInMillis > kegiatan.berlakuMulai
    }

    /**
     * Kegiatan yang batas waktunya hari ini sudah lewat saat kelompok dibuat/diaktifkan
     * tidak ditandai "Terlewat"; kegiatan itu baru berlaku mulai besok.
     * Mengembalikan daftar kegiatan yang ditunda (untuk ditampilkan ke pengguna).
     */
    fun tundaKegiatanYangSudahLewat(
        kelompok: KelompokTugas,
        sekarang: Calendar = Calendar.getInstance()
    ): List<ItemKegiatan> {
        val ditunda = mutableListOf<ItemKegiatan>()
        for (kegiatan in kelompok.kegiatanHariIni(sekarang)) {
            if (kegiatan.selesai || kegiatan.tidakSelesai) continue
            val batas = hitungBatasWaktu(kegiatan, sekarang) ?: continue
            if (batas.timeInMillis <= kegiatan.berlakuMulai) continue // sudah ditunda sebelumnya
            if (sekarang.after(batas)) {
                kegiatan.berlakuMulai = sekarang.timeInMillis
                ditunda.add(kegiatan)
            }
        }
        return ditunda
    }

    /** Menyalin status selesai/terlewat dari kegiatan lama ke kegiatan baru yang nama & jamnya sama. */
    fun salinStatusKegiatan(lama: List<ItemKegiatan>, baru: List<ItemKegiatan>) {
        // Data lama bisa menyimpan awalan "[jam] " di teks: buang agar tetap cocok
        fun kunci(k: ItemKegiatan) =
            k.teks.replace(Regex("^\\[.*?\\]\\s*"), "").trim().lowercase(Locale.ROOT) + "|" + k.waktuJam
        val petaLama = lama.associateBy { kunci(it) }
        for (keg in baru) {
            val asal = petaLama[kunci(keg)] ?: continue
            keg.selesai = asal.selesai
            keg.tidakSelesai = asal.tidakSelesai
            keg.berlakuMulai = asal.berlakuMulai
        }
    }

    fun pesanKegiatanDitunda(ditunda: List<ItemKegiatan>): String {
        val daftar = ditunda.joinToString("\n") { "• ${formatTeksKegiatan(it)}" }
        return "${ditunda.size} kegiatan sudah lewat jamnya hari ini:\n$daftar\n\n" +
            "Kegiatan tersebut tidak dihitung terlewat dan akan dimulai besok."
    }

    fun pastikanSaluranNotifikasiAda(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        // Hapus saluran lama jika masih ada agar sistem memakai saluran prioritas tertinggi yang baru
        manager.deleteNotificationChannel("tugas_kilat_channel")

        val channel = NotificationChannel(
            CHANNEL_ID_PRIORITAS,
            "Tugas Prioritas Utama",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Menampilkan daftar tugas di posisi paling atas panel notifikasi"
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)

        // Saluran terpisah untuk pengingat jam mulai: muncul sebagai heads-up dengan suara & getar
        val channelPengingat = NotificationChannel(
            CHANNEL_ID_PENGINGAT,
            "Pengingat Jam Mulai",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Memberi tahu saat jam mulai sebuah kegiatan tiba"
            enableVibration(true)
        }
        manager.createNotificationChannel(channelPengingat)

        // Ringkasan pagi & malam: tidak perlu heads-up
        val channelRingkasan = NotificationChannel(
            CHANNEL_ID_RINGKASAN,
            "Ringkasan Harian",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Ringkasan rencana pagi hari dan hasil malam hari"
        }
        manager.createNotificationChannel(channelRingkasan)
    }

    private fun bolehKirimNotifikasi(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** ID notifikasi pengingat satu kegiatan: pengingat berikutnya menggantikan yang lama. */
    fun idNotifPengingat(idKelompok: Int, idKegiatan: Int): Int =
        java.util.Objects.hash("pengingat", idKelompok, idKegiatan)

    /** Request code PendingIntent per jenis alarm/aksi per kegiatan (tidak bertabrakan antar jenis). */
    private fun kodeJenis(jenis: String, idKelompok: Int, idKegiatan: Int): Int =
        java.util.Objects.hash(jenis, idKelompok, idKegiatan)

    private fun intentPengingat(context: Context, jenis: String, idKelompok: Int, idKegiatan: Int, nama: String) =
        Intent(context, PengingatReceiver::class.java).apply {
            putExtra("TIPE_ALARM", jenis)
            putExtra("ID_KELOMPOK", idKelompok)
            putExtra("ID_KEGIATAN", idKegiatan)
            putExtra("NAMA_KEGIATAN", nama)
        }

    /**
     * Notifikasi heads-up pengingat kegiatan: saat jam mulai, N menit sebelumnya,
     * atau menjelang batas waktu. Dilengkapi tombol "Tunda" dan "Selesai".
     */
    fun tampilkanPengingat(
        context: Context, kelompok: KelompokTugas, kegiatan: ItemKegiatan?, namaKegiatan: String,
        jenis: String = ALARM_MULAI
    ) {
        pastikanSaluranNotifikasiAda(context)
        if (!bolehKirimNotifikasi(context)) return

        val idKegiatan = kegiatan?.id ?: 0
        val idNotif = idNotifPengingat(kelompok.id, idKegiatan)
        val intentBuka = Intent(context, DetailKelompokActivity::class.java).apply {
            putExtra("ID_KELOMPOK", kelompok.id)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingBuka = PendingIntent.getActivity(
            context, idNotif, intentBuka,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val judul = when (jenis) {
            ALARM_SEBELUM -> "🔔 ${kegiatan?.pengingatSebelumMenit ?: 0} menit lagi: $namaKegiatan"
            ALARM_MENJELANG -> "⏳ $MENIT_MENJELANG_BATAS menit lagi berakhir: $namaKegiatan"
            else -> "⏰ Waktunya: $namaKegiatan"
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID_PENGINGAT)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(judul)
            .setContentText(kelompok.judul)
            .setContentIntent(pendingBuka)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)

        if (kegiatan != null) {
            if (jenis != ALARM_MENJELANG) {
                val pendingTunda = PendingIntent.getBroadcast(
                    context, kodeJenis(AKSI_TUNDA, kelompok.id, idKegiatan),
                    intentPengingat(context, AKSI_TUNDA, kelompok.id, idKegiatan, namaKegiatan),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(0, "Tunda $MENIT_TUNDA menit", pendingTunda)
            }
            val pendingSelesai = PendingIntent.getBroadcast(
                context, kodeJenis(AKSI_SELESAI, kelompok.id, idKegiatan),
                intentPengingat(context, AKSI_SELESAI, kelompok.id, idKegiatan, namaKegiatan),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "✓ Selesai", pendingSelesai)
        }

        try {
            NotificationManagerCompat.from(context).notify(idNotif, builder.build())
        } catch (_: SecurityException) { }
    }

    /** Pasang pengingat ulang [MENIT_TUNDA] menit dari sekarang (tombol "Tunda" di notifikasi). */
    fun tundaPengingat(context: Context, idKelompok: Int, idKegiatan: Int, nama: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(
            context, kodeJenis(ALARM_TUNDA, idKelompok, idKegiatan),
            intentPengingat(context, ALARM_MULAI, idKelompok, idKegiatan, nama),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        pasangAlarmPresisi(alarmManager, System.currentTimeMillis() + MENIT_TUNDA * 60_000L, pending)
    }

    /**
     * Ringkasan kegiatan hari ini dari kelompok yang aktif. Kegiatan yang ditunda ke besok
     * tidak dihitung. [berikutnya] = kegiatan berjam terdekat yang belum lewat & belum selesai.
     */
    fun hitungRingkasanHariIni(daftar: List<KelompokTugas>, sekarang: Calendar): RingkasanHariIni {
        val aktif = daftar.filter { it.isNotifAktif }
        val kegiatanHariIni = aktif.flatMap { k ->
            k.kegiatanHariIni(sekarang).filter { it.berlakuMulai <= sekarang.timeInMillis }
        }
        val jamSekarang = String.format(
            Locale.ROOT, "%02d:%02d", sekarang.get(Calendar.HOUR_OF_DAY), sekarang.get(Calendar.MINUTE)
        )
        val berikutnya = kegiatanHariIni
            .filter { !it.selesai && !it.tidakSelesai && it.waktuJam.isNotEmpty() && it.waktuJam >= jamSekarang }
            .minByOrNull { it.waktuJam }
        return RingkasanHariIni(
            jumlahKelompok = aktif.count { k -> k.kegiatanHariIni(sekarang).any { it.berlakuMulai <= sekarang.timeInMillis } },
            total = kegiatanHariIni.size,
            selesai = kegiatanHariIni.count { it.selesai },
            berikutnya = berikutnya
        )
    }

    /** Teks notifikasi ringkasan, atau null bila tidak ada yang perlu dilaporkan. */
    fun teksRingkasan(ringkasan: RingkasanHariIni, pagi: Boolean): Pair<String, String>? {
        if (ringkasan.total == 0) return null
        return if (pagi) {
            val sisa = ringkasan.total - ringkasan.selesai
            if (sisa == 0) return null
            val pertama = ringkasan.berikutnya?.let {
                " Berikutnya: ${it.waktuJam} ${it.teks.replace(Regex("^\\[.*?\\]\\s*"), "")}."
            } ?: ""
            "☀️ Rencana hari ini" to "$sisa kegiatan di ${ringkasan.jumlahKelompok} kelompok.$pertama"
        } else {
            val persen = ringkasan.selesai * 100 / ringkasan.total
            val sisa = ringkasan.total - ringkasan.selesai
            val ekor = if (sisa == 0) " Semua beres, mantap! 🎉" else " $sisa belum selesai."
            "🌙 Hasil hari ini" to "Selesai ${ringkasan.selesai} dari ${ringkasan.total} kegiatan ($persen%).$ekor"
        }
    }

    fun tampilkanRingkasanHarian(context: Context, pagi: Boolean) {
        pastikanSaluranNotifikasiAda(context)
        if (!bolehKirimNotifikasi(context)) return
        val (judul, isi) = teksRingkasan(
            hitungRingkasanHariIni(bacaDaftarTersimpan(context), Calendar.getInstance()), pagi
        ) ?: return

        val intentBuka = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingBuka = PendingIntent.getActivity(
            context, KODE_RINGKASAN_PAGI - 10, intentBuka,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notifikasi = NotificationCompat.Builder(context, CHANNEL_ID_RINGKASAN)
            .setSmallIcon(android.R.drawable.ic_menu_agenda)
            .setContentTitle(judul)
            .setContentText(isi)
            .setStyle(NotificationCompat.BigTextStyle().bigText(isi))
            .setContentIntent(pendingBuka)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(ID_NOTIF_RINGKASAN, notifikasi)
        } catch (_: SecurityException) { }
    }

    private const val KODE_RINGKASAN_PAGI = 99990
    private const val KODE_RINGKASAN_MALAM = 99991
    private const val ID_NOTIF_RINGKASAN = 99992
    const val JAM_RINGKASAN_PAGI = 7
    const val JAM_RINGKASAN_MALAM = 21

    /** Pasang alarm ringkasan pagi (07:00) & malam (21:00) berikutnya. Tidak perlu presisi. */
    fun jadwalkanRingkasanHarian(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for ((pagi, jam) in listOf(true to JAM_RINGKASAN_PAGI, false to JAM_RINGKASAN_MALAM)) {
            val intent = Intent(context, RingkasanReceiver::class.java).apply {
                putExtra(RingkasanReceiver.EXTRA_PAGI, pagi)
            }
            val pending = PendingIntent.getBroadcast(
                context, if (pagi) KODE_RINGKASAN_PAGI else KODE_RINGKASAN_MALAM, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val kalender = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, jam)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (!kalender.after(Calendar.getInstance())) kalender.add(Calendar.DATE, 1)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, kalender.timeInMillis, pending)
        }
    }

    fun tampilkanNotifikasiKelompok(context: Context, idKelompok: Int, idDicoret: Int = -1) {
        pastikanSaluranNotifikasiAda(context)
        cekSemuaMasaAktif(context)

        val notificationManager = NotificationManagerCompat.from(context)
        val kelompok = daftarKelompok.find { it.id == idKelompok } ?: return

        // Jika opsi tampil di notifikasi dimatikan, batalkan notifikasi tanpa mematikan status aktif kelompok
        if (!kelompok.tampilDiNotifikasi) {
            notificationManager.cancel(idKelompok)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
        }

        val kegiatanHariIni = kelompok.kegiatanHariIni()
        val kegiatanAktif = kegiatanHariIni.filter { !it.selesai && !it.tidakSelesai }

        // Semua kegiatan hari ini beres (atau kelompok nonaktif): sembunyikan notifikasi saja.
        // Kelompok tetap aktif agar di-reset lagi pada hari berikutnya.
        if (kegiatanAktif.isEmpty() || !kelompok.isNotifAktif) {
            notificationManager.cancel(idKelompok)
            return
        }

        val jumlahTersisa = kegiatanAktif.size
        val jumlahSelesai = kegiatanHariIni.count { it.selesai }
        val jumlahTidakSelesai = kegiatanHariIni.count { it.tidakSelesai }

        val tampilanRingkas = RemoteViews(context.packageName, R.layout.layout_notifikasi_ringkas)
        tampilanRingkas.setTextViewText(R.id.teksJudulRingkas, "📝 ${kelompok.judul}")
        tampilanRingkas.setTextViewText(
            R.id.teksRingkasanTugas,
            "$jumlahTersisa tersisa • $jumlahSelesai selesai • $jumlahTidakSelesai tidak selesai"
        )

        val persenSelesai = if (kegiatanHariIni.isNotEmpty()) jumlahSelesai * 100 / kegiatanHariIni.size else 0
        tampilanRingkas.setProgressBar(R.id.progresNotifRingkas, 100, persenSelesai, false)

        val tampilanPenuh = RemoteViews(context.packageName, R.layout.layout_wadah_notifikasi)
        tampilanPenuh.removeAllViews(R.id.wadahTugas)
        tampilanPenuh.setTextViewText(R.id.teksJudulWadah, "📝 ${kelompok.judul}")
        tampilanPenuh.setProgressBar(R.id.progresNotifPenuh, 100, persenSelesai, false)

        for (kegiatan in kegiatanAktif) {
            val tampilanBaris = RemoteViews(context.packageName, R.layout.layout_notifikasi_kustom)
            val teksTampil = formatTeksKegiatan(kegiatan)

            if (kegiatan.id == idDicoret) {
                tampilanBaris.setImageViewResource(R.id.ikonCheckbox, R.drawable.ic_bulat_centang)
                val teksTercoret = Html.fromHtml("<s>$teksTampil</s>", Html.FROM_HTML_MODE_LEGACY)
                tampilanBaris.setTextViewText(R.id.teksTugasNotifikasi, teksTercoret)
            } else {
                tampilanBaris.setImageViewResource(R.id.ikonCheckbox, R.drawable.ic_bulat_kosong)
                tampilanBaris.setTextViewText(R.id.teksTugasNotifikasi, teksTampil)

                val intentSelesai = Intent(context, SinyalSelesaiReceiver::class.java).apply {
                    putExtra("AKSI", "CORET")
                    putExtra("ID_KELOMPOK", idKelompok)
                    putExtra("ID_KEGIATAN", kegiatan.id)
                }
                val kodeUnikCheck = abs((idKelompok * 100) + kegiatan.id)
                val pendingIntent = PendingIntent.getBroadcast(
                    context, kodeUnikCheck, intentSelesai,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                tampilanBaris.setOnClickPendingIntent(R.id.ikonCheckbox, pendingIntent)
            }
            tampilanPenuh.addView(R.id.wadahTugas, tampilanBaris)
        }

        val intentBangkit = Intent(context, SinyalSelesaiReceiver::class.java).apply {
            putExtra("AKSI", "BANGKITKAN")
            putExtra("ID_KELOMPOK", idKelompok)
        }
        val pendingBangkit = PendingIntent.getBroadcast(
            context, idKelompok, intentBangkit,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val intentBukaDetail = Intent(context, DetailKelompokActivity::class.java).apply {
            putExtra("ID_KELOMPOK", idKelompok)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingBukaDetail = PendingIntent.getActivity(
            context, idKelompok + 10000, intentBukaDetail,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID_PRIORITAS)
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setCustomContentView(tampilanRingkas)
            .setCustomBigContentView(tampilanPenuh)
            .setContentIntent(pendingBukaDetail)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setSortKey("0000")
            .setWhen(System.currentTimeMillis())
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setDeleteIntent(pendingBangkit)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        // Tombol cepat: tandai kegiatan berikutnya (paling atas yang belum beres) sebagai selesai
        val berikutnya = kegiatanAktif.firstOrNull { it.id != idDicoret }
        if (berikutnya != null) {
            val namaBerikutnya = berikutnya.teks.replace(Regex("^\\[.*?\\]\\s*"), "")
            val pendingBerikutnya = PendingIntent.getBroadcast(
                context, kodeJenis(AKSI_SELESAI_BERIKUTNYA, idKelompok, 0),
                intentPengingat(context, AKSI_SELESAI, idKelompok, berikutnya.id, namaBerikutnya),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "✓ Selesai: ${namaBerikutnya.take(24)}", pendingBerikutnya)
        }

        try {
            notificationManager.notify(idKelompok, builder.build())
        } catch (_: SecurityException) { }
    }

    private fun pasangAlarmPresisi(alarmManager: AlarmManager, waktuMillis: Long, pendingIntent: PendingIntent) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, waktuMillis, pendingIntent)
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, waktuMillis, pendingIntent)
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, waktuMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, waktuMillis, pendingIntent)
        }
    }

    fun aturAlarmKegiatan(context: Context, idKelompok: Int, kegiatan: ItemKegiatan) {
        if (kegiatan.waktuJam.isEmpty()) return
        val parts = kegiatan.waktuJam.split(":")
        if (parts.size != 2) return
        val jam = parts[0].toIntOrNull() ?: return
        val menit = parts[1].toIntOrNull() ?: return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val kodeUnikAlarm = kodeAlarm(idKelompok, kegiatan.id)

        val intentMulai = Intent(context, PengingatReceiver::class.java).apply {
            putExtra("ID_KELOMPOK", idKelompok)
            putExtra("ID_KEGIATAN", kegiatan.id)
            putExtra("NAMA_KEGIATAN", formatTeksKegiatan(kegiatan))
            putExtra("TIPE_ALARM", "MULAI")
        }
        val pendingMulai = PendingIntent.getBroadcast(
            context, kodeUnikAlarm, intentMulai,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val kalenderMulai = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, jam)
            set(Calendar.MINUTE, menit)
            set(Calendar.SECOND, 0)
        }
        if (kalenderMulai.before(Calendar.getInstance())) {
            kalenderMulai.add(Calendar.DATE, 1)
        }
        // Kegiatan khusus hari tertentu: tidak perlu alarm di hari lain
        // (alarm dipasang ulang setiap reset harian)
        if (!kegiatan.berlakuPada(kalenderMulai.get(Calendar.DAY_OF_WEEK))) return

        pasangAlarmPresisi(alarmManager, kalenderMulai.timeInMillis, pendingMulai)

        val intentSelesai = Intent(context, PengingatReceiver::class.java).apply {
            putExtra("ID_KELOMPOK", idKelompok)
            putExtra("ID_KEGIATAN", kegiatan.id)
            putExtra("TIPE_ALARM", "KADALUARSA")
        }
        val pendingSelesai = PendingIntent.getBroadcast(
            context, kodeUnikAlarm + OFFSET_ALARM_KADALUARSA, intentSelesai,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val kalenderSelesai = (kalenderMulai.clone() as Calendar).apply {
            add(Calendar.MINUTE, kegiatan.durasiMenit.coerceAtLeast(0))
            add(Calendar.MINUTE, 1)
        }

        pasangAlarmPresisi(alarmManager, kalenderSelesai.timeInMillis, pendingSelesai)

        val sekarang = System.currentTimeMillis()
        val nama = formatTeksKegiatan(kegiatan)

        // Pengingat N menit sebelum mulai (dilewati bila waktunya sudah lewat)
        if (kegiatan.pengingatSebelumMenit > 0) {
            val waktuSebelum = kalenderMulai.timeInMillis - kegiatan.pengingatSebelumMenit * 60_000L
            if (waktuSebelum > sekarang) {
                val pending = PendingIntent.getBroadcast(
                    context, kodeJenis(ALARM_SEBELUM, idKelompok, kegiatan.id),
                    intentPengingat(context, ALARM_SEBELUM, idKelompok, kegiatan.id, nama),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                pasangAlarmPresisi(alarmManager, waktuSebelum, pending)
            }
        }

        // Peringatan menjelang batas waktu untuk kegiatan yang cukup panjang
        val durasi = kegiatan.durasiMenit
        if (durasi >= 2 * MENIT_MENJELANG_BATAS) {
            val waktuMenjelang = kalenderMulai.timeInMillis + (durasi - MENIT_MENJELANG_BATAS) * 60_000L
            if (waktuMenjelang > sekarang) {
                val pending = PendingIntent.getBroadcast(
                    context, kodeJenis(ALARM_MENJELANG, idKelompok, kegiatan.id),
                    intentPengingat(context, ALARM_MENJELANG, idKelompok, kegiatan.id, nama),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                pasangAlarmPresisi(alarmManager, waktuMenjelang, pending)
            }
        }
    }


    private const val OFFSET_ALARM_KADALUARSA = 500000

    private fun kodeAlarm(idKelompok: Int, idKegiatan: Int): Int = abs((idKelompok * 100) + idKegiatan)

    /** Membatalkan semua alarm (mulai, kadaluarsa, pengingat, tunda) milik kegiatan di kelompok ini. */
    fun batalkanAlarmKelompok(context: Context, kelompok: KelompokTugas) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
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
                val pending = PendingIntent.getBroadcast(
                    context, requestCode, Intent(context, PengingatReceiver::class.java),
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                ) ?: continue
                alarmManager.cancel(pending)
                pending.cancel()
            }
        }
    }

    const val AKSI_TENGAH_MALAM = "com.todolist.AKSI_TENGAH_MALAM"
    private const val KUNCI_TANGGAL_RESET = "TANGGAL_RESET_TERAKHIR"

    fun kunciTanggal(kalender: Calendar): String =
        String.format(
            Locale.ROOT, "%04d-%02d-%02d",
            kalender.get(Calendar.YEAR), kalender.get(Calendar.MONTH) + 1, kalender.get(Calendar.DAY_OF_MONTH)
        )

    /** Kebalikan [kunciTanggal]: "2026-12-05" -> Calendar tengah hari tanggal itu, atau null bila tidak valid. */
    fun parseKunciTanggal(teks: String): Calendar? {
        val bagian = teks.split("-").mapNotNull { it.toIntOrNull() }
        if (bagian.size != 3) return null
        return Calendar.getInstance().apply {
            clear()
            set(bagian[0], bagian[1] - 1, bagian[2], 12, 0, 0)
        }
    }

    /**
     * Reset harian kelompok berjadwal, maksimal sekali per tanggal.
     * Dipanggil dari alarm tengah malam, saat HP menyala ulang, dan saat aplikasi dibuka,
     * sehingga restart HP tidak menghapus progres, tetapi reset yang terlewat (HP mati
     * saat 00:00) tetap dijalankan.
     */
    fun jalankanResetHarianBilaPerlu(context: Context, dariAlarmTengahMalam: Boolean): List<RiwayatKegiatan> {
        val prefs = context.getSharedPreferences("TugasPrefs", Context.MODE_PRIVATE)
        val tanggalHariIni = kunciTanggal(Calendar.getInstance())
        val tanggalTerakhir = prefs.getString(KUNCI_TANGGAL_RESET, null)
        if (tanggalTerakhir == tanggalHariIni) return emptyList()
        if (tanggalTerakhir == null && !dariAlarmTengahMalam) {
            // Pertama kali setelah update: anggap hari ini sudah di-reset agar progres tidak hilang
            prefs.edit().putString(KUNCI_TANGGAL_RESET, tanggalHariIni).apply()
            return emptyList()
        }

        // Catat hasil hari terakhir SEBELUM status di-reset. Dibaca langsung dari penyimpanan
        // (bukan muatData) agar kelompok yang masa aktifnya baru habis tetap ikut tercatat.
        val snapshot = if (tanggalTerakhir != null) {
            buatSnapshotRiwayat(bacaDaftarTersimpan(context), tanggalTerakhir)
        } else emptyList()

        muatData(context)
        val hariIni = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        var adaPerubahan = false

        for (kelompok in daftarKelompok) {
            if (kelompok.hariPengulangan.contains(hariIni)) {
                // Reset status kegiatan untuk hari baru & aktifkan notifikasi
                for (keg in kelompok.daftarKegiatan) {
                    keg.selesai = false
                    keg.tidakSelesai = false
                }
                kelompok.isNotifAktif = true
                adaPerubahan = true

                tampilkanNotifikasiKelompok(context, kelompok.id)
                for (kegiatan in kelompok.daftarKegiatan) {
                    aturAlarmKegiatan(context, kelompok.id, kegiatan)
                }
            } else if (kelompok.hariPengulangan.isNotEmpty() && kelompok.isNotifAktif) {
                // Matikan kelompok terjadwal yang bukan jadwal hari ini
                kelompok.isNotifAktif = false
                batalkanAlarmKelompok(context, kelompok)
                NotificationManagerCompat.from(context).cancel(kelompok.id)
                adaPerubahan = true
            } else if (kelompok.hariPengulangan.isEmpty() && kelompok.isNotifAktif) {
                // Kelompok "masa aktif N hari" / permanen: mulai hari baru selama masih berlaku
                // (yang masa aktifnya habis sudah dinonaktifkan oleh cekSemuaMasaAktif saat muatData)
                for (keg in kelompok.daftarKegiatan) {
                    keg.selesai = false
                    keg.tidakSelesai = false
                }
                adaPerubahan = true
                tampilkanNotifikasiKelompok(context, kelompok.id)
                for (kegiatan in kelompok.daftarKegiatan) {
                    aturAlarmKegiatan(context, kelompok.id, kegiatan)
                }
            }
        }

        prefs.edit().putString(KUNCI_TANGGAL_RESET, tanggalHariIni).apply()
        if (adaPerubahan) simpanData(context)
        return snapshot
    }

    /**
     * Hasil setiap kegiatan dari kelompok yang aktif pada [tanggal].
     * Kegiatan yang ditunda ("dimulai besok") pada tanggal itu dan belum selesai tidak dihitung.
     */
    fun buatSnapshotRiwayat(daftar: List<KelompokTugas>, tanggal: String): List<RiwayatKegiatan> {
        val hasil = mutableListOf<RiwayatKegiatan>()
        val kalenderTanggal = parseKunciTanggal(tanggal)
        for (kelompok in daftar.filter { it.isNotifAktif }) {
            val kegiatanHariItu = if (kalenderTanggal != null) {
                kelompok.kegiatanHariIni(kalenderTanggal)
            } else kelompok.daftarKegiatan
            for (keg in kegiatanHariItu) {
                val ditundaHariItu = keg.berlakuMulai > 0L &&
                    kunciTanggal(Calendar.getInstance().apply { timeInMillis = keg.berlakuMulai }) == tanggal
                if (ditundaHariItu && !keg.selesai) continue
                hasil.add(
                    RiwayatKegiatan(
                        tanggal = tanggal,
                        idKelompok = kelompok.id,
                        judulKelompok = kelompok.judul,
                        idKegiatan = keg.id,
                        namaKegiatan = keg.teks.replace(Regex("^\\[.*?\\]\\s*"), ""),
                        selesai = keg.selesai
                    )
                )
            }
        }
        return hasil
    }

    /** Menampilkan ulang notifikasi & memasang ulang alarm kelompok aktif (mis. setelah HP restart). */
    fun pulihkanNotifikasiDanAlarm(context: Context) {
        muatData(context)
        for (kelompok in daftarKelompok.filter { it.isNotifAktif }) {
            tampilkanNotifikasiKelompok(context, kelompok.id)
            for (kegiatan in kelompok.daftarKegiatan) {
                if (!kegiatan.selesai && !kegiatan.tidakSelesai) {
                    aturAlarmKegiatan(context, kelompok.id, kegiatan)
                }
            }
        }
    }

    fun jadwalkanPengecekanTengahMalam(context: Context) {
        val intent = Intent(context, JadwalHarianReceiver::class.java).apply {
            action = AKSI_TENGAH_MALAM
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context, 99999, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val kalender = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 5)
            set(Calendar.MILLISECOND, 0)
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        pasangAlarmPresisi(alarmManager, kalender.timeInMillis, pendingIntent)
    }
}
