package com.todolist

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.text.Html
import android.widget.RemoteViews
import android.widget.RemoteViewsService

class WidgetTugasService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return WidgetTugasFactory(applicationContext, intent)
    }
}

class WidgetTugasFactory(
    private val context: Context,
    intent: Intent
) : RemoteViewsService.RemoteViewsFactory {

    private val appWidgetId = intent.getIntExtra(
        AppWidgetManager.EXTRA_APPWIDGET_ID,
        AppWidgetManager.INVALID_APPWIDGET_ID
    )
    private var daftarItem = listOf<ItemKegiatan>()
    private var idKelompokTampil = -1
    private var teksPutih = false

    override fun onCreate() {}

    override fun onDataSetChanged() {
        val (kelompok, _) = WidgetTugasProvider.ambilDataWidget(context, appWidgetId)
        val prefs = context.getSharedPreferences("WidgetPrefs", Context.MODE_PRIVATE)
        val sembunyiSelesai = prefs.getBoolean("WIDGET_HIDE_DONE_$appWidgetId", false)

        if (kelompok != null) {
            idKelompokTampil = kelompok.id
            daftarItem = if (sembunyiSelesai) {
                kelompok.daftarKegiatan.filter { !it.selesai }
            } else {
                kelompok.daftarKegiatan.toList()
            }
            teksPutih = DataTugas.isWarnaGelapWidget(context, kelompok)
        } else {
            idKelompokTampil = -1
            daftarItem = emptyList()
        }
    }

    override fun onDestroy() {}

    override fun getCount(): Int = daftarItem.size

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.item_widget_tugas)
        if (position !in daftarItem.indices) return views

        val kegiatan = daftarItem[position]
        val teksFormatted = DataTugas.formatTeksKegiatan(kegiatan)
        val warnaTeks = if (teksPutih) Color.WHITE else Color.parseColor("#1A1A1A")

        views.setTextColor(R.id.teksItemWidget, warnaTeks)

        if (kegiatan.selesai) {
            views.setImageViewResource(R.id.ikonCheckWidget, R.drawable.ic_bulat_centang)
            views.setTextViewText(
                R.id.teksItemWidget,
                Html.fromHtml("<s>$teksFormatted</s>", Html.FROM_HTML_MODE_LEGACY)
            )
        } else {
            views.setImageViewResource(R.id.ikonCheckWidget, R.drawable.ic_bulat_kosong)
            views.setTextViewText(R.id.teksItemWidget, teksFormatted)
        }

        val fillInIntent = Intent().apply {
            putExtra("ID_KELOMPOK", idKelompokTampil)
            putExtra("ID_KEGIATAN", kegiatan.id)
        }
        views.setOnClickFillInIntent(R.id.barisItemWidget, fillInIntent)

        return views
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = daftarItem.getOrNull(position)?.id?.toLong() ?: position.toLong()
    override fun hasStableIds(): Boolean = true
}