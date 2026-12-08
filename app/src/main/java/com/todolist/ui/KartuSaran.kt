package com.todolist.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.todolist.asisten.Saran
import com.todolist.asisten.SumberSaran
import com.todolist.ui.kaca.KartuKaca

/**
 * Kartu "Saran untukmu" di Hari ini (di bawah Berikutnya). Tidak dipanggil bila tidak ada saran.
 * [cuaca] = ringkasan singkat di pojok (mis. "🌧 24° · hujan 05–07"); ✦ menandai saran dari AI.
 */
@Composable
fun KartuSaran(
    saran: List<Saran>,
    cuaca: String?,
    onJalankan: (Saran) -> Unit,
    onAbaikan: (Saran) -> Unit,
    modifier: Modifier = Modifier
) {
    KartuKaca(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) {
                Text(
                    "SARAN UNTUKMU", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.weight(1f))
                if (cuaca != null) {
                    Text(cuaca, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            saran.forEachIndexed { i, s ->
                if (i > 0) HorizontalDivider(Modifier.padding(top = 4.dp, end = 8.dp))
                Text(
                    (if (s.sumber == SumberSaran.AI) "✦ " else "") + s.teks,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp, end = 8.dp)
                )
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = { onAbaikan(s) }) { Text("Abaikan") }
                    if (s.aksi != null) {
                        Spacer(Modifier.width(4.dp))
                        TextButton(onClick = { onJalankan(s) }) { Text(s.labelAksi, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}
