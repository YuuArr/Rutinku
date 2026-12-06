package com.todolist.ui

import com.todolist.ui.kaca.KartuKaca
import com.todolist.ui.kaca.TombolGradasi
import com.todolist.ui.tema.LocalGayaKaca
import com.todolist.ui.tema.Neon
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todolist.DataTugas
import com.todolist.Fokus
import com.todolist.KeadaanFokus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PILIHAN_MENIT = listOf(15, 25, 30, 45, 60, 90)

/**
 * Mode fokus. Tanpa sesi berjalan: layar persiapan untuk kegiatan [idKelompok]/[idKegiatan].
 * Dengan sesi berjalan: penghitung waktu, jeda/lanjut, selesai.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayarFokus(vm: RutinkuViewModel, idKelompok: Int, idKegiatan: Int, kembali: () -> Unit) {
    val context = LocalContext.current
    val keadaan by Fokus.keadaan(context).collectAsStateWithLifecycle()
    val gulirBilah = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(gulirBilah.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = warnaBilahKaca(), scrollBehavior = gulirBilah,
                title = { Text("Mode fokus", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = kembali) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Kembali") } }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val k = keadaan
            if (k != null) SesiBerjalan(k, kembali) else PersiapanFokus(vm, idKelompok, idKegiatan, kembali)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PersiapanFokus(vm: RutinkuViewModel, idKelompok: Int, idKegiatan: Int, kembali: () -> Unit) {
    val context = LocalContext.current
    val daftar by vm.daftar.collectAsStateWithLifecycle()
    val kelompok = daftar?.find { it.id == idKelompok }
    val kegiatan = kelompok?.daftarKegiatan?.find { it.id == idKegiatan }
    if (daftar == null) return
    if (kelompok == null || kegiatan == null) {
        KeadaanKosong("Pilih kegiatan dulu", "Buka mode fokus dari kartu \"Berikutnya\" di Hari ini atau dari detail rutinitas.")
        return
    }
    var menit by remember { mutableIntStateOf(kegiatan.durasiMenit.takeIf { it > 0 } ?: Fokus.MENIT_BAWAAN) }
    var pakaiDnd by remember { mutableStateOf(false) }
    var bisaDnd by remember { mutableStateOf(Fokus.bisaDnd(context)) }
    LifecycleResumeEffect(Unit) {
        bisaDnd = Fokus.bisaDnd(context)
        onPauseOrDispose { }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text(kelompok.judul, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
        Text(kegiatan.nama, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        if (kegiatan.durasiMenit > 0) {
            Text(
                "Rencana ${DataTugas.teksDurasi(kegiatan.durasiMenit)} (${DataTugas.teksRentangJam(kegiatan)})",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(24.dp))
        Text("Lama fokus", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (PILIHAN_MENIT + listOfNotNull(kegiatan.durasiMenit.takeIf { it > 0 && it !in PILIHAN_MENIT })).sorted().forEach { m ->
                ChipWarna(DataTugas.teksDurasi(m), MaterialTheme.colorScheme.secondary, menit == m) { menit = m }
            }
        }
        Spacer(Modifier.height(16.dp))
        KartuKaca { ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            headlineContent = { Text("Jangan Ganggu selama fokus") },
            supportingContent = {
                Text(if (bisaDnd) "Notifikasi lain dibisukan sampai sesi selesai" else "Perlu izin akses Jangan Ganggu")
            },
            trailingContent = {
                if (bisaDnd) Switch(checked = pakaiDnd, onCheckedChange = { pakaiDnd = it })
                else TextButton(onClick = {
                    try {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                    } catch (_: Exception) { }
                }) { Text("Beri izin") }
            }
        ) }
        Spacer(Modifier.height(24.dp))
        TombolGradasi(
            "Mulai fokus ${DataTugas.teksDurasi(menit)}", Icons.Outlined.PlayArrow,
            onClick = { Fokus.mulai(context, kelompok, kegiatan, menit, pakaiDnd) },
            modifier = Modifier.fillMaxWidth().height(52.dp)
        )
        TextButton(onClick = kembali, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Batal") }
    }
}

@Composable
private fun SesiBerjalan(k: KeadaanFokus, kembali: () -> Unit) {
    val context = LocalContext.current
    val cakupan = rememberCoroutineScope()
    var kini by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var konfirmasiBatal by remember { mutableStateOf(false) }
    LaunchedEffect(k.dijeda) {
        while (true) {
            kini = System.currentTimeMillis()
            if (k.dijeda) break
            delay(1_000)
        }
    }
    val sisa = k.msSisa(kini)
    val target = k.targetMenit * 60_000f
    val kemajuan = (k.msFokus(kini) / target).coerceIn(0f, 1f)
    val lewat = sisa < 0
    val warna = if (lewat) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
    val jalur = LocalGayaKaca.current.isiKartu

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(k.judulKelompok, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
        Text(k.namaKegiatan, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(32.dp))
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(260.dp)) {
            Canvas(Modifier.fillMaxSize().semantics { contentDescription = "Sisa waktu ${Fokus.teksDurasiJam(sisa)}" }) {
                val tebal = 16.dp.toPx()
                val gaya = Stroke(width = tebal, cap = StrokeCap.Round)
                drawArc(jalur, 0f, 360f, false, style = gaya, topLeft = Offset(tebal / 2, tebal / 2),
                    size = Size(size.width - tebal, size.height - tebal))
                drawArc(
                    if (lewat) Brush.sweepGradient(listOf(Neon.MerahMuda, Neon.Ungu, Neon.MerahMuda))
                    else Brush.sweepGradient(listOf(Neon.Cyan, Neon.Ungu, Neon.Cyan)),
                    -90f, 360f * kemajuan, false, style = gaya, topLeft = Offset(tebal / 2, tebal / 2),
                    size = Size(size.width - tebal, size.height - tebal)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Fokus.teksDurasiJam(sisa), fontSize = 52.sp, fontWeight = FontWeight.Light, color = warna)
                Text(
                    when {
                        k.dijeda -> "Dijeda"
                        sisa < 0 -> "Lewat target"
                        else -> "dari ${DataTugas.teksDurasi(k.targetMenit)}"
                    },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(32.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilledTonalButton(onClick = { if (k.dijeda) Fokus.lanjut(context) else Fokus.jeda(context) }) {
                Icon(if (k.dijeda) Icons.Outlined.PlayArrow else Icons.Outlined.Pause, null)
                Spacer(Modifier.width(6.dp))
                Text(if (k.dijeda) "Lanjut" else "Jeda")
            }
            OutlinedButton(onClick = { Fokus.tambahMenit(context, 5) }) { Text("+5 menit") }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { cakupan.launch { Fokus.selesai(context, tandaiSelesai = true); kembali() } },
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Icon(Icons.Outlined.Check, null)
            Spacer(Modifier.width(8.dp))
            Text("Selesai & tandai kegiatan")
        }
        TextButton(onClick = { cakupan.launch { Fokus.selesai(context, tandaiSelesai = false); kembali() } }) {
            Text("Akhiri tanpa menandai")
        }
        TextButton(onClick = { konfirmasiBatal = true }) {
            Text("Batalkan sesi", color = MaterialTheme.colorScheme.error)
        }
        if (k.pakaiDnd) {
            Text(
                "Jangan Ganggu aktif selama sesi", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (konfirmasiBatal) {
        AlertDialog(
            onDismissRequest = { konfirmasiBatal = false },
            title = { Text("Batalkan sesi?") },
            text = { Text("Waktu fokus sesi ini tidak akan dicatat.") },
            confirmButton = { TextButton(onClick = { konfirmasiBatal = false; Fokus.batal(context); kembali() }) { Text("Batalkan sesi") } },
            dismissButton = { TextButton(onClick = { konfirmasiBatal = false }) { Text("Lanjut fokus") } }
        )
    }
}
