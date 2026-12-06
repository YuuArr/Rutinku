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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.todolist.DataTugas
import com.todolist.HasilUrai
import com.todolist.JenisJadwal
import com.todolist.KelompokTugas
import com.todolist.PenguraiKegiatan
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
 * Kolom "tambah cepat": ketik kalimat biasa, pratinjau hasil urai tampil langsung, kirim untuk menambah.
 * [daftar] = pilihan rutinitas tujuan; null tujuan = rutinitas baru "Kegiatan harian".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KolomTambahCepat(
    daftar: List<KelompokTugas>,
    onTambah: (Int?, HasilUrai) -> Unit,
    modifier: Modifier = Modifier,
    tampilTujuan: Boolean = true
) {
    var teks by rememberSaveable { mutableStateOf("") }
    var idTujuan by rememberSaveable { mutableStateOf<Int?>(null) }
    var menu by remember { mutableStateOf(false) }
    val hasil = remember(teks) { PenguraiKegiatan.urai(teks) }
    val gaya = LocalGayaKaca.current
    val tujuan = daftar.find { it.id == idTujuan } ?: daftar.firstOrNull { it.isNotifAktif } ?: daftar.firstOrNull()

    fun kirim() {
        val h = hasil ?: return
        onTambah(tujuan?.id, h)
        teks = ""
    }

    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = teks, onValueChange = { teks = it },
            placeholder = { Text("mis. olahraga jam 6 pagi 30 menit") },
            leadingIcon = { Icon(Icons.Outlined.Bolt, contentDescription = null) },
            trailingIcon = {
                IconButton(onClick = ::kirim, enabled = hasil != null) {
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
        if (teks.isNotBlank()) {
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
