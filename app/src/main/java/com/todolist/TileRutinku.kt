package com.todolist

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.todolist.data.RepoRutinitas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/** Ubin Pengaturan Cepat: menampilkan progres hari ini, ketuk untuk membuka aplikasi. */
class TileRutinku : TileService() {
    private var pekerjaan: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        pekerjaan?.cancel()
        pekerjaan = cakupanAplikasi.launch {
            val ringkasan = DataTugas.hitungRingkasanHariIni(
                RepoRutinitas.ambil(this@TileRutinku).semua(), Calendar.getInstance(),
                DatabaseRutinku.ambil(this@TileRutinku).penggantiDao().semua()
            )
            withContext(Dispatchers.Main) { tampilkan(ringkasan) }
        }
    }

    override fun onStopListening() {
        pekerjaan?.cancel()
        super.onStopListening()
    }

    // Versi Intent hanya dipakai di bawah Android 14, tempat versi PendingIntent belum ada
    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun tampilkan(ringkasan: RingkasanHariIni) {
        val tile = qsTile ?: return
        tile.label = "Rutinku"
        tile.subtitle = when {
            ringkasan.total == 0 -> "Tidak ada kegiatan"
            ringkasan.selesai == ringkasan.total -> "Semua selesai"
            else -> "${ringkasan.selesai}/${ringkasan.total} selesai"
        }
        // Menyala selama masih ada kegiatan yang belum selesai hari ini
        tile.state = if (ringkasan.total > ringkasan.selesai) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    companion object {
        /** Minta sistem memanggil onStartListening lagi agar ubin terbarui. */
        fun mintaPerbarui(context: Context) {
            try {
                requestListeningState(context, ComponentName(context, TileRutinku::class.java))
            } catch (_: Exception) { }
        }
    }
}
