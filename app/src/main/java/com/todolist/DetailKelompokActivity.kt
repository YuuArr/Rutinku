package com.todolist

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Bundle
import android.text.Html
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.card.MaterialCardView
import java.util.Calendar

class DetailKelompokActivity : AppCompatActivity() {

    private var idKelompok: Int = -1
    // 0 = Semua, 1 = Tersisa, 2 = Selesai, 3 = Terlewat
    private var filterAktif: Int = 0

    private val receiverUpdateDetail = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val idDariSinyal = intent.getIntExtra("ID_KELOMPOK", -1)
            if (idDariSinyal == idKelompok) {
                DataTugas.muatData(this@DetailKelompokActivity)
                tampilkanDetail()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail_kelompok)

        DataTugas.terapkanWarnaSistemBar(this)

        idKelompok = intent.getIntExtra("ID_KELOMPOK", -1)
        if (idKelompok == -1) {
            finish()
            return
        }

        // Setup klik 4 Kartu Statistik sebagai filter
        findViewById<MaterialCardView>(R.id.statCardSemua).setOnClickListener {
            filterAktif = 0
            tampilkanDetail()
        }
        findViewById<MaterialCardView>(R.id.statCardTersisa).setOnClickListener {
            filterAktif = 1
            tampilkanDetail()
        }
        findViewById<MaterialCardView>(R.id.statCardSelesai).setOnClickListener {
            filterAktif = 2
            tampilkanDetail()
        }
        findViewById<MaterialCardView>(R.id.statCardTerlewat).setOnClickListener {
            filterAktif = 3
            tampilkanDetail()
        }

        val tombolEdit = findViewById<MaterialCardView>(R.id.tombolEditDetail)
        tombolEdit.setOnClickListener {
            val intentEdit = Intent(this, BuatKelompokActivity::class.java).apply {
                putExtra("ID_EDIT", idKelompok)
            }
            startActivity(intentEdit)
        }

        val tombolReset = findViewById<MaterialCardView>(R.id.tombolResetDetail)
        tombolReset.setOnClickListener {
            val kelompok = DataTugas.daftarKelompok.find { it.id == idKelompok } ?: return@setOnClickListener

            for (keg in kelompok.daftarKegiatan) {
                keg.selesai = false
                keg.tidakSelesai = false
            }

            kelompok.isNotifAktif = true
            if (kelompok.durasiHari > 0) {
                kelompok.waktuKadaluarsa = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, kelompok.durasiHari)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                }.timeInMillis
            }

            val ditunda = DataTugas.tundaKegiatanYangSudahLewat(kelompok)

            DataTugas.simpanData(this)
            DataTugas.tampilkanNotifikasiKelompok(this, kelompok.id)
            for (kegiatan in kelompok.daftarKegiatan) {
                DataTugas.aturAlarmKegiatan(this, kelompok.id, kegiatan)
            }

            filterAktif = 0
            tampilkanDetail()
            if (ditunda.isNotEmpty()) {
                android.app.AlertDialog.Builder(this)
                    .setTitle("Dimulai besok")
                    .setMessage(DataTugas.pesanKegiatanDitunda(ditunda))
                    .setPositiveButton("Mengerti", null)
                    .show()
            } else {
                Pesan.tampil(this, "Semua tugas di-reset!")
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter("com.todolist.UPDATE_DETAIL")
        // Broadcast internal aplikasi: tidak boleh diterima dari aplikasi lain
        ContextCompat.registerReceiver(
            this, receiverUpdateDetail, filter, ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(receiverUpdateDetail)
    }

    override fun onResume() {
        super.onResume()
        DataTugas.muatData(this)
        tampilkanDetail()
    }

    private fun tampilkanDetail() {
        val kelompok = DataTugas.daftarKelompok.find { it.id == idKelompok }
        if (kelompok == null) {
            finish()
            return
        }

        findViewById<TextView>(R.id.teksDetailJudul).text = kelompok.judul
        findViewById<TextView>(R.id.teksDetailInfoJadwal).text = if (kelompok.hariPengulangan.isNotEmpty()) {
            val namaHari = kelompok.hariPengulangan.map {
                when (it) {
                    Calendar.MONDAY -> "Senin"
                    Calendar.TUESDAY -> "Selasa"
                    Calendar.WEDNESDAY -> "Rabu"
                    Calendar.THURSDAY -> "Kamis"
                    Calendar.FRIDAY -> "Jumat"
                    Calendar.SATURDAY -> "Sabtu"
                    Calendar.SUNDAY -> "Minggu"
                    else -> ""
                }
            }
            "Jadwal: ${namaHari.joinToString(", ")}"
        } else if (kelompok.durasiHari > 0) {
            "Masa aktif: ${kelompok.durasiHari} hari"
        } else {
            "Masa aktif: Permanen"
        }

        // Hitung angka statistik
        val kegiatanHariIni = kelompok.kegiatanHariIni()
        val totalSemua = kegiatanHariIni.size
        val totalTersisa = kegiatanHariIni.count { !it.selesai && !it.tidakSelesai }
        val totalSelesai = kegiatanHariIni.count { it.selesai }
        val totalTerlewat = kegiatanHariIni.count { it.tidakSelesai }

        val angkaSemua = findViewById<TextView>(R.id.angkaStatSemua)
        val angkaTersisa = findViewById<TextView>(R.id.angkaStatTersisa)
        val angkaSelesai = findViewById<TextView>(R.id.angkaStatSelesai)
        val angkaTerlewat = findViewById<TextView>(R.id.angkaStatTerlewat)

        angkaSemua.text = totalSemua.toString()
        angkaTersisa.text = totalTersisa.toString()
        angkaSelesai.text = totalSelesai.toString()
        angkaTerlewat.text = totalTerlewat.toString()

        val cardSemua = findViewById<MaterialCardView>(R.id.statCardSemua)
        val cardTersisa = findViewById<MaterialCardView>(R.id.statCardTersisa)
        val cardSelesai = findViewById<MaterialCardView>(R.id.statCardSelesai)
        val cardTerlewat = findViewById<MaterialCardView>(R.id.statCardTerlewat)

        val tombolReset = findViewById<MaterialCardView>(R.id.tombolResetDetail)
        val ikonReset = findViewById<ImageView>(R.id.ikonResetDetail)
        val tombolEdit = findViewById<MaterialCardView>(R.id.tombolEditDetail)
        val ikonEdit = findViewById<ImageView>(R.id.ikonEditDetail)

        val modeGelap = DataTugas.isModeGelap(this)
        val daftarKartuStat = listOf(cardSemua, cardTersisa, cardSelesai, cardTerlewat)
        val daftarAngkaStat = listOf(angkaSemua, angkaTersisa, angkaSelesai, angkaTerlewat)

        if (modeGelap) {
            // MODE GELAP: Latar gelap pekat dengan garis tepi & angka neon menyala
            cardSemua.setCardBackgroundColor(Color.parseColor("#10232A"))
            cardTersisa.setCardBackgroundColor(Color.parseColor("#292212"))
            cardSelesai.setCardBackgroundColor(Color.parseColor("#112620"))
            cardTerlewat.setCardBackgroundColor(Color.parseColor("#1E162B"))

            val warnaNeonStat = listOf(
                Color.parseColor("#00E5FF"), // Electric Cyan
                Color.parseColor("#FFEA00"), // Neon Yellow
                Color.parseColor("#00E676"), // Neon Green
                Color.parseColor("#D500F9")  // Neon Purple
            )

            daftarKartuStat.forEachIndexed { index, card ->
                card.strokeColor = warnaNeonStat[index]
                card.strokeWidth = if (index == filterAktif) 7 else 3
                daftarAngkaStat[index].setTextColor(warnaNeonStat[index])
                val rel = card.getChildAt(0) as RelativeLayout
                (rel.getChildAt(0) as TextView).setTextColor(Color.WHITE)
            }

            // Tema Neon untuk Tombol Ikon Reset & Edit
            tombolReset.setCardBackgroundColor(Color.parseColor("#2B1420"))
            tombolReset.strokeColor = Color.parseColor("#FF1744")
            tombolReset.strokeWidth = 4
            ikonReset.setColorFilter(Color.parseColor("#FF1744"))

            tombolEdit.setCardBackgroundColor(Color.parseColor("#10232A"))
            tombolEdit.strokeColor = Color.parseColor("#00E5FF")
            tombolEdit.strokeWidth = 4
            ikonEdit.setColorFilter(Color.parseColor("#00E5FF"))
        } else {
            // MODE CERAH: Kartu berwarna colorful penuh
            cardSemua.setCardBackgroundColor(Color.parseColor("#B5C9FF"))
            cardTersisa.setCardBackgroundColor(Color.parseColor("#FFF176"))
            cardSelesai.setCardBackgroundColor(Color.parseColor("#C5EFE0"))
            cardTerlewat.setCardBackgroundColor(Color.parseColor("#F5D5F5"))

            daftarKartuStat.forEachIndexed { index, card ->
                card.strokeColor = Color.parseColor("#1976D2")
                card.strokeWidth = if (index == filterAktif) 6 else 0
                daftarAngkaStat[index].setTextColor(Color.parseColor("#1A1A1A"))
                val rel = card.getChildAt(0) as RelativeLayout
                (rel.getChildAt(0) as TextView).setTextColor(Color.parseColor("#1A1A1A"))
            }

            // Tema Cerah untuk Tombol Ikon Reset & Edit
            tombolReset.setCardBackgroundColor(Color.parseColor("#FFEBEE"))
            tombolReset.strokeColor = Color.parseColor("#E53935")
            tombolReset.strokeWidth = 3
            ikonReset.setColorFilter(Color.parseColor("#E53935"))

            tombolEdit.setCardBackgroundColor(Color.parseColor("#1976D2"))
            tombolEdit.strokeWidth = 0
            ikonEdit.setColorFilter(Color.WHITE)
        }

        findViewById<TextView>(R.id.labelDaftarTugasDetail).text = when (filterAktif) {
            1 -> "Kegiatan Tersisa ($totalTersisa)"
            2 -> "Kegiatan Selesai ($totalSelesai)"
            3 -> "Kegiatan Terlewat ($totalTerlewat)"
            else -> "Semua Kegiatan ($totalSemua)"
        }

        // Saring kegiatan sesuai kartu statistik yang dipilih
        val kegiatanTampil = when (filterAktif) {
            1 -> kegiatanHariIni.filter { !it.selesai && !it.tidakSelesai }
            2 -> kegiatanHariIni.filter { it.selesai }
            3 -> kegiatanHariIni.filter { it.tidakSelesai }
            else -> kegiatanHariIni
        }

        val wadahKegiatan = findViewById<LinearLayout>(R.id.wadahDetailKegiatan)
        wadahKegiatan.removeAllViews()

        for (kegiatan in kegiatanTampil) {
            val itemView = layoutInflater.inflate(R.layout.item_tugas_detail, wadahKegiatan, false)
            val btnCheck = itemView.findViewById<ImageButton>(R.id.btnCheckItemDetail)
            val wadahWaktu = itemView.findViewById<LinearLayout>(R.id.wadahWaktuItem)
            val teksWaktu = itemView.findViewById<TextView>(R.id.teksWaktuItemDetail)
            val teksNama = itemView.findViewById<TextView>(R.id.teksNamaItemDetail)

            // Bersihkan nama murni & tampilkan rentang waktu di baris atas
            val namaBersih = kegiatan.teks.replace(Regex("^\\[.*?\\]\\s*"), "")
            if (kegiatan.waktuJam.isNotEmpty()) {
                wadahWaktu.visibility = View.VISIBLE
                teksWaktu.text = if (kegiatan.durasiMenit > 0) {
                    "${kegiatan.waktuJam} - ${DataTugas.hitungJamSelesai(kegiatan.waktuJam, kegiatan.durasiMenit)}"
                } else {
                    kegiatan.waktuJam
                }
            } else {
                wadahWaktu.visibility = View.GONE
            }

            val teksCatatan = itemView.findViewById<TextView>(R.id.teksCatatanItemDetail)
            teksCatatan.visibility = if (kegiatan.catatan.isNotBlank()) View.VISIBLE else View.GONE
            teksCatatan.text = "📝 ${kegiatan.catatan}"

            when {
                kegiatan.selesai -> {
                    btnCheck.setImageResource(R.drawable.ic_check_detail_selesai)
                    teksNama.text = Html.fromHtml("<s>$namaBersih</s>", Html.FROM_HTML_MODE_LEGACY)
                    teksNama.setTextColor(ContextCompat.getColor(this, R.color.teks_sekunder))
                }
                kegiatan.tidakSelesai -> {
                    btnCheck.setImageResource(R.drawable.ic_check_detail_kosong)
                    teksNama.text = Html.fromHtml("<font color='#F44336'>$namaBersih (Terlewat)</font>", Html.FROM_HTML_MODE_LEGACY)
                }
                else -> {
                    btnCheck.setImageResource(R.drawable.ic_check_detail_kosong)
                    teksNama.text = namaBersih
                    teksNama.setTextColor(ContextCompat.getColor(this, R.color.teks_utama))
                }
            }

            // Klik tombol lingkaran centang untuk mengubah status selesai
            // Cari ulang lewat ID saat diklik: objek bisa diganti bila data dimuat ulang (receiver/notifikasi)
            val idKegiatan = kegiatan.id
            btnCheck.setOnClickListener {
                val kegTerkini = DataTugas.daftarKelompok.find { it.id == idKelompok }
                    ?.daftarKegiatan?.find { it.id == idKegiatan } ?: return@setOnClickListener
                kegTerkini.selesai = !kegTerkini.selesai
                if (kegTerkini.selesai) {
                    kegTerkini.tidakSelesai = false
                }

                DataTugas.simpanData(this)
                // Notifikasi otomatis disembunyikan bila semua kegiatan sudah beres
                DataTugas.tampilkanNotifikasiKelompok(this, idKelompok)
                tampilkanDetail()
            }

            wadahKegiatan.addView(itemView)
        }
    }
}