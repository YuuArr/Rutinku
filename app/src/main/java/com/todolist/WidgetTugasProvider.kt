package com.todolist

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import com.todolist.data.RepoRutinitas
import com.todolist.ui.tema.SkemaGelap
import com.todolist.ui.tema.SkemaTerang
import java.util.Calendar

/**
 * Receiver widget layar utama. Nama kelas dipertahankan agar widget yang sudah terpasang tetap jalan.
 * Pengaturan per widget tetap di SharedPreferences "WidgetPrefs" (kunci sama seperti versi lama).
 */
class WidgetTugasProvider : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WidgetRutinku()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val editor = WidgetPrefs.prefs(context).edit()
        for (id in appWidgetIds) {
            editor.remove(WidgetPrefs.kunciKelompok(id))
            editor.remove(WidgetPrefs.kunciOtomatis(id))
            editor.remove(WidgetPrefs.kunciIndeks(id))
            editor.remove(WidgetPrefs.kunciSembunyiSelesai(id))
        }
        editor.apply()
    }
}

/** Setelan per widget. */
object WidgetPrefs {
    fun prefs(context: Context) = context.getSharedPreferences("WidgetPrefs", Context.MODE_PRIVATE)
    fun kunciOtomatis(id: Int) = "WIDGET_AUTO_$id"
    fun kunciKelompok(id: Int) = "WIDGET_KELOMPOK_$id"
    fun kunciIndeks(id: Int) = "WIDGET_INDEX_$id"
    fun kunciSembunyiSelesai(id: Int) = "WIDGET_HIDE_DONE_$id"

    /**
     * Kelompok yang ditampilkan widget. Mode otomatis: kelompok berjadwal hari ini atau tanpa jadwal yang
     * aktif, digeser dengan tombol panah ([indeks]). Mode tetap: kelompok [idTetap].
     * Mengembalikan kelompok terpilih dan jumlah kandidat (untuk tombol geser).
     */
    fun pilihKelompok(
        semua: List<KelompokTugas>, otomatis: Boolean, idTetap: Int, indeks: Int, hariIni: Int
    ): Pair<KelompokTugas?, Int> {
        if (!otomatis) return (semua.find { it.id == idTetap } ?: semua.firstOrNull()) to 1
        val kandidat = semua.filter {
            // Rutinitas tanggal / setiap N hari dinyalakan reset harian pada harinya: cukup lihat sakelarnya
            if (it.hariPengulangan.isNotEmpty()) hariIni in it.hariPengulangan else it.isNotifAktif
        }.ifEmpty { semua }
        if (kandidat.isEmpty()) return null to 0
        return kandidat[indeks.mod(kandidat.size)] to kandidat.size
    }
}

class WidgetRutinku : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val aliran = RepoRutinitas.ambil(context).alirSemua()
        provideContent {
            val daftar by aliran.collectAsState(initial = null)
            val warna = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) null else ColorProviders(SkemaTerang, SkemaGelap)
            if (warna == null) GlanceTheme { IsiWidget(daftar, appWidgetId) }
            else GlanceTheme(colors = warna) { IsiWidget(daftar, appWidgetId) }
        }
    }

    companion object {
        suspend fun perbaruiSemua(context: Context) {
            try {
                WidgetRutinku().updateAll(context)
            } catch (_: Exception) { }
        }
    }
}

@Composable
private fun IsiWidget(daftar: List<KelompokTugas>?, appWidgetId: Int) {
    val context = LocalContext.current
    val prefs = WidgetPrefs.prefs(context)
    val sekarang = Calendar.getInstance()
    val otomatis = prefs.getBoolean(WidgetPrefs.kunciOtomatis(appWidgetId), true)
    val (kelompok, jumlahKandidat) = WidgetPrefs.pilihKelompok(
        daftar.orEmpty(), otomatis,
        prefs.getInt(WidgetPrefs.kunciKelompok(appWidgetId), -1),
        prefs.getInt(WidgetPrefs.kunciIndeks(appWidgetId), 0),
        sekarang.get(Calendar.DAY_OF_WEEK)
    )
    val sembunyiSelesai = prefs.getBoolean(WidgetPrefs.kunciSembunyiSelesai(appWidgetId), false)
    val ringkas = LocalSize.current.height < 120.dp

    val bukaAplikasi = actionStartActivity(
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (kelompok != null) putExtra(Notifikasi.EXTRA_ID_KELOMPOK, kelompok.id)
        }
    )

    Column(
        modifier = GlanceModifier.fillMaxSize().appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground).cornerRadius(20.dp).padding(12.dp)
    ) {
        if (daftar == null) {
            Text("Memuat…", style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant))
            return@Column
        }
        if (kelompok == null) {
            Text(
                "Belum ada rutinitas. Ketuk untuk membuat.",
                modifier = GlanceModifier.clickable(bukaAplikasi),
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp)
            )
            return@Column
        }

        val kegiatan = kelompok.kegiatanHariIni(sekarang).filter { !DataTugas.isDitunda(it, sekarang) }
        val selesai = kegiatan.count { it.selesai }

        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = GlanceModifier.defaultWeight().clickable(bukaAplikasi)) {
                Text(
                    kelompok.judul, maxLines = 1,
                    style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    if (!kelompok.isNotifAktif) "Tidak aktif hari ini" else "$selesai dari ${kegiatan.size} selesai",
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp)
                )
            }
            if (otomatis && jumlahKandidat > 1) {
                TombolGeser(R.drawable.ic_panah_kiri, "Sebelumnya", appWidgetId, -1)
                TombolGeser(R.drawable.ic_panah_kanan, "Berikutnya", appWidgetId, 1)
            }
        }
        Spacer(GlanceModifier.height(8.dp))
        LinearProgressIndicator(
            progress = if (kegiatan.isEmpty()) 0f else selesai.toFloat() / kegiatan.size,
            modifier = GlanceModifier.fillMaxWidth().height(6.dp),
            color = GlanceTheme.colors.primary,
            backgroundColor = GlanceTheme.colors.secondaryContainer
        )
        Spacer(GlanceModifier.height(6.dp))

        val tampil = if (sembunyiSelesai) kegiatan.filter { !it.selesai } else kegiatan
        if (ringkas) {
            val berikutnya = kegiatan.firstOrNull { !it.selesai && !it.tidakSelesai }
            Text(
                berikutnya?.let { "Berikutnya: ${DataTugas.formatTeksKegiatan(it)}" } ?: "Semua beres hari ini",
                maxLines = 1, modifier = GlanceModifier.clickable(bukaAplikasi),
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 13.sp)
            )
        } else if (tampil.isEmpty()) {
            Text(
                if (kegiatan.isEmpty()) "Tidak ada kegiatan hari ini" else "Semua beres hari ini",
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp)
            )
        } else {
            LazyColumn {
                items(tampil, itemId = { it.id.toLong() }) { keg ->
                    BarisKegiatan(kelompok.id, keg)
                }
            }
        }
    }
}

@Composable
private fun TombolGeser(ikon: Int, deskripsi: String, appWidgetId: Int, arah: Int) {
    Image(
        provider = ImageProvider(ikon), contentDescription = deskripsi,
        colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurfaceVariant),
        modifier = GlanceModifier.size(32.dp).padding(4.dp).clickable(
            actionRunCallback<AksiGeserWidget>(
                actionParametersOf(AksiGeserWidget.ID_WIDGET to appWidgetId, AksiGeserWidget.ARAH to arah)
            )
        )
    )
    Spacer(GlanceModifier.width(2.dp))
}

@Composable
private fun BarisKegiatan(idKelompok: Int, keg: ItemKegiatan) {
    val warnaTeks = when {
        keg.tidakSelesai -> GlanceTheme.colors.error
        keg.selesai -> GlanceTheme.colors.onSurfaceVariant
        else -> GlanceTheme.colors.onSurface
    }
    CheckBox(
        checked = keg.selesai,
        onCheckedChange = actionRunCallback<AksiCentangWidget>(
            actionParametersOf(AksiCentangWidget.ID_KELOMPOK to idKelompok, AksiCentangWidget.ID_KEGIATAN to keg.id)
        ),
        text = DataTugas.formatTeksKegiatan(keg),
        maxLines = 1,
        style = TextStyle(
            color = warnaTeks, fontSize = 13.sp,
            textDecoration = if (keg.selesai) TextDecoration.LineThrough else TextDecoration.None
        ),
        modifier = GlanceModifier.fillMaxWidth()
    )
}

/** Centang/batal centang kegiatan dari widget. */
class AksiCentangWidget : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val idKelompok = parameters[ID_KELOMPOK] ?: return
        val idKegiatan = parameters[ID_KEGIATAN] ?: return
        val kelompok = RepoRutinitas.ambil(context).satu(idKelompok) ?: return
        val keg = kelompok.daftarKegiatan.find { it.id == idKegiatan } ?: return
        AksiRutinitas.tandaiKegiatan(context, idKelompok, idKegiatan, !keg.selesai)
    }

    companion object {
        val ID_KELOMPOK = ActionParameters.Key<Int>("idKelompok")
        val ID_KEGIATAN = ActionParameters.Key<Int>("idKegiatan")
    }
}

/** Geser ke kelompok sebelumnya/berikutnya (mode otomatis). */
class AksiGeserWidget : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ID_WIDGET] ?: return
        val arah = parameters[ARAH] ?: return
        val prefs = WidgetPrefs.prefs(context)
        prefs.edit().putInt(WidgetPrefs.kunciIndeks(id), prefs.getInt(WidgetPrefs.kunciIndeks(id), 0) + arah).commit()
        WidgetRutinku().update(context, glanceId)
    }

    companion object {
        val ID_WIDGET = ActionParameters.Key<Int>("idWidget")
        val ARAH = ActionParameters.Key<Int>("arah")
    }
}
