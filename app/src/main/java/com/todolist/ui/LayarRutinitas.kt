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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todolist.DataTugas
import com.todolist.KelompokTugas
import com.todolist.kegiatanHariIni
import com.todolist.ui.kaca.CincinProgres
import com.todolist.ui.kaca.KartuKaca
import com.todolist.ui.kaca.munculBertahap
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
    val (lewat, berlaku) = semua.partition { it.sudahLewat(sekarang) }
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 88.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(berlaku, key = { _, k -> k.id }) { i, k ->
            KartuRutinitas(
                kelompok = k, sekarang = sekarang, streak = streak[k.id] ?: 0,
                bisaNaik = i > 0, bisaTurun = i < berlaku.lastIndex,
                onBuka = { bukaDetail(k.id) },
                onAktif = { vm.aturAktif(k.id, it) },
                onTampilNotif = { vm.aturTampilNotif(k.id, !k.tampilDiNotifikasi) },
                onDuplikat = { vm.duplikat(k.id) },
                onHapus = { akanDihapus = k },
                onPindah = { vm.pindah(k.id, it) },
                modifier = Modifier.munculBertahap(i)
            )
        }
        if (lewat.isNotEmpty()) {
            item(key = "judul-lewat") { JudulBagianKaca("Sudah lewat", Modifier.padding(start = 0.dp)) }
            items(lewat, key = { it.id }) { k ->
                // Rutinitas satu tanggal yang tanggalnya lewat: disimpan, pudar; ketuk untuk ubah tanggal / hapus
                KartuKaca(onClick = { bukaDetail(k.id) }, modifier = Modifier.fillMaxWidth().alpha(0.5f)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        TitikWarna(warnaAksen(k.indeksWarna))
                        Spacer(Modifier.width(12.dp))
                        Text(k.judul, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(DataTugas.teksJadwalKelompok(k), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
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
    onDuplikat: () -> Unit, onHapus: () -> Unit, onPindah: (Int) -> Unit, modifier: Modifier = Modifier
) {
    val hariIni = kelompok.kegiatanHariIni(sekarang)
    val selesai = hariIni.count { it.selesai }
    var menu by remember { mutableStateOf(false) }
    val aksen = warnaAksen(kelompok.indeksWarna)
    KartuKaca(onClick = onBuka, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (kelompok.isNotifAktif && hariIni.isNotEmpty()) {
                    CincinProgres(
                        selesai, hariIni.size, 46.dp, warna = aksen, warnaJalur = aksen.copy(alpha = 0.2f),
                        warnaTeks = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) { TitikWarna(aksen.copy(alpha = 0.6f), 14) }
                }
                Spacer(Modifier.width(12.dp))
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
