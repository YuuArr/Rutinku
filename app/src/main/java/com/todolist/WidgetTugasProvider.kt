package com.todolist

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import java.util.Calendar

class WidgetTugasProvider : AppWidgetProvider() {

    companion object {
        const val AKSI_CENTANG_WIDGET = "com.todolist.AKSI_CENTANG_WIDGET"
        const val AKSI_GESER_WIDGET = "com.todolist.AKSI_GESER_WIDGET"

        // Mengambil daftar kandidat kelompok & kelompok aktif untuk widget tertentu
        fun ambilDataWidget(context: Context, appWidgetId: Int): Pair<KelompokTugas?, List<KelompokTugas>> {
            // Baca salinan sendiri; jangan ganti DataTugas.daftarKelompok yang dipakai layar aplikasi
            val semuaKelompok = DataTugas.bacaDaftarTersimpan(context)
            val prefs = context.getSharedPreferences("WidgetPrefs", Context.MODE_PRIVATE)
            val modeOtomatis = prefs.getBoolean("WIDGET_AUTO_$appWidgetId", true)

            if (modeOtomatis) {
                val hariIni = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
                // Ambil semua kelompok yang dijadwalkan hari ini atau kelompok non-jadwal yang sedang aktif
                val kandidatHariIni = semuaKelompok.filter {
                    it.hariPengulangan.contains(hariIni) || (it.hariPengulangan.isEmpty() && it.isNotifAktif)
                }.ifEmpty { semuaKelompok }

                if (kandidatHariIni.isEmpty()) return Pair(null, emptyList())

                val indeksGeser = prefs.getInt("WIDGET_INDEX_$appWidgetId", 0)
                val indeksAman = ((indeksGeser % kandidatHariIni.size) + kandidatHariIni.size) % kandidatHariIni.size
                return Pair(kandidatHariIni[indeksAman], kandidatHariIni)
            } else {
                val idTersimpan = prefs.getInt("WIDGET_KELOMPOK_$appWidgetId", -1)
                val kelompok = semuaKelompok.find { it.id == idTersimpan }
                    ?: semuaKelompok.firstOrNull()
                val listTunggal = if (kelompok != null) listOf(kelompok) else emptyList()
                return Pair(kelompok, listTunggal)
            }
        }

        fun perbaruiSatuWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val (kelompok, daftarKandidat) = ambilDataWidget(context, appWidgetId)
            val prefs = context.getSharedPreferences("WidgetPrefs", Context.MODE_PRIVATE)
            val sembunyiSelesai = prefs.getBoolean("WIDGET_HIDE_DONE_$appWidgetId", false)

            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 200)
            val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 130)
            val modeKecil = (minHeight < 125 || minWidth < 170)

            // Warna widget mengikuti pengaturan sistem HP
            val warnaKartu = if (kelompok != null) {
                DataTugas.ambilWarnaKartuWidget(context, kelompok)
            } else {
                if (DataTugas.isModeGelapSistem(context)) Color.parseColor("#10232A") else Color.parseColor("#B5C9FF")
            }

            val gelap = if (kelompok != null) {
                DataTugas.isWarnaGelapWidget(context, kelompok)
            } else {
                DataTugas.isModeGelapSistem(context)
            }
            val warnaTeks = if (gelap) Color.WHITE else Color.parseColor("#1A1A1A")
            val warnaSubTeks = if (gelap) Color.parseColor("#E0E0E0") else Color.parseColor("#333333")

            val judulTampil = kelompok?.judul ?: "Belum ada jadwal"
            val totalKeg = kelompok?.kegiatanHariIni()?.size ?: 0
            val selesaiKeg = kelompok?.kegiatanHariIni()?.count { it.selesai } ?: 0
            val kegiatanTampilCount = if (sembunyiSelesai) (totalKeg - selesaiKeg) else totalKeg
            val persenSelesai = if (totalKeg > 0) selesaiKeg * 100 / totalKeg else 0

            // Intent buka detail saat judul diklik
            val intentBuka = if (kelompok != null) {
                Intent(context, DetailKelompokActivity::class.java).apply {
                    putExtra("ID_KELOMPOK", kelompok.id)
                }
            } else {
                Intent(context, MainActivity::class.java)
            }
            val pendingBuka = PendingIntent.getActivity(
                context, appWidgetId + 3000, intentBuka,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Intent buka pengaturan titik tiga (⋮)
            val intentMenu = Intent(context, WidgetKonfigurasiActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingMenu = PendingIntent.getActivity(
                context, appWidgetId + 4000, intentMenu,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Intent geser kiri (-1) & kanan (+1)
            val intentPrev = Intent(context, WidgetTugasProvider::class.java).apply {
                action = AKSI_GESER_WIDGET
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                putExtra("ARAH", -1)
            }
            val pendingPrev = PendingIntent.getBroadcast(
                context, appWidgetId + 5000, intentPrev,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val intentNext = Intent(context, WidgetTugasProvider::class.java).apply {
                action = AKSI_GESER_WIDGET
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                putExtra("ARAH", 1)
            }
            val pendingNext = PendingIntent.getBroadcast(
                context, appWidgetId + 6000, intentNext,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val bisaGeser = daftarKandidat.size > 1
            val posisiAktif = if (kelompok != null) daftarKandidat.indexOfFirst { it.id == kelompok.id } + 1 else 1

            val views = if (modeKecil) {
                RemoteViews(context.packageName, R.layout.widget_tugas_kecil).apply {
                    setInt(R.id.bgWidgetKecil, "setColorFilter", warnaKartu)
                    setTextViewText(R.id.teksJudulWidgetKecil, judulTampil)
                    setTextViewText(R.id.teksProgresWidgetKecil, "$selesaiKeg/$totalKeg Selesai")
                    setTextColor(R.id.teksJudulWidgetKecil, warnaTeks)
                    setTextColor(R.id.teksProgresWidgetKecil, warnaSubTeks)
                    setTextColor(R.id.btnMenuWidgetKecil, warnaTeks)
                    setTextColor(R.id.btnPrevWidgetKecil, warnaTeks)
                    setTextColor(R.id.btnNextWidgetKecil, warnaTeks)

                    setViewVisibility(R.id.wadahNavigasiWidgetKecil, if (bisaGeser) View.VISIBLE else View.GONE)
                    setOnClickPendingIntent(R.id.teksJudulWidgetKecil, pendingBuka)
                    setOnClickPendingIntent(R.id.btnMenuWidgetKecil, pendingMenu)
                    setOnClickPendingIntent(R.id.btnPrevWidgetKecil, pendingPrev)
                    setOnClickPendingIntent(R.id.btnNextWidgetKecil, pendingNext)
                }
            } else {
                RemoteViews(context.packageName, R.layout.widget_tugas_besar).apply {
                    setInt(R.id.bgWidgetBesar, "setColorFilter", warnaKartu)
                    setTextViewText(R.id.teksJudulWidgetBesar, judulTampil)
                    setTextColor(R.id.teksJudulWidgetBesar, warnaTeks)
                    setTextColor(R.id.btnMenuWidgetBesar, warnaTeks)
                    setTextColor(R.id.btnPrevWidgetBesar, warnaTeks)
                    setTextColor(R.id.btnNextWidgetBesar, warnaTeks)
                    setTextColor(R.id.teksHalamanWidget, warnaSubTeks)

                    setViewVisibility(R.id.wadahNavigasiWidgetBesar, if (bisaGeser) View.VISIBLE else View.GONE)
                    if (bisaGeser) {
                        setTextViewText(R.id.teksHalamanWidget, "$posisiAktif/${daftarKandidat.size}")
                    }

                    setOnClickPendingIntent(R.id.teksJudulWidgetBesar, pendingBuka)
                    setOnClickPendingIntent(R.id.btnMenuWidgetBesar, pendingMenu)
                    setOnClickPendingIntent(R.id.btnPrevWidgetBesar, pendingPrev)
                    setOnClickPendingIntent(R.id.btnNextWidgetBesar, pendingNext)

                    if (kegiatanTampilCount <= 0) {
                        setViewVisibility(R.id.listWidgetKegiatan, View.GONE)
                        setViewVisibility(R.id.teksWidgetKosong, View.VISIBLE)
                        setTextViewText(
                            R.id.teksWidgetKosong,
                            if (totalKeg == 0) "Ketuk judul untuk menambah tugas" else "Semua tugas hari ini selesai 🎉"
                        )
                        setTextColor(R.id.teksWidgetKosong, warnaSubTeks)
                    } else {
                        setViewVisibility(R.id.listWidgetKegiatan, View.VISIBLE)
                        setViewVisibility(R.id.teksWidgetKosong, View.GONE)

                        val intentService = Intent(context, WidgetTugasService::class.java).apply {
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                            data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
                        }
                        setRemoteAdapter(R.id.listWidgetKegiatan, intentService)

                        val intentKlikItem = Intent(context, WidgetTugasProvider::class.java).apply {
                            action = AKSI_CENTANG_WIDGET
                        }
                        val flagPending = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                        } else {
                            PendingIntent.FLAG_UPDATE_CURRENT
                        }
                        val pendingTemplate = PendingIntent.getBroadcast(
                            context, appWidgetId + 7000, intentKlikItem, flagPending
                        )
                        setPendingIntentTemplate(R.id.listWidgetKegiatan, pendingTemplate)
                    }
                }
            }

            // Bilah progres hari ini (warna mengikuti teks widget di Android 12+)
            val idProgres = if (modeKecil) R.id.progresWidgetKecil else R.id.progresWidgetBesar
            views.setProgressBar(idProgres, 100, persenSelesai, false)
            views.setViewVisibility(idProgres, if (totalKeg > 0) View.VISIBLE else View.GONE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                views.setColorStateList(idProgres, "setProgressTintList", ColorStateList.valueOf(warnaTeks))
                views.setColorStateList(
                    idProgres, "setProgressBackgroundTintList",
                    ColorStateList.valueOf(ColorUtils.setAlphaComponent(warnaTeks, 0x40))
                )
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
            if (!modeKecil) {
                appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.listWidgetKegiatan)
            }
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            perbaruiSatuWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        perbaruiSatuWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            AKSI_GESER_WIDGET -> {
                val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                val arah = intent.getIntExtra("ARAH", 1)
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    val prefs = context.getSharedPreferences("WidgetPrefs", Context.MODE_PRIVATE)
                    val indeksLama = prefs.getInt("WIDGET_INDEX_$appWidgetId", 0)
                    prefs.edit().putInt("WIDGET_INDEX_$appWidgetId", indeksLama + arah).apply()

                    val manager = AppWidgetManager.getInstance(context)
                    perbaruiSatuWidget(context, manager, appWidgetId)
                }
            }
            AKSI_CENTANG_WIDGET -> {
                val idKelompok = intent.getIntExtra("ID_KELOMPOK", -1)
                val idKegiatan = intent.getIntExtra("ID_KEGIATAN", -1)

                if (idKelompok != -1 && idKegiatan != -1) {
                    DataTugas.muatData(context)
                    val kelompok = DataTugas.daftarKelompok.find { it.id == idKelompok }
                    val kegiatan = kelompok?.daftarKegiatan?.find { it.id == idKegiatan }

                    if (kelompok != null && kegiatan != null) {
                        kegiatan.selesai = !kegiatan.selesai
                        if (kegiatan.selesai) kegiatan.tidakSelesai = false

                        DataTugas.simpanData(context)
                        // Notifikasi otomatis disembunyikan bila semua kegiatan sudah beres
                        DataTugas.tampilkanNotifikasiKelompok(context, kelompok.id)

                        val intentUpdateDetail = Intent("com.todolist.UPDATE_DETAIL").apply {
                            putExtra("ID_KELOMPOK", idKelompok)
                            setPackage(context.packageName)
                        }
                        context.sendBroadcast(intentUpdateDetail)
                    }
                }
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val editor = context.getSharedPreferences("WidgetPrefs", Context.MODE_PRIVATE).edit()
        for (id in appWidgetIds) {
            editor.remove("WIDGET_KELOMPOK_$id")
            editor.remove("WIDGET_AUTO_$id")
            editor.remove("WIDGET_INDEX_$id")
            editor.remove("WIDGET_HIDE_DONE_$id")
        }
        editor.apply()
    }
}