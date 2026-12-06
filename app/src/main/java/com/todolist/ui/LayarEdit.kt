package com.todolist.ui

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.todolist.AksiRutinitas
import com.todolist.DataTugas
import com.todolist.ItemKegiatan
import com.todolist.JenisJadwal
import com.todolist.KelompokTugas
import com.todolist.data.RepoRutinitas
import com.todolist.ui.kaca.KartuKaca
import com.todolist.ui.tema.LocalGayaKaca
import com.todolist.ui.tema.warnaAksen
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Calendar
import java.util.Locale

enum class ModeJadwal(val label: String) { HARI("Hari tertentu"), MASA("Masa aktif"), PERMANEN("Tanpa batas") }

/** State formulir rutinitas baru / ubah rutinitas. */
class EditViewModel(app: Application, simpanan: SavedStateHandle) : AndroidViewModel(app) {
    val id: Int = simpanan.get<Int>("id") ?: -1
    val baru get() = id == -1

    var dimuat by mutableStateOf(false); private set
    var judul by mutableStateOf("")
    var mode by mutableStateOf(ModeJadwal.HARI)
    var hari by mutableStateOf(setOf<Int>())
    var durasiHari by mutableIntStateOf(7)
    var tampilNotif by mutableStateOf(true)
    var urutanManual by mutableStateOf(false); private set
    var indeksWarna by mutableIntStateOf(0)
    val kegiatan = mutableStateListOf<ItemKegiatan>()
    var galat by mutableStateOf<String?>(null)
    /** Non-null setelah tersimpan: daftar kegiatan yang ditunda ke besok (boleh kosong). */
    var hasil by mutableStateOf<List<ItemKegiatan>?>(null); private set

    private var asal: KelompokTugas? = null

    init {
        viewModelScope.launch {
            val repo = RepoRutinitas.ambil(app)
            val k = if (baru) null else repo.satu(id)
            asal = k
            if (k != null) {
                judul = k.judul
                mode = when {
                    k.hariPengulangan.isNotEmpty() -> ModeJadwal.HARI
                    k.durasiHari > 0 -> ModeJadwal.MASA
                    else -> ModeJadwal.PERMANEN
                }
                hari = k.hariPengulangan.toSet()
                if (k.durasiHari > 0) durasiHari = k.durasiHari
                tampilNotif = k.tampilDiNotifikasi
                urutanManual = k.urutanManual
                indeksWarna = if (k.indeksWarna >= 0) k.indeksWarna else 0
                kegiatan.addAll(k.daftarKegiatan.map { it.copy(hariKhusus = it.hariKhusus.toList()) })
            } else {
                hari = DataTugas.HARI_SEPEKAN.map { it.first }.toSet()
                indeksWarna = repo.semua().size.mod(AksiRutinitas.JUMLAH_WARNA)
            }
            dimuat = true
        }
    }

    /** Rutinitas sesuai isian formulir saat ini (untuk peringatan jadwal kegiatan). */
    fun drafKelompok(): KelompokTugas = KelompokTugas(
        id = id, judul = judul, daftarKegiatan = mutableListOf(),
        hariPengulangan = if (mode == ModeJadwal.HARI) hari.toMutableList() else mutableListOf(),
        // Rutinitas baru belum pernah dimatikan pengguna: anggap aktif
        isNotifAktif = asal?.isNotifAktif ?: true,
        waktuKadaluarsa = if (mode == ModeJadwal.MASA) asal?.waktuKadaluarsa else null
    )

    fun idKegiatanBaru(): Int = (kegiatan.maxOfOrNull { it.id } ?: 0) + 1

    fun simpanKegiatan(item: ItemKegiatan) {
        val i = kegiatan.indexOfFirst { it.id == item.id }
        if (i >= 0) kegiatan[i] = item else kegiatan.add(item)
        if (!urutanManual) urutkan()
    }

    fun hapusKegiatan(idKegiatan: Int) {
        kegiatan.removeAll { it.id == idKegiatan }
    }

    fun pindahKegiatan(indeks: Int, arah: Int) {
        val tujuan = indeks + arah
        if (tujuan !in kegiatan.indices) return
        val item = kegiatan.removeAt(indeks)
        kegiatan.add(tujuan, item)
        urutanManual = true
    }

    fun urutkanMenurutJam() {
        urutanManual = false
        urutkan()
    }

    private fun urutkan() {
        val terurut = DataTugas.urutkanMenurutJam(kegiatan)
        kegiatan.clear()
        kegiatan.addAll(terurut)
    }

    fun simpan() {
        val judulBersih = judul.trim()
        galat = when {
            judulBersih.isEmpty() -> "Judul tidak boleh kosong"
            kegiatan.isEmpty() -> "Tambahkan minimal 1 kegiatan"
            mode == ModeJadwal.HARI && hari.isEmpty() -> "Pilih minimal 1 hari"
            else -> null
        }
        if (galat != null) return
        viewModelScope.launch {
            val app = getApplication<Application>()
            val idFinal = if (baru) AksiRutinitas.idBaru(RepoRutinitas.ambil(app).semua()) else id
            val kelompok = KelompokTugas(
                id = idFinal,
                judul = judulBersih,
                daftarKegiatan = kegiatan.map { it.copy() }.toMutableList(),
                hariPengulangan = if (mode == ModeJadwal.HARI) DataTugas.HARI_SEPEKAN.map { it.first }.filter { it in hari }.toMutableList()
                else mutableListOf(),
                isNotifAktif = asal?.isNotifAktif ?: false,
                tampilDiNotifikasi = tampilNotif,
                durasiHari = if (mode == ModeJadwal.MASA) durasiHari else 0,
                indeksWarna = indeksWarna,
                urutanManual = urutanManual
            )
            hasil = AksiRutinitas.simpanKelompok(app, kelompok)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LayarEdit(kembali: () -> Unit, vm: EditViewModel = viewModel()) {
    var lembar by remember { mutableStateOf<ItemKegiatan?>(null) }

    vm.hasil?.let { ditunda ->
        if (ditunda.isEmpty()) {
            LaunchedEffect(Unit) { kembali() }
        } else {
            DialogDitunda(ditunda, onTutup = kembali)
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = warnaBilahKaca(),
                title = { Text(if (vm.baru) "Rutinitas baru" else "Ubah rutinitas", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = kembali) { Icon(Icons.Outlined.Close, "Tutup") } },
                actions = {
                    TextButton(onClick = { vm.simpan() }, enabled = vm.dimuat && vm.hasil == null) { Text("Simpan", fontWeight = FontWeight.Bold) }
                }
            )
        }
    ) { padding ->
        if (!vm.dimuat) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 32.dp),
            modifier = Modifier.fillMaxSize().imePadding()
        ) {
            item {
                KartuKaca(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                OutlinedTextField(
                    value = vm.judul, onValueChange = { vm.judul = it; vm.galat = null },
                    label = { Text("Judul rutinitas") }, placeholder = { Text("mis. Rutinitas pagi") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                )
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(AksiRutinitas.JUMLAH_WARNA) { i ->
                        Box(
                            Modifier.size(28.dp).clickable { vm.indeksWarna = i },
                            contentAlignment = Alignment.Center
                        ) {
                            val pilih = vm.indeksWarna == i
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = warnaAksen(i),
                                border = if (pilih) androidx.compose.foundation.BorderStroke(3.dp, Color.White) else null,
                                modifier = Modifier.size(if (pilih) 28.dp else 22.dp).then(
                                    if (pilih) Modifier.shadow(10.dp, RoundedCornerShape(50), ambientColor = warnaAksen(i), spotColor = warnaAksen(i))
                                    else Modifier
                                )
                            ) {}
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                }
            }
            item { JudulBagian("Jadwal") }
            item {
                KartuKaca(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(12.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    ModeJadwal.entries.forEachIndexed { i, m ->
                        SegmentedButton(
                            selected = vm.mode == m, onClick = { vm.mode = m },
                            shape = SegmentedButtonDefaults.itemShape(i, ModeJadwal.entries.size)
                        ) { Text(m.label, maxLines = 1) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                when (vm.mode) {
                    ModeJadwal.HARI -> PilihHari(vm.hari, { vm.hari = it; vm.galat = null }, Modifier.padding(horizontal = 16.dp))
                    ModeJadwal.MASA -> Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Aktif selama", modifier = Modifier.weight(1f))
                        FilledTonalIconButton(onClick = { vm.durasiHari = (vm.durasiHari - 1).coerceAtLeast(1) }) {
                            Icon(Icons.Outlined.Remove, "Kurangi")
                        }
                        Text("${vm.durasiHari} hari", modifier = Modifier.padding(horizontal = 12.dp), fontWeight = FontWeight.SemiBold)
                        FilledTonalIconButton(onClick = { vm.durasiHari = (vm.durasiHari + 1).coerceAtMost(365) }) {
                            Icon(Icons.Outlined.Add, "Tambah")
                        }
                    }
                    ModeJadwal.PERMANEN -> Text(
                        "Aktif setiap hari sampai dimatikan.", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Tampil di panel notifikasi")
                        Text(
                            "Daftar centang yang selalu ada di notifikasi", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = vm.tampilNotif, onCheckedChange = { vm.tampilNotif = it })
                }
                Spacer(Modifier.height(12.dp))
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(end = 8.dp)) {
                    JudulBagian("Kegiatan (${vm.kegiatan.size})", Modifier.weight(1f))
                    if (vm.urutanManual) TextButton(onClick = { vm.urutkanMenurutJam() }) { Text("Urutkan menurut jam") }
                }
            }
            itemsIndexed(vm.kegiatan, key = { _, k -> k.id }) { i, keg ->
                KartuKaca(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp), onClick = { lembar = keg },
                    bentuk = RoundedCornerShape(16.dp)
                ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        keg.waktuJam.ifEmpty { "—" }, style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.width(52.dp), color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(Modifier.weight(1f)) {
                        Text(keg.nama, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val meta = listOfNotNull(
                            keg.durasiMenit.takeIf { it > 0 }?.let { DataTugas.teksDurasi(it) },
                            keg.pengingatSebelumMenit.takeIf { it > 0 }?.let { "ingatkan $it mnt sebelum" },
                            DataTugas.teksJadwal(keg).takeIf { it.isNotEmpty() },
                            keg.catatan.takeIf { it.isNotBlank() }?.let { "ada catatan" }
                        )
                        if (meta.isNotEmpty()) Text(
                            meta.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { vm.pindahKegiatan(i, -1) }, enabled = i > 0) { Icon(Icons.Outlined.KeyboardArrowUp, "Naikkan") }
                    IconButton(onClick = { vm.pindahKegiatan(i, 1) }, enabled = i < vm.kegiatan.lastIndex) {
                        Icon(Icons.Outlined.KeyboardArrowDown, "Turunkan")
                    }
                }
                }
            }
            item {
                KolomTambahCepat(
                    daftar = emptyList(), tampilTujuan = false,
                    onTambah = { _, hasil -> vm.simpanKegiatan(hasil.keKegiatan(vm.idKegiatanBaru())); vm.galat = null },
                    modifier = Modifier.padding(top = 8.dp)
                )
                OutlinedButton(
                    onClick = { lembar = ItemKegiatan(id = vm.idKegiatanBaru(), teks = "") },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Outlined.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tambah kegiatan")
                }
                vm.galat?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }

    lembar?.let { awal ->
        LembarKegiatan(
            awal = awal,
            sudahAda = vm.kegiatan.any { it.id == awal.id },
            rutinitas = vm.drafKelompok(),
            onSimpan = { vm.simpanKegiatan(it); vm.galat = null; lembar = null },
            onHapus = { vm.hapusKegiatan(awal.id); lembar = null },
            onTutup = { lembar = null }
        )
    }
}

@Composable
private fun JudulBagian(teks: String, modifier: Modifier = Modifier) {
    Text(
        teks, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary,
        fontWeight = FontWeight.Bold, modifier = modifier.padding(start = 20.dp, top = 20.dp, bottom = 8.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PilihHari(terpilih: Set<Int>, onUbah: (Set<Int>) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DataTugas.HARI_SEPEKAN.forEach { (hari, nama) ->
            FilterChip(
                selected = hari in terpilih,
                onClick = { onUbah(if (hari in terpilih) terpilih - hari else terpilih + hari) },
                label = { Text(nama) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LembarKegiatan(
    awal: ItemKegiatan, sudahAda: Boolean, rutinitas: KelompokTugas,
    onSimpan: (ItemKegiatan) -> Unit, onHapus: () -> Unit, onTutup: () -> Unit
) {
    var nama by remember { mutableStateOf(awal.nama) }
    var jam by remember { mutableStateOf(awal.waktuJam) }
    var durasi by remember { mutableIntStateOf(awal.durasiMenit) }
    var pengingat by remember { mutableIntStateOf(awal.pengingatSebelumMenit) }
    var hariKhusus by remember { mutableStateOf(awal.hariKhusus.toSet()) }
    val hariIni = remember { LocalDate.now() }
    var pilihan by remember {
        mutableStateOf(
            when (awal.jenisJadwal) {
                JenisJadwal.TANGGAL -> PilihanJadwal.TANGGAL
                JenisJadwal.INTERVAL -> PilihanJadwal.INTERVAL
                JenisJadwal.MINGGUAN -> if (awal.hariKhusus.isEmpty()) PilihanJadwal.SETIAP else PilihanJadwal.HARI
            }
        )
    }
    var tanggal by remember {
        mutableStateOf(awal.tanggalJadwal()?.takeIf { awal.jenisJadwal == JenisJadwal.TANGGAL } ?: hariIni)
    }
    var mulai by remember {
        mutableStateOf(awal.tanggalJadwal()?.takeIf { awal.jenisJadwal == JenisJadwal.INTERVAL } ?: hariIni)
    }
    var tiapHari by remember { mutableIntStateOf(awal.intervalHari.coerceIn(2, 30)) }
    var pilihTanggal by remember { mutableStateOf<PilihanJadwal?>(null) }
    var catatan by remember { mutableStateOf(awal.catatan) }
    var pilihJam by remember { mutableStateOf(false) }
    var galat by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onTutup, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().imePadding()
        ) {
            Text(if (sudahAda) "Ubah kegiatan" else "Kegiatan baru", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = nama, onValueChange = { nama = it; galat = false }, label = { Text("Nama kegiatan") },
                singleLine = true, isError = galat,
                supportingText = if (galat) ({ Text("Nama tidak boleh kosong") }) else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { pilihJam = true }) {
                    Icon(Icons.Outlined.Schedule, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (jam.isEmpty()) "Atur jam" else "Jam $jam")
                }
                if (jam.isNotEmpty()) TextButton(onClick = { jam = ""; durasi = 0; pengingat = 0 }) { Text("Tanpa jam") }
            }
            if (jam.isNotEmpty()) {
                Text("Durasi", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DataTugas.PILIHAN_DURASI_MENIT.forEach { m ->
                        FilterChip(
                            selected = durasi == m, onClick = { durasi = m },
                            label = { Text(if (m == 0) "Tanpa" else DataTugas.teksDurasi(m)) }
                        )
                    }
                }
                Text("Ingatkan sebelum mulai", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DataTugas.PILIHAN_PENGINGAT_SEBELUM.forEach { m ->
                        FilterChip(
                            selected = pengingat == m, onClick = { pengingat = m },
                            label = { Text(if (m == 0) "Tepat waktu" else "$m mnt") }
                        )
                    }
                }
            }
            Text("Jadwal", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PilihanJadwal.entries.forEach { p ->
                    ChipWarna(p.label, MaterialTheme.colorScheme.secondary, pilihan == p) { pilihan = p }
                }
            }
            Spacer(Modifier.height(8.dp))
            when (pilihan) {
                PilihanJadwal.SETIAP -> Text(
                    "Muncul setiap hari rutinitas aktif.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PilihanJadwal.HARI -> PilihHari(hariKhusus, { hariKhusus = it })
                PilihanJadwal.TANGGAL -> OutlinedButton(onClick = { pilihTanggal = PilihanJadwal.TANGGAL }) {
                    Text("Tanggal: ${teksTanggalLengkap(tanggal, hariIni)}")
                }
                PilihanJadwal.INTERVAL -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Setiap", modifier = Modifier.padding(end = 8.dp))
                        FilledTonalIconButton(onClick = { tiapHari = (tiapHari - 1).coerceAtLeast(2) }, enabled = tiapHari > 2) {
                            Icon(Icons.Outlined.Remove, "Kurangi")
                        }
                        Text("$tiapHari hari", modifier = Modifier.padding(horizontal = 12.dp), fontWeight = FontWeight.SemiBold)
                        FilledTonalIconButton(onClick = { tiapHari = (tiapHari + 1).coerceAtMost(30) }, enabled = tiapHari < 30) {
                            Icon(Icons.Outlined.Add, "Tambah")
                        }
                    }
                    OutlinedButton(onClick = { pilihTanggal = PilihanJadwal.INTERVAL }, modifier = Modifier.padding(top = 4.dp)) {
                        Text("Mulai: ${teksTanggalLengkap(mulai, hariIni)}")
                    }
                }
            }
            val calon = jadwalDipilih(awal, pilihan, hariKhusus, tanggal, mulai, tiapHari)
            val kini = remember { Calendar.getInstance() }
            if (pilihan == PilihanJadwal.INTERVAL) {
                val berikut = DataTugas.kemunculanBerikutnya(calon, kini)
                if (berikut.isNotEmpty()) Text(
                    "Berikutnya: " + berikut.joinToString(", ") { DataTugas.teksTanggalPendek(it) },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            DataTugas.peringatanJadwal(rutinitas, calon, kini)?.let {
                Text(
                    it, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
                    color = LocalGayaKaca.current.teksRawan, modifier = Modifier.padding(top = 4.dp)
                )
            }
            OutlinedTextField(
                value = catatan, onValueChange = { catatan = it }, label = { Text("Catatan (opsional)") },
                minLines = 2, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (sudahAda) TextButton(onClick = onHapus) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onTutup) { Text("Batal") }
                Button(onClick = {
                    if (nama.isBlank()) {
                        galat = true
                        return@Button
                    }
                    val adaJam = jam.isNotEmpty()
                    onSimpan(
                        jadwalDipilih(awal, pilihan, hariKhusus, tanggal, mulai, tiapHari).copy(
                            teks = nama.trim(), waktuJam = jam,
                            durasiMenit = if (adaJam) durasi else 0,
                            pengingatSebelumMenit = if (adaJam) pengingat else 0,
                            catatan = catatan.trim()
                        )
                    )
                }) { Text("Simpan") }
            }
        }
    }

    if (pilihJam) {
        val (j, m) = DataTugas.parseJam(jam) ?: (Calendar.getInstance().get(Calendar.HOUR_OF_DAY) to 0)
        val state = rememberTimePickerState(initialHour = j, initialMinute = m, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pilihJam = false },
            confirmButton = {
                TextButton(onClick = {
                    jam = String.format(Locale.ROOT, "%02d:%02d", state.hour, state.minute)
                    pilihJam = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pilihJam = false }) { Text("Batal") } },
            text = { TimePicker(state = state) }
        )
    }

    pilihTanggal?.let { target ->
        val awalPilih = if (target == PilihanJadwal.TANGGAL) tanggal else mulai
        val batasBawah = keMilidetikUtc(hariIni)
        val state = rememberDatePickerState(
            initialSelectedDateMillis = keMilidetikUtc(awalPilih),
            selectableDates = object : SelectableDates {
                // Tanggal satu kali tidak boleh di masa lalu; tanggal mulai "setiap N hari" boleh
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    target != PilihanJadwal.TANGGAL || utcTimeMillis >= batasBawah
            }
        )
        DatePickerDialog(
            onDismissRequest = { pilihTanggal = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        val t = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        if (target == PilihanJadwal.TANGGAL) tanggal = t else mulai = t
                    }
                    pilihTanggal = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pilihTanggal = null }) { Text("Batal") } }
        ) { DatePicker(state = state) }
    }
}

private enum class PilihanJadwal(val label: String) {
    SETIAP("Setiap hari rutinitas"), HARI("Hari tertentu"), TANGGAL("Tanggal"), INTERVAL("Setiap N hari")
}

private fun keMilidetikUtc(t: LocalDate): Long = t.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

/** "20 Des" untuk tahun ini, "20 Des 2027" untuk tahun lain. */
private fun teksTanggalLengkap(t: LocalDate, hariIni: LocalDate): String =
    DataTugas.teksTanggalPendek(t) + if (t.year != hariIni.year) " ${t.year}" else ""

/** [awal] dengan field jadwal sesuai pilihan di lembar; hariKhusus dikosongkan bila bukan mingguan. */
private fun jadwalDipilih(
    awal: ItemKegiatan, pilihan: PilihanJadwal, hariKhusus: Set<Int>, tanggal: LocalDate, mulai: LocalDate, tiapHari: Int
): ItemKegiatan = when (pilihan) {
    PilihanJadwal.SETIAP -> awal.copy(jenisJadwal = JenisJadwal.MINGGUAN, hariKhusus = emptyList(), tanggal = "", intervalHari = 0)
    PilihanJadwal.HARI -> awal.copy(
        jenisJadwal = JenisJadwal.MINGGUAN, tanggal = "", intervalHari = 0,
        hariKhusus = if (hariKhusus.size == 7) emptyList()
        else DataTugas.HARI_SEPEKAN.map { it.first }.filter { it in hariKhusus }
    )
    PilihanJadwal.TANGGAL -> awal.copy(jenisJadwal = JenisJadwal.TANGGAL, hariKhusus = emptyList(), tanggal = tanggal.toString(), intervalHari = 0)
    PilihanJadwal.INTERVAL -> awal.copy(
        jenisJadwal = JenisJadwal.INTERVAL, hariKhusus = emptyList(), tanggal = mulai.toString(), intervalHari = tiapHari
    )
}
