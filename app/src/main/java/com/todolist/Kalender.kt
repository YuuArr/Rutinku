package com.todolist

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.TimeZone

/** Satu kemunculan acara kalender pada hari tertentu. */
data class AcaraKalender(
    val idAcara: Long,
    val judul: String,
    val mulai: Long,
    val selesai: Long,
    val seharian: Boolean,
    val namaKalender: String,
    val warna: Int
)

/**
 * Integrasi kalender HP (hanya membaca). Data tidak disalin ke database aplikasi; dibaca saat ditampilkan.
 * Butuh izin READ_CALENDAR yang diminta hanya ketika pengguna menyalakannya di Setelan.
 */
object Kalender {
    fun bolehBaca(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Acara pada tanggal [hari] (termasuk acara berulang) dari semua kalender yang terlihat. */
    suspend fun acaraPada(context: Context, hari: Calendar): List<AcaraKalender> = withContext(Dispatchers.IO) {
        if (!bolehBaca(context)) return@withContext emptyList()
        val awal = (hari.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val akhir = (awal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, awal.timeInMillis)
            ContentUris.appendId(it, akhir.timeInMillis)
        }.build()
        val kolom = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
            CalendarContract.Instances.DISPLAY_COLOR
        )
        val hasil = mutableListOf<AcaraKalender>()
        try {
            context.contentResolver.query(
                uri, kolom, "${CalendarContract.Instances.VISIBLE} = 1", null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val seharian = c.getInt(4) == 1
                    var mulai = c.getLong(2)
                    var selesai = c.getLong(3)
                    if (seharian) {
                        // Acara seharian disimpan dalam UTC: geser ke zona lokal
                        mulai -= TimeZone.getDefault().getOffset(mulai)
                        selesai -= TimeZone.getDefault().getOffset(selesai)
                    }
                    hasil += AcaraKalender(
                        idAcara = c.getLong(0), judul = c.getString(1).orEmpty().ifBlank { "(Tanpa judul)" },
                        mulai = mulai, selesai = selesai, seharian = seharian,
                        namaKalender = c.getString(5).orEmpty(), warna = c.getInt(6)
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        }
        hasil.filter { it.selesai > awal.timeInMillis && it.mulai < akhir.timeInMillis }
    }

    /** Intent membuka acara di aplikasi kalender. */
    fun intentBuka(acara: AcaraKalender): Intent =
        Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, acara.idAcara))
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, acara.mulai)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, acara.selesai)

    /** "HH:MM" dari milidetik. */
    fun jam(ms: Long): String {
        val c = Calendar.getInstance().apply { timeInMillis = ms }
        return "%02d:%02d".format(java.util.Locale.ROOT, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
    }

    /**
     * Acara (bukan seharian) yang waktunya bertabrakan dengan kegiatan pada tanggal [hari].
     * Kegiatan tanpa durasi dianggap berlangsung 1 menit.
     */
    fun cariBentrok(kegiatan: ItemKegiatan, acara: List<AcaraKalender>, hari: Calendar): AcaraKalender? {
        val mulai = DataTugas.hitungWaktuMulai(kegiatan, hari)?.timeInMillis ?: return null
        val selesai = mulai + kegiatan.durasiMenit.coerceAtLeast(1) * 60_000L
        return acara.firstOrNull { !it.seharian && it.mulai < selesai && mulai < it.selesai }
    }
}
