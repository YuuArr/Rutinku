package com.todolist

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

class StatistikActivity : AppCompatActivity() {

    private val namaHariSingkat = mapOf(
        Calendar.MONDAY to "Sen", Calendar.TUESDAY to "Sel", Calendar.WEDNESDAY to "Rab",
        Calendar.THURSDAY to "Kam", Calendar.FRIDAY to "Jum", Calendar.SATURDAY to "Sab", Calendar.SUNDAY to "Min"
    )

    private data class DataStatistik(
        val ringkasan30: List<RingkasanHari>,
        val seringTerlewat: List<KegiatanTerlewat>,
        val streak: Map<Int, Int>
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_statistik)
        DataTugas.terapkanWarnaSistemBar(this)
        terapkanTemaKartu()
    }

    override fun onResume() {
        super.onResume()
        DataTugas.muatData(this)
        val kelompok = DataTugas.daftarKelompok.toList()

        // Query database di thread latar, lalu tampilkan di main thread
        lifecycleScope.launch {
            val data = withContext(Dispatchers.IO) {
                val dao = DatabaseRutinku.ambil(this@StatistikActivity).riwayatDao()
                val dari30 = DataTugas.kunciTanggal(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -30) })
                DataStatistik(
                    ringkasan30 = dao.ringkasanPerHari(dari30),
                    seringTerlewat = dao.palingSeringTerlewat(dari30, 5),
                    streak = RepoRiwayat.petaStreak(this@StatistikActivity, kelompok)
                )
            }
            tampilkan(data, kelompok)
        }
    }

    private fun tampilkan(data: DataStatistik, kelompok: List<KelompokTugas>) {
        val kemarin = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val deret7 = RepoRiwayat.deretHarian(data.ringkasan30, kemarin, 7)

        findViewById<TextView>(R.id.angkaStreakTerbaik).text = (data.streak.values.maxOrNull() ?: 0).toString()
        findViewById<TextView>(R.id.angkaPersen7).text =
            RepoRiwayat.persenSelesai(deret7.mapNotNull { it.second })?.let { "$it%" } ?: "-"
        findViewById<TextView>(R.id.angkaPersen30).text =
            RepoRiwayat.persenSelesai(data.ringkasan30)?.let { "$it%" } ?: "-"

        val batang = deret7.map { (hari, r) ->
            val persen = r?.let { if (it.total == 0) 0 else it.selesai * 100 / it.total }
            GrafikBatang.Batang(
                label = namaHariSingkat[hari.get(Calendar.DAY_OF_WEEK)].orEmpty(),
                persen = persen,
                teksAtas = r?.let { "${it.selesai}/${it.total}" }.orEmpty()
            )
        }
        findViewById<GrafikBatang>(R.id.grafik7Hari).setData(batang, GrafikBatang.warnaAksen(this))

        // Streak per kelompok
        val wadahStreak = findViewById<LinearLayout>(R.id.wadahStreakKelompok)
        wadahStreak.removeAllViews()
        if (kelompok.isEmpty()) {
            wadahStreak.addView(barisTeks("Belum ada kelompok tugas.", ""))
        }
        for (k in kelompok.sortedByDescending { data.streak[it.id] ?: 0 }) {
            val streak = data.streak[k.id] ?: 0
            wadahStreak.addView(barisTeks(k.judul, if (streak > 0) "🔥 $streak hari" else "-"))
        }

        // Paling sering terlewat
        val wadahTerlewat = findViewById<LinearLayout>(R.id.wadahSeringTerlewat)
        wadahTerlewat.removeAllViews()
        if (data.seringTerlewat.isEmpty()) {
            val pesan = if (data.ringkasan30.isEmpty())
                "Riwayat akan muncul setelah hari pertama berakhir."
            else "Tidak ada kegiatan terlewat. Mantap! 🎉"
            wadahTerlewat.addView(barisTeks(pesan, ""))
        }
        for (t in data.seringTerlewat) {
            wadahTerlewat.addView(barisTeks("${t.namaKegiatan}  ·  ${t.judulKelompok}", "${t.jumlah}×"))
        }
    }

    /** Satu baris kartu: teks kiri & nilai kanan. */
    private fun barisTeks(kiri: String, kanan: String): View {
        val dp = resources.displayMetrics.density
        val kartu = MaterialCardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = (8 * dp).toInt() }
            radius = 14 * dp
            cardElevation = 0f
            setCardBackgroundColor(ContextCompat.getColor(this@StatistikActivity, R.color.latar_kartu))
            strokeColor = ContextCompat.getColor(this@StatistikActivity, R.color.garis_tepi)
            strokeWidth = (1 * dp).toInt()
        }
        val baris = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding((16 * dp).toInt(), (12 * dp).toInt(), (16 * dp).toInt(), (12 * dp).toInt())
        }
        baris.addView(TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            text = kiri
            textSize = 14f
            setTextColor(ContextCompat.getColor(this@StatistikActivity, R.color.teks_utama))
        })
        if (kanan.isNotEmpty()) {
            baris.addView(TextView(this).apply {
                text = kanan
                textSize = 14f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setTextColor(GrafikBatang.warnaAksen(this@StatistikActivity))
            })
        }
        kartu.addView(baris)
        return kartu
    }

    private fun terapkanTemaKartu() {
        if (!DataTugas.isModeGelap(this)) return
        // Mode gelap: latar pekat dengan garis & angka neon, seperti halaman detail
        val pasangan = listOf(
            Triple(R.id.kartuStreakTerbaik, "#292212", "#FFEA00"),
            Triple(R.id.kartuPersen7, "#112620", "#00E676"),
            Triple(R.id.kartuPersen30, "#10232A", "#00E5FF")
        )
        val angka = listOf(R.id.angkaStreakTerbaik, R.id.angkaPersen7, R.id.angkaPersen30)
        val label = listOf(R.id.labelStreakTerbaik, R.id.labelPersen7, R.id.labelPersen30)
        pasangan.forEachIndexed { i, (idKartu, latar, neon) ->
            findViewById<MaterialCardView>(idKartu).apply {
                setCardBackgroundColor(Color.parseColor(latar))
                strokeColor = Color.parseColor(neon)
                strokeWidth = (2 * resources.displayMetrics.density).toInt()
            }
            findViewById<TextView>(angka[i]).setTextColor(Color.parseColor(neon))
            findViewById<TextView>(label[i]).setTextColor(Color.WHITE)
        }
    }
}
