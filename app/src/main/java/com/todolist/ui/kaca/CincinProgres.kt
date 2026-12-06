package com.todolist.ui.kaca

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Cincin progres dengan persen di tengah. Digambar langsung (tanpa filter/bayangan) agar tidak
 * muncul kotak di sekitarnya. [kuas] opsional untuk garis bergradasi.
 */
@Composable
fun CincinProgres(
    selesai: Int,
    total: Int,
    ukuran: Dp = 70.dp,
    warna: Color = Color.White,
    warnaJalur: Color = Color.White.copy(alpha = 0.3f),
    kuas: Brush? = null,
    warnaTeks: Color = warna
) {
    val target = if (total == 0) 0f else selesai.toFloat() / total
    val nilai by animateFloatAsState(target, spring(stiffness = Spring.StiffnessVeryLow), label = "cincin")
    val persen = if (total == 0) "–" else "${selesai * 100 / total}%"
    Box(Modifier.size(ukuran).semantics { contentDescription = "Selesai $persen" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val tebal = size.minDimension * 0.1f
            val gaya = Stroke(width = tebal, cap = StrokeCap.Round)
            val inset = tebal / 2
            val ukuranBusur = androidx.compose.ui.geometry.Size(size.width - tebal, size.height - tebal)
            val kiriAtas = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(warnaJalur, 0f, 360f, false, kiriAtas, ukuranBusur, style = Stroke(width = tebal))
            if (nilai > 0f) {
                if (kuas != null) drawArc(kuas, -90f, 360f * nilai, false, kiriAtas, ukuranBusur, style = gaya)
                else drawArc(warna, -90f, 360f * nilai, false, kiriAtas, ukuranBusur, style = gaya)
            }
        }
        Text(
            persen, color = warnaTeks, fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = (ukuran.value * 0.22f).sp)
        )
    }
}
