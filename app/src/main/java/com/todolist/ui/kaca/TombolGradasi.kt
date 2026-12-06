package com.todolist.ui.kaca

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.todolist.ui.tema.LocalGayaKaca
import com.todolist.ui.tema.Neon

/** Tombol utama berlatar gradasi cyan → ungu. */
@Composable
fun TombolGradasi(teks: String, ikon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val bentuk = RoundedCornerShape(14.dp)
    val bayangan = if (LocalGayaKaca.current.gelap) 14.dp else 6.dp
    Row(
        modifier
            .shadow(bayangan, bentuk, ambientColor = Neon.Ungu, spotColor = Neon.Ungu)
            .clip(bentuk)
            .background(Neon.gradasiAksen())
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (ikon != null) {
            Icon(ikon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(teks, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}
