package com.todolist

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import java.util.Calendar

/** Ubin Pengaturan Cepat: menampilkan progres hari ini, ketuk untuk membuka aplikasi. */
class TileRutinku : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        perbarui()
    }

    // Versi Intent hanya dipakai di bawah Android 14, tempat versi PendingIntent belum ada
    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun perbarui() {
        val tile = qsTile ?: return
        val ringkasan = DataTugas.hitungRingkasanHariIni(
            DataTugas.bacaDaftarTersimpan(this), Calendar.getInstance()
        )
        tile.label = "Rutinku"
        tile.subtitle = when {
            ringkasan.total == 0 -> "Tidak ada kegiatan"
            ringkasan.selesai == ringkasan.total -> "Semua selesai 🎉"
            else -> "${ringkasan.selesai}/${ringkasan.total} selesai"
        }
        // Menyala selama masih ada kegiatan yang belum selesai hari ini
        tile.state = if (ringkasan.total > ringkasan.selesai) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
