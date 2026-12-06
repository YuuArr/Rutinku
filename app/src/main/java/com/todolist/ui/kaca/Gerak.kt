package com.todolist.ui.kaca

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.todolist.ui.tema.LocalAnimasiDekoratif
import com.todolist.ui.tema.LocalGayaKaca
import com.todolist.ui.tema.Neon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Masuk bertahap: memudar + naik ~14 dp, jeda 80 ms per [indeks] (maks 8 langkah). Sekali per komposisi. */
fun Modifier.munculBertahap(indeks: Int): Modifier = composed {
    if (!LocalAnimasiDekoratif.current) return@composed this
    val naik = with(LocalDensity.current) { 14.dp.toPx() }
    val kemajuan = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(indeks.coerceIn(0, 8) * 80L)
        kemajuan.animateTo(1f, tween(450))
    }
    graphicsLayer {
        alpha = kemajuan.value
        translationY = (1f - kemajuan.value) * naik
    }
}

/** Tombol centang bulat; memantul saat diubah. Gelap: cyan menyala. Terang: gradasi. */
@Composable
fun CentangBulat(selesai: Boolean, aktif: Boolean, onUbah: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val gaya = LocalGayaKaca.current
    val skala = remember { Animatable(1f) }
    val pertama = remember { booleanArrayOf(true) }
    LaunchedEffect(selesai) {
        // Pantulan hanya saat status berubah, bukan saat baris pertama kali tampil
        if (pertama[0]) { pertama[0] = false; return@LaunchedEffect }
        launch {
            skala.snapTo(0.75f)
            skala.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        }
    }
    val tepi by animateColorAsState(
        if (selesai) Color.Transparent else MaterialTheme.colorScheme.outline.copy(alpha = if (aktif) 0.8f else 0.3f),
        label = "tepi-centang"
    )
    val ikonAlpha by animateFloatAsState(if (selesai) 1f else 0f, label = "ikon-centang")
    val latar = when {
        !selesai -> Modifier
        gaya.gelap -> Modifier.shadow(8.dp, CircleShape, ambientColor = Neon.CentangCyan, spotColor = Neon.CentangCyan)
            .background(Neon.CentangCyan, CircleShape)
        else -> Modifier.background(Neon.gradasiAksen(), CircleShape)
    }
    Box(
        modifier
            .size(28.dp)
            .graphicsLayer { scaleX = skala.value; scaleY = skala.value }
            .then(latar)
            .clip(CircleShape)
            .border(2.dp, tepi, CircleShape)
            .toggleable(value = selesai, enabled = aktif, role = Role.Checkbox, onValueChange = onUbah),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Rounded.Check, contentDescription = null,
            tint = if (gaya.gelap) Color(0xFF0D0B1A) else Color.White,
            modifier = Modifier.size(18.dp).graphicsLayer { alpha = ikonAlpha }
        )
    }
}
