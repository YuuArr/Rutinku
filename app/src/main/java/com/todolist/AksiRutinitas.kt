package com.todolist

import android.content.Context
import com.todolist.asisten.AksiAsisten
import com.todolist.asisten.Pengganti
import com.todolist.data.RepoRutinitas
import java.util.Calendar

/**
 * Aksi tingkat aplikasi: mengubah data lewat [RepoRutinitas] lalu menyelaraskan efek sampingnya
 * (alarm, notifikasi, riwayat). Dipakai oleh layar, receiver, ubin, dan widget agar perilakunya sama.
 */
object AksiRutinitas {
    private const val PREFS = "TugasPrefs"
    private const val KUNCI_TANGGAL_RESET = "TANGGAL_RESET_TERAKHIR"

    private fun repo(context: Context) = RepoRutinitas.ambil(context)
    private fun daoPengganti(context: Context) = DatabaseRutinku.ambil(context).penggantiDao()

    /**
     * Menyamakan alarm & notifikasi satu kelompok dengan statusnya. Kegiatan yang hari ini dipindah
     * tidak memakai alarm jadwal aslinya; kegiatan pindahan hari ini dipasang dengan jam barunya.
     */
    suspend fun selaraskan(context: Context, kelompok: KelompokTugas) {
        val pengganti = daoPengganti(context).semua()
        val sekarang = Calendar.getInstance()
        Penjadwal.batalkanAlarmKelompok(context, kelompok)
        if (kelompok.isNotifAktif) Penjadwal.aturAlarmKelompok(context, kelompok, DataTugas.lewatiAlarm(kelompok, pengganti, sekarang))
        for ((id, keg) in DataTugas.alarmPengganti(listOf(kelompok), pengganti, sekarang)) {
            Penjadwal.aturAlarmKegiatan(context, id, keg, hanyaHariIni = true)
        }
        Notifikasi.tampilkanKelompok(context, kelompok)
    }

    /** Hal yang bisa dibatalkan setelah perintah asisten dijalankan. */
    sealed interface Urungan {
        /** Pengganti baru dihapus; [lama] = pengganti sebelumnya untuk kunci yang sama (bila ada). */
        data class HapusPengganti(val baru: Pengganti, val lama: Pengganti?) : Urungan
        data class TandaiBatal(val idKelompok: Int, val idKegiatan: Int) : Urungan
        data class KembalikanKelompok(val salinan: KelompokTugas) : Urungan
    }

    /** Menjalankan perintah asisten. Mengembalikan cara mengurungkannya, atau null bila target tidak ada. */
    suspend fun jalankan(context: Context, aksi: AksiAsisten): Urungan? {
        val kelompok = repo(context).satu(aksi.idKelompok) ?: return null
        if (kelompok.daftarKegiatan.none { it.id == aksi.idKegiatan }) return null
        return when (aksi) {
            is AksiAsisten.PindahHari -> simpanPengganti(context, kelompok, Pengganti(aksi.idKelompok, aksi.idKegiatan, aksi.tanggalAsal, aksi.tanggalBaru, idKelompokTampil = aksi.idKelompokTujuan))
            is AksiAsisten.UbahJam -> simpanPengganti(context, kelompok, Pengganti(aksi.idKelompok, aksi.idKegiatan, aksi.tanggal, aksi.tanggal, aksi.jamBaru))
            is AksiAsisten.Tandai -> {
                tandaiKegiatan(context, aksi.idKelompok, aksi.idKegiatan, true) ?: return null
                Urungan.TandaiBatal(aksi.idKelompok, aksi.idKegiatan)
            }
            is AksiAsisten.Hapus -> {
                val salinan = kelompok.copy(daftarKegiatan = kelompok.daftarKegiatan.map { it.copy() }.toMutableList())
                Penjadwal.batalkanAlarmKelompok(context, kelompok)
                Notifikasi.batalkan(context, Notifikasi.idNotifPengingat(aksi.idKelompok, aksi.idKegiatan))
                val baru = repo(context).ubah(aksi.idKelompok) { k -> k.daftarKegiatan.removeAll { it.id == aksi.idKegiatan } } ?: return null
                selaraskan(context, baru)
                Urungan.KembalikanKelompok(salinan)
            }
        }
    }

    private suspend fun simpanPengganti(context: Context, kelompok: KelompokTugas, p: Pengganti): Urungan {
        val dao = daoPengganti(context)
        val lama = dao.semua().find { it.idKelompok == p.idKelompok && it.idKegiatan == p.idKegiatan && it.tanggalAsal == p.tanggalAsal }
        dao.simpan(p)
        // Kegiatan yang sudah terlewat lalu dipindah: hapus tanda terlewat (urungkan → segarkanStatus menandai lagi)
        val terbaru = repo(context).ubah(kelompok.id) { DataTugas.siapkanPengganti(it, p, Calendar.getInstance()) } ?: kelompok
        selaraskan(context, terbaru)
        return Urungan.HapusPengganti(p, lama)
    }

    suspend fun urungkan(context: Context, u: Urungan) {
        when (u) {
            is Urungan.HapusPengganti -> {
                val dao = daoPengganti(context)
                dao.hapus(u.baru.idKelompok, u.baru.idKegiatan, u.baru.tanggalAsal)
                u.lama?.let { dao.simpan(it) }
                segarkanStatus(context)
                repo(context).satu(u.baru.idKelompok)?.let { selaraskan(context, it) }
            }
            is Urungan.TandaiBatal -> tandaiKegiatan(context, u.idKelompok, u.idKegiatan, false)
            is Urungan.KembalikanKelompok -> {
                repo(context).simpan(u.salinan)
                selaraskan(context, u.salinan)
            }
        }
    }

    /** Kelompok yang masa aktifnya habis dinonaktifkan; kegiatan yang jamnya lewat ditandai terlewat. */
    suspend fun segarkanStatus(context: Context): List<KelompokTugas> {
        val pengganti = daoPengganti(context).semua()
        val (daftar, berubah) = repo(context).ubahSemua {
            DataTugas.terapkanMasaAktifDanTerlewat(it, Calendar.getInstance(), pengganti)
        }
        daftar.filter { it.id in berubah }.forEach { Notifikasi.tampilkanKelompok(context, it) }
        return daftar
    }

    /**
     * Reset harian, maksimal sekali per tanggal. Dipanggil dari alarm tengah malam, saat HP menyala
     * ulang, dan saat aplikasi dibuka: restart HP tidak menghapus progres, tetapi reset yang
     * terlewat (HP mati saat 00:00) tetap dijalankan. Hasil hari terakhir dicatat ke riwayat dulu.
     */
    suspend fun jalankanResetHarianBilaPerlu(context: Context, dariAlarmTengahMalam: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val sekarang = Calendar.getInstance()
        val tanggalHariIni = DataTugas.kunciTanggal(sekarang)
        val tanggalTerakhir = prefs.getString(KUNCI_TANGGAL_RESET, null)
        if (tanggalTerakhir == tanggalHariIni) return
        if (tanggalTerakhir == null && !dariAlarmTengahMalam) {
            // Pertama kali setelah update: anggap hari ini sudah di-reset agar progres tidak hilang
            prefs.edit().putString(KUNCI_TANGGAL_RESET, tanggalHariIni).apply()
            return
        }

        // Catat hasil hari terakhir SEBELUM status di-reset (termasuk kelompok yang masa aktifnya baru habis)
        if (tanggalTerakhir != null) {
            val snapshot = DataTugas.buatSnapshotRiwayat(repo(context).semua(), tanggalTerakhir, daoPengganti(context).semua())
            if (snapshot.isNotEmpty()) DatabaseRutinku.ambil(context).riwayatDao().simpanSemua(snapshot)
        }

        val pengganti = daoPengganti(context).semua()
        val (daftar, berubah) = repo(context).ubahSemua { semua ->
            DataTugas.terapkanMasaAktifDanTerlewat(semua, sekarang, pengganti) +
                DataTugas.mulaiHariBaru(semua, sekarang)
        }
        prefs.edit().putString(KUNCI_TANGGAL_RESET, tanggalHariIni).apply()
        // Pengganti kedaluwarsa / yatim dibuang; kelompok dengan pengganti hari ini ikut diselaraskan
        val bersih = DataTugas.bersihkanPengganti(daftar, pengganti, sekarang)
        if (bersih.size != pengganti.size) {
            daoPengganti(context).hapusSemua()
            daoPengganti(context).simpanSemua(bersih)
        }
        val adaPindahan = bersih.filter { it.tanggalBaru == tanggalHariIni || it.tanggalAsal == tanggalHariIni }.map { it.idKelompok }
        daftar.filter { it.id in berubah || it.id in adaPindahan }.forEach { selaraskan(context, it) }
    }

    /** Menampilkan ulang notifikasi & memasang ulang alarm kelompok aktif (mis. setelah HP restart). */
    suspend fun pulihkan(context: Context) {
        val pengganti = daoPengganti(context).semua()
        val sekarang = Calendar.getInstance()
        val semua = repo(context).semua()
        for (kelompok in semua.filter { it.isNotifAktif }) {
            Notifikasi.tampilkanKelompok(context, kelompok)
            Penjadwal.aturAlarmKelompok(context, kelompok, DataTugas.lewatiAlarm(kelompok, pengganti, sekarang))
        }
        for ((id, keg) in DataTugas.alarmPengganti(semua, pengganti, sekarang)) {
            Penjadwal.aturAlarmKegiatan(context, id, keg, hanyaHariIni = true)
        }
    }

    /**
     * Sekali setelah update: kegiatan bertanggal / setiap N hari di dalam rutinitas dipindah ke rutinitasnya
     * sendiri (lihat [DataTugas.pisahkanKegiatanBerjadwal]). Tidak melakukan apa pun bila tidak ada yang dipindah.
     */
    private suspend fun pisahkanJadwalLama(context: Context) {
        val lama = repo(context).semua()
        val baru = DataTugas.pisahkanKegiatanBerjadwal(lama, Calendar.getInstance()) ?: return
        // Alarm lama memakai ID kegiatan yang dipindah: batalkan sebelum data diganti
        lama.forEach { Penjadwal.batalkanAlarmKelompok(context, it) }
        repo(context).gantiSemua(baru)
        baru.forEach { selaraskan(context, it) }
    }

    /** Rutinitas harian saat aplikasi dibuka / receiver sistem berjalan. */
    suspend fun pemeliharaan(context: Context) {
        pisahkanJadwalLama(context)
        jalankanResetHarianBilaPerlu(context, dariAlarmTengahMalam = false)
        segarkanStatus(context)
        Penjadwal.jadwalkanPengecekanTengahMalam(context)
        Penjadwal.jadwalkanRingkasanHarian(context)
    }

    /**
     * Menandai kegiatan selesai (true) atau membatalkan tanda (false).
     * Kegiatan yang sudah ditandai terlewat bisa tetap dicentang selesai dari dalam aplikasi.
     */
    suspend fun tandaiKegiatan(context: Context, idKelompok: Int, idKegiatan: Int, selesai: Boolean): KelompokTugas? {
        val kelompok = repo(context).ubah(idKelompok) { k ->
            val keg = k.daftarKegiatan.find { it.id == idKegiatan } ?: return@ubah
            keg.selesai = selesai
            if (selesai) keg.tidakSelesai = false
            else keg.tidakSelesai = DataTugas.isTerlewat(keg, Calendar.getInstance())
        } ?: return null
        Notifikasi.batalkan(context, Notifikasi.idNotifPengingat(idKelompok, idKegiatan))
        val keg = kelompok.daftarKegiatan.find { it.id == idKegiatan }
        if (!selesai && keg != null && kelompok.isNotifAktif && !keg.tidakSelesai) {
            Penjadwal.aturAlarmKegiatan(context, idKelompok, keg)
        }
        Notifikasi.tampilkanKelompok(context, kelompok)
        return kelompok
    }

    /** Dari notifikasi: hanya kegiatan yang masih berjalan yang boleh ditandai selesai. */
    suspend fun selesaikanDariNotifikasi(context: Context, idKelompok: Int, idKegiatan: Int) {
        val kelompok = repo(context).ubah(idKelompok) { k ->
            k.daftarKegiatan.find { it.id == idKegiatan }?.let { if (!it.tidakSelesai) it.selesai = true }
        } ?: return
        Notifikasi.batalkan(context, Notifikasi.idNotifPengingat(idKelompok, idKegiatan))
        Notifikasi.tampilkanKelompok(context, kelompok)
    }

    /** Mengaktifkan/menonaktifkan kelompok. Mengembalikan kegiatan yang ditunda ke besok. */
    suspend fun aturAktif(context: Context, id: Int, aktif: Boolean): List<ItemKegiatan> {
        var ditunda = emptyList<ItemKegiatan>()
        val kelompok = repo(context).ubah(id) { k ->
            if (aktif) {
                ditunda = DataTugas.aktifkan(k, Calendar.getInstance())
            } else {
                k.isNotifAktif = false
                k.waktuKadaluarsa = null
            }
        } ?: return emptyList()
        selaraskan(context, kelompok)
        return ditunda
    }

    suspend fun aturTampilNotif(context: Context, id: Int, tampil: Boolean) {
        val kelompok = repo(context).ubah(id) { it.tampilDiNotifikasi = tampil } ?: return
        Notifikasi.tampilkanKelompok(context, kelompok)
    }

    /** Tombol reset di detail: kosongkan status, aktifkan, hitung ulang masa aktif. */
    suspend fun resetKelompok(context: Context, id: Int): List<ItemKegiatan> {
        var ditunda = emptyList<ItemKegiatan>()
        val kelompok = repo(context).ubah(id) { ditunda = DataTugas.resetManual(it, Calendar.getInstance()) } ?: return emptyList()
        selaraskan(context, kelompok)
        return ditunda
    }

    /**
     * Menyimpan kelompok baru / hasil edit. Status kegiatan yang tidak diubah (nama & jam sama)
     * dipertahankan. Kelompok langsung aktif bila tanpa jadwal hari atau hari ini termasuk jadwalnya.
     * Mengembalikan kegiatan yang ditunda ke besok karena jamnya sudah lewat.
     */
    suspend fun simpanKelompok(context: Context, kelompok: KelompokTugas): List<ItemKegiatan> {
        val sekarang = Calendar.getInstance()
        val lama = repo(context).satu(kelompok.id)
        if (lama != null) {
            DataTugas.salinStatusKegiatan(lama.daftarKegiatan, kelompok.daftarKegiatan)
            // Alarm lama bisa memakai kegiatan yang sudah dihapus: batalkan dulu
            Penjadwal.batalkanAlarmKelompok(context, lama)
        }
        if (!kelompok.urutanManual) {
            val terurut = DataTugas.urutkanMenurutJam(kelompok.daftarKegiatan)
            kelompok.daftarKegiatan.clear()
            kelompok.daftarKegiatan.addAll(terurut)
        }
        if (kelompok.berjadwal()) kelompok.durasiHari = 0
        kelompok.isNotifAktif = DataTugas.langsungAktif(kelompok, sekarang)
        kelompok.waktuKadaluarsa = DataTugas.hitungWaktuKadaluarsa(kelompok.durasiHari, sekarang)
        val ditunda = if (kelompok.isNotifAktif) DataTugas.tundaKegiatanYangSudahLewat(kelompok, sekarang) else emptyList()
        repo(context).simpan(kelompok)
        selaraskan(context, kelompok)
        return ditunda
    }

    /**
     * Tambah cepat: menambahkan satu kegiatan ke kelompok [idKelompok], atau ke rutinitas baru
     * "Kegiatan harian" (tanpa batas, langsung aktif) bila null. Kalimat bertanggal masuk ke rutinitas
     * Tanggal yang sama (dibuat bila belum ada); "tiap N hari" selalu rutinitas baru mulai hari ini.
     * Kegiatan yang jamnya hari ini sudah lewat baru berlaku besok. Mengembalikan kelompok tujuan
     * dan apakah kegiatan ditunda.
     */
    suspend fun tambahKegiatan(context: Context, idKelompokPilihan: Int?, hasil: HasilUrai): Pair<KelompokTugas, Boolean>? {
        val sekarang = Calendar.getInstance()
        var idKelompok = idKelompokPilihan
        if (hasil.jenisJadwal != JenisJadwal.MINGGUAN) {
            val semua = repo(context).semua()
            val sama = if (hasil.jenisJadwal == JenisJadwal.TANGGAL) {
                semua.firstOrNull { it.jenisJadwal == JenisJadwal.TANGGAL && it.tanggal == hasil.tanggal }
            } else null
            if (sama == null) {
                val baru = KelompokTugas(
                    id = idBaru(semua), judul = hasil.nama,
                    daftarKegiatan = mutableListOf(hasil.keKegiatan(1)),
                    indeksWarna = semua.size.mod(JUMLAH_WARNA),
                    jenisJadwal = hasil.jenisJadwal, tanggal = hasil.tanggal,
                    intervalHari = if (hasil.jenisJadwal == JenisJadwal.INTERVAL) hasil.intervalHari else 0
                )
                return baru to simpanKelompok(context, baru).isNotEmpty()
            }
            idKelompok = sama.id
        }
        if (idKelompok == null) {
            val semua = repo(context).semua()
            val baru = KelompokTugas(
                id = idBaru(semua), judul = "Kegiatan harian",
                daftarKegiatan = mutableListOf(hasil.keKegiatan(1)),
                indeksWarna = semua.size.mod(JUMLAH_WARNA)
            )
            val ditunda = simpanKelompok(context, baru)
            return baru to ditunda.isNotEmpty()
        }
        var ditunda = false
        val kelompok = repo(context).ubah(idKelompok) { k ->
            val keg = hasil.keKegiatan((k.daftarKegiatan.maxOfOrNull { it.id } ?: 0) + 1)
            if (k.isNotifAktif && k.jenisJadwal == JenisJadwal.MINGGUAN) {
                val batas = DataTugas.hitungBatasWaktu(keg, sekarang)
                if (batas != null && sekarang.after(batas) && keg.berlakuPada(sekarang)) {
                    keg.berlakuMulai = sekarang.timeInMillis
                    ditunda = true
                }
            }
            k.daftarKegiatan.add(keg)
            if (!k.urutanManual) {
                val terurut = DataTugas.urutkanMenurutJam(k.daftarKegiatan)
                k.daftarKegiatan.clear()
                k.daftarKegiatan.addAll(terurut)
            }
        } ?: return null
        selaraskan(context, kelompok)
        return kelompok to ditunda
    }

    suspend fun hapus(context: Context, id: Int) {
        val kelompok = repo(context).satu(id) ?: return
        Penjadwal.batalkanAlarmKelompok(context, kelompok)
        Notifikasi.batalkan(context, id)
        repo(context).hapus(id)
    }

    suspend fun duplikat(context: Context, id: Int): KelompokTugas? {
        val semua = repo(context).semua()
        val asal = semua.find { it.id == id } ?: return null
        val salinan = DataTugas.duplikatKelompok(asal, idBaru(semua), (asal.indeksWarna + 1).mod(JUMLAH_WARNA))
        repo(context).simpan(salinan)
        return salinan
    }

    suspend fun urutkanUlang(context: Context, idTerurut: List<Int>) = repo(context).urutkanUlang(idTerurut)

    /** Mengganti seluruh data dengan isi file cadangan (riwayat ikut diganti). */
    suspend fun terapkanCadangan(context: Context, data: DataCadangan) {
        val hariIni = DataTugas.kunciTanggal(Calendar.getInstance())
        val kelompokBaru = data.kelompok.map { it.copy(daftarKegiatan = it.daftarKegiatan.toMutableList()) }
        Cadangan.bersihkanStatusBila(kelompokBaru, data.tanggal, hariIni)
        for (lama in repo(context).semua()) {
            Penjadwal.batalkanAlarmKelompok(context, lama)
            Notifikasi.batalkan(context, lama.id)
        }
        repo(context).gantiSemua(kelompokBaru)
        val dao = DatabaseRutinku.ambil(context).riwayatDao()
        dao.hapusSemua()
        if (data.riwayat.isNotEmpty()) dao.simpanSemua(data.riwayat)
        val fokusDao = DatabaseRutinku.ambil(context).fokusDao()
        fokusDao.hapusSemua()
        if (data.sesiFokus.isNotEmpty()) fokusDao.simpanSemua(data.sesiFokus)
        val penggantiDao = DatabaseRutinku.ambil(context).penggantiDao()
        penggantiDao.hapusSemua()
        if (data.pengganti.isNotEmpty()) penggantiDao.simpanSemua(data.pengganti)
        segarkanStatus(context).filter { it.isNotifAktif }.forEach { selaraskan(context, it) }
    }

    suspend fun buatCadangan(context: Context): DataCadangan = DataCadangan(
        tanggal = DataTugas.kunciTanggal(Calendar.getInstance()),
        kelompok = repo(context).semua(),
        riwayat = DatabaseRutinku.ambil(context).riwayatDao().semua(),
        sesiFokus = DatabaseRutinku.ambil(context).fokusDao().semua(),
        pengganti = DatabaseRutinku.ambil(context).penggantiDao().semua()
    )

    /** Jumlah warna aksen kartu (lihat palet di ui.tema). */
    const val JUMLAH_WARNA = 8

    /** ID kecil yang belum dipakai (ID dipakai juga sebagai ID notifikasi & bagian kode alarm). */
    fun idBaru(daftar: List<KelompokTugas>): Int {
        val terpakai = daftar.map { it.id }.toSet()
        val kandidat = (daftar.filter { it.id in 1 until BATAS_ID }.maxOfOrNull { it.id } ?: 0) + 1
        if (kandidat < BATAS_ID && kandidat !in terpakai) return kandidat
        return (1 until BATAS_ID).first { it !in terpakai }
    }

    private const val BATAS_ID = 1_000_000
}
