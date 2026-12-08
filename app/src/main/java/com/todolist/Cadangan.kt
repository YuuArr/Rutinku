package com.todolist

import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.todolist.asisten.Pengganti
import com.todolist.data.SesiFokus

/** Isi file cadangan (format JSON yang bisa dibaca manusia). */
data class DataCadangan(
    val aplikasi: String = NAMA_APLIKASI,
    val versi: Int = VERSI_FORMAT,
    val tanggal: String,
    val kelompok: List<KelompokTugas>,
    val riwayat: List<RiwayatKegiatan>,
    // Sejak format versi 2; cadangan versi 1 tidak memilikinya
    val sesiFokus: List<SesiFokus> = emptyList(),
    // Sejak format versi 5: jadwal pengganti dari asisten
    val pengganti: List<Pengganti> = emptyList()
) {
    companion object {
        const val NAMA_APLIKASI = "Rutinku"
        const val VERSI_FORMAT = 5
    }
}

/** Ekspor/impor seluruh data (kelompok + riwayat) ke satu file JSON. */
object Cadangan {
    private val gson = GsonBuilder().setPrettyPrinting().create()

    fun keJson(data: DataCadangan): String = gson.toJson(data)

    /**
     * Membaca file cadangan. Mengembalikan null bila bukan file cadangan Rutinku yang valid.
     * Kelompok dinormalisasi dengan aturan yang sama seperti data tersimpan (field hilang diisi aman,
     * durasi lama dimigrasi); baris riwayat yang tidak lengkap dibuang.
     */
    fun dariJson(teks: String): DataCadangan? {
        val akar = try {
            JsonParser.parseString(teks)
        } catch (_: JsonParseException) {
            return null
        }
        if (!akar.isJsonObject) return null
        val obj = akar.asJsonObject
        if (obj.get("aplikasi")?.takeIf { it.isJsonPrimitive }?.asString != DataCadangan.NAMA_APLIKASI) return null
        val versi = obj.get("versi")?.takeIf { it.isJsonPrimitive }?.asInt ?: return null
        if (versi > DataCadangan.VERSI_FORMAT) return null

        val kelompokMentah = obj.get("kelompok")?.let { DataTugas.parseDaftarKelompok(it.toString()) } ?: return null
        // Cadangan v3 bisa berisi kegiatan bertanggal di dalam rutinitas mingguan: pindahkan ke rutinitasnya sendiri
        val kelompok = DataTugas.pisahkanKegiatanBerjadwal(kelompokMentah, java.util.Calendar.getInstance()) ?: kelompokMentah
        val riwayat = obj.get("riwayat")?.let { bacaRiwayat(it) } ?: emptyList()
        val sesiFokus = obj.get("sesiFokus")?.let { bacaSesiFokus(it) } ?: emptyList()
        val tanggal = obj.get("tanggal")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
        val pengganti = obj.get("pengganti")?.let { bacaPengganti(it) } ?: emptyList()
        return DataCadangan(tanggal = tanggal, kelompok = kelompok, riwayat = riwayat, sesiFokus = sesiFokus, pengganti = pengganti)
    }

    private fun bacaRiwayat(elemen: JsonElement): List<RiwayatKegiatan> {
        if (!elemen.isJsonArray) return emptyList()
        return elemen.asJsonArray.mapNotNull { baris ->
            try {
                val r = gson.fromJson(baris, RiwayatKegiatan::class.java) ?: return@mapNotNull null
                // Gson dapat mengisi properti non-null Kotlin dengan null
                val tanggal: String? = r.tanggal
                val judul: String? = r.judulKelompok
                val nama: String? = r.namaKegiatan
                if (tanggal == null || DataTugas.parseKunciTanggal(tanggal) == null) return@mapNotNull null
                r.copy(judulKelompok = judul.orEmpty(), namaKegiatan = nama.orEmpty())
            } catch (_: JsonParseException) {
                null
            } catch (_: IllegalStateException) {
                null
            }
        }
    }

    private fun bacaSesiFokus(elemen: JsonElement): List<SesiFokus> {
        if (!elemen.isJsonArray) return emptyList()
        return elemen.asJsonArray.mapNotNull { baris ->
            try {
                val s = gson.fromJson(baris, SesiFokus::class.java) ?: return@mapNotNull null
                val tanggal: String? = s.tanggal
                val judul: String? = s.judulKelompok
                val nama: String? = s.namaKegiatan
                if (tanggal == null || DataTugas.parseKunciTanggal(tanggal) == null) return@mapNotNull null
                // ID dibuat ulang oleh database saat dipulihkan
                s.copy(id = 0, judulKelompok = judul.orEmpty(), namaKegiatan = nama.orEmpty())
            } catch (_: JsonParseException) {
                null
            } catch (_: IllegalStateException) {
                null
            }
        }
    }

    private fun bacaPengganti(elemen: JsonElement): List<Pengganti> {
        if (!elemen.isJsonArray) return emptyList()
        return elemen.asJsonArray.mapNotNull { baris ->
            try {
                val p = gson.fromJson(baris, Pengganti::class.java) ?: return@mapNotNull null
                val asal: String? = p.tanggalAsal
                val baru: String? = p.tanggalBaru
                val jam: String? = p.jamBaru
                if (asal == null || baru == null || DataTugas.parseKunciTanggal(asal) == null ||
                    DataTugas.parseKunciTanggal(baru) == null) return@mapNotNull null
                p.copy(jamBaru = jam.orEmpty())
            } catch (_: JsonParseException) {
                null
            } catch (_: IllegalStateException) {
                null
            }
        }
    }

    /** Status kegiatan dari cadangan hari lain sudah basi: mulai bersih. */
    fun bersihkanStatusBila(kelompok: List<KelompokTugas>, tanggalCadangan: String, tanggalHariIni: String) {
        if (tanggalCadangan == tanggalHariIni) return
        for (k in kelompok) {
            for (keg in k.daftarKegiatan) {
                keg.selesai = false
                keg.tidakSelesai = false
                keg.berlakuMulai = 0L
            }
        }
    }
}
