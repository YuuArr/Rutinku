package com.todolist.ui.tema

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Warna inti gaya "kaca neon". */
object Neon {
    val Cyan = Color(0xFF06B6D4)
    val Ungu = Color(0xFF7C3AED)
    val MerahMuda = Color(0xFFF43F5E)
    val CentangCyan = Color(0xFF22D3EE)

    /** Gradasi aksen untuk tombol utama, pil navigasi, batang grafik. */
    fun gradasiAksen(): Brush = Brush.horizontalGradient(listOf(Cyan, Ungu))

    /**
     * Gradasi diagonal header cyan → ungu → merah muda. [geser] 0..1 menggeser posisi warna
     * (dianimasikan pelan bila animasi dekoratif aktif).
     */
    fun gradasiHeader(geser: Float, lebar: Float, tinggi: Float): Brush {
        val dx = lebar * geser
        return Brush.linearGradient(
            colors = listOf(Cyan, Ungu, MerahMuda, Cyan),
            start = Offset(-dx, 0f),
            end = Offset(lebar * 2f - dx, tinggi)
        )
    }
}

/** Token permukaan gaya kaca untuk mode terang/gelap. */
data class GayaKaca(
    val gelap: Boolean,
    val latar: Color,
    val cahaya: List<Color>,
    val isiKartu: Color,
    val tepiKartu: Color,
    val teksRawan: Color
)

fun gayaKaca(gelap: Boolean): GayaKaca = if (gelap) {
    GayaKaca(
        gelap = true,
        latar = Color(0xFF0D0B1A),
        cahaya = listOf(Color(0xFF7C3AED), Color(0xFF06B6D4), Color(0xFFF43F5E)),
        isiKartu = Color.White.copy(alpha = 0.08f),
        tepiKartu = Color.White.copy(alpha = 0.16f),
        teksRawan = Color(0xFFFDA4AF)
    )
} else {
    GayaKaca(
        gelap = false,
        latar = Color(0xFFF4F2FF),
        cahaya = listOf(Color(0xFFC4B5FD), Color(0xFF67E8F9), Color(0xFFFDA4AF)),
        isiKartu = Color.White.copy(alpha = 0.6f),
        tepiKartu = Color.White.copy(alpha = 0.9f),
        teksRawan = Color(0xFFE11D48)
    )
}

val LocalGayaKaca: ProvidableCompositionLocal<GayaKaca> = staticCompositionLocalOf { gayaKaca(gelap = true) }

/** false bila pengguna mematikan animasi di setelan sistem: gerakan dekoratif dimatikan. */
val LocalAnimasiDekoratif: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { true }

fun animasiSistemAktif(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
