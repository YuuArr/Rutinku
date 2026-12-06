package com.todolist

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.todolist.ui.kaca.LatarBercahaya
import com.todolist.ui.warnaBilahKaca
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.todolist.data.RepoRutinitas
import com.todolist.ui.TitikWarna
import com.todolist.ui.tema.TemaRutinku
import com.todolist.ui.tema.warnaAksen
import kotlinx.coroutines.launch

/** Pemilih kelompok saat widget dipasang / dikonfigurasi ulang. */
class WidgetKonfigurasiActivity : ComponentActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        appWidgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val prefs = WidgetPrefs.prefs(this)
        val aliran = RepoRutinitas.ambil(this).alirSemua()

        setContent {
            val tema by Setelan.tema(this).collectAsStateWithLifecycle()
            val daftar by aliran.collectAsStateWithLifecycle(initialValue = emptyList())
            var sembunyiSelesai by remember {
                mutableStateOf(prefs.getBoolean(WidgetPrefs.kunciSembunyiSelesai(appWidgetId), false))
            }
            TemaRutinku(tema) {
                LatarBercahaya {
                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = { TopAppBar(title = { Text("Atur widget", fontWeight = FontWeight.Bold) }, colors = warnaBilahKaca()) }
                ) { padding ->
                    LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding()), modifier = Modifier.fillMaxSize()) {
                        item {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = { Text("Sembunyikan kegiatan selesai") },
                                trailingContent = {
                                    Switch(checked = sembunyiSelesai, onCheckedChange = {
                                        sembunyiSelesai = it
                                        prefs.edit().putBoolean(WidgetPrefs.kunciSembunyiSelesai(appWidgetId), it).apply()
                                    })
                                }
                            )
                            HorizontalDivider()
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = { Text("Otomatis sesuai hari ini") },
                                supportingContent = { Text("Tampilkan rutinitas hari ini; geser dengan tombol panah") },
                                leadingContent = { Icon(Icons.Outlined.AutoAwesome, null, tint = MaterialTheme.colorScheme.secondary) },
                                modifier = Modifier.clickable {
                                    prefs.edit()
                                        .putBoolean(WidgetPrefs.kunciOtomatis(appWidgetId), true)
                                        .putInt(WidgetPrefs.kunciIndeks(appWidgetId), 0)
                                        .apply()
                                    selesai()
                                }
                            )
                            Text(
                                "Atau tampilkan satu rutinitas:", style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp)
                            )
                        }
                        items(daftar, key = { it.id }) { k ->
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = { Text(k.judul) },
                                supportingContent = { Text("${DataTugas.teksJadwalKelompok(k)} · ${k.daftarKegiatan.size} kegiatan") },
                                leadingContent = { TitikWarna(warnaAksen(k.indeksWarna), 14) },
                                modifier = Modifier.clickable {
                                    prefs.edit()
                                        .putBoolean(WidgetPrefs.kunciOtomatis(appWidgetId), false)
                                        .putInt(WidgetPrefs.kunciKelompok(appWidgetId), k.id)
                                        .apply()
                                    selesai()
                                }
                            )
                        }
                    }
                }
                }
            }
        }
    }

    private fun selesai() {
        lifecycleScope.launch {
            try {
                val glanceId = GlanceAppWidgetManager(this@WidgetKonfigurasiActivity).getGlanceIdBy(appWidgetId)
                WidgetRutinku().update(this@WidgetKonfigurasiActivity, glanceId)
            } catch (_: IllegalArgumentException) { }
            setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
            finish()
        }
    }
}
