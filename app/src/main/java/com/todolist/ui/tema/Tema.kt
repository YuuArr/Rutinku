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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.todolist.PilihanTema
import com.todolist.Setelan

/** Skema teal (dipakai bila warna dinamis tidak tersedia/dimatikan). */
val SkemaTerang: ColorScheme = lightColorScheme(
    primary = Color(0xFF006A60), onPrimary = Color.White,
    primaryContainer = Color(0xFF74F8E5), onPrimaryContainer = Color(0xFF00201C),
    secondary = Color(0xFF4A635F), onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCE8E2), onSecondaryContainer = Color(0xFF05201C),
    tertiary = Color(0xFF456179), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCCE5FF), onTertiaryContainer = Color(0xFF001E31),
    error = Color(0xFFBA1A1A), onError = Color.White,
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF4FBF8), onBackground = Color(0xFF171D1B),
    surface = Color(0xFFF4FBF8), onSurface = Color(0xFF171D1B),
    surfaceVariant = Color(0xFFDAE5E1), onSurfaceVariant = Color(0xFF3F4947),
    outline = Color(0xFF6F7977), outlineVariant = Color(0xFFBEC9C5),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFEFF5F2),
    surfaceContainer = Color(0xFFE9EFEC), surfaceContainerHigh = Color(0xFFE3EAE7),
    surfaceContainerHighest = Color(0xFFDDE4E1)
)

val SkemaGelap: ColorScheme = darkColorScheme(
    primary = Color(0xFF53DBC9), onPrimary = Color(0xFF003731),
    primaryContainer = Color(0xFF005048), onPrimaryContainer = Color(0xFF74F8E5),
    secondary = Color(0xFFB1CCC6), onSecondary = Color(0xFF1C3531),
    secondaryContainer = Color(0xFF334B47), onSecondaryContainer = Color(0xFFCCE8E2),
    tertiary = Color(0xFFADCAE6), onTertiary = Color(0xFF153349),
    tertiaryContainer = Color(0xFF2D4961), onTertiaryContainer = Color(0xFFCCE5FF),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0E1513), onBackground = Color(0xFFDDE4E1),
    surface = Color(0xFF0E1513), onSurface = Color(0xFFDDE4E1),
    surfaceVariant = Color(0xFF3F4947), onSurfaceVariant = Color(0xFFBEC9C5),
    outline = Color(0xFF899390), outlineVariant = Color(0xFF3F4947),
    surfaceContainerLowest = Color(0xFF090F0E), surfaceContainerLow = Color(0xFF171D1B),
    surfaceContainer = Color(0xFF1B211F), surfaceContainerHigh = Color(0xFF252B2A),
    surfaceContainerHighest = Color(0xFF303634)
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
    MaterialTheme(colorScheme = skema, content = isi)
}
