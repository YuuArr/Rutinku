package com.todolist

import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.reflect.TypeToken
import com.todolist.asisten.Pengganti
import java.util.Calendar
import java.util.Locale

/**
 * Logika jadwal murni (tanpa Android, tanpa penyimpanan) sehingga bisa diuji dengan unit test biasa.
 * Penyimpanan ada di [com.todolist.data.RepoRutinitas]; efek samping (alarm, notifikasi)
 * ada di [Penjadwal], [Notifikasi], dan [AksiRutinitas].
 */
object DataTugas {
    val PILIHAN_PENGINGAT_SEBELUM = intArrayOf(0, 5, 10, 15, 30)
    val PILIHAN_DURASI_MENIT = intArrayOf(0, 15, 30, 45, 60, 90, 120, 180, 240, 300, 360)

    /** Urutan hari Senin..Minggu dengan nama pendeknya. */
    val HARI_SEPEKAN = listOf(
        Calendar.MONDAY to "Sen", Calendar.TUESDAY to "Sel", Calendar.WEDNESDAY to "Rab",
        Calendar.THURSDAY to "Kam", Calendar.FRIDAY to "Jum", Calendar.SATURDAY to "Sab",
        Calendar.SUNDAY to "Min"
    )

    private val AWALAN_JAM = Regex("^\\[.*?\\]\\s*")

    fun namaBersih(teks: String): String = teks.replace(AWALAN_JAM, "")

    fun formatTeksKegiatan(kegiatan: ItemKegiatan): String {
        val nama = namaBersih(kegiatan.teks)
        if (kegiatan.waktuJam.isEmpty()) return nama
        return "[${teksRentangJam(kegiatan)}] $nama"
    }

    /** "05:00" atau "05:00 - 05:45"; kosong bila tanpa jam. */
    fun teksRentangJam(kegiatan: ItemKegiatan): String = when {
        kegiatan.waktuJam.isEmpty() -> ""
        kegiatan.durasiMenit > 0 -> "${kegiatan.waktuJam} - ${hitungJamSelesai(kegiatan.waktuJam, kegiatan.durasiMenit)}"
        else -> kegiatan.waktuJam
    }

    fun hitungJamSelesai(jamMulai: String, durasiMenit: Int): String {
        val parts = jamMulai.split(":")
        if (parts.size != 2) return jamMulai
        val jam = parts[0].toIntOrNull() ?: return jamMulai
        val menit = parts[1].toIntOrNull() ?: return jamMulai

        val totalAkhir = (jam * 60 + menit + durasiMenit) % (24 * 60)
        return String.format(Locale.ROOT, "%02d:%02d", totalAkhir / 60, totalAkhir % 60)
    }

    /** "45 mnt", "1 jam", "1 jam 30 mnt". */
    fun teksDurasi(menit: Int): String {
        val j = menit / 60
        val m = menit % 60
        return when {
            j == 0 -> "$m mnt"
            m == 0 -> "$j jam"
            else -> "$j jam $m mnt"
        }
    }

    fun teksHariKhusus(hari: List<Int>): String =
        if (hari.isEmpty() || hari.size == 7) "Setiap hari"
        else HARI_SEPEKAN.filter { it.first in hari }.joinToString(", ") { it.second }

    private val NAMA_BULAN_PENDEK = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

    /** "20 Des" dari tanggal kalender. */
    fun teksTanggalPendek(tanggal: java.time.LocalDate): String =
        "${tanggal.dayOfMonth} ${NAMA_BULAN_PENDEK[tanggal.monthValue - 1]}"

    fun teksTanggalPendek(kalender: Calendar): String = teksTanggalPendek(kalender.keLocalDate())

    /** Keterangan jadwal kegiatan: "20 Des" / "Tiap 3 hari" / "Sen, Rab" / "" (setiap hari rutinitas). */
    fun teksJadwal(k: ItemKegiatan): String = when (k.jenisJadwal) {
        JenisJadwal.TANGGAL -> k.tanggalJadwal()?.let { teksTanggalPendek(it) }.orEmpty()
        JenisJadwal.INTERVAL -> if (k.intervalHari > 0) "Tiap ${k.intervalHari} hari" else ""
        JenisJadwal.MINGGUAN -> if (k.hariKhusus.isEmpty()) "" else teksHariKhusus(k.hariKhusus)
    }

    /** Sampai [jumlah] tanggal (mulai [dari], inklusif) kegiatan [k] muncul; mencari paling jauh 366 hari. */
    fun kemunculanBerikutnya(k: ItemKegiatan, dari: Calendar, jumlah: Int = 3): List<Calendar> =
        kemunculanBerikutnya(dari, jumlah) { k.berlakuPada(it) }

    /** Sampai [jumlah] tanggal (mulai [dari], inklusif) rutinitas berjadwal [k] menyala. */
    fun kemunculanBerikutnya(k: KelompokTugas, dari: Calendar, jumlah: Int = 3): List<Calendar> =
        kemunculanBerikutnya(dari, jumlah) { k.terjadwalPada(it) }

    private fun kemunculanBerikutnya(dari: Calendar, jumlah: Int, cocok: (Calendar) -> Boolean): List<Calendar> {
        val hasil = mutableListOf<Calendar>()
        val hari = (dari.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        repeat(367) {
            if (hasil.size >= jumlah) return hasil
            if (cocok(hari)) hasil += hari.clone() as Calendar
            hari.add(Calendar.DATE, 1)
        }
        return hasil
    }

    /**
     * Apakah rutinitas aktif pada [hari]. Rutinitas berhari tertentu diaktifkan otomatis tiap harinya
     * (sakelar hari ini tidak berpengaruh); lainnya harus menyala. Masa aktif yang habis = tidak aktif.
     */
    fun rutinitasAktifPada(kelompok: KelompokTugas, hari: Calendar): Boolean {
        val kadaluarsa = kelompok.waktuKadaluarsa
        if (kadaluarsa != null && hari.timeInMillis >= kadaluarsa) return false
        return if (kelompok.berjadwal()) kelompok.terjadwalPada(hari) else kelompok.isNotifAktif
    }

    /** Keterangan jadwal kelompok: "Sen–Jum" / "Setiap hari" / "Masa aktif 7 hari" / "Permanen". */
    fun teksJadwalKelompok(kelompok: KelompokTugas): String = when {
        kelompok.jenisJadwal == JenisJadwal.TANGGAL ->
            runCatching { java.time.LocalDate.parse(kelompok.tanggal) }.getOrNull()?.let { teksTanggalPendek(it) }.orEmpty()
        kelompok.jenisJadwal == JenisJadwal.INTERVAL -> "Tiap ${kelompok.intervalHari} hari"
        kelompok.hariPengulangan.size == 7 -> "Setiap hari"
        kelompok.hariPengulangan.isNotEmpty() -> teksHariKhusus(kelompok.hariPengulangan)
        kelompok.durasiHari > 0 -> "Masa aktif ${kelompok.durasiHari} hari"
        else -> "Permanen"
    }

    /**
     * Salinan kelompok dengan ID baru: status kegiatan dikosongkan dan kelompok dalam keadaan
     * nonaktif agar tidak langsung memunculkan notifikasi/alarm.
     */
    fun duplikatKelompok(asal: KelompokTugas, idBaru: Int, indeksWarna: Int): KelompokTugas =
        asal.copy(
            id = idBaru,
            judul = "${asal.judul} (salinan)",
            daftarKegiatan = asal.daftarKegiatan.map {
                it.copy(selesai = false, tidakSelesai = false, berlakuMulai = 0L, hariKhusus = it.hariKhusus.toList())
            }.toMutableList(),
            hariPengulangan = asal.hariPengulangan.toMutableList(),
            isNotifAktif = false,
            waktuKadaluarsa = null,
            indeksWarna = indeksWarna
        )

    /**
     * Mengubah JSON (format penyimpanan lama / file cadangan) menjadi daftar kelompok.
     * Mengembalikan null bila JSON rusak. Field yang hilang diisi nilai aman karena
     * Gson bisa mengisi properti non-null Kotlin dengan null.
     */
    fun parseDaftarKelompok(jsonText: String): MutableList<KelompokTugas>? {
        val tipeData = object : TypeToken<List<KelompokTugas?>>() {}.type
        val mentah: List<KelompokTugas?>? = try {
            Gson().fromJson(jsonText, tipeData)
        } catch (_: JsonParseException) {
            return null
        }
        return mentah.orEmpty().mapNotNull { normalisasiKelompok(it) }.toMutableList()
    }

    private fun normalisasiKelompok(kelompok: KelompokTugas?): KelompokTugas? {
        if (kelompok == null) return null
        val kegiatanMentah: List<ItemKegiatan?>? = kelompok.daftarKegiatan
        val hariMentah: List<Int?>? = kelompok.hariPengulangan
        val judulMentah: String? = kelompok.judul
        val kegiatanBersih = kegiatanMentah.orEmpty().filterNotNull().map { keg ->
            val teks: String? = keg.teks
            val jam: String? = keg.waktuJam
            val hari: List<Int?>? = keg.hariKhusus
            val catatan: String? = keg.catatan
            // Gson melewati nilai default Kotlin: data lama tanpa field jadwal -> null
            val jenis: JenisJadwal? = keg.jenisJadwal
            val tanggal: String? = keg.tanggal
            // Migrasi data lama: durasi dalam jam -> menit
            val durasi = if (keg.durasiMenit <= 0 && keg.durasiJam > 0) keg.durasiJam * 60 else keg.durasiMenit
            keg.copy(
                teks = teks.orEmpty(), waktuJam = jam.orEmpty(),
                durasiJam = 0, durasiMenit = durasi,
                hariKhusus = hari.orEmpty().filterNotNull(), catatan = catatan.orEmpty(),
                jenisJadwal = jenis ?: JenisJadwal.MINGGUAN, tanggal = tanggal.orEmpty()
            )
        }
        val jenisKelompok: JenisJadwal? = kelompok.jenisJadwal
        val tanggalKelompok: String? = kelompok.tanggal
        return kelompok.copy(
            jenisJadwal = jenisKelompok ?: JenisJadwal.MINGGUAN, tanggal = tanggalKelompok.orEmpty(),
            judul = judulMentah.orEmpty(),
            daftarKegiatan = kegiatanBersih.toMutableList(),
            hariPengulangan = hariMentah.orEmpty().filterNotNull().toMutableList()
        )
    }

    /**
     * Memindahkan kegiatan bertanggal / setiap N hari (format lama, jadwal di tingkat kegiatan) ke
     * rutinitasnya sendiri: bertanggal digabung ke rutinitas Tanggal dengan tanggal sama (dibuat bila belum ada),
     * setiap N hari selalu rutinitas baru. Mengembalikan daftar baru, atau null bila tidak ada yang dipindah.
     */
    fun pisahkanKegiatanBerjadwal(daftar: List<KelompokTugas>, hariIni: Calendar): List<KelompokTugas>? {
        if (daftar.none { k -> k.daftarKegiatan.any { it.jenisJadwal != JenisJadwal.MINGGUAN } }) return null
        val hasil = daftar.map { it.copy(daftarKegiatan = it.daftarKegiatan.toMutableList()) }.toMutableList()
        var warna = (daftar.maxOfOrNull { it.indeksWarna } ?: -1) + 1
        fun rutinitasBaru(keg: ItemKegiatan): KelompokTugas = KelompokTugas(
            id = AksiRutinitas.idBaru(hasil), judul = keg.nama, daftarKegiatan = mutableListOf(),
            indeksWarna = (warna++).mod(AksiRutinitas.JUMLAH_WARNA), jenisJadwal = keg.jenisJadwal,
            tanggal = keg.tanggal, intervalHari = if (keg.jenisJadwal == JenisJadwal.INTERVAL) keg.intervalHari else 0
        ).also { it.isNotifAktif = langsungAktif(it, hariIni) && !it.sudahLewat(hariIni); hasil += it }

        for (asal in hasil.toList()) {
            val pindah = asal.daftarKegiatan.filter { it.jenisJadwal != JenisJadwal.MINGGUAN }
            if (pindah.isEmpty()) continue
            asal.daftarKegiatan.removeAll(pindah.toSet())
            for (keg in pindah) {
                val tujuan = if (keg.jenisJadwal == JenisJadwal.TANGGAL) {
                    hasil.firstOrNull { it !== asal && it.jenisJadwal == JenisJadwal.TANGGAL && it.tanggal == keg.tanggal }
                        ?: rutinitasBaru(keg)
                } else rutinitasBaru(keg)
                val idBaru = (tujuan.daftarKegiatan.maxOfOrNull { it.id } ?: 0) + 1
                tujuan.daftarKegiatan += keg.copy(
                    id = idBaru, jenisJadwal = JenisJadwal.MINGGUAN, tanggal = "", intervalHari = 0, hariKhusus = emptyList()
                )
            }
        }
        return hasil
    }

    /** Jam:menit dari "HH:MM", atau null bila tidak valid. */
    fun parseJam(waktuJam: String): Pair<Int, Int>? {
        val parts = waktuJam.split(":")
        if (parts.size != 2) return null
        val jam = parts[0].toIntOrNull() ?: return null
        val menit = parts[1].toIntOrNull() ?: return null
        if (jam !in 0..23 || menit !in 0..59) return null
        return jam to menit
    }

    /** Jam mulai kegiatan pada tanggal [acuan], atau null bila tanpa jam. */
    fun hitungWaktuMulai(kegiatan: ItemKegiatan, acuan: Calendar): Calendar? {
        val (jam, menit) = parseJam(kegiatan.waktuJam) ?: return null
        return (acuan.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, jam)
            set(Calendar.MINUTE, menit)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    /** Batas waktu kegiatan pada tanggal [acuan] (jam mulai + durasi), atau null bila tanpa jam. */
    fun hitungBatasWaktu(kegiatan: ItemKegiatan, acuan: Calendar): Calendar? =
        hitungWaktuMulai(kegiatan, acuan)?.apply { add(Calendar.MINUTE, kegiatan.durasiMenit) }

    /** Kegiatan dianggap terlewat bila batas waktunya hari ini sudah lewat dan batas itu masih berlaku. */
    fun isTerlewat(kegiatan: ItemKegiatan, sekarang: Calendar): Boolean {
        val batas = hitungBatasWaktu(kegiatan, sekarang) ?: return false
        return sekarang.after(batas) && batas.timeInMillis > kegiatan.berlakuMulai
    }

    /** Kegiatan ditunda ke besok (dibuat/diaktifkan setelah jamnya lewat) dan belum berlaku saat [sekarang]. */
    fun isDitunda(kegiatan: ItemKegiatan, sekarang: Calendar): Boolean {
        // Kegiatan bertanggal/berinterval tidak "pindah ke besok": tetap tampil hari ini
        if (kegiatan.jenisJadwal != JenisJadwal.MINGGUAN) return false
        val batas = hitungBatasWaktu(kegiatan, sekarang) ?: return false
        return kegiatan.berlakuMulai > 0L && batas.timeInMillis <= kegiatan.berlakuMulai
    }

    /**
     * Kegiatan yang batas waktunya hari ini sudah lewat saat kelompok dibuat/diaktifkan
     * tidak ditandai "Terlewat"; kegiatan itu baru berlaku mulai besok.
     * Mengembalikan daftar kegiatan yang ditunda (untuk ditampilkan ke pengguna).
     */
    fun tundaKegiatanYangSudahLewat(
        kelompok: KelompokTugas,
        sekarang: Calendar = Calendar.getInstance()
    ): List<ItemKegiatan> {
        // Rutinitas tanggal / setiap N hari tidak menyala besok: kegiatannya tetap tampil hari ini (boleh terlewat)
        if (kelompok.jenisJadwal != JenisJadwal.MINGGUAN) return emptyList()
        val ditunda = mutableListOf<ItemKegiatan>()
        for (kegiatan in kelompok.kegiatanHariIni(sekarang)) {
            if (kegiatan.selesai || kegiatan.tidakSelesai) continue
            val batas = hitungBatasWaktu(kegiatan, sekarang) ?: continue
            if (batas.timeInMillis <= kegiatan.berlakuMulai) continue // sudah ditunda sebelumnya
            if (sekarang.after(batas)) {
                kegiatan.berlakuMulai = sekarang.timeInMillis
                // Bertanggal/berinterval: tidak dihitung terlewat, tapi juga tidak ditunda ke besok
                if (kegiatan.jenisJadwal == JenisJadwal.MINGGUAN) ditunda.add(kegiatan)
            }
        }
        return ditunda
    }

    /** Menyalin status selesai/terlewat dari kegiatan lama ke kegiatan baru yang nama & jamnya sama. */
    fun salinStatusKegiatan(lama: List<ItemKegiatan>, baru: List<ItemKegiatan>) {
        // Data lama bisa menyimpan awalan "[jam] " di teks: buang agar tetap cocok
        fun kunci(k: ItemKegiatan) = namaBersih(k.teks).trim().lowercase(Locale.ROOT) + "|" + k.waktuJam
        val petaLama = lama.associateBy { kunci(it) }
        for (keg in baru) {
            val asal = petaLama[kunci(keg)] ?: continue
            keg.selesai = asal.selesai
            keg.tidakSelesai = asal.tidakSelesai
            keg.berlakuMulai = asal.berlakuMulai
        }
    }

    fun pesanKegiatanDitunda(ditunda: List<ItemKegiatan>): String {
        val daftar = ditunda.joinToString("\n") { "• ${formatTeksKegiatan(it)}" }
        return "${ditunda.size} kegiatan sudah lewat jamnya hari ini:\n$daftar\n\n" +
            "Kegiatan tersebut tidak dihitung terlewat dan akan dimulai besok."
    }

    private fun resetStatus(kelompok: KelompokTugas) {
        for (keg in kelompok.daftarKegiatan) {
            keg.selesai = false
            keg.tidakSelesai = false
        }
    }

    /**
     * Menonaktifkan kelompok yang masa aktifnya habis dan menandai kegiatan hari ini yang
     * jamnya sudah lewat sebagai terlewat. Mengembalikan ID kelompok yang berubah.
     */
    fun terapkanMasaAktifDanTerlewat(
        daftar: List<KelompokTugas>, sekarang: Calendar, pengganti: List<Pengganti> = emptyList()
    ): Set<Int> {
        val berubah = mutableSetOf<Int>()
        for (kelompok in daftar.filter { it.isNotifAktif }) {
            val kadaluarsa = kelompok.waktuKadaluarsa
            if (kadaluarsa != null && sekarang.timeInMillis >= kadaluarsa) {
                kelompok.isNotifAktif = false
                kelompok.waktuKadaluarsa = null
                berubah += kelompok.id
            }
        }
        // Jam efektif (termasuk pengganti): kegiatan yang dipindah pergi tidak ditandai, yang jamnya diubah memakai jam baru
        for (item in kegiatanEfektif(daftar, sekarang, pengganti)) {
            if (!item.kelompok.isNotifAktif) continue
            val asli = item.kelompok.daftarKegiatan.find { it.id == item.kegiatan.id } ?: continue
            if (!asli.selesai && !asli.tidakSelesai && isTerlewat(item.kegiatan, sekarang)) {
                asli.tidakSelesai = true
                berubah += item.kelompok.id
            }
        }
        return berubah
    }

    /**
     * Kegiatan hari ini setelah jadwal pengganti diterapkan: kegiatan rutinitas aktif yang tidak dipindah pergi
     * (jam diganti bila ada pengganti hari yang sama), ditambah kegiatan pindahan ke hari ini — walau rutinitasnya
     * tidak aktif. Kegiatan pengganti berupa salinan; status selesai tetap di kegiatan asli.
     */
    fun kegiatanEfektif(
        daftar: List<KelompokTugas>, sekarang: Calendar, pengganti: List<Pengganti>,
        aktif: (KelompokTugas) -> Boolean = { it.isNotifAktif }
    ): List<KegiatanTerjadwal> {
        val hari = kunciTanggal(sekarang)
        val pergi = pengganti.filter { it.tanggalAsal == hari && it.tanggalBaru != hari }.map { it.idKelompok to it.idKegiatan }.toSet()
        val datang = pengganti.filter { it.tanggalBaru == hari }.associateBy { it.idKelompok to it.idKegiatan }
        val hasil = mutableListOf<KegiatanTerjadwal>()
        for (k in daftar) {
            val tampil = if (aktif(k)) k.kegiatanHariIni(sekarang) else emptyList()
            for (keg in k.daftarKegiatan) {
                val kunci = k.id to keg.id
                val p = datang[kunci]
                when {
                    p != null -> hasil += KegiatanTerjadwal(
                        k, if (p.jamBaru.isEmpty()) keg else keg.copy(waktuJam = p.jamBaru),
                        pindahanDari = if (p.tanggalAsal == hari) null else singkatHari(p.tanggalAsal)
                    )
                    kunci in pergi -> Unit
                    keg in tampil -> hasil += KegiatanTerjadwal(k, keg)
                }
            }
        }
        return hasil
    }

    /**
     * Apakah rutinitas aktif pada [hari] di masa depan: berjadwal → menurut jadwalnya; selain itu bila
     * sekarang aktif dan masa aktifnya belum habis saat [hari] dimulai.
     */
    fun aktifPada(k: KelompokTugas, hari: Calendar): Boolean {
        if (k.berjadwal()) return k.terjadwalPada(hari)
        if (!k.isNotifAktif) return false
        val awal = (hari.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        return k.waktuKadaluarsa.let { it == null || it > awal.timeInMillis }
    }

    /**
     * Agenda [jumlahHari] hari setelah hari ini (besok dst.), termasuk pindahan & ubah jam, diurutkan menurut jam.
     * Hari tanpa kegiatan dilewati. Hanya untuk dilihat: status selesai berlaku untuk hari ini saja.
     */
    fun agendaMendatang(
        daftar: List<KelompokTugas>, sekarang: Calendar, pengganti: List<Pengganti>, jumlahHari: Int = 6
    ): List<Pair<Calendar, List<KegiatanTerjadwal>>> = (1..jumlahHari).mapNotNull { i ->
        val hari = (sekarang.clone() as Calendar).apply { add(Calendar.DATE, i) }
        val isi = kegiatanEfektif(daftar, hari, pengganti) { aktifPada(it, hari) }
            .sortedWith(compareBy<KegiatanTerjadwal> { it.kegiatan.waktuJam.isEmpty() }.thenBy { it.kegiatan.waktuJam })
        if (isi.isEmpty()) null else hari to isi
    }

    private fun singkatHari(tanggal: String): String {
        val hari = parseKunciTanggal(tanggal)?.get(Calendar.DAY_OF_WEEK) ?: return tanggal
        return HARI_SEPEKAN.first { it.first == hari }.second
    }

    /**
     * Sebelum pengganti [p] disimpan: bila kegiatan dipindah/diubah jamnya dari hari ini dan sudah ditandai
     * terlewat, tanda itu dibuang agar tampil & berbunyi lagi di jadwal barunya. Mengembalikan true bila berubah.
     */
    fun siapkanPengganti(kelompok: KelompokTugas, p: Pengganti, sekarang: Calendar): Boolean {
        if (p.tanggalAsal != kunciTanggal(sekarang)) return false
        val keg = kelompok.daftarKegiatan.find { it.id == p.idKegiatan } ?: return false
        if (!keg.tidakSelesai || keg.selesai) return false
        keg.tidakSelesai = false
        return true
    }

    /** ID kegiatan [kelompok] yang alarm jadwal aslinya dilewati hari ini karena punya pengganti dari hari ini. */
    fun lewatiAlarm(kelompok: KelompokTugas, pengganti: List<Pengganti>, sekarang: Calendar): Set<Int> {
        val hari = kunciTanggal(sekarang)
        return pengganti.filter { it.idKelompok == kelompok.id && it.tanggalAsal == hari }.map { it.idKegiatan }.toSet()
    }

    /** Kegiatan pengganti hari ini yang perlu alarm (salinan dengan jam baru), walau rutinitasnya tidak aktif. */
    fun alarmPengganti(daftar: List<KelompokTugas>, pengganti: List<Pengganti>, sekarang: Calendar): List<Pair<Int, ItemKegiatan>> {
        val hari = kunciTanggal(sekarang)
        return pengganti.filter { it.tanggalBaru == hari }.mapNotNull { p ->
            val keg = daftar.find { it.id == p.idKelompok }?.daftarKegiatan?.find { it.id == p.idKegiatan } ?: return@mapNotNull null
            if (keg.selesai || keg.tidakSelesai) null
            else p.idKelompok to if (p.jamBaru.isEmpty()) keg else keg.copy(waktuJam = p.jamBaru)
        }
    }

    /** Buang pengganti yang tanggal barunya lewat > 14 hari atau kegiatannya sudah tidak ada. */
    fun bersihkanPengganti(daftar: List<KelompokTugas>, pengganti: List<Pengganti>, hariIni: Calendar): List<Pengganti> {
        val batas = kunciTanggal((hariIni.clone() as Calendar).apply { add(Calendar.DATE, -14) })
        return pengganti.filter { p ->
            p.tanggalBaru >= batas && daftar.any { k -> k.id == p.idKelompok && k.daftarKegiatan.any { it.id == p.idKegiatan } }
        }
    }

    /**
     * Memulai hari baru: kelompok berjadwal (hari/tanggal/interval) hari ini di-reset & diaktifkan, kelompok berjadwal
     * lain dinonaktifkan, kelompok tanpa jadwal yang masih aktif di-reset.
     * Mengembalikan ID kelompok yang berubah.
     */
    fun mulaiHariBaru(daftar: List<KelompokTugas>, hariIni: Calendar): Set<Int> {
        val berubah = mutableSetOf<Int>()
        for (kelompok in daftar) {
            when {
                kelompok.berjadwal() && kelompok.terjadwalPada(hariIni) -> {
                    resetStatus(kelompok)
                    kelompok.isNotifAktif = true
                    berubah += kelompok.id
                }
                kelompok.berjadwal() && kelompok.isNotifAktif -> {
                    kelompok.isNotifAktif = false
                    berubah += kelompok.id
                }
                !kelompok.berjadwal() && kelompok.isNotifAktif -> {
                    resetStatus(kelompok)
                    berubah += kelompok.id
                }
            }
        }
        return berubah
    }

    /** Batas masa aktif kelompok "N hari": tengah malam N hari dari [sekarang]. */
    fun hitungWaktuKadaluarsa(durasiHari: Int, sekarang: Calendar = Calendar.getInstance()): Long? =
        if (durasiHari <= 0) null else (sekarang.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, durasiHari)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    /**
     * Mengaktifkan kelompok secara manual: bila semua kegiatan sudah beres, mulai ulang;
     * masa aktif dihitung ulang; kegiatan yang jamnya lewat ditunda ke besok.
     */
    fun aktifkan(kelompok: KelompokTugas, sekarang: Calendar): List<ItemKegiatan> {
        kelompok.isNotifAktif = true
        if (kelompok.daftarKegiatan.all { it.selesai || it.tidakSelesai }) resetStatus(kelompok)
        kelompok.waktuKadaluarsa = hitungWaktuKadaluarsa(kelompok.durasiHari, sekarang)
        return tundaKegiatanYangSudahLewat(kelompok, sekarang)
    }

    /** Tombol reset di detail: kosongkan status, aktifkan, hitung ulang masa aktif. */
    fun resetManual(kelompok: KelompokTugas, sekarang: Calendar): List<ItemKegiatan> {
        resetStatus(kelompok)
        kelompok.isNotifAktif = true
        kelompok.waktuKadaluarsa = hitungWaktuKadaluarsa(kelompok.durasiHari, sekarang)
        return tundaKegiatanYangSudahLewat(kelompok, sekarang)
    }

    /** Kelompok baru/diedit langsung aktif bila tanpa jadwal hari, atau hari ini termasuk jadwalnya. */
    fun langsungAktif(kelompok: KelompokTugas, hariIni: Calendar): Boolean =
        !kelompok.berjadwal() || kelompok.terjadwalPada(hariIni)

    /** Urutan otomatis: berjam dulu menurut jam, tanpa jam di akhir. */
    fun urutkanMenurutJam(daftar: List<ItemKegiatan>): MutableList<ItemKegiatan> =
        daftar.sortedWith(compareBy<ItemKegiatan> { it.waktuJam.isEmpty() }.thenBy { it.waktuJam }).toMutableList()

    enum class StatusKegiatan { SELESAI, TERLEWAT, DITUNDA, BERLANGSUNG, MENUNGGU }

    /** Status tampilan satu kegiatan pada saat [sekarang]. */
    fun statusKegiatan(kegiatan: ItemKegiatan, sekarang: Calendar): StatusKegiatan {
        if (kegiatan.selesai) return StatusKegiatan.SELESAI
        if (kegiatan.tidakSelesai) return StatusKegiatan.TERLEWAT
        if (isDitunda(kegiatan, sekarang)) return StatusKegiatan.DITUNDA
        val mulai = hitungWaktuMulai(kegiatan, sekarang) ?: return StatusKegiatan.MENUNGGU
        // Batas + 1 menit, sama seperti alarm kadaluarsa (kegiatan tanpa durasi tetap "berlangsung" sebentar)
        val batas = (mulai.clone() as Calendar).apply { add(Calendar.MINUTE, kegiatan.durasiMenit + 1) }
        return when {
            sekarang.before(mulai) -> StatusKegiatan.MENUNGGU
            sekarang.before(batas) -> StatusKegiatan.BERLANGSUNG
            else -> StatusKegiatan.TERLEWAT
        }
    }

    /** Kegiatan hari ini dari satu kelompok aktif (status tampilan). */
    data class KegiatanTerjadwal(
        val kelompok: KelompokTugas,
        val kegiatan: ItemKegiatan,
        // Singkatan hari asal ("Sen") bila kegiatan dipindah sekali ke hari ini
        val pindahanDari: String? = null
    )

    /**
     * Kegiatan yang sebaiknya dikerjakan berikutnya: yang sedang berlangsung, lalu yang berjam
     * terdekat, lalu yang tanpa jam. Null bila semua beres.
     */
    fun kegiatanBerikutnya(lini: List<KegiatanTerjadwal>, sekarang: Calendar): KegiatanTerjadwal? {
        val terbuka = lini.filter {
            statusKegiatan(it.kegiatan, sekarang).let { s -> s == StatusKegiatan.BERLANGSUNG || s == StatusKegiatan.MENUNGGU }
        }
        return terbuka.firstOrNull { statusKegiatan(it.kegiatan, sekarang) == StatusKegiatan.BERLANGSUNG }
            ?: terbuka.firstOrNull { it.kegiatan.waktuJam.isNotEmpty() }
            ?: terbuka.firstOrNull()
    }

    /**
     * Lini waktu hari ini: semua kegiatan yang berlaku hari ini dari kelompok aktif,
     * berjam diurutkan menurut jam, tanpa jam di akhir. Kegiatan yang ditunda ke besok disembunyikan.
     */
    fun liniWaktuHariIni(
        daftar: List<KelompokTugas>, sekarang: Calendar, pengganti: List<Pengganti> = emptyList()
    ): List<KegiatanTerjadwal> =
        kegiatanEfektif(daftar, sekarang, pengganti).filter { !isDitunda(it.kegiatan, sekarang) }
            .sortedWith(compareBy<KegiatanTerjadwal> { it.kegiatan.waktuJam.isEmpty() }.thenBy { it.kegiatan.waktuJam })

    /**
     * Ringkasan kegiatan hari ini dari kelompok yang aktif. Kegiatan yang ditunda ke besok
     * tidak dihitung. [berikutnya] = kegiatan berjam terdekat yang belum lewat & belum selesai.
     */
    fun hitungRingkasanHariIni(
        daftar: List<KelompokTugas>, sekarang: Calendar, pengganti: List<Pengganti> = emptyList()
    ): RingkasanHariIni {
        val efektif = kegiatanEfektif(daftar, sekarang, pengganti).filter { it.kegiatan.berlakuMulai <= sekarang.timeInMillis }
        val kegiatanHariIni = efektif.map { it.kegiatan }
        val jamSekarang = String.format(
            Locale.ROOT, "%02d:%02d", sekarang.get(Calendar.HOUR_OF_DAY), sekarang.get(Calendar.MINUTE)
        )
        val berikutnya = kegiatanHariIni
            .filter { !it.selesai && !it.tidakSelesai && it.waktuJam.isNotEmpty() && it.waktuJam >= jamSekarang }
            .minByOrNull { it.waktuJam }
        return RingkasanHariIni(
            jumlahKelompok = efektif.map { it.kelompok.id }.distinct().size,
            total = kegiatanHariIni.size,
            selesai = kegiatanHariIni.count { it.selesai },
            berikutnya = berikutnya
        )
    }

    /** Teks notifikasi ringkasan, atau null bila tidak ada yang perlu dilaporkan. */
    fun teksRingkasan(ringkasan: RingkasanHariIni, pagi: Boolean): Pair<String, String>? {
        if (ringkasan.total == 0) return null
        return if (pagi) {
            val sisa = ringkasan.total - ringkasan.selesai
            if (sisa == 0) return null
            val pertama = ringkasan.berikutnya?.let { " Berikutnya: ${it.waktuJam} ${it.nama}." } ?: ""
            "☀️ Rencana hari ini" to "$sisa kegiatan di ${ringkasan.jumlahKelompok} kelompok.$pertama"
        } else {
            val persen = ringkasan.selesai * 100 / ringkasan.total
            val sisa = ringkasan.total - ringkasan.selesai
            val ekor = if (sisa == 0) " Semua beres, mantap! 🎉" else " $sisa belum selesai."
            "🌙 Hasil hari ini" to "Selesai ${ringkasan.selesai} dari ${ringkasan.total} kegiatan ($persen%).$ekor"
        }
    }

    fun kunciTanggal(kalender: Calendar): String =
        String.format(
            Locale.ROOT, "%04d-%02d-%02d",
            kalender.get(Calendar.YEAR), kalender.get(Calendar.MONTH) + 1, kalender.get(Calendar.DAY_OF_MONTH)
        )

    /** Kebalikan [kunciTanggal]: "2026-12-05" -> Calendar tengah hari tanggal itu, atau null bila tidak valid. */
    fun parseKunciTanggal(teks: String): Calendar? {
        val bagian = teks.split("-").mapNotNull { it.toIntOrNull() }
        if (bagian.size != 3) return null
        return Calendar.getInstance().apply {
            clear()
            set(bagian[0], bagian[1] - 1, bagian[2], 12, 0, 0)
        }
    }

    /**
     * Hasil setiap kegiatan dari kelompok yang aktif pada [tanggal].
     * Kegiatan yang ditunda ("dimulai besok") pada tanggal itu dan belum selesai tidak dihitung.
     */
    fun buatSnapshotRiwayat(
        daftar: List<KelompokTugas>, tanggal: String, pengganti: List<Pengganti> = emptyList()
    ): List<RiwayatKegiatan> {
        val hasil = mutableListOf<RiwayatKegiatan>()
        val kalenderTanggal = parseKunciTanggal(tanggal)
        val pasangan = if (kalenderTanggal != null) {
            // Status selesai ada di kegiatan asli, bukan salinan pengganti
            kegiatanEfektif(daftar, kalenderTanggal, pengganti).map { t ->
                t.kelompok to (t.kelompok.daftarKegiatan.find { it.id == t.kegiatan.id } ?: t.kegiatan)
            }
        } else daftar.filter { it.isNotifAktif }.flatMap { k -> k.daftarKegiatan.map { k to it } }
        for ((kelompok, keg) in pasangan) {
            val ditundaHariItu = keg.berlakuMulai > 0L &&
                kunciTanggal(Calendar.getInstance().apply { timeInMillis = keg.berlakuMulai }) == tanggal
            if (ditundaHariItu && !keg.selesai) continue
            hasil.add(
                RiwayatKegiatan(
                    tanggal = tanggal,
                    idKelompok = kelompok.id,
                    judulKelompok = kelompok.judul,
                    idKegiatan = keg.id,
                    namaKegiatan = keg.nama,
                    selesai = keg.selesai
                )
            )
        }
        return hasil
    }
}
