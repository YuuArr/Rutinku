package com.todolist

import androidx.compose.ui.graphics.Color
import com.todolist.ui.tema.gayaKaca
import org.junit.Assert.assertEquals
import org.junit.Test

class TemaTest {
    @Test
    fun gayaGelap_sesuaiSpesifikasi() {
        val g = gayaKaca(gelap = true)
        assertEquals(Color(0xFF0D0B1A), g.latar)
        assertEquals(listOf(Color(0xFF7C3AED), Color(0xFF06B6D4), Color(0xFFF43F5E)), g.cahaya)
        assertEquals(Color.White.copy(alpha = 0.08f), g.isiKartu)
        assertEquals(Color.White.copy(alpha = 0.16f), g.tepiKartu)
        assertEquals(Color(0xFFFDA4AF), g.teksRawan)
    }

    @Test
    fun gayaTerang_sesuaiSpesifikasi() {
        val g = gayaKaca(gelap = false)
        assertEquals(Color(0xFFF4F2FF), g.latar)
        assertEquals(listOf(Color(0xFFC4B5FD), Color(0xFF67E8F9), Color(0xFFFDA4AF)), g.cahaya)
        assertEquals(Color.White.copy(alpha = 0.6f), g.isiKartu)
        assertEquals(Color.White.copy(alpha = 0.9f), g.tepiKartu)
        assertEquals(Color(0xFFE11D48), g.teksRawan)
    }
}
