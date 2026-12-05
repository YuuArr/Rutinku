package com.todolist

import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import java.util.Calendar

/** Pilihan tambahan satu baris input kegiatan (disimpan di tag view baris). */
private class NilaiBaris(var durasiJam: Int = 0, var pengingatSebelumMenit: Int = 0)

class BuatKelompokActivity : AppCompatActivity() {

    private val daftarViewKegiatan = mutableListOf<View>()
    private var idKelompokEdit: Int = -1
    private var jumlahHariAktif: Int = 1
    private val hariDipilihSet = mutableSetOf<Int>()
    private var sedangSyncHari = false

    private lateinit var petaTombolHari: Map<Int, TextView>

    override fun onCreate(savedInstanceState: Bundle?) {
        // Edge-to-edge di semua versi agar padding bar sistem & keyboard ditangani satu listener
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_buat_kelompok)

        DataTugas.terapkanWarnaSistemBar(this)

        val rootBuat = findViewById<View>(R.id.rootBuatKelompok)
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(rootBuat) { v, insets ->
            val systemBars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            // Edge-to-edge (Android 15+): adjustResize tidak lagi berlaku, jadi tinggi keyboard
            // ditambahkan manual agar kolom input bawah tidak tertutup
            val keyboard = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime())
            v.setPadding(
                systemBars.left, systemBars.top, systemBars.right,
                maxOf(systemBars.bottom, keyboard.bottom)
            )
            insets
        }

        val btnBatal = findViewById<MaterialCardView>(R.id.btnBatalBuat)
        val btnSimpan = findViewById<MaterialCardView>(R.id.btnSimpanBuat)
        val teksHeader = findViewById<TextView>(R.id.teksHeaderBuatKelompok)
        val inputJudul = findViewById<EditText>(R.id.inputJudulKelompok)

        val wadahKegiatan = findViewById<LinearLayout>(R.id.wadahDaftarKegiatan)
        val tombolTambahKegiatan = findViewById<MaterialCardView>(R.id.tombolTambahKegiatan)

        val chkSetiapHari = findViewById<CheckBox>(R.id.chkSetiapHari)
        val switchTampilNotifikasi = findViewById<Switch>(R.id.switchTampilNotifikasi)
        val wadahBagianMasaAktif = findViewById<LinearLayout>(R.id.wadahBagianMasaAktif)
        val switchPermanen = findViewById<Switch>(R.id.switchPermanen)
        val teksKetMasaAktif = findViewById<TextView>(R.id.teksKetMasaAktif)
        val wadahStepperHari = findViewById<LinearLayout>(R.id.wadahStepperHari)
        val btnKurangHari = findViewById<MaterialCardView>(R.id.btnKurangHari)
        val btnTambahHari = findViewById<MaterialCardView>(R.id.btnTambahHari)
        val teksAngkaHari = findViewById<TextView>(R.id.teksAngkaHari)

        petaTombolHari = mapOf(
            Calendar.MONDAY to findViewById(R.id.hariSenin),
            Calendar.TUESDAY to findViewById(R.id.hariSelasa),
            Calendar.WEDNESDAY to findViewById(R.id.hariRabu),
            Calendar.THURSDAY to findViewById(R.id.hariKamis),
            Calendar.FRIDAY to findViewById(R.id.hariJumat),
            Calendar.SATURDAY to findViewById(R.id.hariSabtu),
            Calendar.SUNDAY to findViewById(R.id.hariMinggu)
        )

        btnBatal.setOnClickListener { finish() }

        fun perbaruiTampilanHariDanMasaAktif() {
            val modeGelap = DataTugas.isModeGelap(this)
            val warnaLatarKartu = ContextCompat.getColor(this, R.color.latar_kartu)
            val warnaGaris = ContextCompat.getColor(this, R.color.garis_tepi)
            val warnaTeksUtama = ContextCompat.getColor(this, R.color.teks_utama)

            for ((kodeHari, tvHari) in petaTombolHari) {
                val aktif = hariDipilihSet.contains(kodeHari)
                val bgLingkaran = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (aktif) {
                        if (modeGelap) {
                            setColor(Color.parseColor("#2B1420"))
                            setStroke((2 * resources.displayMetrics.density).toInt(), Color.parseColor("#FF4081"))
                        } else {
                            setColor(Color.parseColor("#F5D5F5"))
                            setStroke(0, Color.TRANSPARENT)
                        }
                    } else {
                        setColor(warnaLatarKartu)
                        setStroke((1.5f * resources.displayMetrics.density).toInt(), warnaGaris)
                    }
                }
                tvHari.background = bgLingkaran
                tvHari.setTextColor(
                    if (aktif && modeGelap) Color.parseColor("#FF4081") else warnaTeksUtama
                )
            }

            sedangSyncHari = true
            chkSetiapHari.isChecked = (hariDipilihSet.size == 7)
            sedangSyncHari = false

            // Sembunyikan bagian masa aktif jika hari pengulangan dipilih
            wadahBagianMasaAktif.visibility = if (hariDipilihSet.isNotEmpty()) View.GONE else View.VISIBLE
        }

        for ((kodeHari, tvHari) in petaTombolHari) {
            tvHari.setOnClickListener {
                if (hariDipilihSet.contains(kodeHari)) {
                    hariDipilihSet.remove(kodeHari)
                } else {
                    hariDipilihSet.add(kodeHari)
                }
                perbaruiTampilanHariDanMasaAktif()
            }
        }

        chkSetiapHari.setOnCheckedChangeListener { _, isChecked ->
            if (sedangSyncHari) return@setOnCheckedChangeListener
            if (isChecked) {
                hariDipilihSet.addAll(petaTombolHari.keys)
            } else {
                hariDipilihSet.clear()
            }
            perbaruiTampilanHariDanMasaAktif()
        }

        switchPermanen.setOnCheckedChangeListener { _, isPermanen ->
            if (isPermanen) {
                wadahStepperHari.visibility = View.GONE
                teksKetMasaAktif.text = "Tetap aktif hingga dimatikan manual"
            } else {
                wadahStepperHari.visibility = View.VISIBLE
                teksKetMasaAktif.text = "Otomatis nonaktif setelah batas hari habis"
            }
        }

        btnKurangHari.setOnClickListener {
            if (jumlahHariAktif > 1) {
                jumlahHariAktif--
                teksAngkaHari.text = jumlahHariAktif.toString()
            }
        }

        btnTambahHari.setOnClickListener {
            if (jumlahHariAktif < 365) {
                jumlahHariAktif++
                teksAngkaHari.text = jumlahHariAktif.toString()
            }
        }

        terapkanTemaHalaman()

        idKelompokEdit = intent.getIntExtra("ID_EDIT", -1)
        if (idKelompokEdit != -1) {
            teksHeader.text = "Edit Kelompok"
            val kelompok = DataTugas.daftarKelompok.find { it.id == idKelompokEdit }
            if (kelompok != null) {
                inputJudul.setText(kelompok.judul)
                hariDipilihSet.addAll(kelompok.hariPengulangan)
                switchTampilNotifikasi.isChecked = kelompok.tampilDiNotifikasi

                if (kelompok.durasiHari > 0) {
                    switchPermanen.isChecked = false
                    jumlahHariAktif = kelompok.durasiHari
                    teksAngkaHari.text = jumlahHariAktif.toString()
                    wadahStepperHari.visibility = View.VISIBLE
                    teksKetMasaAktif.text = "Otomatis nonaktif setelah batas hari habis"
                } else {
                    switchPermanen.isChecked = true
                    wadahStepperHari.visibility = View.GONE
                }

                for (keg in kelompok.daftarKegiatan) {
                    val namaBersih = keg.teks.replace(Regex("^\\[.*?\\]\\s*"), "")
                    tambahBarisInputKegiatan(
                        wadahKegiatan, namaBersih, keg.waktuJam,
                        NilaiBaris(keg.durasiJam, keg.pengingatSebelumMenit)
                    )
                }
            }
        } else {
            tambahBarisInputKegiatan(wadahKegiatan)
        }

        perbaruiTampilanHariDanMasaAktif()

        tombolTambahKegiatan.setOnClickListener {
            tambahBarisInputKegiatan(wadahKegiatan)
        }

        btnSimpan.setOnClickListener {
            val judul = inputJudul.text.toString().trim()
            if (judul.isEmpty()) {
                Pesan.tampil(this, "Judul kelompok tidak boleh kosong!")
                return@setOnClickListener
            }

            val listKegiatanMentah = mutableListOf<ItemKegiatan>()
            var idKeg = 1
            for (viewBaris in daftarViewKegiatan) {
                val inputTeks = viewBaris.findViewById<EditText>(R.id.inputNamaKegiatan).text.toString().trim()
                var teksJam = viewBaris.findViewById<MaterialButton>(R.id.tombolJamKegiatan).text.toString()
                if (teksJam == "Set Jam") teksJam = ""

                val nilai = (viewBaris.tag as? NilaiBaris) ?: NilaiBaris()

                if (inputTeks.isNotEmpty()) {
                    listKegiatanMentah.add(
                        ItemKegiatan(
                            idKeg, inputTeks, teksJam, nilai.durasiJam,
                            pengingatSebelumMenit = if (teksJam.isEmpty()) 0 else nilai.pengingatSebelumMenit
                        )
                    )
                    idKeg++
                }
            }

            if (listKegiatanMentah.isEmpty()) {
                Pesan.tampil(this, "Minimal isi 1 kegiatan!")
                return@setOnClickListener
            }

            val listKegiatanTerurut = listKegiatanMentah.sortedWith(
                compareBy<ItemKegiatan> { it.waktuJam.isEmpty() }
                    .thenBy { it.waktuJam }
            ).toMutableList()

            val hariDipilih = hariDipilihSet.toMutableList()

            val durasi = if (hariDipilih.isNotEmpty() || switchPermanen.isChecked) {
                0
            } else {
                jumlahHariAktif
            }

            val batasWaktuMillis: Long? = if (durasi > 0) {
                Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, durasi)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                }.timeInMillis
            } else null

            val idKelompokBaru = if (idKelompokEdit != -1) idKelompokEdit else System.currentTimeMillis().toInt()

            val kelompokLama = DataTugas.daftarKelompok.find { it.id == idKelompokEdit }

            // Pertahankan status kegiatan yang tidak diubah (nama & jam sama) saat mengedit
            if (kelompokLama != null) {
                DataTugas.salinStatusKegiatan(kelompokLama.daftarKegiatan, listKegiatanTerurut)
            }
            val warnaTerpilih = if (kelompokLama != null && kelompokLama.indeksWarna != -1) {
                kelompokLama.indeksWarna
            } else {
                DataTugas.ambilIndeksWarnaAcak()
            }

            // Alarm lama memakai ID kegiatan lama: batalkan sebelum kelompok diganti
            if (kelompokLama != null) DataTugas.batalkanAlarmKelompok(this, kelompokLama)
            DataTugas.daftarKelompok.removeAll { it.id == idKelompokEdit }

            // Aktif sekarang bila tanpa jadwal, atau bila hari ini termasuk hari jadwalnya
            val hariIni = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
            val langsungAktif = hariDipilih.isEmpty() || hariDipilih.contains(hariIni)
            val pakaiNotif = switchTampilNotifikasi.isChecked

            val kelompokBaru = KelompokTugas(
                id = idKelompokBaru,
                judul = judul,
                daftarKegiatan = listKegiatanTerurut,
                hariPengulangan = hariDipilih,
                isNotifAktif = langsungAktif,
                tampilDiNotifikasi = pakaiNotif,
                durasiHari = durasi,
                waktuKadaluarsa = batasWaktuMillis,
                indeksWarna = warnaTerpilih
            )

            val ditunda = if (langsungAktif) DataTugas.tundaKegiatanYangSudahLewat(kelompokBaru) else emptyList()

            DataTugas.daftarKelompok.add(kelompokBaru)
            DataTugas.simpanData(this)

            if (langsungAktif) {
                DataTugas.tampilkanNotifikasiKelompok(this, idKelompokBaru)
                for (kegiatan in kelompokBaru.daftarKegiatan) {
                    DataTugas.aturAlarmKegiatan(this, idKelompokBaru, kegiatan)
                }
                Pesan.tampil(this, "Tersimpan & diaktifkan!")
            } else {
                androidx.core.app.NotificationManagerCompat.from(this).cancel(idKelompokBaru)
                Pesan.tampil(this, "Tersimpan! Menunggu hari jadwal.")
            }

            if (ditunda.isNotEmpty()) {
                // Beri tahu kegiatan yang jamnya sudah lewat; halaman ditutup setelah pengguna membaca
                AlertDialog.Builder(this)
                    .setTitle("Dimulai besok")
                    .setMessage(DataTugas.pesanKegiatanDitunda(ditunda))
                    .setPositiveButton("Mengerti", null)
                    .setOnDismissListener { finish() }
                    .show()
            } else {
                finish()
            }
        }
    }

    private fun terapkanTemaHalaman() {
        val modeGelap = DataTugas.isModeGelap(this)

        val btnBatal = findViewById<MaterialCardView>(R.id.btnBatalBuat)
        val teksIkonBatal = findViewById<TextView>(R.id.teksIkonBatal)
        val btnSimpan = findViewById<MaterialCardView>(R.id.btnSimpanBuat)
        val teksIkonSimpan = findViewById<TextView>(R.id.teksIkonSimpan)
        val lingkaranIkonJudul = findViewById<MaterialCardView>(R.id.lingkaranIkonJudul)
        val ikonJudul = findViewById<ImageView>(R.id.ikonJudulKelompok)
        val tombolTambahKegiatan = findViewById<MaterialCardView>(R.id.tombolTambahKegiatan)
        val teksTambahKegiatan = findViewById<TextView>(R.id.teksTambahKegiatan)
        val chkSetiapHari = findViewById<CheckBox>(R.id.chkSetiapHari)

        if (modeGelap) {
            // MODE GELAP: Aksen Neon Merah & Hijau
            btnBatal.setCardBackgroundColor(Color.parseColor("#2B1420"))
            btnBatal.strokeColor = Color.parseColor("#FF1744")
            btnBatal.strokeWidth = 4
            teksIkonBatal.setTextColor(Color.parseColor("#FF1744"))

            btnSimpan.setCardBackgroundColor(Color.parseColor("#112620"))
            btnSimpan.strokeColor = Color.parseColor("#00E676")
            btnSimpan.strokeWidth = 4
            teksIkonSimpan.setTextColor(Color.parseColor("#00E676"))

            lingkaranIkonJudul.setCardBackgroundColor(Color.parseColor("#292212"))
            lingkaranIkonJudul.strokeColor = Color.parseColor("#FFEA00")
            lingkaranIkonJudul.strokeWidth = 3
            ikonJudul.setColorFilter(Color.parseColor("#FFEA00"))

            tombolTambahKegiatan.setCardBackgroundColor(Color.parseColor("#10232A"))
            tombolTambahKegiatan.strokeColor = Color.parseColor("#00E5FF")
            tombolTambahKegiatan.strokeWidth = 3
            teksTambahKegiatan.setTextColor(Color.parseColor("#00E5FF"))

            chkSetiapHari.buttonTintList = ColorStateList.valueOf(Color.parseColor("#FF4081"))
        } else {
            // MODE CERAH: Merah Lembut & Hijau Lembut
            btnBatal.setCardBackgroundColor(Color.parseColor("#FFEBEE"))
            btnBatal.strokeColor = Color.parseColor("#E53935")
            btnBatal.strokeWidth = 3
            teksIkonBatal.setTextColor(Color.parseColor("#E53935"))

            btnSimpan.setCardBackgroundColor(Color.parseColor("#E8F5E9"))
            btnSimpan.strokeColor = Color.parseColor("#2E7D32")
            btnSimpan.strokeWidth = 3
            teksIkonSimpan.setTextColor(Color.parseColor("#2E7D32"))

            lingkaranIkonJudul.setCardBackgroundColor(Color.parseColor("#FFF176"))
            lingkaranIkonJudul.strokeWidth = 0
            ikonJudul.setColorFilter(Color.parseColor("#1A1A1A"))

            tombolTambahKegiatan.setCardBackgroundColor(Color.parseColor("#B5C9FF"))
            tombolTambahKegiatan.strokeWidth = 0
            teksTambahKegiatan.setTextColor(Color.parseColor("#1A1A1A"))

            chkSetiapHari.buttonTintList = ColorStateList.valueOf(Color.parseColor("#1A1A1A"))
        }
    }

    private fun tambahBarisInputKegiatan(
        wadah: LinearLayout,
        teksAwal: String = "",
        jamAwal: String = "",
        nilaiAwal: NilaiBaris = NilaiBaris()
    ) {
        val viewBaris = layoutInflater.inflate(R.layout.layout_input_kegiatan, wadah, false)
        val inputTeks = viewBaris.findViewById<EditText>(R.id.inputNamaKegiatan)
        val tombolJam = viewBaris.findViewById<MaterialButton>(R.id.tombolJamKegiatan)
        val tombolDurasi = viewBaris.findViewById<MaterialButton>(R.id.tombolDurasiKegiatan)
        val tombolPengingat = viewBaris.findViewById<MaterialButton>(R.id.tombolPengingatKegiatan)
        val tombolHapus = viewBaris.findViewById<ImageButton>(R.id.tombolHapusBaris)

        val modeGelap = DataTugas.isModeGelap(this)
        val warnaChip = if (modeGelap) Color.parseColor("#00E5FF") else Color.parseColor("#1976D2")
        for (tombol in listOf(tombolJam, tombolDurasi, tombolPengingat)) {
            tombol.setTextColor(warnaChip)
            tombol.strokeColor = ColorStateList.valueOf(warnaChip)
        }

        val nilai = nilaiAwal
        viewBaris.tag = nilai

        fun teksPengingat(menit: Int) = if (menit > 0) "🔔 $menit mnt sebelum" else "🔔 Tepat waktu"

        if (teksAwal.isNotEmpty()) inputTeks.setText(teksAwal)
        if (jamAwal.isNotEmpty()) {
            tombolJam.text = jamAwal
            tombolDurasi.visibility = View.VISIBLE
            tombolDurasi.text = if (nilai.durasiJam > 0) "Durasi: ${nilai.durasiJam} Jam" else "Durasi: -"
            tombolPengingat.visibility = View.VISIBLE
            tombolPengingat.text = teksPengingat(nilai.pengingatSebelumMenit)
        }

        tombolJam.setOnClickListener {
            val kalender = Calendar.getInstance()
            TimePickerDialog(this, { _, jam, menit ->
                tombolJam.text = String.format(java.util.Locale.ROOT, "%02d:%02d", jam, menit)
                tombolDurasi.visibility = View.VISIBLE
                tombolPengingat.visibility = View.VISIBLE
            }, kalender.get(Calendar.HOUR_OF_DAY), kalender.get(Calendar.MINUTE), true).show()
        }

        tombolDurasi.setOnClickListener {
            val pilihanDurasi = arrayOf("Tanpa durasi", "1 Jam", "2 Jam", "3 Jam", "4 Jam", "5 Jam", "6 Jam")
            AlertDialog.Builder(this)
                .setTitle("Berapa lama kegiatan berlangsung?")
                .setItems(pilihanDurasi) { _, which ->
                    nilai.durasiJam = which
                    tombolDurasi.text = if (which == 0) "Durasi: -" else "Durasi: $which Jam"
                }
                .show()
        }

        tombolPengingat.setOnClickListener {
            val pilihan = DataTugas.PILIHAN_PENGINGAT_SEBELUM
            val label = pilihan.map { if (it == 0) "Tepat waktu saja" else "$it menit sebelumnya" }.toTypedArray()
            AlertDialog.Builder(this)
                .setTitle("Kapan diingatkan?")
                .setItems(label) { _, which ->
                    nilai.pengingatSebelumMenit = pilihan[which]
                    tombolPengingat.text = teksPengingat(pilihan[which])
                }
                .show()
        }

        tombolHapus.setOnClickListener {
            wadah.removeView(viewBaris)
            daftarViewKegiatan.remove(viewBaris)
        }

        wadah.addView(viewBaris)
        daftarViewKegiatan.add(viewBaris)
    }
}