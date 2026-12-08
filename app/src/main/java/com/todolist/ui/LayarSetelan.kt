package com.todolist.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.outlined.Place
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import com.todolist.asisten.KlienAsisten
import com.todolist.asisten.SumberCuaca
import kotlinx.coroutines.launch
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todolist.DataTugas
import com.todolist.Kalender
import com.todolist.Notifikasi
import com.todolist.Penjadwal
import com.todolist.Setelan
import com.todolist.ui.kaca.KartuKaca
import java.util.Calendar

@Composable
fun LayarSetelan(vm: RutinkuViewModel, padding: PaddingValues) {
    val context = LocalContext.current
    val tema by Setelan.tema(context).collectAsStateWithLifecycle()
    val cadangan by vm.cadanganMenunggu.collectAsStateWithLifecycle()
    var ringkasanPagi by remember { mutableStateOf(Setelan.ringkasanPagi(context)) }
    var ringkasanMalam by remember { mutableStateOf(Setelan.ringkasanMalam(context)) }
    // Dibaca ulang setiap layar kembali tampil (izin bisa diubah dari Pengaturan sistem)
    var cekUlang by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        cekUlang++
        onPauseOrDispose { }
    }
    val bolehNotif = remember(cekUlang) { Notifikasi.boleh(context) }
    val alarmPresisi = remember(cekUlang) { Penjadwal.bisaAlarmPresisi(context) }

    val mintaIzinNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { cekUlang++ }
    val kalenderAktif by Setelan.kalender(context).collectAsStateWithLifecycle()
    val bolehKalender = remember(cekUlang) { Kalender.bolehBaca(context) }
    val mintaIzinKalender = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { diberi ->
        cekUlang++
        Setelan.aturKalender(context, diberi)
    }
    // Asisten
    val mintaAi by vm.mintaPersetujuanAi.collectAsStateWithLifecycle()
    var saranCuaca by remember { mutableStateOf(Setelan.saranCuaca(context)) }
    var saranKebiasaan by remember { mutableStateOf(Setelan.saranKebiasaan(context)) }
    val aiOnline = remember(mintaAi, cekUlang) { Setelan.aiOnline(context) }
    var aiOnlineLokal by remember(aiOnline) { mutableStateOf(aiOnline) }
    var kota by remember { mutableStateOf(Setelan.kotaManual(context)) }
    var dialogKota by remember { mutableStateOf(false) }
    val bolehLokasi = remember(cekUlang) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
    val mintaIzinLokasi = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { diberi ->
        cekUlang++
        // Ditolak: tawarkan kota manual
        if (!diberi && kota.isEmpty()) dialogKota = true
        vm.segarkanSaran()
    }
    val peluncurEkspor = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.ekspor(uri)
    }
    val peluncurImpor = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.bacaCadangan(uri)
    }

    if (dialogKota) DialogKota(kota, onTutup = { dialogKota = false }) { baru ->
        kota = baru
        vm.segarkanSaran()
    }

    LazyColumn(
        contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item { JudulSetelan("Tampilan") }
        item {
            KartuKaca(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp)) {
                listOf(Setelan.TEMA_IKUT_SISTEM, Setelan.TEMA_TERANG, Setelan.TEMA_GELAP).forEach { mode ->
                    Row(
                        Modifier.fillMaxWidth()
                            .selectable(selected = tema.mode == mode, role = Role.RadioButton) { Setelan.aturTema(context, mode) }
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = tema.mode == mode, onClick = null)
                        Text(Setelan.namaTema(mode), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 16.dp))
                    }
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            item {
                BarisSakelar(
                    "Warna dari wallpaper", "Matikan untuk memakai warna neon Rutinku",
                    tema.warnaDinamis
                ) { Setelan.aturWarnaDinamis(context, it) }
            }
        }

        item { JudulSetelan("Ringkasan harian") }
        item {
            BarisSakelar(
                "Ringkasan pagi", "Pukul %02d:00 — rencana kegiatan hari ini".format(Penjadwal.JAM_RINGKASAN_PAGI), ringkasanPagi
            ) { ringkasanPagi = it; Setelan.aturRingkasan(context, true, it) }
        }
        item {
            BarisSakelar(
                "Ringkasan malam", "Pukul %02d:00 — hasil hari ini".format(Penjadwal.JAM_RINGKASAN_MALAM), ringkasanMalam
            ) { ringkasanMalam = it; Setelan.aturRingkasan(context, false, it) }
        }

        item { JudulSetelan("Kalender") }
        item {
            BarisSakelar(
                "Tampilkan acara kalender",
                when {
                    kalenderAktif && !bolehKalender -> "Izin kalender dicabut — ketuk untuk mengizinkan lagi"
                    else -> "Acara hari ini ikut tampil di lini waktu & bentrok jadwal ditandai. Hanya dibaca, tidak disalin."
                },
                kalenderAktif && bolehKalender
            ) { aktif ->
                if (!aktif) Setelan.aturKalender(context, false)
                else if (Kalender.bolehBaca(context)) Setelan.aturKalender(context, true)
                else mintaIzinKalender.launch(Manifest.permission.READ_CALENDAR)
            }
        }

        item { JudulSetelan("Asisten") }
        item {
            BarisSakelar(
                "Saran cuaca",
                if (saranCuaca && !bolehLokasi && kota.isEmpty()) "Butuh lokasi perkiraan atau kota — ketuk Kota di bawah"
                else "Prakiraan Open-Meteo dari lokasi perkiraan (bukan GPS) atau kota pilihanmu",
                saranCuaca
            ) { aktif ->
                saranCuaca = aktif
                Setelan.aturSaranCuaca(context, aktif)
                if (aktif && !bolehLokasi && kota.isEmpty()) mintaIzinLokasi.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                vm.segarkanSaran()
            }
        }
        if (saranCuaca) item {
            ListItemKaca(
                headlineContent = { Text("Kota untuk cuaca") },
                supportingContent = { Text(kota.ifEmpty { if (bolehLokasi) "Memakai lokasi HP" else "Belum diisi" }) },
                leadingContent = { Icon(Icons.Outlined.Place, null) },
                modifier = Modifier.clickable { dialogKota = true }
            )
        }
        item {
            BarisSakelar(
                "Saran dari kebiasaan", "Dari riwayat di HP ini (kegiatan yang sering terlewat). Tidak dikirim ke mana pun.",
                saranKebiasaan
            ) { aktif ->
                saranKebiasaan = aktif
                Setelan.aturSaranKebiasaan(context, aktif)
                vm.segarkanSaran()
            }
        }
        if (KlienAsisten.adaServer) item {
            BarisSakelar(
                "AI daring (Gemini)",
                "Memahami kalimat bebas & menyempurnakan saran. Mengirim kalimat, nama & jam kegiatan, dan ringkasan cuaca ke server.",
                aiOnlineLokal
            ) { aktif ->
                if (aktif && !Setelan.persetujuanAiDitanya(context)) {
                    vm.tampilkanPersetujuanAi()
                } else {
                    aiOnlineLokal = aktif
                    Setelan.aturAiOnline(context, aktif)
                    vm.segarkanSaran()
                }
            }
        }

        item { JudulSetelan("Izin") }
        item {
            ListItemKaca(
                headlineContent = { Text("Notifikasi") },
                supportingContent = { Text(if (bolehNotif) "Diizinkan" else "Belum diizinkan — pengingat tidak akan muncul") },
                leadingContent = { Icon(Icons.Outlined.Notifications, null) },
                trailingContent = {
                    if (!bolehNotif) TextButton(onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            mintaIzinNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            )
                        }
                    }) { Text("Izinkan") }
                }
            )
        }
        item {
            ListItemKaca(
                headlineContent = { Text("Alarm tepat waktu") },
                supportingContent = {
                    Text(if (alarmPresisi) "Diizinkan" else "Belum diizinkan — pengingat bisa terlambat beberapa menit")
                },
                leadingContent = { Icon(Icons.Outlined.Alarm, null) },
                trailingContent = {
                    if (!alarmPresisi && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) TextButton(onClick = {
                        try {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                            )
                        } catch (_: Exception) { }
                    }) { Text("Buka") }
                }
            )
        }

        item { JudulSetelan("Data") }
        item {
            ListItemKaca(
                headlineContent = { Text("Cadangkan data") },
                supportingContent = { Text("Simpan rutinitas & riwayat ke file JSON") },
                leadingContent = { Icon(Icons.Outlined.Backup, null) },
                modifier = Modifier.clickable {
                    peluncurEkspor.launch("rutinku-${DataTugas.kunciTanggal(Calendar.getInstance())}.json")
                }
            )
        }
        item {
            ListItemKaca(
                headlineContent = { Text("Pulihkan dari cadangan") },
                supportingContent = { Text("Ganti semua data dengan isi file cadangan") },
                leadingContent = { Icon(Icons.Outlined.Restore, null) },
                modifier = Modifier.clickable { peluncurImpor.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
            )
        }
        item { Spacer(Modifier.height(16.dp)) }
        item {
            Text(
                "Rutinku · data tersimpan hanya di perangkat ini",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }

    cadangan?.let { data ->
        AlertDialog(
            onDismissRequest = vm::batalCadangan,
            title = { Text("Pulihkan cadangan?") },
            text = {
                Text(
                    "Cadangan ${data.tanggal.ifEmpty { "(tanpa tanggal)" }} berisi ${data.kelompok.size} rutinitas " +
                        "dan ${data.riwayat.size} catatan riwayat.\n\nSemua data saat ini akan DIGANTI dan tidak bisa dikembalikan."
                )
            },
            confirmButton = { TextButton(onClick = { vm.terapkanCadangan() }) { Text("Ganti data") } },
            dismissButton = { TextButton(onClick = vm::batalCadangan) { Text("Batal") } }
        )
    }
}

@Composable
private fun JudulSetelan(teks: String) {
    Text(
        teks, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary,
        fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 6.dp)
    )
}

@Composable
private fun BarisSakelar(judul: String, keterangan: String, nilai: Boolean, onUbah: (Boolean) -> Unit) {
    ListItemKaca(
        headlineContent = { Text(judul) },
        supportingContent = { Text(keterangan) },
        trailingContent = { Switch(checked = nilai, onCheckedChange = onUbah) },
        modifier = Modifier.clickable { onUbah(!nilai) }
    )
}

private fun jamPenuh(jam: Int) = jam.toString().padStart(2, '0') + ":00"

/** ListItem transparen di dalam kartu kaca. */
@Composable
private fun ListItemKaca(
    headlineContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    supportingContent: (@Composable () -> Unit)? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    KartuKaca(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp)) {
        // Huruf satu tingkat lebih kecil dari bawaan ListItem agar baris setelan tidak terasa besar
        ListItem(
            headlineContent = { ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)) { headlineContent() } },
            supportingContent = supportingContent?.let { isi -> { ProvideTextStyle(MaterialTheme.typography.bodySmall) { isi() } } },
            leadingContent = leadingContent, trailingContent = trailingContent,
            colors = ListItemDefaults.colors(containerColor = Color.Transparent, leadingIconColor = MaterialTheme.colorScheme.secondary),
            modifier = modifier
        )
    }
}

/** Isi / hapus kota cuaca manual (dicari lewat geocoding Open-Meteo). */
@Composable
private fun DialogKota(awal: String, onTutup: () -> Unit, onSimpan: (String) -> Unit) {
    val context = LocalContext.current
    val cakupan = rememberCoroutineScope()
    var teks by remember { mutableStateOf(awal) }
    var galat by remember { mutableStateOf<String?>(null) }
    var mencari by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text("Kota untuk cuaca") },
        text = {
            Column {
                OutlinedTextField(
                    value = teks, onValueChange = { teks = it; galat = null }, singleLine = true,
                    label = { Text("Nama kota") }, isError = galat != null,
                    supportingText = { Text(galat ?: "Kosongkan untuk memakai lokasi HP") }
                )
            }
        },
        confirmButton = {
            TextButton(enabled = !mencari, onClick = {
                if (teks.isBlank()) {
                    Setelan.aturKotaManual(context, "")
                    onSimpan("")
                    onTutup()
                    return@TextButton
                }
                mencari = true
                cakupan.launch {
                    val hasil = SumberCuaca.cariKota(teks)
                    mencari = false
                    if (hasil == null) {
                        galat = "Kota tidak ditemukan atau tidak ada internet"
                    } else {
                        Setelan.aturKotaManual(context, hasil.first, hasil.second, hasil.third)
                        onSimpan(hasil.first)
                        onTutup()
                    }
                }
            }) { Text(if (mencari) "Mencari…" else "Simpan") }
        },
        dismissButton = { TextButton(onClick = onTutup) { Text("Batal") } }
    )
}
