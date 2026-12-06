package com.todolist.ui.kaca

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.todolist.ui.tema.LocalGayaKaca
import com.todolist.ui.tema.Neon

/**
 * Kartu semi-transparan dengan garis tepi tipis (efek kaca). [sorot] menambah bayangan ungu
 * untuk kartu utama seperti "Berikutnya".
 */
@Composable
fun KartuKaca(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    sorot: Boolean = false,
    bentuk: Shape = RoundedCornerShape(22.dp),
    isi: @Composable ColumnScope.() -> Unit
) {
    val gaya = LocalGayaKaca.current
    // Kartu sorot lebih pekat agar teks tetap terbaca di atas header gradasi
    val warna = when {
        !sorot -> gaya.isiKartu
        // Pekat penuh: tepi header gradasi tidak boleh terlihat menembus kartu
        gaya.gelap -> Color(0xFF1E183C)
        else -> Color.White.copy(alpha = 0.97f)
    }
    val m = if (sorot) {
        modifier.shadow(18.dp, bentuk, ambientColor = Neon.Ungu, spotColor = Neon.Ungu.copy(alpha = if (gaya.gelap) 0.7f else 0.4f))
    } else modifier
    val tepi = BorderStroke(1.dp, gaya.tepiKartu)
    val konten: @Composable () -> Unit = { Column(content = isi) }
    if (onClick != null) {
        Surface(
            onClick = onClick, modifier = m, shape = bentuk, color = warna, border = tepi,
            contentColor = MaterialTheme.colorScheme.onSurface, content = konten
        )
    } else {
        Surface(
            modifier = m, shape = bentuk, color = warna, border = tepi,
            contentColor = MaterialTheme.colorScheme.onSurface, content = konten
        )
    }
}
