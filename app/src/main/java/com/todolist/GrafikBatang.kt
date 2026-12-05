package com.todolist

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils

/**
 * Grafik batang sederhana: tinggi batang = persentase kegiatan selesai per hari.
 * Hari tanpa catatan digambar sebagai garis tipis di dasar.
 */
class GrafikBatang @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    data class Batang(val label: String, val persen: Int?, val teksAtas: String)

    private var data: List<Batang> = emptyList()
    private val dp = resources.displayMetrics.density

    private val catBatang = Paint(Paint.ANTI_ALIAS_FLAG)
    private val catLatar = Paint(Paint.ANTI_ALIAS_FLAG)
    private val catTeks = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11f, resources.displayMetrics)
    }
    private val kotak = RectF()

    fun setData(batang: List<Batang>, warnaAksen: Int) {
        data = batang
        catBatang.color = warnaAksen
        catLatar.color = ColorUtils.setAlphaComponent(warnaAksen, 40)
        catTeks.color = ContextCompat.getColor(context, R.color.teks_sekunder)
        contentDescription = batang.joinToString(", ") { "${it.label} ${it.persen?.let { p -> "$p persen" } ?: "tanpa data"}" }
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val tinggi = (180 * dp).toInt()
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), resolveSize(tinggi, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (data.isEmpty()) return

        val ruangLabelBawah = 20 * dp
        val ruangLabelAtas = 16 * dp
        val dasar = height - ruangLabelBawah
        val tinggiMaks = dasar - ruangLabelAtas
        val lebarKolom = width.toFloat() / data.size
        val lebarBatang = lebarKolom * 0.5f
        val radius = 6 * dp

        data.forEachIndexed { i, b ->
            val tengah = lebarKolom * i + lebarKolom / 2
            val kiri = tengah - lebarBatang / 2
            val kanan = tengah + lebarBatang / 2

            // Jalur latar penuh (100%)
            kotak.set(kiri, ruangLabelAtas, kanan, dasar)
            canvas.drawRoundRect(kotak, radius, radius, catLatar)

            if (b.persen != null) {
                val atas = dasar - tinggiMaks * (b.persen.coerceIn(0, 100) / 100f)
                kotak.set(kiri, atas, kanan, dasar)
                canvas.drawRoundRect(kotak, radius, radius, catBatang)
                canvas.drawText(b.teksAtas, tengah, atas - 4 * dp, catTeks)
            }
            canvas.drawText(b.label, tengah, height - 4 * dp, catTeks)
        }
    }

    companion object {
        fun warnaAksen(context: Context): Int =
            if (DataTugas.isModeGelap(context)) Color.parseColor("#00E5FF") else Color.parseColor("#1976D2")
    }
}
