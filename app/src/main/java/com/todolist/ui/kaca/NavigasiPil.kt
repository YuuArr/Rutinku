package com.todolist.ui.kaca

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.todolist.ui.tema.LocalGayaKaca
import com.todolist.ui.tema.Neon

data class ItemNav(val label: String, val ikon: ImageVector)

/** Tinggi navigasi pil + margin bawahnya; layar memakai ini untuk ruang kosong di bawah daftar. */
val TINGGI_NAVIGASI_PIL = 58.dp
val MARGIN_NAVIGASI_PIL = 16.dp

/** Navigasi bawah berbentuk pil yang melayang. Tab aktif = pil gradasi berisi ikon + label. */
@Composable
fun NavigasiPil(item: List<ItemNav>, aktif: Int, onPilih: (Int) -> Unit, modifier: Modifier = Modifier) {
    val gaya = LocalGayaKaca.current
    val bentuk = RoundedCornerShape(50)
    val latar = if (gaya.gelap) Color(0xFF1A1630).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.88f)
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = MARGIN_NAVIGASI_PIL)
            .height(TINGGI_NAVIGASI_PIL)
            .shadow(16.dp, bentuk, ambientColor = Neon.Ungu.copy(alpha = 0.4f), spotColor = Neon.Ungu.copy(alpha = 0.4f))
            .clip(bentuk)
            .background(latar)
            .border(1.dp, gaya.tepiKartu, bentuk)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        item.forEachIndexed { i, it ->
            val terpilih = i == aktif
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .then(if (terpilih) Modifier.background(Neon.gradasiAksen()) else Modifier)
                    .clickable(role = Role.Tab) { onPilih(i) }
                    .semantics { selected = terpilih; contentDescription = it.label }
                    .animateContentSize()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        it.ikon, contentDescription = null, modifier = Modifier.size(22.dp),
                        tint = if (terpilih) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AnimatedVisibility(terpilih, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
                        Row {
                            Spacer(Modifier.width(6.dp))
                            Text(it.label, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
