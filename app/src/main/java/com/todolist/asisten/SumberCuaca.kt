package com.todolist.asisten

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.google.gson.JsonParser
import com.todolist.DataTugas
import com.todolist.Setelan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar
import java.util.Locale

/**
 * Prakiraan dari Open-Meteo (tanpa kunci API). Lokasi kasar dari HP (izin ACCESS_COARSE_LOCATION)
 * atau kota yang diisi manual. Hasil disimpan 3 jam. Semua galat (offline, tanpa lokasi) → null.
 */
object SumberCuaca {
    private const val PREFS = "CacheCuaca"
    private const val KUNCI_JSON = "JSON"
    private const val KUNCI_WAKTU = "WAKTU"
    private const val KUNCI_LOKASI = "LOKASI"
    private const val UMUR_CACHE = 3 * 60 * 60 * 1000L
    private const val BATAS_WAKTU = 8_000

    /** Prakiraan untuk hari ini, atau null. [bolehUnduh] false = hanya dari cache (mis. di receiver). */
    suspend fun ambil(context: Context, bolehUnduh: Boolean = true): PrakiraanCuaca? = withContext(Dispatchers.IO) {
        try {
            val lokasi = lokasi(context) ?: return@withContext null
            val kunciLokasi = String.format(Locale.ROOT, "%.2f,%.2f", lokasi.first, lokasi.second)
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val sekarang = System.currentTimeMillis()
            val tersimpan = prefs.getString(KUNCI_JSON, null)
            val json = if (tersimpan != null && prefs.getString(KUNCI_LOKASI, null) == kunciLokasi &&
                sekarang - prefs.getLong(KUNCI_WAKTU, 0) in 0 until UMUR_CACHE
            ) {
                tersimpan
            } else if (!bolehUnduh) {
                tersimpan ?: return@withContext null
            } else {
                val url = String.format(
                    Locale.ROOT,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f" +
                        "&hourly=temperature_2m,precipitation_probability&timezone=auto&forecast_days=2",
                    lokasi.first, lokasi.second
                )
                unduh(url).also {
                    prefs.edit().putString(KUNCI_JSON, it).putLong(KUNCI_WAKTU, sekarang).putString(KUNCI_LOKASI, kunciLokasi).apply()
                }
            }
            val hariIni = DataTugas.kunciTanggal(Calendar.getInstance())
            Cuaca.urai(json, prefs.getLong(KUNCI_WAKTU, sekarang)).find { it.tanggal == hariIni }
        } catch (_: Exception) {
            null
        }
    }

    /** Kota manual didahulukan; bila kosong, lokasi terakhir yang diketahui HP (tanpa GPS). */
    private fun lokasi(context: Context): Pair<Double, Double>? {
        Setelan.koordinatManual(context)?.let { return it }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        for (penyedia in listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)) {
            val l = try { lm.getLastKnownLocation(penyedia) } catch (_: Exception) { null }
            if (l != null) return l.latitude to l.longitude
        }
        return null
    }

    /** Mencari koordinat kota lewat geocoding Open-Meteo. Mengembalikan (nama, lat, lon) atau null. */
    suspend fun cariKota(nama: String): Triple<String, Double, Double>? = withContext(Dispatchers.IO) {
        try {
            val q = URLEncoder.encode(nama.trim(), "UTF-8")
            val json = unduh("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=1&language=id&format=json")
            val hasil = JsonParser.parseString(json).asJsonObject.getAsJsonArray("results") ?: return@withContext null
            val o = hasil.firstOrNull()?.asJsonObject ?: return@withContext null
            Triple(o.get("name").asString, o.get("latitude").asDouble, o.get("longitude").asDouble)
        } catch (_: Exception) {
            null
        }
    }

    private fun unduh(url: String): String {
        val koneksi = URL(url).openConnection() as HttpURLConnection
        try {
            koneksi.connectTimeout = BATAS_WAKTU
            koneksi.readTimeout = BATAS_WAKTU
            if (koneksi.responseCode != 200) error("HTTP ${koneksi.responseCode}")
            return koneksi.inputStream.bufferedReader().use { it.readText() }
        } finally {
            koneksi.disconnect()
        }
    }
}
