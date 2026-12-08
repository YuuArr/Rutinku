package com.todolist.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.todolist.DataTugas
import com.todolist.HasilUrai
import com.todolist.JenisJadwal
import com.todolist.KelompokTugas
import com.todolist.PenguraiKegiatan
import com.todolist.asisten.AksiAsisten
import com.todolist.asisten.PenguraiPerintah
import com.todolist.asisten.teksPratinjau
import kotlinx.coroutines.delay
import java.util.Calendar
import com.todolist.ui.tema.LocalGayaKaca
import com.todolist.ui.tema.warnaAksen

/** Ringkasan hasil urai sebagai teks pendek ("06:00 · 30 mnt · Sen, Kam"). */
fun ringkasanUrai(h: HasilUrai): List<String> = listOfNotNull(
    h.waktuJam.takeIf { it.isNotEmpty() },
    h.durasiMenit.takeIf { it > 0 }?.let { DataTugas.teksDurasi(it) },
    h.teksJadwal().takeIf { it.isNotEmpty() },
    h.pengingatSebelumMenit.takeIf { it > 0 }?.let { "ingatkan $it mnt sebelum" }
)

/**
 * Penghubung Tambah cepat ke asisten. [pahamiAi] null = AI tidak tersedia;
 * [mintaPersetujuan] null = tidak perlu menanyakan persetujuan AI.
 */
class AsistenTambahCepat(
    val jalankan: (AksiAsisten) -> Unit,
    val pahamiAi: (suspend (String) -> AksiAsisten?)?,
    val mintaPersetujuan: (() -> Unit)?
)

/** Status pemahaman kalimat lewat AI. */
private sealed interface KeadaanAi {
    data object Diam : KeadaanAi
    data object Memahami : KeadaanAi
    data class Paham(val aksi: AksiAsisten) : KeadaanAi
    data object TidakPaham : KeadaanAi
}

/**
 * Kolom "tambah cepat": ketik kalimat biasa, pratinjau hasil urai tampil langsung, kirim untuk menambah.
 * [daftar] = pilihan rutinitas tujuan; null tujuan = rutinitas baru "Kegiatan harian".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KolomTambahCepat(
    daftar: List<KelompokTugas>,
    onTambah: (Int?, HasilUrai) -> Unit,
    modifier: Modifier = Modifier,
    tampilTujuan: Boolean = true,
    asisten: AsistenTambahCepat? = null
) {
    var teks by rememberSaveable { mutableStateOf("") }
    var idTujuan by rememberSaveable { mutableStateOf<Int?>(null) }
    var menu by remember { mutableStateOf(false) }
    // Perintah (pindah/tunda/selesai/hapus) dicek dulu; bukan perintah → kalimat kegiatan baru seperti biasa
    val perintah = remember(teks, daftar) { if (asisten == null) null else PenguraiPerintah.urai(teks, daftar, Calendar.getInstance()) }
    val hasil = remember(teks, perintah) { if (perintah != null) null else PenguraiKegiatan.urai(teks) }
    var keadaanAi by remember { mutableStateOf<KeadaanAi>(KeadaanAi.Diam) }
    var konfirmasiHapus by remember { mutableStateOf<AksiAsisten?>(null) }
    val gaya = LocalGayaKaca.current
    val tujuan = daftar.find { it.id == idTujuan } ?: daftar.firstOrNull { it.isNotifAktif } ?: daftar.firstOrNull()

    // Kata kerja dikenal tetapi kegiatannya tidak ketemu: tanya AI (setelah berhenti mengetik)
    val perluAi = perintah != null && perintah.aksi == null && perintah.pilihan.isEmpty()
    LaunchedEffect(teks, perluAi) {
        keadaanAi = KeadaanAi.Diam
        val pahami = asisten?.pahamiAi
        if (!perluAi || pahami == null) return@LaunchedEffect
        delay(700)
        keadaanAi = KeadaanAi.Memahami
        keadaanAi = pahami(teks)?.let { KeadaanAi.Paham(it) } ?: KeadaanAi.TidakPaham
    }
    val aksiSiap: AksiAsisten? = perintah?.aksi ?: (keadaanAi as? KeadaanAi.Paham)?.aksi

    fun jalankan(aksi: AksiAsisten) {
        if (aksi is AksiAsisten.Hapus) {
            konfirmasiHapus = aksi
            return
        }
        asisten?.jalankan(aksi)
        teks = ""
    }

    fun kirim() {
        if (perintah != null) {
            aksiSiap?.let(::jalankan)
            return
        }
        val h = hasil ?: return
        onTambah(tujuan?.id, h)
        teks = ""
    }

    konfirmasiHapus?.let { aksi ->
        AlertDialog(
            onDismissRequest = { konfirmasiHapus = null },
            title = { Text("Hapus kegiatan?") },
            text = { Text(aksi.teksPratinjau(daftar) + ". Bisa diurungkan sesaat setelahnya.") },
            confirmButton = {
                TextButton(onClick = {
                    asisten?.jalankan(aksi)
                    konfirmasiHapus = null
                    teks = ""
                }) { Text("Hapus") }
            },
            dismissButton = { TextButton(onClick = { konfirmasiHapus = null }) { Text("Batal") } }
        )
    }

    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = teks, onValueChange = { teks = it },
            placeholder = { Text("mis. olahraga jam 6 pagi 30 menit") },
            leadingIcon = { Icon(Icons.Outlined.Bolt, contentDescription = null) },
            trailingIcon = {
                IconButton(onClick = ::kirim, enabled = hasil != null || aksiSiap != null) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Tambah")
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { kirim() }),
            label = { Text("Tambah cepat") },
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = gaya.isiKartu, unfocusedContainerColor = gaya.isiKartu,
                unfocusedBorderColor = gaya.tepiKartu, focusedBorderColor = MaterialTheme.colorScheme.secondary,
                focusedLeadingIconColor = MaterialTheme.colorScheme.secondary
            ),
            modifier = Modifier.fillMaxWidth()
        )
        if (teks.isNotBlank() && perintah != null) {
            BarisPerintah(perintah.pilihan, aksiSiap, keadaanAi, daftar, asisten, ::jalankan)
        } else if (teks.isNotBlank()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                if (hasil == null) {
                    Text(
                        "Tulis nama kegiatannya juga", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    AssistChip(onClick = {}, label = { Text(hasil.nama) })
                    ringkasanUrai(hasil).forEach { AssistChip(onClick = {}, label = { Text(it) }) }
                }
                val jadwalSendiri = hasil != null && hasil.jenisJadwal != JenisJadwal.MINGGUAN
                if (tampilTujuan && jadwalSendiri) {
                    Text(
                        "masuk rutinitas ${hasil?.teksJadwal()}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else if (tampilTujuan) Box {
                    TextButton(onClick = { menu = true }) {
                        if (tujuan != null) TitikWarna(warnaAksen(tujuan.indeksWarna), 8)
                        Text(" ke ${tujuan?.judul ?: "rutinitas baru"}", maxLines = 1)
                        Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Pilih rutinitas")
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        daftar.forEach { k ->
                            DropdownMenuItem(
                                text = { Text(k.judul) },
                                leadingIcon = { TitikWarna(warnaAksen(k.indeksWarna)) },
                                onClick = { idTujuan = k.id; menu = false }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Pratinjau perintah di bawah kolom: aksi siap jalan, pilihan bila ambigu, atau status AI. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BarisPerintah(
    pilihan: List<AksiAsisten>,
    aksi: AksiAsisten?,
    keadaanAi: KeadaanAi,
    daftar: List<KelompokTugas>,
    asisten: AsistenTambahCepat?,
    jalankan: (AksiAsisten) -> Unit
) {
    val kecil = MaterialTheme.typography.bodySmall
    Column(Modifier.padding(top = 4.dp)) {
        when {
            aksi != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (if (keadaanAi is KeadaanAi.Paham) "✦ " else "") + aksi.teksPratinjau(daftar),
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { jalankan(aksi) }) {
                    Text(if (aksi is AksiAsisten.Hapus) "Hapus…" else "Jalankan", fontWeight = FontWeight.Bold)
                }
            }
            pilihan.isNotEmpty() -> {
                Text("Maksudnya yang mana?", style = kecil, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    pilihan.forEach { p -> AssistChip(onClick = { jalankan(p) }, label = { Text(p.teksPratinjau(daftar)) }) }
                }
            }
            keadaanAi is KeadaanAi.Memahami -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                Text("  Memahami kalimat…", style = kecil, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            asisten?.mintaPersetujuan != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Tidak paham. AI daring bisa membantu memahami kalimat ini.", style = kecil,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f)
                )
                TextButton(onClick = asisten.mintaPersetujuan) { Text("Nyalakan") }
            }
            else -> Text(
                if (keadaanAi is KeadaanAi.TidakPaham || asisten?.pahamiAi == null) "Tidak paham, coba tulis nama kegiatannya" else "",
                style = kecil, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp)
            )
        }
    }
}
