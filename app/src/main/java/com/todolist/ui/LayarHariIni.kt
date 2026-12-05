package com.todolist.ui

import android.content.ActivityNotFoundException
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todolist.AcaraKalender
import com.todolist.DataTugas
import com.todolist.Kalender
import com.todolist.PrediksiRisiko
import com.todolist.Risiko
import com.todolist.DataTugas.StatusKegiatan
import com.todolist.Fokus
import com.todolist.KeadaanFokus
import kotlinx.coroutines.delay
import com.todolist.ui.tema.warnaAksen
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun LayarHariIni(vm: RutinkuViewModel, bukaDetail: (Int) -> Unit, bukaFokus: (Int, Int) -> Unit, padding: PaddingValues) {
    val daftar by vm.daftar.collectAsStateWithLifecycle()
    val sekarang by vm.sekarang.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val fokus by Fokus.keadaan(context).collectAsStateWithLifecycle()
    val acara by vm.acara.collectAsStateWithLifecycle()
    val risiko by vm.risiko.collectAsStateWithLifecycle()
    val semua = daftar
    if (semua == null) {
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val lini = remember(semua, sekarang) { DataTugas.liniWaktuHariIni(semua, sekarang) }
    val berikutnya = remember(lini, sekarang) { DataTugas.kegiatanBerikutnya(lini, sekarang) }
    val selesai = lini.count { it.kegiatan.selesai }
    val gabungan = remember(lini, acara, sekarang) { gabungLini(lini, acara, sekarang) }

    LazyColumn(
        contentPadding = PaddingValues(
            top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 24.dp
        ),
        modifier = Modifier.fillMaxSize()
    ) {
        item { KepalaHariIni(sekarang, selesai, lini.size) }
        fokus?.let { f -> item { KartuSesiFokus(f) { bukaFokus(-1, -1) } } }
        item { KolomTambahCepat(semua, vm::tambahCepat, Modifier.padding(bottom = 8.dp)) }
        if (berikutnya != null) {
            item {
                KartuBerikutnya(
                    berikutnya, sekarang, risiko[berikutnya.kelompok.id to berikutnya.kegiatan.id],
                    onSelesai = { vm.tandai(berikutnya.kelompok.id, berikutnya.kegiatan.id, true) },
                    onFokus = { bukaFokus(berikutnya.kelompok.id, berikutnya.kegiatan.id) },
                    onBuka = { bukaDetail(berikutnya.kelompok.id) }
                )
            }
        }
        if (lini.isEmpty() && acara.isEmpty()) {
            item {
                KeadaanKosong(
                    if (semua.isEmpty()) "Belum ada rutinitas" else "Hari ini kosong",
                    if (semua.isEmpty()) "Buat rutinitas pertama di tab Rutinitas, atau ketik di kolom tambah cepat."
                    else "Tidak ada kegiatan terjadwal untuk hari ini."
                )
            }
        } else {
            item {
                Text(
                    "Lini waktu", style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp)
                )
            }
            items(gabungan, key = { it.kunci }) { baris ->
                when (baris) {
                    is BarisLini.Kegiatan -> BarisKegiatan(
                        kegiatan = baris.item.kegiatan,
                        status = DataTugas.statusKegiatan(baris.item.kegiatan, sekarang),
                        onCentang = { vm.tandai(baris.item.kelompok.id, baris.item.kegiatan.id, it) },
                        keterangan = baris.item.kelompok.judul,
                        warnaKeterangan = warnaAksen(baris.item.kelompok.indeksWarna),
                        bentrok = baris.bentrok,
                        risiko = risiko[baris.item.kelompok.id to baris.item.kegiatan.id],
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    is BarisLini.Acara -> BarisAcara(baris.acara, sekarang) {
                        try {
                            context.startActivity(Kalender.intentBuka(baris.acara))
                        } catch (_: ActivityNotFoundException) { }
                    }
                }
            }
        }
    }
}

/** Baris lini waktu Hari ini: kegiatan rutinitas atau acara kalender. */
private sealed interface BarisLini {
    val kunci: String
    val urutan: String

    data class Kegiatan(val item: DataTugas.KegiatanTerjadwal, val bentrok: String?) : BarisLini {
        override val kunci get() = "k-${item.kelompok.id}-${item.kegiatan.id}"
        override val urutan get() = item.kegiatan.waktuJam.ifEmpty { "99:99" }
    }

    data class Acara(val acara: AcaraKalender, val awalHari: Long) : BarisLini {
        override val kunci get() = "a-${acara.idAcara}-${acara.mulai}"
        override val urutan get() = if (acara.seharian) "" else Kalender.jam(maxOf(acara.mulai, awalHari))
    }
}

private fun gabungLini(lini: List<DataTugas.KegiatanTerjadwal>, acara: List<AcaraKalender>, sekarang: Calendar): List<BarisLini> {
    val awalHari = (sekarang.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    return (lini.map { BarisLini.Kegiatan(it, Kalender.cariBentrok(it.kegiatan, acara, sekarang)?.judul) } +
        acara.map { BarisLini.Acara(it, awalHari) }).sortedBy { it.urutan }
}

@Composable
private fun BarisAcara(acara: AcaraKalender, sekarang: Calendar, onBuka: () -> Unit) {
    val lewat = !acara.seharian && acara.selesai < sekarang.timeInMillis
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onBuka).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.width(52.dp)) {
            Text(
                if (acara.seharian) "Seharian" else Kalender.jam(acara.mulai),
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!acara.seharian) Text(
                Kalender.jam(acara.selesai), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                acara.judul, style = MaterialTheme.typography.bodyLarge, maxLines = 2,
                color = if (lewat) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TitikWarna(Color(acara.warna), 8)
                Spacer(Modifier.width(6.dp))
                Text(
                    "Kalender · ${acara.namaKalender}",style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                )
            }
        }
        Icon(
            Icons.Outlined.Event, contentDescription = "Acara kalender", tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, end = 12.dp)
        )
    }
}

@Composable
private fun KepalaHariIni(sekarang: Calendar, selesai: Int, total: Int) {
    val formatTanggal = remember { SimpleDateFormat("EEEE, d MMMM", Locale.forLanguageTag("id-ID")) }
    val jam = sekarang.get(Calendar.HOUR_OF_DAY)
    val sapaan = when (jam) {
        in 4..10 -> "Selamat pagi"
        in 11..14 -> "Selamat siang"
        in 15..17 -> "Selamat sore"
        else -> "Selamat malam"
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(formatTanggal.format(sekarang.time), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(sapaan, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text(
                when {
                    total == 0 -> "Tidak ada kegiatan hari ini"
                    selesai == total -> "Semua kegiatan beres"
                    else -> "${total - selesai} kegiatan tersisa"
                },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        CincinProgres(selesai, total)
    }
}

@Composable
fun CincinProgres(selesai: Int, total: Int, ukuran: Int = 72) {
    Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { if (total == 0) 0f else selesai.toFloat() / total },
            modifier = Modifier.size(ukuran.dp),
            strokeWidth = 7.dp,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
        Text(
            if (total == 0) "–" else "${selesai * 100 / total}%",
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun KartuBerikutnya(
    item: DataTugas.KegiatanTerjadwal, sekarang: Calendar, risiko: Risiko?,
    onSelesai: () -> Unit, onFokus: () -> Unit, onBuka: () -> Unit
) {
    val status = DataTugas.statusKegiatan(item.kegiatan, sekarang)
    Card(
        onClick = onBuka,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                if (status == StatusKegiatan.BERLANGSUNG) "Sedang berlangsung" else "Berikutnya",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(Modifier.height(4.dp))
            Text(
                item.kegiatan.nama, style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                listOf(DataTugas.teksRentangJam(item.kegiatan), item.kelompok.judul).filter { it.isNotEmpty() }.joinToString("  ·  "),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            if (risiko != null && risiko.peluang >= PrediksiRisiko.AMBANG_RAWAN) {
                Spacer(Modifier.height(8.dp))
                Label(
                    "Rawan terlewat · ${risiko.alasan}",
                    MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f))
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onFokus) {
                    Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mulai fokus")
                }
                FilledTonalButton(onClick = onSelesai) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Selesai")
                }
            }
        }
    }
}

@Composable
private fun KartuSesiFokus(k: KeadaanFokus, onBuka: () -> Unit) {
    var kini by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(k) {
        while (true) {
            kini = System.currentTimeMillis()
            if (k.dijeda) break
            delay(1_000)
        }
    }
    Card(
        onClick = onBuka,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (k.dijeda) "Fokus dijeda" else "Sedang fokus", style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(k.namaKegiatan, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
            }
            Text(
                Fokus.teksDurasiJam(k.msSisa(kini)), style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
    }
}