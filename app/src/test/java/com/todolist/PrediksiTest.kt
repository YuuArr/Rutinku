package com.todolist

import com.todolist.data.RekapFokus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class PrediksiTest {
    private val hariIni: Calendar = Calendar.getInstance().apply {
        clear(); set(2026, Calendar.DECEMBER, 7, 8, 0, 0) // Senin
    }

    private fun tanggalMundur(n: Int): String =
        DataTugas.kunciTanggal((hariIni.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -n) })

    /** Riwayat [hari] hari terakhir; [terlewat] menentukan apakah hari ke-n (1 = kemarin) terlewat. */
    private fun riwayat(nama: String, hari: Int, idKelompok: Int = 1, terlewat: (Int) -> Boolean) =
        (1..hari).map { n -> RiwayatKegiatan(tanggalMundur(n), idKelompok, "Pagi", 1, nama, selesai = !terlewat(n)) }

    private fun kelompok(vararg kegiatan: ItemKegiatan) =
        KelompokTugas(1, "Pagi", daftarKegiatan = kegiatan.toMutableList(), hariPengulangan = (1..7).toMutableList())

    private fun lini(k: KelompokTugas) = k.daftarKegiatan.map { DataTugas.KegiatanTerjadwal(k, it) }

    @Test
    fun modelLogistik_memisahkanDataSederhana() {
        val data = (0 until 40).map { i ->
            val x = i / 40.0
            PrediksiRisiko.Sampel("d$i", doubleArrayOf(x), terlewat = x > 0.5)
        }
        val model = PrediksiRisiko.latih(data, epoch = 2000, laju = 1.0, l2 = 0.0)
        assertTrue(model.peluang(doubleArrayOf(0.95)) > 0.5)
        assertTrue(model.peluang(doubleArrayOf(0.05)) < 0.5)
    }

    @Test
    fun fiturTidakMemakaiDataHariItu() {
        // Kemunculan ke-4 terlewat, tetapi fiturnya hanya dari 3 hari sebelumnya yang semuanya selesai
        val r = listOf(4, 3, 2, 1).map { n -> RiwayatKegiatan(tanggalMundur(n), 1, "Pagi", 1, "Lari", selesai = n != 1) }
        val data = PrediksiRisiko.bangunDataset(r, emptyMap())
        assertEquals(1, data.size)
        assertTrue(data[0].terlewat)
        assertEquals(1.0 / 5.0, data[0].fitur[0], 1e-9) // Laplace (0+1)/(3+2)
    }

    @Test
    fun kegiatanYangSeringTerlewat_berisikoTinggi() {
        val lari = ItemKegiatan(1, "Lari pagi", "05:00", durasiMenit = 30)
        val baca = ItemKegiatan(2, "Baca", "19:00", durasiMenit = 30)
        val k = kelompok(lari, baca)
        val r = riwayat("Lari pagi", 30) { it % 5 != 0 } + riwayat("Baca", 30) { it % 7 == 0 }
        val (risiko, info) = PrediksiRisiko.prediksi(r, lini(k), hariIni)
        assertTrue(info.aktif)
        assertNotNull(info.akurasiUji)
        val pLari = risiko.getValue(1 to 1).peluang
        val pBaca = risiko.getValue(1 to 2).peluang
        assertTrue("lari=$pLari baca=$pBaca", pLari > PrediksiRisiko.AMBANG_RAWAN && pBaca < PrediksiRisiko.AMBANG_RAWAN)
    }

    @Test
    fun dataSedikit_tanpaModelDanTanpaRisikoUntukKegiatanBaru() {
        val k = kelompok(ItemKegiatan(1, "Lari", "06:00"), ItemKegiatan(2, "Baru"))
        val r = riwayat("Lari", 4) { true }
        val (risiko, info) = PrediksiRisiko.prediksi(r, lini(k), hariIni)
        assertFalse(info.aktif)
        assertNull(info.akurasiUji)
        assertTrue(risiko.getValue(1 to 1).peluang > 0.5)
        assertNull(risiko[1 to 2])
    }

    @Test
    fun saran_jamTerlaluPagi() {
        val k = kelompok(ItemKegiatan(1, "Lari", "04:30", durasiMenit = 30))
        val saran = PrediksiRisiko.saran(riwayat("Lari", 10) { it % 2 == 0 }, listOf(k), emptyList())
        assertEquals(1, saran.size)
        assertTrue(saran[0], saran[0].contains("terlalu pagi"))
    }

    @Test
    fun saran_abaikanKegiatanTerhapusDanYangLancar() {
        val k = kelompok(ItemKegiatan(1, "Lari", "06:00", pengingatSebelumMenit = 10))
        val r = riwayat("Lari", 10) { false } + riwayat("Dihapus", 10) { true }
        assertTrue(PrediksiRisiko.saran(r, listOf(k), emptyList()).isEmpty())
    }

    @Test
    fun saran_fokusYangJauhDariRencana() {
        val rekap = RekapFokus("Belajar", "Sekolah", jumlahSesi = 3, rencanaMenit = 180, detikFokus = 3 * 20 * 60L)
        val saran = PrediksiRisiko.saran(emptyList(), emptyList(), listOf(rekap))
        assertEquals(1, saran.size)
        assertTrue(saran[0], saran[0].contains("Belajar") && saran[0].contains("20 mnt"))
    }
}
