package com.todolist.ui.kaca

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.todolist.ui.tema.LocalAnimasiDekoratif
import com.todolist.ui.tema.LocalGayaKaca

/**
 * Latar gaya kaca: warna dasar + tiga bulatan cahaya buram yang bergerak pelan di belakang konten.
 * Cahaya digambar dengan gradasi radial yang memudar ke transparan, jadi tidak ada tepi kotak.
 */
@Composable
fun LatarBercahaya(modifier: Modifier = Modifier, isi: @Composable BoxScope.() -> Unit) {
    val gaya = LocalGayaKaca.current
    val gerak = if (LocalAnimasiDekoratif.current) {
        val transisi = rememberInfiniteTransition(label = "cahaya")
        val t by transisi.animateFloat(
            0f, 1f,
            infiniteRepeatable(tween(7_000, easing = LinearEasing), RepeatMode.Reverse),
            label = "geser-cahaya"
        )
        t
    } else 0.5f
    val kekuatan = if (gaya.gelap) 0.55f else 0.75f
    Box(modifier.fillMaxSize().background(gaya.latar)) {
        Canvas(Modifier.fillMaxSize()) {
            val (a, b, c) = gaya.cahaya
            val r = size.minDimension * 0.75f
            cahaya(a.copy(alpha = kekuatan), Offset(size.width * (0.05f + 0.1f * gerak), size.height * (0.35f + 0.05f * gerak)), r)
            cahaya(b.copy(alpha = kekuatan * 0.9f), Offset(size.width * (0.95f - 0.1f * gerak), size.height * (0.62f + 0.04f * gerak)), r)
            cahaya(c.copy(alpha = kekuatan * 0.6f), Offset(size.width * (0.4f + 0.15f * gerak), size.height * (1.0f - 0.04f * gerak)), r)
        }
        isi()
    }
}

private fun DrawScope.cahaya(warna: Color, pusat: Offset, radius: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            0f to warna, 0.45f to warna.copy(alpha = warna.alpha * 0.45f), 1f to Color.Transparent,
            center = pusat, radius = radius
        ),
        radius = radius, center = pusat
    )
}
