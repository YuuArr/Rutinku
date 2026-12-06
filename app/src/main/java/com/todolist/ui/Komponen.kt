package com.todolist.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.todolist.DataTugas
import com.todolist.DataTugas.StatusKegiatan
import com.todolist.ItemKegiatan
import com.todolist.PrediksiRisiko
import com.todolist.Risiko
import com.todolist.ui.kaca.CentangBulat
import com.todolist.ui.kaca.KartuKaca
import com.todolist.ui.tema.LocalGayaKaca

/** Label kecil berwarna (status, streak, jadwal). */
@Composable
fun Label(teks: String, latar: Color, warna: Color, modifier: Modifier = Modifier) {
    Surface(color = latar, contentColor = warna, shape = RoundedCornerShape(8.dp), modifier = modifier) {
        Text(
            teks, style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), maxLines = 1
        )
    }
}

@Composable
fun LabelStatus(status: StatusKegiatan) {
    val s = MaterialTheme.colorScheme
    when (status) {
        StatusKegiatan.TERLEWAT -> Label("Terlewat", s.errorContainer, s.onErrorContainer)
        StatusKegiatan.DITUNDA -> Label("Mulai besok", s.surfaceContainerHighest, s.onSurfaceVariant)
        StatusKegiatan.BERLANGSUNG -> Label("Sekarang", s.primaryContainer, s.onPrimaryContainer)
        else -> {}
    }
}

/** Titik warna aksen kelompok. */
@Composable
fun TitikWarna(warna: Color, ukuran: Int = 10) {
    Box(Modifier.size(ukuran.dp).clip(CircleShape).background(warna))
}

/**
 * Satu baris kegiatan berbentuk kartu kaca: jam di kiri, garis warna rutinitas, nama + keterangan
 * di tengah, centang bulat di kanan. [keterangan] opsional (mis. nama kelompok di lini waktu Hari ini);
 * [warnaKeterangan] juga menjadi warna garis vertikal.
 */
@Composable
fun BarisKegiatan(
    kegiatan: ItemKegiatan,
    status: StatusKegiatan,
    onCentang: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    keterangan: String? = null,
    warnaKeterangan: Color? = null,
    tampilCatatan: Boolean = false,
    onFokus: (() -> Unit)? = null,
    bentrok: String? = null,
    risiko: Risiko? = null
) {
    val selesai = status == StatusKegiatan.SELESAI
    val bisaDicentang = status != StatusKegiatan.DITUNDA
    val rawan = risiko != null && risiko.peluang >= PrediksiRisiko.AMBANG_RAWAN &&
        (status == StatusKegiatan.MENUNGGU || status == StatusKegiatan.BERLANGSUNG)
    val gaya = LocalGayaKaca.current
    val garis = warnaKeterangan ?: MaterialTheme.colorScheme.primary
    KartuKaca(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        onClick = if (bisaDicentang) ({ onCentang(!selesai) }) else null,
        bentuk = RoundedCornerShape(18.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.width(46.dp)) {
                Text(
                    kegiatan.waktuJam.ifEmpty { "—" },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (status == StatusKegiatan.BERLANGSUNG) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (kegiatan.durasiMenit > 0) {
                    Text(
                        DataTugas.teksDurasi(kegiatan.durasiMenit),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Box(
                Modifier.padding(end = 10.dp).width(4.dp).fillMaxHeight().clip(RoundedCornerShape(4.dp))
                    .background(if (selesai) garis.copy(alpha = 0.35f) else garis)
            )
            Column(Modifier.weight(1f)) {
                Text(
                    kegiatan.nama,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (selesai) TextDecoration.LineThrough else null,
                    color = if (selesai) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                if (keterangan != null || bentrok != null || rawan || status != StatusKegiatan.MENUNGGU && status != StatusKegiatan.SELESAI) {
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (keterangan != null) {
                            Text(
                                keterangan, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        LabelStatus(status)
                        if (bentrok != null && status != StatusKegiatan.SELESAI) {
                            Label("Bentrok: $bentrok", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                        }
                    }
                }
                if (rawan) {
                    Text(
                        "⚠ Rawan terlewat", style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold, color = gaya.teksRawan
                    )
                }
                if (tampilCatatan && kegiatan.catatan.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Notes, contentDescription = null, modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            kegiatan.catatan, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (onFokus != null) {
                IconButton(onClick = onFokus) { Icon(Icons.Outlined.Timer, contentDescription = "Mulai fokus") }
            }
            CentangBulat(selesai, bisaDicentang, onCentang)
        }
    }
}

/** Dialog pemberitahuan kegiatan yang jamnya sudah lewat sehingga baru dimulai besok. */
@Composable
fun DialogDitunda(ditunda: List<ItemKegiatan>, onTutup: () -> Unit) {
    if (ditunda.isEmpty()) return
    AlertDialog(
        onDismissRequest = onTutup,
        confirmButton = { TextButton(onClick = onTutup) { Text("Mengerti") } },
        title = { Text("Dimulai besok") },
        text = { Text(DataTugas.pesanKegiatanDitunda(ditunda)) }
    )
}

/** Keadaan kosong di tengah layar. */
@Composable
fun KeadaanKosong(judul: String, isi: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(judul, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            isi, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}
