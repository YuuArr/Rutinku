package com.todolist.ui

import com.todolist.asisten.namaHari
import android.content.ActivityNotFoundException
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todolist.AcaraKalender
import com.todolist.DataTugas
import com.todolist.DataTugas.StatusKegiatan
import com.todolist.Fokus
import com.todolist.KeadaanFokus
import com.todolist.Kalender
import com.todolist.KelompokTugas
import com.todolist.PrediksiRisiko
import com.todolist.Risiko
import com.todolist.ui.kaca.CincinProgres
import com.todolist.ui.kaca.KartuKaca
import com.todolist.ui.kaca.TombolGradasi
import com.todolist.ui.kaca.munculBertahap
import com.todolist.ui.tema.LocalAnimasiDekoratif
import com.todolist.ui.tema.LocalGayaKaca
import com.todolist.ui.tema.Neon
import com.todolist.ui.tema.warnaAksen
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Sapaan menurut jam (tanpa ikon/emoji). */
fun sapaan(jam: Int): String = when (jam) {
    in 4..10 -> "Selamat pagi"
    in 11..14 -> "Selamat siang"
    in 15..17 -> "Selamat sore"
    else -> "Selamat malam"
}

/** Saring lini waktu ke satu rutinitas ([idKelompok] null = semua). Acara kalender selalu ikut. */
internal fun saringLini(baris: List<BarisLini>, idKelompok: Int?): List<BarisLini> =
    if (idKelompok == null) baris
    else baris.filter { it !is BarisLini.Kegiatan || it.item.kelompok.id == idKelompok }

/** Tinggi bagian header di bawah status bar; kartu Berikutnya menumpuk [TUMPUK_HEADER] ke atasnya. */
private val TINGGI_HEADER = 184.dp
private val TUMPUK_HEADER = 44.dp

@Composable
fun LayarHariIni(vm: RutinkuViewModel, bukaDetail: (Int) -> Unit, bukaFokus: (Int, Int) -> Unit, padding: PaddingValues) {
    val daftar by vm.daftar.collectAsStateWithLifecycle()
    val sekarang by vm.sekarang.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val fokus by Fokus.keadaan(context).collectAsStateWithLifecycle()
    val acara by vm.acara.collectAsStateWithLifecycle()
    val risiko by vm.risiko.collectAsStateWithLifecycle()
    val pengganti by vm.pengganti.collectAsStateWithLifecycle()
    val saran by vm.saran.collectAsStateWithLifecycle()
    var saringan by rememberSaveable { mutableStateOf<Int?>(null) }
    val semua = daftar
    if (semua == null) {
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val lini = remember(semua, sekarang, pengganti) { DataTugas.liniWaktuHariIni(semua, sekarang, pengganti) }
    val berikutnya = remember(lini, sekarang) { DataTugas.kegiatanBerikutnya(lini, sekarang) }
    val selesai = lini.count { it.kegiatan.selesai }
    val gabungan = remember(lini, acara, sekarang) { gabungLini(lini, acara, sekarang) }
    val kelompokLini = remember(lini) { lini.map { it.kelompok }.distinctBy { it.id } }
    // Saringan yang rutinitasnya sudah tidak ada di lini hari ini dianggap "Semua"
    val saringanAktif = saringan?.takeIf { id -> kelompokLini.any { it.id == id } }
    val tampil = remember(gabungan, saringanAktif) { saringLini(gabungan, saringanAktif) }
    val tanggalHariIni = DataTugas.kunciTanggal(sekarang)
    val agenda = remember(semua, tanggalHariIni, pengganti, saringanAktif) {
        DataTugas.agendaMendatang(semua, sekarang, pengganti)
            .map { (hari, isi) -> hari to isi.filter { saringanAktif == null || it.kelompok.id == saringanAktif } }
            .filter { it.second.isNotEmpty() }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 24.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "kepala") {
            KepalaDanBerikutnya(
                sekarang, selesai, lini.size, berikutnya,
                risiko = berikutnya?.let { risiko[it.kelompok.id to it.kegiatan.id] },
                onSelesai = { b -> vm.tandai(b.kelompok.id, b.kegiatan.id, true) },
                onFokus = { b -> bukaFokus(b.kelompok.id, b.kegiatan.id) },
                onBuka = { b -> bukaDetail(b.kelompok.id) }
            )
        }
        if (saran.saran.isNotEmpty()) {
            item(key = "saran") { KartuSaran(saran.saran, saran.cuaca, vm::jalankanSaran, vm::abaikanSaran) }
        }
        fokus?.let { f -> item(key = "fokus") { KartuSesiFokus(f) { bukaFokus(-1, -1) } } }
        item(key = "tambah") {
            val asisten = AsistenTambahCepat(
                jalankan = vm::jalankanPerintah,
                pahamiAi = if (vm.aiTersedia()) vm::pahamiDenganAi else null,
                mintaPersetujuan = if (vm.perluPersetujuanAi()) vm::tampilkanPersetujuanAi else null
            )
            KolomTambahCepat(semua, vm::tambahCepat, Modifier.padding(top = 8.dp, bottom = 4.dp), asisten = asisten)
        }
        if (kelompokLini.size >= 2) {
            item(key = "chip") { ChipRutinitas(kelompokLini, saringanAktif) { saringan = it } }
        }
        if (lini.isEmpty() && acara.isEmpty()) {
            item(key = "kosong") {
                KeadaanKosong(
                    if (semua.isEmpty()) "Belum ada rutinitas" else "Hari ini kosong",
                    if (semua.isEmpty()) "Buat rutinitas pertama di tab Rutinitas, atau ketik di kolom tambah cepat."
                    else "Tidak ada kegiatan terjadwal untuk hari ini."
                )
            }
        } else {
            item(key = "judul-lini") {
                Text(
                    "Lini waktu", style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp)
                )
            }
            itemsIndexed(tampil, key = { _, b -> b.kunci }) { i, baris ->
                val m = Modifier.munculBertahap(i)
                when (baris) {
                    is BarisLini.Kegiatan -> BarisKegiatan(
                        kegiatan = baris.item.kegiatan,
                        status = DataTugas.statusKegiatan(baris.item.kegiatan, sekarang),
                        onCentang = { vm.tandai(baris.item.kelompok.id, baris.item.kegiatan.id, it) },
                        keterangan = baris.item.kelompok.judul +
                            (baris.item.pindahanDari?.let { " · Pindahan dari $it" } ?: ""),
                        warnaKeterangan = warnaAksen(baris.item.kelompok.indeksWarna),
                        bentrok = baris.bentrok,
                        risiko = risiko[baris.item.kelompok.id to baris.item.kegiatan.id],
                        modifier = m
                    )
                    is BarisLini.Acara -> BarisAcara(baris.acara, sekarang, m) {
                        try {
                            context.startActivity(Kalender.intentBuka(baris.acara))
                        } catch (_: ActivityNotFoundException) { }
                    }
                }
            }
        }
        // Agenda hari-hari berikutnya: pindahan ke hari lain langsung terlihat di harinya
        if (agenda.isNotEmpty()) {
            item(key = "judul-agenda") {
                Text(
                    "Hari berikutnya", style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 2.dp)
                )
            }
            val kunciBesok = DataTugas.kunciTanggal((sekarang.clone() as Calendar).apply { add(Calendar.DATE, 1) })
            agenda.forEach { (hari, isi) ->
                val kunciHari = DataTugas.kunciTanggal(hari)
                item(key = "agenda-$kunciHari") {
                    Text(
                        (if (kunciHari == kunciBesok) "Besok · " else "") +
                            namaHari(kunciHari) + ", " + DataTugas.teksTanggalPendek(hari),
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 2.dp)
                    )
                }
                isi.forEach { t ->
                    item(key = "agenda-$kunciHari-${t.kelompok.id}-${t.kegiatan.id}") { BarisAgenda(t) }
                }
            }
        }
    }
}

/** Satu kegiatan di agenda hari berikutnya (hanya dilihat, tanpa centang). */
@Composable
private fun BarisAgenda(t: DataTugas.KegiatanTerjadwal) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp)
    ) {
        Text(
            t.kegiatan.waktuJam.ifEmpty { "—" }, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(52.dp)
        )
        TitikWarna(warnaAksen(t.kelompok.indeksWarna), 8)
        Column(Modifier.padding(start = 10.dp)) {
            Text(t.kegiatan.nama, style = MaterialTheme.typography.bodyMedium)
            Text(
                t.kelompok.judul + (t.pindahanDari?.let { " · Pindahan dari $it" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = if (t.pindahanDari != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Baris lini waktu Hari ini: kegiatan rutinitas atau acara kalender. */
internal sealed interface BarisLini {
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
private fun ChipRutinitas(kelompok: List<KelompokTugas>, terpilih: Int?, onPilih: (Int?) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 8.dp)
    ) {
        item { ChipWarna("Semua", MaterialTheme.colorScheme.secondary, terpilih == null) { onPilih(null) } }
        items(kelompok, key = { it.id }) { k ->
            ChipWarna(k.judul, warnaAksen(k.indeksWarna), terpilih == k.id) { onPilih(k.id) }
        }
    }
}

@Composable
private fun BarisAcara(acara: AcaraKalender, sekarang: Calendar, modifier: Modifier, onBuka: () -> Unit) {
    val lewat = !acara.seharian && acara.selesai < sekarang.timeInMillis
    KartuKaca(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        onClick = onBuka, bentuk = RoundedCornerShape(18.dp)
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(56.dp)) {
                Text(
                    if (acara.seharian) "Seharian" else Kalender.jam(acara.mulai),
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!acara.seharian) Text(
                    Kalender.jam(acara.selesai), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    acara.judul, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 2,
                    color = if (lewat) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TitikWarna(Color(acara.warna), 8)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Kalender · ${acara.namaKalender}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                    )
                }
            }
            Icon(
                Icons.Outlined.Event, contentDescription = "Acara kalender", tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

/** Header gradasi (tanggal, sapaan, sisa kegiatan, cincin) + kartu Berikutnya yang menumpuk di atasnya. */
@Composable
private fun KepalaDanBerikutnya(
    sekarang: Calendar,
    selesai: Int,
    total: Int,
    berikutnya: DataTugas.KegiatanTerjadwal?,
    risiko: Risiko?,
    onSelesai: (DataTugas.KegiatanTerjadwal) -> Unit,
    onFokus: (DataTugas.KegiatanTerjadwal) -> Unit,
    onBuka: (DataTugas.KegiatanTerjadwal) -> Unit
) {
    val atas = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(Modifier.fillMaxWidth()) {
        HeaderGradasi(sekarang, selesai, total, Modifier.fillMaxWidth().height(atas + TINGGI_HEADER + if (berikutnya != null) 0.dp else 12.dp), atas)
        if (berikutnya != null) {
            KartuBerikutnya(
                berikutnya, sekarang, risiko,
                onSelesai = { onSelesai(berikutnya) }, onFokus = { onFokus(berikutnya) }, onBuka = { onBuka(berikutnya) },
                modifier = Modifier.padding(top = atas + TINGGI_HEADER - TUMPUK_HEADER)
            )
        }
    }
}

@Composable
private fun HeaderGradasi(sekarang: Calendar, selesai: Int, total: Int, modifier: Modifier, atas: Dp) {
    val formatTanggal = remember { SimpleDateFormat("EEEE, d MMMM", Locale.forLanguageTag("id-ID")) }
    val geser = if (LocalAnimasiDekoratif.current) {
        val t by rememberInfiniteTransition(label = "header").animateFloat(
            0f, 1f, infiniteRepeatable(tween(8_000, easing = LinearEasing), RepeatMode.Reverse), label = "geser-header"
        )
        t
    } else 0.3f
    Box(
        modifier
            .clip(RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp))
            .drawBehind { drawRect(Neon.gradasiHeader(geser, size.width, size.height)) }
            .padding(top = atas)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    formatTanggal.format(sekarang.time), style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.9f), maxLines = 1
                )
                Text(
                    sapaan(sekarang.get(Calendar.HOUR_OF_DAY)), style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    when {
                        total == 0 -> "Tidak ada kegiatan hari ini"
                        selesai == total -> "Semua kegiatan beres"
                        else -> "${total - selesai} kegiatan tersisa"
                    },
                    style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f), maxLines = 1
                )
            }
            Spacer(Modifier.width(12.dp))
            CincinProgres(selesai, total)
        }
    }
}

@Composable
private fun KartuBerikutnya(
    item: DataTugas.KegiatanTerjadwal, sekarang: Calendar, risiko: Risiko?,
    onSelesai: () -> Unit, onFokus: () -> Unit, onBuka: () -> Unit, modifier: Modifier
) {
    val status = DataTugas.statusKegiatan(item.kegiatan, sekarang)
    val gaya = LocalGayaKaca.current
    KartuKaca(
        onClick = onBuka, sorot = true,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                if (status == StatusKegiatan.BERLANGSUNG) "SEDANG BERLANGSUNG" else "BERIKUTNYA",
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(Modifier.height(4.dp))
            Text(item.kegiatan.nama, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                listOf(DataTugas.teksRentangJam(item.kegiatan), item.kelompok.judul).filter { it.isNotEmpty() }.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (risiko != null && risiko.peluang >= PrediksiRisiko.AMBANG_RAWAN) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "⚠ Rawan terlewat · ${risiko.alasan}", style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold, color = gaya.teksRawan
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TombolGradasi("Mulai fokus", Icons.Outlined.Timer, onFokus, Modifier.weight(1f))
                FilledTonalButton(onClick = onSelesai, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Selesai", fontWeight = FontWeight.Bold)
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
    KartuKaca(onClick = onBuka, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Timer, contentDescription = null, tint = Neon.MerahMuda)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (k.dijeda) "Fokus dijeda" else "Sedang fokus", style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.tertiary
                )
                Text(k.namaKegiatan, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Text(Fokus.teksDurasiJam(k.msSisa(kini)), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
}
