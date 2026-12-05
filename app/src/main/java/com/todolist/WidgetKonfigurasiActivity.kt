package com.todolist

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.card.MaterialCardView

class WidgetKonfigurasiActivity : AppCompatActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        setContentView(R.layout.activity_widget_konfigurasi)

        DataTugas.terapkanWarnaSistemBar(this)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        DataTugas.muatData(this)
        val prefs = getSharedPreferences("WidgetPrefs", Context.MODE_PRIVATE)
        val wadah = findViewById<LinearLayout>(R.id.wadahPilihanWidget)
        val modeGelap = DataTugas.isModeGelap(this)

        val padH = (20 * resources.displayMetrics.density).toInt()
        val padV = (16 * resources.displayMetrics.density).toInt()
        val marginBawah = (12 * resources.displayMetrics.density).toInt()

        // 1. Opsi Filter: Sembunyikan Tugas yang Sudah Selesai
        val kartuFilter = MaterialCardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = marginBawah }
            radius = 22 * resources.displayMetrics.density
            cardElevation = 0f
            setCardBackgroundColor(ContextCompat.getColor(this@WidgetKonfigurasiActivity, R.color.latar_kartu))
            strokeColor = ContextCompat.getColor(this@WidgetKonfigurasiActivity, R.color.garis_tepi)
            strokeWidth = (1.5f * resources.displayMetrics.density).toInt()
        }

        val barisFilter = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(padH, padV, padH, padV)
            gravity = android.view.Gravity.CENTER_VERTICAL
        }

        val tvFilter = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            text = "Sembunyikan Tugas Selesai"
            textSize = 14f
            setTextColor(ContextCompat.getColor(this@WidgetKonfigurasiActivity, R.color.teks_utama))
            setTypeface(null, android.graphics.Typeface.BOLD)
        }

        val switchFilter = Switch(this).apply {
            isChecked = prefs.getBoolean("WIDGET_HIDE_DONE_$appWidgetId", false)
            setOnCheckedChangeListener { _, isChecked ->
                prefs.edit().putBoolean("WIDGET_HIDE_DONE_$appWidgetId", isChecked).apply()
                WidgetTugasProvider.perbaruiSatuWidget(
                    this@WidgetKonfigurasiActivity,
                    AppWidgetManager.getInstance(this@WidgetKonfigurasiActivity),
                    appWidgetId
                )
            }
        }

        barisFilter.addView(tvFilter)
        barisFilter.addView(switchFilter)
        kartuFilter.addView(barisFilter)
        wadah.addView(kartuFilter)

        // 2. Pilihan Pintar: Otomatis Sesuai Hari Ini (Bisa geser ‹ › jika > 1 kelompok)
        val kartuAuto = MaterialCardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = (20 * resources.displayMetrics.density).toInt() }
            radius = 22 * resources.displayMetrics.density
            cardElevation = 0f
            if (modeGelap) {
                setCardBackgroundColor(Color.parseColor("#10232A"))
                strokeColor = Color.parseColor("#00E5FF")
                strokeWidth = (2 * resources.displayMetrics.density).toInt()
            } else {
                setCardBackgroundColor(Color.parseColor("#1976D2"))
            }
        }

        val tvAuto = TextView(this).apply {
            text = "✨ Otomatis Sesuai Hari Ini\n(Tampilkan jadwal hari ini & bisa digeser ‹ ›)"
            textSize = 14f
            setTextColor(if (modeGelap) Color.parseColor("#00E5FF") else Color.WHITE)
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(padH, padV, padH, padV)
        }

        kartuAuto.addView(tvAuto)
        kartuAuto.setOnClickListener {
            prefs.edit()
                .putBoolean("WIDGET_AUTO_$appWidgetId", true)
                .putInt("WIDGET_INDEX_$appWidgetId", 0)
                .apply()
            selesaikanKonfigurasi()
        }
        wadah.addView(kartuAuto)

        // 3. Label & Daftar Kelompok Manual
        val tvLabelManual = TextView(this).apply {
            text = "Atau Kunci Pada Satu Kelompok:"
            textSize = 13f
            setTextColor(ContextCompat.getColor(this@WidgetKonfigurasiActivity, R.color.teks_sekunder))
            setPadding(4, 0, 0, marginBawah)
        }
        wadah.addView(tvLabelManual)

        for (kelompok in DataTugas.daftarKelompok) {
            val kartu = MaterialCardView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = marginBawah }
                radius = 22 * resources.displayMetrics.density
                cardElevation = 0f
                setCardBackgroundColor(DataTugas.ambilWarnaKartu(this@WidgetKonfigurasiActivity, kelompok))
                if (modeGelap) {
                    strokeWidth = (2 * resources.displayMetrics.density).toInt()
                    strokeColor = DataTugas.ambilWarnaNeon(kelompok)
                }
            }

            val gelap = DataTugas.isWarnaGelap(this, kelompok)
            val warnaTeks = if (gelap) Color.WHITE else Color.parseColor("#1A1A1A")

            val tvJudul = TextView(this).apply {
                text = "${kelompok.judul}  (${kelompok.daftarKegiatan.size} kegiatan)"
                textSize = 15f
                setTextColor(warnaTeks)
                setTypeface(null, android.graphics.Typeface.BOLD)
                setPadding(padH, padV, padH, padV)
            }

            kartu.addView(tvJudul)
            kartu.setOnClickListener {
                prefs.edit()
                    .putBoolean("WIDGET_AUTO_$appWidgetId", false)
                    .putInt("WIDGET_KELOMPOK_$appWidgetId", kelompok.id)
                    .apply()
                selesaikanKonfigurasi()
            }

            wadah.addView(kartu)
        }
    }

    private fun selesaikanKonfigurasi() {
        val appWidgetManager = AppWidgetManager.getInstance(this)
        WidgetTugasProvider.perbaruiSatuWidget(this, appWidgetManager, appWidgetId)

        val resultValue = Intent().apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        setResult(Activity.RESULT_OK, resultValue)
        finish()
    }
}