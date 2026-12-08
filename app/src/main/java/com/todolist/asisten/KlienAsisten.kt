package com.todolist.asisten

import android.content.Context
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.todolist.BuildConfig
import com.todolist.DataTugas
import com.todolist.JenisJadwal
import com.todolist.KelompokTugas
import com.todolist.Setelan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale

/**
 * Penghubung ke Worker asisten (Gemini). Aktif hanya bila URL server diisi saat build
 * (`asisten.url` di local.properties), AI daring dinyalakan, dan pengguna sudah setuju.
 * Semua galat → null, sehingga pemanggil kembali ke aturan di HP.
 */
object KlienAsisten {
    private const val BATAS_WAKTU = 8_000
    private const val MAKS_KEGIATAN = 40
    private const val MAKS_NAMA = 60
    private val POLA_JAM = Regex("""([01]\d|2[0-3]):[0-5]\d""")
    private val POLA_TANGGAL = Regex("""\d{4}-\d{2}-\d{2}""")
    private val SINGKAT_HARI = mapOf(
        Calendar.MONDAY to "Sen", Calendar.TUESDAY to "Sel", Calendar.WEDNESDAY to "Rab", Calendar.THURSDAY to "Kam",
        Calendar.FRIDAY to "Jum", Calendar.SATURDAY to "Sab", Calendar.SUNDAY to "Min"
    )

    /** Server dikonfigurasi saat build (tanpa melihat setelan pengguna). */
    val adaServer: Boolean get() = BuildConfig.URL_ASISTEN.isNotBlank()

    fun tersedia(context: Context): Boolean =
        adaServer && Setelan.aiOnline(context) && Setelan.persetujuanAiDitanya(context)

    suspend fun perintah(context: Context, teks: String, semua: List<KelompokTugas>, sekarang: Calendar): AksiAsisten? {
        if (!tersedia(context)) return null
        val json = kirim("/perintah", bodyPerintah(Setelan.idInstalasi(context), teks, semua, sekarang)) ?: return null
        return keAksi(json, semua)
    }

    suspend fun saran(
        context: Context, lini: List<DataTugas.KegiatanTerjadwal>, semua: List<KelompokTugas>,
        cuaca: PrakiraanCuaca?, kandidat: List<Saran>, sekarang: Calendar
    ): List<Saran>? {
        if (!tersedia(context)) return null
        val json = kirim("/saran", bodySaran(Setelan.idInstalasi(context), lini, cuaca, kandidat, sekarang)) ?: return null
        return keSaran(json, semua, kandidat, sekarang)
    }

    private suspend fun kirim(jalur: String, body: String): String? = withContext(Dispatchers.IO) {
        try {
            val koneksi = URL(BuildConfig.URL_ASISTEN.trimEnd('/') + jalur).openConnection() as HttpURLConnection
            try {
                koneksi.requestMethod = "POST"
                koneksi.connectTimeout = BATAS_WAKTU
                koneksi.readTimeout = BATAS_WAKTU
                koneksi.doOutput = true
                koneksi.setRequestProperty("content-type", "application/json; charset=utf-8")
                koneksi.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                if (koneksi.responseCode != 200) null
                else koneksi.inputStream.bufferedReader().use { it.readText() }
            } finally {
                koneksi.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun jam(c: Calendar) = String.format(Locale.ROOT, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))

    private fun teksHari(k: KelompokTugas): String = when (k.jenisJadwal) {
        JenisJadwal.TANGGAL -> k.tanggal
        JenisJadwal.INTERVAL -> "tiap ${k.intervalHari} hari mulai ${k.tanggal}"
        else -> k.hariPengulangan.sortedBy { (it + 5) % 7 }.mapNotNull { SINGKAT_HARI[it] }.joinToString(",")
    }

    private fun objekKegiatan(k: KelompokTugas, i: Int, nama: String, jamKeg: String) = JsonObject().apply {
        addProperty("k", k.id)
        addProperty("i", i)
        addProperty("nama", nama.take(MAKS_NAMA))
        addProperty("jam", jamKeg)
        addProperty("hari", teksHari(k).take(MAKS_NAMA))
        addProperty("rutinitas", k.judul.take(MAKS_NAMA))
    }

    fun bodyPerintah(idInstalasi: String, teks: String, semua: List<KelompokTugas>, sekarang: Calendar): String {
        val kegiatan = JsonArray()
        semua.flatMap { k -> k.daftarKegiatan.map { k to it } }.take(MAKS_KEGIATAN)
            .forEach { (k, g) -> kegiatan.add(objekKegiatan(k, g.id, g.nama, g.waktuJam)) }
        return JsonObject().apply {
            addProperty("idInstalasi", idInstalasi)
            addProperty("teks", teks.trim().take(160))
            addProperty("hariIni", DataTugas.kunciTanggal(sekarang))
            add("kegiatan", kegiatan)
        }.toString()
    }

    fun bodySaran(
        idInstalasi: String, lini: List<DataTugas.KegiatanTerjadwal>, cuaca: PrakiraanCuaca?,
        kandidat: List<Saran>, sekarang: Calendar
    ): String {
        val kegiatan = JsonArray()
        lini.take(MAKS_KEGIATAN).forEach { t -> kegiatan.add(objekKegiatan(t.kelompok, t.kegiatan.id, t.kegiatan.nama, t.kegiatan.waktuJam)) }
        val jamCuaca = JsonArray()
        cuaca?.perJam?.filter { it.jam >= sekarang.get(Calendar.HOUR_OF_DAY) }?.forEach { c ->
            jamCuaca.add(JsonObject().apply {
                addProperty("jam", c.jam)
                addProperty("suhu", c.suhu)
                addProperty("hujan", c.peluangHujan)
            })
        }
        val daftarKandidat = JsonArray()
        kandidat.take(5).forEach { s ->
            daftarKandidat.add(JsonObject().apply {
                addProperty("id", s.id)
                addProperty("teks", s.teks.take(160))
            })
        }
        return JsonObject().apply {
            addProperty("idInstalasi", idInstalasi)
            addProperty("hariIni", DataTugas.kunciTanggal(sekarang))
            addProperty("jamSekarang", jam(sekarang))
            add("cuaca", jamCuaca)
            add("kegiatan", kegiatan)
            add("kandidat", daftarKandidat)
        }.toString()
    }

    /** `{"aksi": {...}}` → aksi yang menunjuk kegiatan yang ada, dengan jam/tanggal valid; selain itu null. */
    fun keAksi(json: String, semua: List<KelompokTugas>): AksiAsisten? = try {
        val o = JsonParser.parseString(json).asJsonObject["aksi"]
        if (o == null || !o.isJsonObject) null else aksiDari(o.asJsonObject, semua)
    } catch (_: Exception) {
        null
    }

    private fun aksiDari(o: JsonObject, semua: List<KelompokTugas>): AksiAsisten? {
        val k = o["k"]?.asInt ?: return null
        val i = o["i"]?.asInt ?: return null
        if (semua.none { g -> g.id == k && g.daftarKegiatan.any { it.id == i } }) return null
        fun teks(kunci: String) = o[kunci]?.takeIf { it.isJsonPrimitive }?.asString
        fun tanggal(kunci: String) = teks(kunci)?.takeIf { POLA_TANGGAL.matches(it) && DataTugas.parseKunciTanggal(it) != null }
        return when (teks("jenis")) {
            "PINDAH_HARI" -> {
                val asal = tanggal("tanggal") ?: return null
                val baru = tanggal("tanggalBaru") ?: return null
                if (asal == baru) null else AksiAsisten.PindahHari(k, i, asal, baru)
            }
            "UBAH_JAM" -> {
                val tgl = tanggal("tanggal") ?: return null
                val jamBaru = teks("jamBaru")?.takeIf { POLA_JAM.matches(it) } ?: return null
                AksiAsisten.UbahJam(k, i, tgl, jamBaru)
            }
            "TANDAI" -> AksiAsisten.Tandai(k, i)
            "HAPUS" -> AksiAsisten.Hapus(k, i)
            else -> null
        }
    }

    /** Label tombol saran untuk [aksi]. */
    fun labelAksi(aksi: AksiAsisten, sekarang: Calendar): String = when (aksi) {
        is AksiAsisten.UbahJam -> "Geser ke ${aksi.jamBaru}"
        is AksiAsisten.PindahHari -> {
            val besok = DataTugas.kunciTanggal((sekarang.clone() as Calendar).apply { add(Calendar.DATE, 1) })
            if (aksi.tanggalBaru == besok) "Pindah ke besok" else "Pindah ke ${namaHari(aksi.tanggalBaru)}"
        }
        is AksiAsisten.Tandai -> "Tandai selesai"
        is AksiAsisten.Hapus -> "Hapus"
    }

    /**
     * `{"saran": [...]}` → maks 2 saran AI. Saran yang menyebut id kandidat memakai aksi kandidat itu
     * (aksi dari aturan lebih bisa dipercaya); aksi lain divalidasi seperti [keAksi]. Rusak → kosong.
     */
    fun keSaran(json: String, semua: List<KelompokTugas>, kandidat: List<Saran>, sekarang: Calendar): List<Saran> = try {
        val tanggal = DataTugas.kunciTanggal(sekarang)
        val daftar = JsonParser.parseString(json).asJsonObject.getAsJsonArray("saran") ?: JsonArray()
        daftar.mapNotNull { el ->
            val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val teks = o["teks"]?.takeIf { it.isJsonPrimitive }?.asString?.trim()?.take(160)
            if (teks.isNullOrEmpty()) return@mapNotNull null
            val asal = o["id"]?.takeIf { it.isJsonPrimitive }?.asString?.let { id -> kandidat.find { it.id == id } }
            val aksi = asal?.aksi ?: o["aksi"]?.takeIf { it.isJsonObject }?.let { aksiDari(it.asJsonObject, semua) }
            Saran(
                asal?.id ?: "ai:${teks.hashCode()}:$tanggal", SumberSaran.AI, teks, aksi,
                aksi?.let { labelAksi(it, sekarang) }.orEmpty()
            )
        }.take(2)
    } catch (_: Exception) {
        emptyList()
    }
}
