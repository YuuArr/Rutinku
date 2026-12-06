package com.todolist.ui.tema

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.todolist.PilihanTema
import com.todolist.Setelan

/** Skema neon terang: ungu (utama), cyan (kedua), merah muda (ketiga) di atas latar lavender pucat. */
val SkemaTerang: ColorScheme = lightColorScheme(
    primary = Color(0xFF6D28D9), onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE), onPrimaryContainer = Color(0xFF2E1065),
    secondary = Color(0xFF0E7490), onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFFAFE), onSecondaryContainer = Color(0xFF083344),
    tertiary = Color(0xFFBE185D), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFCE7F3), onTertiaryContainer = Color(0xFF500724),
    error = Color(0xFFE11D48), onError = Color.White,
    errorContainer = Color(0xFFFFE4E6), onErrorContainer = Color(0xFF4C0519),
    background = Color(0xFFF4F2FF), onBackground = Color(0xFF1E1B2E),
    surface = Color(0xFFF4F2FF), onSurface = Color(0xFF1E1B2E),
    surfaceVariant = Color(0xFFE4E0F5), onSurfaceVariant = Color(0xFF5B5870),
    outline = Color(0xFF8A879B), outlineVariant = Color(0xFFD4D2E3),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF9F8FF),
    surfaceContainer = Color(0xFFF1EFFC), surfaceContainerHigh = Color(0xFFEBE8F8),
    surfaceContainerHighest = Color(0xFFE4E0F5)
)

/** Skema neon gelap: latar hampir hitam keunguan dengan aksen cyan/ungu menyala. */
val SkemaGelap: ColorScheme = darkColorScheme(
    primary = Color(0xFFC4B5FD), onPrimary = Color(0xFF2E1065),
    primaryContainer = Color(0xFF4C1D95), onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = Color(0xFF67E8F9), onSecondary = Color(0xFF083344),
    secondaryContainer = Color(0xFF155E75), onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = Color(0xFFF9A8D4), onTertiary = Color(0xFF500724),
    tertiaryContainer = Color(0xFF9D174D), onTertiaryContainer = Color(0xFFFCE7F3),
    error = Color(0xFFFDA4AF), onError = Color(0xFF4C0519),
    errorContainer = Color(0xFF881337), onErrorContainer = Color(0xFFFFE4E6),
    background = Color(0xFF0D0B1A), onBackground = Color(0xFFF2F0FF),
    surface = Color(0xFF0D0B1A), onSurface = Color(0xFFF2F0FF),
    surfaceVariant = Color(0xFF2A2640), onSurfaceVariant = Color(0xFFB9B6D6),
    outline = Color(0xFF7A7697), outlineVariant = Color(0xFF3A3654),
    surfaceContainerLowest = Color(0xFF090712), surfaceContainerLow = Color(0xFF16132A),
    surfaceContainer = Color(0xFF1C1833), surfaceContainerHigh = Color(0xFF241F3E),
    surfaceContainerHighest = Color(0xFF2C2749)
)

/** Warna aksen kelompok (titik warna / avatar), dipilih lewat indeksWarna. */
private val AKSEN = listOf(
    Color(0xFF00897B), Color(0xFF1E88E5), Color(0xFF8E24AA), Color(0xFFD81B60),
    Color(0xFFF4511E), Color(0xFFFFB300), Color(0xFF43A047), Color(0xFF3949AB)
)

fun warnaAksen(indeks: Int): Color = AKSEN[indeks.mod(AKSEN.size)]

fun pakaiModeGelap(pilihan: PilihanTema, sistemGelap: Boolean): Boolean = when (pilihan.mode) {
    Setelan.TEMA_TERANG -> false
    Setelan.TEMA_GELAP -> true
    else -> sistemGelap
}

@Composable
fun TemaRutinku(pilihan: PilihanTema, isi: @Composable () -> Unit) {
    val gelap = pakaiModeGelap(pilihan, isSystemInDarkTheme())
    val context = LocalContext.current
    val skema = when {
        pilihan.warnaDinamis && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (gelap) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        gelap -> SkemaGelap
        else -> SkemaTerang
    }
    val animasi = remember(context) { animasiSistemAktif(context) }
    CompositionLocalProvider(LocalGayaKaca provides gayaKaca(gelap), LocalAnimasiDekoratif provides animasi) {
        MaterialTheme(colorScheme = skema, content = isi)
    }
}
