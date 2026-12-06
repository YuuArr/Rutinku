package com.todolist.ui

import com.todolist.ui.kaca.CincinProgres
import com.todolist.ui.kaca.KartuKaca
import com.todolist.ui.kaca.munculBertahap
import com.todolist.ui.tema.LocalGayaKaca
import com.todolist.ui.tema.Neon
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todolist.DataTugas
import com.todolist.DataTugas.StatusKegiatan
import com.todolist.kegiatanHariIni
import com.todolist.ui.tema.warnaAksen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class Saring(val label: String) { SEMUA("Semua"), TERSISA("Tersisa"), SELESAI("Selesai"), TERLEWAT("Terlewat") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayarDetail(vm: RutinkuViewModel, id: Int, kembali: () -> Unit, ubah: (Int) -> Unit, fokus: (Int) -> Unit) {
    val daftar by vm.daftar.collectAsStateWithLifecycle()
    val sekarang by vm.sekarang.collectAsStateWithLifecycle()
    val kelompok = daftar?.find { it.id == id }
    var menu by remember { mutableStateOf(false) }
    var konfirmasiHapus by remember { mutableStateOf(false) }
    var saring by rememberSaveable { mutableStateOf(Saring.SEMUA) }

    // Kelompok dihapus (dari sini atau tempat lain): kembali
    LaunchedEffect(daftar, kelompok) { if (daftar != null && kelompok == null) kembali() }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = warnaBilahKaca(),
                title = { Text(kelompok?.judul.orEmpty(), maxLines = 1, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = kembali) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Kembali") } },
                actions = {
                    IconButton(onClick = { ubah(id) }) { Icon(Icons.Outlined.Edit, "Ubah") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "Menu lainnya") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Ulangi progres hari ini") }, leadingIcon = { Icon(Icons.Outlined.RestartAlt, null) },
                                onClick = { menu = false; vm.reset(id) }
                            )
                            DropdownMenuItem(
                                text = { Text("Duplikat") }, leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                                onClick = { menu = false; vm.duplikat(id) }
                            )
                            DropdownMenuItem(
                                text = { Text("Hapus") }, leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                                onClick = { menu = false; konfirmasiHapus = true }
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (kelompok == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        val hariIni = kelompok.kegiatanHariIni(sekarang)
        val status = hariIni.associate { it.id to DataTugas.statusKegiatan(it, sekarang) }
        val selesai = status.values.count { it == StatusKegiatan.SELESAI }
        val terlewat = status.values.count { it == StatusKegiatan.TERLEWAT }
        val tampil = hariIni.filter {
            when (saring) {
                Saring.SEMUA -> true
                Saring.TERSISA -> status[it.id] in setOf(StatusKegiatan.MENUNGGU, StatusKegiatan.BERLANGSUNG, StatusKegiatan.DITUNDA)
                Saring.SELESAI -> status[it.id] == StatusKegiatan.SELESAI
                Saring.TERLEWAT -> status[it.id] == StatusKegiatan.TERLEWAT
            }
        }
        val bukanHariIni = kelompok.daftarKegiatan.filter { k -> hariIni.none { it.id == k.id } }
        // Kegiatan satu tanggal yang tanggalnya sudah lewat: disimpan, tampil pudar paling bawah
        val (sudahLewat, lainHari) = bukanHariIni.partition { it.sudahLewat(sekarang) }

        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp)) {
            item {
                val aksen = warnaAksen(kelompok.indeksWarna)
                KartuKaca(sorot = true, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TitikWarna(aksen)
                                Spacer(Modifier.width(8.dp))
                                Text(DataTugas.teksJadwalKelompok(kelompok), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "$selesai selesai · ${hariIni.size - selesai - terlewat} tersisa · $terlewat terlewat",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            kelompok.waktuKadaluarsa?.let {
                                Text(
                                    "Aktif sampai ${SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date(it - 1))}",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        CincinProgres(
                            selesai, hariIni.size, 64.dp, warnaJalur = aksen.copy(alpha = 0.2f),
                            kuas = Neon.gradasiAksen(), warnaTeks = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    HorizontalDivider(color = LocalGayaKaca.current.tepiKartu)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Aktif", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Switch(checked = kelompok.isNotifAktif, onCheckedChange = { vm.aturAktif(id, it) })
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Tampil di panel notifikasi", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Switch(checked = kelompok.tampilDiNotifikasi, onCheckedChange = { vm.aturTampilNotif(id, it) })
                    }
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Saring.entries.forEach { s ->
                        ChipWarna(s.label, MaterialTheme.colorScheme.secondary, saring == s) { saring = s }
                    }
                }
            }
            if (!kelompok.isNotifAktif) {
                item {
                    Text(
                        "Rutinitas ini tidak aktif hari ini. Nyalakan sakelar Aktif untuk mulai mencentang.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                }
            }
            if (tampil.isEmpty()) {
                item { KeadaanKosong("Tidak ada kegiatan", "Tidak ada kegiatan untuk saringan ini.") }
            }
            itemsIndexed(tampil, key = { _, k -> k.id }) { i, keg ->
                BarisKegiatan(
                    modifier = Modifier.munculBertahap(i),
                    kegiatan = keg,
                    status = status[keg.id] ?: StatusKegiatan.MENUNGGU,
                    onCentang = { if (kelompok.isNotifAktif) vm.tandai(id, keg.id, it) },
                    tampilCatatan = true,
                    onFokus = if (kelompok.isNotifAktif && status[keg.id] in setOf(StatusKegiatan.MENUNGGU, StatusKegiatan.BERLANGSUNG)) {
                        { fokus(keg.id) }
                    } else null
                )
            }
            if (lainHari.isNotEmpty() && saring == Saring.SEMUA) {
                item {
                    JudulBagianKaca("Hari lain")
                }
                items(lainHari, key = { "lain-${it.id}" }) { keg ->
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).alpha(0.75f)) {
                        Text(keg.nama, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            listOf(DataTugas.teksRentangJam(keg), DataTugas.teksJadwal(keg)).filter { it.isNotEmpty() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (sudahLewat.isNotEmpty() && saring == Saring.SEMUA) {
                item { JudulBagianKaca("Sudah lewat") }
                items(sudahLewat, key = { "lewat-${it.id}" }) { keg ->
                    Row(
                        Modifier.fillMaxWidth().clickable { ubah(id) }.padding(horizontal = 20.dp, vertical = 8.dp).alpha(0.5f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(keg.nama, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                listOf(DataTugas.teksRentangJam(keg), DataTugas.teksJadwal(keg)).filter { it.isNotEmpty() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Label("Sudah lewat", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (konfirmasiHapus && kelompok != null) {
        KonfirmasiHapus(kelompok.judul, onYa = { konfirmasiHapus = false; vm.hapus(id) }, onBatal = { konfirmasiHapus = false })
    }
}
