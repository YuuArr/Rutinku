package com.todolist

import com.google.gson.JsonParser
import com.todolist.asisten.AksiAsisten
import com.todolist.asisten.CuacaJam
import com.todolist.asisten.KlienAsisten
import com.todolist.asisten.PrakiraanCuaca
import com.todolist.asisten.Saran
import com.todolist.asisten.SumberSaran
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class KlienAsistenTest {
    private val sekarang: Calendar = Calendar.getInstance().apply { clear(); set(2026, 11, 7, 6, 5) }

    private fun semua() = listOf(
        KelompokTugas(
            1, "Pagi", mutableListOf(ItemKegiatan(1, "Olahraga", "07:00"), ItemKegiatan(2, "Baca buku", "")),
            hariPengulangan = mutableListOf(Calendar.MONDAY, Calendar.THURSDAY)
        ),
        KelompokTugas(2, "Ulang tahun", mutableListOf(ItemKegiatan(1, "Beli kue", "10:00")), jenisJadwal = JenisJadwal.TANGGAL, tanggal = "2026-12-20")
    )

    @Test
    fun bodyPerintah_isiLengkap() {
        val o = JsonParser.parseString(KlienAsisten.bodyPerintah("id-uji", "geser olahraga ke sore", semua(), sekarang)).asJsonObject
        assertEquals("id-uji", o["idInstalasi"].asString)
        assertEquals("geser olahraga ke sore", o["teks"].asString)
        assertEquals("2026-12-07", o["hariIni"].asString)
        val keg = o.getAsJsonArray("kegiatan")
        assertEquals(3, keg.size())
        val pertama = keg[0].asJsonObject
        assertEquals(1, pertama["k"].asInt)
        assertEquals(1, pertama["i"].asInt)
        assertEquals("Olahraga", pertama["nama"].asString)
        assertEquals("07:00", pertama["jam"].asString)
        assertEquals("Sen,Kam", pertama["hari"].asString)
        assertEquals("Pagi", pertama["rutinitas"].asString)
        assertEquals("2026-12-20", keg[2].asJsonObject["hari"].asString)
    }

    @Test
    fun keAksi_valid() {
        assertEquals(
            AksiAsisten.UbahJam(1, 1, "2026-12-07", "16:00"),
            KlienAsisten.keAksi("""{"aksi":{"jenis":"UBAH_JAM","k":1,"i":1,"tanggal":"2026-12-07","jamBaru":"16:00"}}""", semua())
        )
        assertEquals(
            AksiAsisten.PindahHari(1, 1, "2026-12-07", "2026-12-10"),
            KlienAsisten.keAksi("""{"aksi":{"jenis":"PINDAH_HARI","k":1,"i":1,"tanggal":"2026-12-07","tanggalBaru":"2026-12-10"}}""", semua())
        )
        assertEquals(AksiAsisten.Tandai(2, 1), KlienAsisten.keAksi("""{"aksi":{"jenis":"TANDAI","k":2,"i":1}}""", semua()))
        assertEquals(AksiAsisten.Hapus(1, 2), KlienAsisten.keAksi("""{"aksi":{"jenis":"HAPUS","k":1,"i":2}}""", semua()))
    }

    @Test
    fun keAksi_tidakValid_null() {
        assertNull(KlienAsisten.keAksi("""{"aksi":null}""", semua()))
        assertNull(KlienAsisten.keAksi("""{"aksi":{"jenis":"TANDAI","k":9,"i":1}}""", semua()))
        assertNull(KlienAsisten.keAksi("""{"aksi":{"jenis":"UBAH_JAM","k":1,"i":1,"tanggal":"2026-12-07","jamBaru":"25:00"}}""", semua()))
        assertNull(KlienAsisten.keAksi("""{"aksi":{"jenis":"PINDAH_HARI","k":1,"i":1,"tanggal":"2026-12-07","tanggalBaru":"besok"}}""", semua()))
        assertNull(KlienAsisten.keAksi("""{"aksi":{"jenis":"LEDAK","k":1,"i":1}}""", semua()))
        assertNull(KlienAsisten.keAksi("bukan json", semua()))
    }

    @Test
    fun bodySaran_danKeSaran() {
        val lini = semua()[0].let { k -> k.daftarKegiatan.map { DataTugas.KegiatanTerjadwal(k, it) } }
        val cuaca = PrakiraanCuaca("2026-12-07", listOf(CuacaJam(7, 24.4, 80)))
        val kandidat = listOf(
            Saran("hujan:1:1:2026-12-07", SumberSaran.ATURAN, "Hujan", AksiAsisten.UbahJam(1, 1, "2026-12-07", "09:00"), "Geser ke 09:00")
        )
        val o = JsonParser.parseString(KlienAsisten.bodySaran("id-uji", lini, cuaca, kandidat, sekarang)).asJsonObject
        assertEquals("06:05", o["jamSekarang"].asString)
        assertEquals(80, o.getAsJsonArray("cuaca")[0].asJsonObject["hujan"].asInt)
        assertEquals("hujan:1:1:2026-12-07", o.getAsJsonArray("kandidat")[0].asJsonObject["id"].asString)

        val hasil = KlienAsisten.keSaran(
            """{"saran":[{"id":"hujan:1:1:2026-12-07","teks":"Hujan pagi, olahraga sore saja?"},{"teks":"Bawa payung"},
               {"teks":"Tandai baca","aksi":{"jenis":"TANDAI","k":1,"i":2}}]}""",
            semua(), kandidat, sekarang
        )
        assertEquals(2, hasil.size)
        // Kandidat yang diperhalus AI tetap memakai aksi dari aturan
        assertEquals(kandidat[0].aksi, hasil[0].aksi)
        assertEquals("Geser ke 09:00", hasil[0].labelAksi)
        assertEquals(SumberSaran.AI, hasil[0].sumber)
        assertNull(hasil[1].aksi)
        assertEquals(emptyList<Saran>(), KlienAsisten.keSaran("rusak", semua(), kandidat, sekarang))
    }
}
