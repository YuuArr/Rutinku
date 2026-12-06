package com.todolist.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import androidx.room.TypeConverter
import com.todolist.ItemKegiatan
import com.todolist.JenisJadwal
import com.todolist.KelompokTugas

/** Satu kelompok rutinitas. [posisi] = urutan tampil di daftar. */
@Entity(tableName = "kelompok")
data class KelompokEntity(
    @PrimaryKey val id: Int,
    val posisi: Int,
    val judul: String,
    val hariPengulangan: List<Int>,
    val isNotifAktif: Boolean,
    val tampilDiNotifikasi: Boolean,
    val durasiHari: Int,
    val waktuKadaluarsa: Long?,
    val indeksWarna: Int,
    val urutanManual: Boolean,
    @ColumnInfo(defaultValue = "MINGGUAN") val jenisJadwal: String = JenisJadwal.MINGGUAN.name,
    @ColumnInfo(defaultValue = "") val tanggal: String = "",
    @ColumnInfo(defaultValue = "0") val intervalHari: Int = 0
)

/** Satu kegiatan milik kelompok. ID kegiatan unik di dalam kelompoknya saja. */
@Entity(
    tableName = "kegiatan",
    primaryKeys = ["idKelompok", "id"],
    foreignKeys = [
        ForeignKey(
            entity = KelompokEntity::class,
            parentColumns = ["id"],
            childColumns = ["idKelompok"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("idKelompok")]
)
data class KegiatanEntity(
    val idKelompok: Int,
    val id: Int,
    val posisi: Int,
    val teks: String,
    val waktuJam: String,
    val durasiMenit: Int,
    val selesai: Boolean,
    val tidakSelesai: Boolean,
    val berlakuMulai: Long,
    val pengingatSebelumMenit: Int,
    val hariKhusus: List<Int>,
    val catatan: String,
    @ColumnInfo(defaultValue = "MINGGUAN") val jenisJadwal: String = JenisJadwal.MINGGUAN.name,
    @ColumnInfo(defaultValue = "") val tanggal: String = "",
    @ColumnInfo(defaultValue = "0") val intervalHari: Int = 0
)

data class KelompokDenganKegiatan(
    @Embedded val kelompok: KelompokEntity,
    @Relation(parentColumn = "id", entityColumn = "idKelompok")
    val kegiatan: List<KegiatanEntity>
)

/** Daftar hari disimpan sebagai teks "2,3,4". */
class KonverterRutinku {
    @TypeConverter
    fun dariDaftar(daftar: List<Int>): String = daftar.joinToString(",")

    @TypeConverter
    fun keDaftar(teks: String): List<Int> =
        if (teks.isBlank()) emptyList() else teks.split(",").mapNotNull { it.trim().toIntOrNull() }
}

// ===== Pemetaan entitas <-> model domain =====

fun KelompokDenganKegiatan.keDomain(): KelompokTugas = KelompokTugas(
    id = kelompok.id,
    judul = kelompok.judul,
    daftarKegiatan = kegiatan.sortedBy { it.posisi }.map { it.keDomain() }.toMutableList(),
    hariPengulangan = kelompok.hariPengulangan.toMutableList(),
    isNotifAktif = kelompok.isNotifAktif,
    tampilDiNotifikasi = kelompok.tampilDiNotifikasi,
    durasiHari = kelompok.durasiHari,
    waktuKadaluarsa = kelompok.waktuKadaluarsa,
    indeksWarna = kelompok.indeksWarna,
    urutanManual = kelompok.urutanManual,
    jenisJadwal = runCatching { JenisJadwal.valueOf(kelompok.jenisJadwal) }.getOrDefault(JenisJadwal.MINGGUAN),
    tanggal = kelompok.tanggal,
    intervalHari = kelompok.intervalHari
)

fun KegiatanEntity.keDomain(): ItemKegiatan = ItemKegiatan(
    id = id,
    teks = teks,
    waktuJam = waktuJam,
    selesai = selesai,
    tidakSelesai = tidakSelesai,
    berlakuMulai = berlakuMulai,
    pengingatSebelumMenit = pengingatSebelumMenit,
    durasiMenit = durasiMenit,
    hariKhusus = hariKhusus,
    catatan = catatan,
    jenisJadwal = runCatching { JenisJadwal.valueOf(jenisJadwal) }.getOrDefault(JenisJadwal.MINGGUAN),
    tanggal = tanggal,
    intervalHari = intervalHari
)

fun KelompokTugas.keEntitas(posisi: Int): KelompokEntity = KelompokEntity(
    id = id,
    posisi = posisi,
    judul = judul,
    hariPengulangan = hariPengulangan.toList(),
    isNotifAktif = isNotifAktif,
    tampilDiNotifikasi = tampilDiNotifikasi,
    durasiHari = durasiHari,
    waktuKadaluarsa = waktuKadaluarsa,
    indeksWarna = indeksWarna,
    urutanManual = urutanManual,
    jenisJadwal = jenisJadwal.name,
    tanggal = tanggal,
    intervalHari = intervalHari
)

fun ItemKegiatan.keEntitas(idKelompok: Int, posisi: Int): KegiatanEntity = KegiatanEntity(
    idKelompok = idKelompok,
    id = id,
    posisi = posisi,
    teks = teks,
    waktuJam = waktuJam,
    durasiMenit = durasiMenit,
    selesai = selesai,
    tidakSelesai = tidakSelesai,
    berlakuMulai = berlakuMulai,
    pengingatSebelumMenit = pengingatSebelumMenit,
    hariKhusus = hariKhusus.toList(),
    catatan = catatan,
    jenisJadwal = jenisJadwal.name,
    tanggal = tanggal,
    intervalHari = intervalHari
)
