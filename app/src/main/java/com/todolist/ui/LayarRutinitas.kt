package com.todolist.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todolist.DataTugas
import com.todolist.KelompokTugas
import com.todolist.kegiatanHariIni
import com.todolist.ui.tema.warnaAksen
import java.util.Calendar

@Composable
fun LayarRutinitas(vm: RutinkuViewModel, bukaDetail: (Int) -> Unit, padding: PaddingValues) {
    val daftar by vm.daftar.collectAsStateWithLifecycle()
    val streak by vm.streak.collectAsStateWithLifecycle()
    val sekarang by vm.sekarang.collectAsStateWithLifecycle()
    var akanDihapus by remember { mutableStateOf<KelompokTugas?>(null) }
    val semua = daftar

    if (semua == null) {
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    if (semua.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            KeadaanKosong("Belum ada rutinitas", "Ketuk \"Rutinitas baru\" untuk membuat rutinitas pagi, belajar, olahraga, dan lainnya.")
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 88.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(semua, key = { _, k -> k.id }) { i, k ->
            KartuRutinitas(
                kelompok = k, sekarang = sekarang, streak = streak[k.id] ?: 0,
                bisaNaik = i > 0, bisaTurun = i < semua.lastIndex,
                onBuka = { bukaDetail(k.id) },
                onAktif = { vm.aturAktif(k.id, it) },
                onTampilNotif = { vm.aturTampilNotif(k.id, !k.tampilDiNotifikasi) },
                onDuplikat = { vm.duplikat(k.id) },
                onHapus = { akanDihapus = k },
                onPindah = { vm.pindah(k.id, it) }
            )
        }
    }

    akanDihapus?.let { k ->
        KonfirmasiHapus(k.judul, onYa = { vm.hapus(k.id); akanDihapus = null }, onBatal = { akanDihapus = null })
    }
}

@Composable
fun KonfirmasiHapus(judul: String, onYa: () -> Unit, onBatal: () -> Unit) {
    AlertDialog(
        onDismissRequest = onBatal,
        title = { Text("Hapus rutinitas?") },
        text = { Text("\"$judul\" beserta semua kegiatannya akan dihapus. Riwayat yang sudah tercatat tetap disimpan.") },
        confirmButton = { TextButton(onClick = onYa) { Text("Hapus", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onBatal) { Text("Batal") } }
    )
}

@Composable
private fun KartuRutinitas(
    kelompok: KelompokTugas, sekarang: Calendar, streak: Int, bisaNaik: Boolean, bisaTurun: Boolean,
    onBuka: () -> Unit, onAktif: (Boolean) -> Unit, onTampilNotif: () -> Unit,
    onDuplikat: () -> Unit, onHapus: () -> Unit, onPindah: (Int) -> Unit
) {
    val hariIni = kelompok.kegiatanHariIni(sekarang)
    val selesai = hariIni.count { it.selesai }
    var menu by remember { mutableStateOf(false) }
    Card(
        onClick = onBuka,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TitikWarna(warnaAksen(kelompok.indeksWarna), 12)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        kelompok.judul, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${DataTugas.teksJadwalKelompok(kelompok)}  ·  ${kelompok.daftarKegiatan.size} kegiatan",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = kelompok.isNotifAktif, onCheckedChange = onAktif)
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = "Menu lainnya") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(if (kelompok.tampilDiNotifikasi) "Sembunyikan dari notifikasi" else "Tampilkan di notifikasi") },
                            leadingIcon = {
                                Icon(if (kelompok.tampilDiNotifikasi) Icons.Outlined.NotificationsOff else Icons.Outlined.Notifications, null)
                            },
                            onClick = { menu = false; onTampilNotif() }
                        )
                        if (bisaNaik) DropdownMenuItem(
                            text = { Text("Pindah ke atas") }, leadingIcon = { Icon(Icons.Outlined.ArrowUpward, null) },
                            onClick = { menu = false; onPindah(-1) }
                        )
                        if (bisaTurun) DropdownMenuItem(
                            text = { Text("Pindah ke bawah") }, leadingIcon = { Icon(Icons.Outlined.ArrowDownward, null) },
                            onClick = { menu = false; onPindah(1) }
                        )
                        DropdownMenuItem(
                            text = { Text("Duplikat") }, leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                            onClick = { menu = false; onDuplikat() }
                        )
                        DropdownMenuItem(
                            text = { Text("Hapus") }, leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                            onClick = { menu = false; onHapus() }
                        )
                    }
                }
            }
            if (kelompok.isNotifAktif && hariIni.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 12.dp)) {
                    LinearProgressIndicator(
                        progress = { selesai.toFloat() / hariIni.size },
                        modifier = Modifier.weight(1f).height(6.dp),
                        color = warnaAksen(kelompok.indeksWarna),
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        drawStopIndicator = {}
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("$selesai/${hariIni.size}", style = MaterialTheme.typography.labelMedium)
                }
            }
            val penanda = buildList {
                if (streak > 0) add("streak")
                if (!kelompok.tampilDiNotifikasi) add("senyap")
            }
            if (penanda.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (streak > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.LocalFireDepartment, null,
                                tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.padding(end = 2.dp)
                            )
                            Text("$streak hari berturut-turut", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                    if (!kelompok.tampilDiNotifikasi) {
                        Label(
                            "Tanpa notifikasi", MaterialTheme.colorScheme.surfaceContainerHighest,
                            MaterialTheme.colorScheme.onSurfaceVariant, Modifier.align(Alignment.CenterVertically)
                        )
                    }
                }
            }
        }
    }
}
