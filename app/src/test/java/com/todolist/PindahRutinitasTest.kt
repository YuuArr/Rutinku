package com.todolist

import com.todolist.asisten.AksiAsisten
import com.todolist.asisten.Pengganti
import com.todolist.asisten.PenguraiPerintah
import com.todolist.asisten.teksPratinjau
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

/** "pindah tidur ke jumat" memindahkan kegiatan (sekali) ke rutinitas Jumat: label, warna & urutan ikut. */
class PindahRutinitasTest {
    /** Selasa 2026-12-08 08:00. */
    private val sekarang: Calendar = Calendar.getInstance().apply { clear(); set(2026, 11, 8, 8, 0) }
    private fun tgl(d: Int): Calendar = Calendar.getInstance().apply { clear(); set(2026, 11, d, 8, 0) }

    /** Dua rutinitas tanpa jadwal hari, sama-sama menyala, dinamai hari. */
    private fun kamis() = KelompokTugas(1, "Kamis", mutableListOf(ItemKegiatan(1, "Baca", "20:00"), ItemKegiatan(2, "Tidur", "21:00")), isNotifAktif = true)
    private fun jumat() = KelompokTugas(2, "Jumat", mutableListOf(ItemKegiatan(1, "Makan", "19:00"), ItemKegiatan(2, "Belajar", "22:00")), isNotifAktif = true)

    private fun keP(a: AksiAsisten.PindahHari) = Pengganti(a.idKelompok, a.idKegiatan, a.tanggalAsal, a.tanggalBaru, idKelompokTampil = a.idKelompokTujuan)

    @Test
    fun pindahKeRutinitasBernamaHari_hariIniJuga() {
        val semua = listOf(kamis(), jumat())
        val aksi = PenguraiPerintah.urai("pindah tidur ke jumat", semua, sekarang)!!.aksi as AksiAsisten.PindahHari
        assertEquals(AksiAsisten.PindahHari(1, 2, "2026-12-08", "2026-12-08", idKelompokTujuan = 2), aksi)
        assertEquals("Pindah \"Tidur\": Kamis → Jumat (hari ini)", aksi.teksPratinjau(semua, sekarang))

        val lini = DataTugas.liniWaktuHariIni(semua, sekarang, listOf(keP(aksi)))
        // Urutan ikut jam; Tidur kini berlabel Jumat, tetapi centang tetap ke kegiatan aslinya (rutinitas 1)
        assertEquals(
            listOf("Makan/Jumat", "Baca/Kamis", "Tidur/Jumat", "Belajar/Jumat"),
            lini.map { "${it.kegiatan.nama}/${it.kelompokTampil.judul}" }
        )
        assertEquals(1, lini.first { it.kegiatan.nama == "Tidur" }.kelompok.id)
        // Besok kembali ke Kamis
        assertEquals("Kamis", DataTugas.liniWaktuHariIni(semua, tgl(9), listOf(keP(aksi))).first { it.kegiatan.nama == "Tidur" }.kelompokTampil.judul)
    }

    @Test
    fun rutinitasBerjadwalHari_pindahKeHariJadwalTujuan() {
        val k = kamis().apply { hariPengulangan = mutableListOf(Calendar.THURSDAY); isNotifAktif = false }
        val j = jumat().apply { hariPengulangan = mutableListOf(Calendar.FRIDAY); isNotifAktif = false }
        val aksi = PenguraiPerintah.urai("pindah tidur ke jumat", listOf(k, j), sekarang)!!.aksi as AksiAsisten.PindahHari
        assertEquals(AksiAsisten.PindahHari(1, 2, "2026-12-10", "2026-12-11", idKelompokTujuan = 2), aksi)
        val jumatIni = DataTugas.liniWaktuHariIni(listOf(k, j.apply { isNotifAktif = true }), tgl(11), listOf(keP(aksi)))
        assertEquals(listOf("Makan/Jumat", "Tidur/Jumat", "Belajar/Jumat"), jumatIni.map { "${it.kegiatan.nama}/${it.kelompokTampil.judul}" })
    }

    @Test
    fun tanpaNamaHari_cariRutinitasBerjadwalHariItu() {
        val pagi = KelompokTugas(3, "Pagi", mutableListOf(ItemKegiatan(1, "Senam", "06:00")),
            hariPengulangan = mutableListOf(Calendar.MONDAY, Calendar.FRIDAY))
        val aksi = PenguraiPerintah.urai("pindah tidur ke jumat", listOf(kamis(), pagi), sekarang)!!.aksi as AksiAsisten.PindahHari
        assertEquals(AksiAsisten.PindahHari(1, 2, "2026-12-08", "2026-12-11", idKelompokTujuan = 3), aksi)
    }

    @Test
    fun beberapaRutinitasJumat_ditanyaYangMana() {
        val a = KelompokTugas(3, "Pagi", mutableListOf(), hariPengulangan = mutableListOf(Calendar.FRIDAY))
        val b = KelompokTugas(4, "Malam", mutableListOf(), hariPengulangan = mutableListOf(Calendar.FRIDAY))
        val hasil = PenguraiPerintah.urai("pindah tidur ke jumat", listOf(kamis(), a, b), sekarang)!!
        assertNull(hasil.aksi)
        assertEquals(listOf(3, 4), hasil.pilihan.map { (it as AksiAsisten.PindahHari).idKelompokTujuan })
    }

    @Test
    fun tanpaRutinitasTujuan_pindahTanggalSeperiBiasa() {
        val aksi = PenguraiPerintah.urai("pindah tidur ke jumat", listOf(kamis()), sekarang)!!.aksi
        assertEquals(AksiAsisten.PindahHari(1, 2, "2026-12-08", "2026-12-11"), aksi)
    }

    /** Seperti di HP pengguna: rutinitas per hari (berjadwal) yang semuanya dinyalakan manual, kegiatan tanpa jam. */
    private fun sepekan(): List<KelompokTugas> = listOf(
        Calendar.TUESDAY to "Selasa", Calendar.WEDNESDAY to "Rabu", Calendar.FRIDAY to "Jumat",
        Calendar.SATURDAY to "Sabtu", Calendar.SUNDAY to "Minggu"
    ).mapIndexed { i, (hari, nama) ->
        val keg = when (nama) {
            "Jumat" -> "Jumatan"; "Sabtu" -> "Malam mingguan"; "Minggu" -> "Libur"; else -> "Tidur"
        }
        KelompokTugas(i + 1, nama, mutableListOf(ItemKegiatan(1, keg)), hariPengulangan = mutableListOf(hari), isNotifAktif = true)
    }

    @Test
    fun rutinitasDinyalakanManual_pindahHariIni_danMasukBlokRutinitasTujuan() {
        val semua = sepekan()
        val aksi = PenguraiPerintah.urai("pindah jumatan ke minggu", semua, sekarang)!!.aksi as AksiAsisten.PindahHari
        assertEquals(AksiAsisten.PindahHari(3, 1, "2026-12-08", "2026-12-08", idKelompokTujuan = 5), aksi)
        assertEquals("Pindah \"Jumatan\": Jumat → Minggu (hari ini)", aksi.teksPratinjau(semua, sekarang))
        val lini = DataTugas.liniWaktuHariIni(semua, sekarang, listOf(keP(aksi)))
        assertEquals(
            listOf("Tidur/Selasa", "Tidur/Rabu", "Malam mingguan/Sabtu", "Libur/Minggu", "Jumatan/Minggu"),
            lini.map { "${it.kegiatan.nama}/${it.kelompokTampil.judul}" }
        )
    }
}
