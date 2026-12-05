package com.todolist

import android.app.Application
import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.todolist.data.RepoRutinitas
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/** Application: menyambungkan perubahan data ke widget & ubin, dan menjadwalkan pemeliharaan berkala. */
class AplikasiTugas : Application() {
    override fun onCreate() {
        super.onCreate()
        RepoRutinitas.ambil(this).saatBerubah = { context ->
            cakupanAplikasi.launch { WidgetRutinku.perbaruiSemua(context) }
            TileRutinku.mintaPerbarui(context)
        }
        PekerjaPemeliharaan.jadwalkan(this)
    }
}

/**
 * Cadangan bila alarm tidak berbunyi (mis. dibatasi penghemat baterai): setiap beberapa jam
 * mengejar reset harian, menandai kegiatan terlewat, dan memasang ulang alarm harian.
 */
class PekerjaPemeliharaan(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        AksiRutinitas.pemeliharaan(applicationContext)
        return Result.success()
    }

    companion object {
        private const val NAMA = "pemeliharaan_rutinku"

        fun jadwalkan(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                NAMA, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<PekerjaPemeliharaan>(3, TimeUnit.HOURS).build()
            )
        }
    }
}
