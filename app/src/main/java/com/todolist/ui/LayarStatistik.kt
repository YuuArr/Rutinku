package com.todolist.ui

import android.app.Application
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.todolist.DataTugas
import com.todolist.DatabaseRutinku
import com.todolist.InfoModel
import com.todolist.PrediksiRisiko
import com.todolist.KegiatanTerlewat
import com.todolist.RepoRiwayat
import com.todolist.RingkasanHari
import com.todolist.data.RekapFokus
import com.todolist.ui.kaca.KartuKaca
import com.todolist.ui.tema.LocalGayaKaca
import com.todolist.ui.tema.Neon
import androidx.compose.ui.graphics.Brush
import com.todolist.data.RepoRutinitas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

data class DataStatistik(
    val persen7: Int?,
    val persen30: Int?,
    val streakTerbaik: Int,
    val deret7: List<Pair<Calendar, RingkasanHari?>>,
    val seringTerlewat: List<KegiatanTerlewat>,
    val streakKelompok: List<Pair<String, Int>>,
    val fokus7: List<RekapFokus>,
    val menitFokusHariIni: Int,
    val adaRiwayat: Boolean,
    val saran: List<String>,
    val infoModel: InfoModel
)

class StatistikViewModel(app: Application) : AndroidViewModel(app) {
    private val _data = MutableStateFlow<DataStatistik?>(null)
    val data: StateFlow<DataStatistik?> = _data.asStateFlow()

    fun muat() = viewModelScope.launch {
        val app = getApplication<Application>()
        val dao = DatabaseRutinku.ambil(app).riwayatDao()
        val kelompok = RepoRutinitas.ambil(app).semua()
        val dari30 = DataTugas.kunciTanggal(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -30) })
        val ringkasan30 = dao.ringkasanPerHari(dari30)
        val streak = RepoRiwayat.petaStreak(app, kelompok)
        val kemarin = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val deret7 = RepoRiwayat.deretHarian(ringkasan30, kemarin, 7)
        val fokusDao = DatabaseRutinku.ambil(app).fokusDao()
        val dari7 = DataTugas.kunciTanggal(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -6) })
        val dari90 = DataTugas.kunciTanggal(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -90) })
        val riwayat90 = dao.sejak(dari90)
        val rekapFokus30 = fokusDao.rekapSejak(dari30)
        val (saran, info) = withContext(Dispatchers.Default) {
            val hariIni = Calendar.getInstance()
            val info = PrediksiRisiko.prediksi(riwayat90, DataTugas.liniWaktuHariIni(kelompok, hariIni), hariIni).second
            PrediksiRisiko.saran(riwayat90.filter { it.tanggal >= dari30 }, kelompok, rekapFokus30) to info
        }
        _data.value = DataStatistik(
            persen7 = RepoRiwayat.persenSelesai(deret7.mapNotNull { it.second }),
            persen30 = RepoRiwayat.persenSelesai(ringkasan30),
            streakTerbaik = streak.values.maxOrNull() ?: 0,
            deret7 = deret7,
            seringTerlewat = dao.palingSeringTerlewat(dari30, 5),
            streakKelompok = kelompok.map { it.judul to (streak[it.id] ?: 0) }.sortedByDescending { it.second },
            fokus7 = fokusDao.rekapSejak(dari7),
            menitFokusHariIni = (fokusDao.detikPadaTanggal(DataTugas.kunciTanggal(Calendar.getInstance())) / 60).toInt(),
            adaRiwayat = ringkasan30.isNotEmpty(),
            saran = saran,
            infoModel = info
        )
    }
}

private val NAMA_HARI_SINGKAT = DataTugas.HARI_SEPEKAN.toMap()

/** Keterangan jujur tentang prediksi: data dari mana dan seberapa akurat. */
private fun teksInfoModel(info: InfoModel): String = buildString {
    append("Prediksi risiko dihitung di HP dari riwayatmu sendiri (tanpa internet). ")
    when {
        !info.aktif -> append("Data belum cukup untuk melatih model (${info.jumlahSampel}/${PrediksiRisiko.MIN_SAMPEL_MODEL}); memakai persentase terlewat terbaru.")
        info.akurasiUji != null -> append("Model: regresi logistik, ${info.jumlahSampel} sampel, akurasi uji ${info.akurasiUji}% (tebakan dasar ${info.akurasiDasar}%).")
        else -> append("Model: regresi logistik, ${info.jumlahSampel} sampel; akurasi diukur setelah ${PrediksiRisiko.MIN_SAMPEL_UJI} sampel.")
    }
}

@Composable
fun LayarStatistik(padding: PaddingValues, vm: StatistikViewModel = viewModel()) {
    val data by vm.data.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.muat() }
    val d = data
    if (d == null) {
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KartuAngka("7 hari", d.persen7?.let { "$it%" } ?: "–", Modifier.weight(1f))
                KartuAngka("30 hari", d.persen30?.let { "$it%" } ?: "–", Modifier.weight(1f))
                KartuAngka("Streak", "${d.streakTerbaik}", Modifier.weight(1f))
            }
        }
        item {
            KartuBagian("Selesai per hari (7 hari terakhir)") {
                GrafikMingguan(d.deret7)
                if (!d.adaRiwayat) {
                    Text(
                        "Riwayat akan muncul setelah hari pertama berakhir.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            KartuBagian("Rencana vs realisasi fokus (7 hari)") {
                Text(
                    "Hari ini fokus ${DataTugas.teksDurasi(d.menitFokusHariIni)}",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (d.fokus7.isEmpty()) {
                    Text(
                        "Belum ada sesi fokus. Mulai dari kartu \"Berikutnya\" di Hari ini.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                d.fokus7.forEach { BarisRealisasi(it) }
            }
        }
        item {
            KartuBagian("Saran untukmu") {
                if (d.saran.isEmpty()) {
                    Text(
                        if (d.adaRiwayat) "Belum ada yang perlu diubah. Pertahankan!" else "Saran muncul setelah beberapa hari riwayat terkumpul.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                d.saran.forEach { s ->
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.Outlined.Lightbulb, contentDescription = null,
                            tint = Neon.CentangCyan, modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(s, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text(
                    teksInfoModel(d.infoModel),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            KartuBagian("Paling sering terlewat (30 hari)") {
                if (d.seringTerlewat.isEmpty()) {
                    Text(
                        if (d.adaRiwayat) "Tidak ada kegiatan terlewat. Mantap!" else "Belum ada data.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                d.seringTerlewat.forEach { t -> BarisNilai("${t.namaKegiatan} · ${t.judulKelompok}", "${t.jumlah}×") }
            }
        }
        item {
            KartuBagian("Streak per rutinitas") {
                if (d.streakKelompok.isEmpty()) {
                    Text("Belum ada rutinitas.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                d.streakKelompok.forEach { (judul, s) -> BarisNilai(judul, if (s > 0) "$s hari" else "–") }
            }
        }
    }
}

@Composable
private fun KartuAngka(label: String, nilai: String, modifier: Modifier = Modifier) {
    KartuKaca(modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                nilai, style = MaterialTheme.typography.headlineSmall.copy(brush = Neon.gradasiAksen()),
                fontWeight = FontWeight.Bold
            )
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun KartuBagian(judul: String, isi: @Composable () -> Unit) {
    KartuKaca {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(judul, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
            isi()
        }
    }
}

@Composable
private fun BarisNilai(kiri: String, kanan: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(kiri, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(kanan, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
    }
}

@Composable
private fun GrafikMingguan(deret: List<Pair<Calendar, RingkasanHari?>>) {
    val warnaJalur = LocalGayaKaca.current.isiKartu
    val deskripsi = deret.joinToString(", ") { (hari, r) ->
        "${NAMA_HARI_SINGKAT[hari.get(Calendar.DAY_OF_WEEK)]} ${r?.let { "${it.selesai} dari ${it.total}" } ?: "tanpa data"}"
    }
    Column {
        Canvas(Modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = deskripsi }) {
            val lebarSlot = size.width / deret.size
            val lebarBatang = lebarSlot * 0.5f
            deret.forEachIndexed { i, (_, r) ->
                val x = i * lebarSlot + (lebarSlot - lebarBatang) / 2
                drawRoundRect(warnaJalur, Offset(x, 0f), Size(lebarBatang, size.height), CornerRadius(12f, 12f))
                val persen = r?.let { if (it.total == 0) 0f else it.selesai.toFloat() / it.total } ?: 0f
                if (persen > 0f) {
                    val tinggi = size.height * persen
                    drawRoundRect(
                        Brush.verticalGradient(listOf(Neon.Cyan, Neon.Ungu), startY = size.height - tinggi, endY = size.height),
                        Offset(x, size.height - tinggi), Size(lebarBatang, tinggi), CornerRadius(12f, 12f)
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth()) {
            deret.forEach { (hari, r) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        NAMA_HARI_SINGKAT[hari.get(Calendar.DAY_OF_WEEK)].orEmpty(),
                        style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center
                    )
                    Text(
                        r?.let { "${it.selesai}/${it.total}" } ?: "–",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun BarisRealisasi(r: RekapFokus) {
    val persen = r.persenRealisasi
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(r.namaKegiatan, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                persen?.let { "$it%" } ?: "–", fontWeight = FontWeight.SemiBold,
                color = if ((persen ?: 0) > 100) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
            )
        }
        BilahGradasi(((persen ?: 0) / 100f).coerceIn(0f, 1f), Modifier.fillMaxWidth().padding(vertical = 4.dp))
        Text(
            "${r.jumlahSesi} sesi · rata-rata ${DataTugas.teksDurasi(r.rataRataMenit)} dari rencana " +
                DataTugas.teksDurasi(if (r.jumlahSesi == 0) 0 else r.rencanaMenit / r.jumlahSesi),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Bilah progres bergradasi cyan → ungu di atas jalur kaca. */
@Composable
private fun BilahGradasi(nilai: Float, modifier: Modifier = Modifier) {
    val jalur = LocalGayaKaca.current.isiKartu
    Canvas(modifier.height(8.dp)) {
        val r = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(jalur, cornerRadius = r)
        if (nilai > 0f) drawRoundRect(Neon.gradasiAksen(), size = Size(size.width * nilai, size.height), cornerRadius = r)
    }
}
