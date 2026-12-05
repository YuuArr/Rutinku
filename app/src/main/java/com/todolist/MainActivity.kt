package com.todolist

import android.Manifest
import android.app.AlarmManager
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Html
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.google.android.material.card.MaterialCardView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.util.Calendar
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    companion object {
        private const val BATAS_UKURAN_CADANGAN = 5 * 1024 * 1024 // 5 MB
    }

    // Menyimpan ID kartu yang sedang memanjang (-1 berarti tidak ada)
    private var idKartuTerbuka: Int = -1
    private var waktuTerakhirExpand: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        DataTugas.terapkanWarnaSistemBar(this)

        // Tema diterapkan di AplikasiTugas; tombol ini berputar: Ikuti sistem -> Terang -> Gelap
        val tombolTema = findViewById<ImageButton>(R.id.tombolTema)
        tombolTema.contentDescription = TemaAplikasi.nama(TemaAplikasi.ambil(this))
        findViewById<ImageButton>(R.id.tombolStatistik).setOnClickListener {
            startActivity(Intent(this, StatistikActivity::class.java))
        }
        tombolTema.setOnClickListener {
            val namaTema = TemaAplikasi.pilihBerikutnya(this)
            Pesan.tampil(this, namaTema)
        }
        findViewById<ImageButton>(R.id.tombolMenu).setOnClickListener { tampilkanMenuLainnya(it) }

        // 1. Izin Notifikasi (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
            }
        }

        // 2. Izin Alarm Presisi (Android 12+): jelaskan dulu lewat dialog, cukup sekali
        tawarkanIzinAlarmPresisi()

        DataTugas.pastikanSaluranNotifikasiAda(this)
        DataTugas.jadwalkanPengecekanTengahMalam(this)
        DataTugas.jadwalkanRingkasanHarian(this)

        val tombolTambah = findViewById<FloatingActionButton>(R.id.tombolTambah)
        tombolTambah.setOnClickListener {
            startActivity(Intent(this, BuatKelompokActivity::class.java))
        }

        // Mengecilkan kartu yang terbuka secara halus saat pengguna melakukan scroll
        val scrollView = findViewById<ScrollView>(R.id.scrollViewMenuUtama)
        scrollView.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
            val selisihScroll = abs(scrollY - oldScrollY)
            val jedaAman = System.currentTimeMillis() - waktuTerakhirExpand > 350
            if (idKartuTerbuka != -1 && selisihScroll > 8 && jedaAman) {
                idKartuTerbuka = -1
                perbaruiStatusExpandKartu(animasi = true)
            }
        }

        perbaruiSapaan()
        perbaruiTemaTombolTambah()
        DataTugas.muatData(this)
        renderKelompokDiLayar()
    }

    override fun onResume() {
        super.onResume()
        idKartuTerbuka = -1
        DataTugas.terapkanWarnaSistemBar(this)
        perbaruiSapaan()
        perbaruiTemaTombolTambah()
        // Kejar reset harian yang terlewat (mis. HP mati saat pukul 00:00)
        val riwayat = DataTugas.jalankanResetHarianBilaPerlu(this, dariAlarmTengahMalam = false)
        DataTugas.muatData(this)
        renderKelompokDiLayar()
        // Streak dihitung dari database setelah riwayat terbaru tersimpan
        RepoRiwayat.simpanLatar(this, riwayat) { runOnUiThread { muatStreak() } }
    }

    // ===== Cadangkan & pulihkan data (file JSON lewat pemilih file sistem, tanpa izin penyimpanan) =====

    private val peluncurEkspor = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) eksporKe(uri) }

    private val peluncurImpor = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) bacaCadangan(uri) }

    private fun tampilkanMenuLainnya(jangkar: View) {
        PopupMenu(this, jangkar).apply {
            menu.add(0, 1, 0, "Cadangkan data…")
            menu.add(0, 2, 1, "Pulihkan dari cadangan…")
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    1 -> peluncurEkspor.launch("rutinku-cadangan-${DataTugas.kunciTanggal(Calendar.getInstance())}.json")
                    2 -> peluncurImpor.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                }
                true
            }
            show()
        }
    }

    private fun eksporKe(uri: Uri) {
        val kelompok = DataTugas.daftarKelompok.toList()
        val hariIni = DataTugas.kunciTanggal(Calendar.getInstance())
        lifecycleScope.launch {
            val hasil = withContext(Dispatchers.IO) {
                runCatching {
                    val riwayat = DatabaseRutinku.ambil(this@MainActivity).riwayatDao().semua()
                    val json = Cadangan.keJson(DataCadangan(tanggal = hariIni, kelompok = kelompok, riwayat = riwayat))
                    contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                        ?: error("File tidak bisa dibuka")
                    riwayat.size
                }
            }
            hasil.onSuccess { jumlahRiwayat ->
                tampilkanPesan("Cadangan tersimpan: ${kelompok.size} kelompok, $jumlahRiwayat catatan riwayat")
            }.onFailure {
                tampilkanPesan("Gagal menyimpan cadangan")
            }
        }
    }

    private fun bacaCadangan(uri: Uri) {
        lifecycleScope.launch {
            val data = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openInputStream(uri)?.use { masukan ->
                        // Batasi ukuran agar file salah pilih yang besar tidak menghabiskan memori
                        val byte = masukan.readNBytesAman(BATAS_UKURAN_CADANGAN + 1)
                        if (byte.size > BATAS_UKURAN_CADANGAN) null
                        else Cadangan.dariJson(String(byte, Charsets.UTF_8))
                    }
                }.getOrNull()
            }
            if (data == null) {
                tampilkanPesan("File ini bukan cadangan Rutinku yang valid")
                return@launch
            }
            AlertDialog.Builder(this@MainActivity)
                .setTitle("Pulihkan cadangan?")
                .setMessage(
                    "Cadangan ${data.tanggal.ifEmpty { "(tanpa tanggal)" }} berisi ${data.kelompok.size} kelompok " +
                        "dan ${data.riwayat.size} catatan riwayat.\n\n" +
                        "Semua data saat ini akan DIGANTI dan tidak bisa dikembalikan."
                )
                .setPositiveButton("Ganti data") { _, _ -> terapkanCadangan(data) }
                .setNegativeButton("Batal", null)
                .show()
        }
    }

    private fun terapkanCadangan(data: DataCadangan) {
        // Bersihkan alarm & notifikasi data lama
        for (k in DataTugas.daftarKelompok) {
            DataTugas.batalkanAlarmKelompok(this, k)
            NotificationManagerCompat.from(this).cancel(k.id)
        }

        val sekarang = Calendar.getInstance()
        Cadangan.bersihkanStatusBila(data.kelompok, data.tanggal, DataTugas.kunciTanggal(sekarang))
        DataTugas.daftarKelompok = data.kelompok.toMutableList()
        for (k in DataTugas.daftarKelompok.filter { it.isNotifAktif }) {
            DataTugas.tundaKegiatanYangSudahLewat(k, sekarang)
        }
        DataTugas.simpanData(this)
        DataTugas.pulihkanNotifikasiDanAlarm(this)
        renderKelompokDiLayar()

        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                val db = DatabaseRutinku.ambil(this@MainActivity)
                db.runInTransaction {
                    db.riwayatDao().hapusSemua()
                    db.riwayatDao().simpanSemua(data.riwayat)
                }
            }
            muatStreak()
            tampilkanPesan("Data dipulihkan")
        }
    }

    private fun java.io.InputStream.readNBytesAman(batas: Int): ByteArray {
        val keluaran = java.io.ByteArrayOutputStream()
        val penampung = ByteArray(8192)
        while (keluaran.size() < batas) {
            val n = read(penampung, 0, minOf(penampung.size, batas - keluaran.size()))
            if (n < 0) break
            keluaran.write(penampung, 0, n)
        }
        return keluaran.toByteArray()
    }

    // idKelompok -> jumlah hari berturut-turut semua kegiatan selesai
    private var petaStreak: Map<Int, Int> = emptyMap()

    private fun muatStreak() {
        if (isDestroyed) return
        val kelompok = DataTugas.daftarKelompok.toList()
        lifecycleScope.launch {
            petaStreak = withContext(Dispatchers.IO) { RepoRiwayat.petaStreak(this@MainActivity, kelompok) }
            perbaruiTeksStreak()
        }
    }

    /** Memperbarui label streak di kartu yang sudah tampil tanpa menggambar ulang seluruh daftar. */
    private fun perbaruiTeksStreak() {
        val wadah = findViewById<LinearLayout>(R.id.wadahDaftarTugasApp)
        for (i in 0 until wadah.childCount) {
            val kartu = wadah.getChildAt(i)
            val id = kartu.tag as? Int ?: continue
            val teks = kartu.findViewById<TextView>(R.id.teksStreakKartu) ?: continue
            val streak = petaStreak[id] ?: 0
            teks.visibility = if (streak > 0) View.VISIBLE else View.GONE
            teks.text = "🔥 $streak hari berturut-turut"
        }
    }

    private fun tampilkanPesan(pesan: String) = Pesan.tampil(this, pesan)

    private fun duplikatKelompok(idKelompok: Int) {
        val asal = DataTugas.daftarKelompok.find { it.id == idKelompok } ?: return
        var idBaru = System.currentTimeMillis().toInt()
        while (DataTugas.daftarKelompok.any { it.id == idBaru }) idBaru++
        val salinan = DataTugas.duplikatKelompok(asal, idBaru, DataTugas.ambilIndeksWarnaAcak())
        DataTugas.daftarKelompok.add(salinan)
        DataTugas.simpanData(this)
        renderKelompokDiLayar()
        tampilkanPesan("Disalin (nonaktif). Nyalakan sakelarnya bila siap.")
    }

    private fun konfirmasiHapus(idKelompok: Int) {
        val kelompok = DataTugas.daftarKelompok.find { it.id == idKelompok } ?: return
        AlertDialog.Builder(this)
            .setTitle("Hapus Kelompok")
            .setMessage("Hapus '${kelompok.judul}'?")
            .setPositiveButton("Hapus") { _, _ ->
                val terkini = DataTugas.daftarKelompok.find { it.id == idKelompok }
                if (terkini != null) DataTugas.batalkanAlarmKelompok(this, terkini)
                DataTugas.daftarKelompok.removeAll { it.id == idKelompok }
                DataTugas.simpanData(this)
                NotificationManagerCompat.from(this).cancel(idKelompok)
                renderKelompokDiLayar()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun gantiTampilDiNotifikasi(idKelompok: Int) {
        val kelompok = DataTugas.daftarKelompok.find { it.id == idKelompok } ?: return
        kelompok.tampilDiNotifikasi = !kelompok.tampilDiNotifikasi
        DataTugas.simpanData(this)
        if (kelompok.tampilDiNotifikasi && kelompok.isNotifAktif) {
            DataTugas.tampilkanNotifikasiKelompok(this, idKelompok)
            tampilkanPesan("Ditampilkan di panel notifikasi")
        } else {
            NotificationManagerCompat.from(this).cancel(idKelompok)
            tampilkanPesan("Disembunyikan dari panel notifikasi")
        }
        renderKelompokDiLayar()
    }

    private fun ubahStatusAktif(idKelompok: Int, aktif: Boolean) {
        val kelompok = DataTugas.daftarKelompok.find { it.id == idKelompok } ?: return
        kelompok.isNotifAktif = aktif
        if (aktif) {
            if (kelompok.daftarKegiatan.all { it.selesai || it.tidakSelesai }) {
                for (keg in kelompok.daftarKegiatan) {
                    keg.selesai = false
                    keg.tidakSelesai = false
                }
            }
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
            DataTugas.tampilkanNotifikasiKelompok(this, idKelompok)
            for (kegiatan in kelompok.daftarKegiatan) {
                if (!kegiatan.selesai && !kegiatan.tidakSelesai) {
                    DataTugas.aturAlarmKegiatan(this, idKelompok, kegiatan)
                }
            }
            if (ditunda.isNotEmpty()) {
                AlertDialog.Builder(this)
                    .setTitle("Dimulai besok")
                    .setMessage(DataTugas.pesanKegiatanDitunda(ditunda))
                    .setPositiveButton("Mengerti", null)
                    .show()
            } else {
                tampilkanPesan("Kelompok aktif")
            }
        } else {
            kelompok.waktuKadaluarsa = null
            DataTugas.simpanData(this)
            DataTugas.batalkanAlarmKelompok(this, kelompok)
            NotificationManagerCompat.from(this).cancel(idKelompok)
            tampilkanPesan("Kelompok dimatikan")
        }
        renderKelompokDiLayar()
    }

    private fun tawarkanIzinAlarmPresisi() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (alarmManager.canScheduleExactAlarms()) return

        val prefs = getSharedPreferences("SetelanIzin", Context.MODE_PRIVATE)
        if (prefs.getBoolean("SUDAH_TAWARKAN_ALARM", false)) return
        prefs.edit().putBoolean("SUDAH_TAWARKAN_ALARM", true).apply()

        AlertDialog.Builder(this)
            .setTitle("Izinkan alarm tepat waktu?")
            .setMessage(
                "Agar pengingat kegiatan dan reset harian pukul 00:00 berbunyi tepat waktu, " +
                    "aplikasi butuh izin \"Alarm & pengingat\". Tanpa izin ini pengingat bisa terlambat beberapa menit."
            )
            .setPositiveButton("Buka Pengaturan") { _, _ ->
                try {
                    startActivity(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))
                    )
                } catch (_: Exception) { }
            }
            .setNegativeButton("Nanti", null)
            .show()
    }

    private fun perbaruiTemaTombolTambah() {
        val tombolTambah = findViewById<FloatingActionButton>(R.id.tombolTambah)
        if (DataTugas.isModeGelap(this)) {
            tombolTambah.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#00E5FF"))
            tombolTambah.imageTintList = ColorStateList.valueOf(Color.parseColor("#121212"))
        } else {
            tombolTambah.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#1976D2"))
            tombolTambah.imageTintList = ColorStateList.valueOf(Color.WHITE)
        }
    }

    private fun perbaruiSapaan() {
        val jam = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val teksSapaan = when (jam) {
            in 4..10 -> "Selamat Pagi 👋"
            in 11..14 -> "Selamat Siang ☀️"
            in 15..18 -> "Selamat Sore 🌤️"
            else -> "Selamat Malam 🌙"
        }
        findViewById<TextView>(R.id.teksSapaanUtama).text = teksSapaan
    }

    // Menganimasikan perubahan tinggi kartu secara halus tanpa menghapus view
    private fun perbaruiStatusExpandKartu(animasi: Boolean) {
        val wadah = findViewById<LinearLayout>(R.id.wadahDaftarTugasApp)
        if (DataTugas.daftarKelompok.isEmpty()) return

        if (animasi) {
            val transisi = AutoTransition().apply {
                duration = 280L
                interpolator = FastOutSlowInInterpolator()
            }
            TransitionManager.beginDelayedTransition(wadah, transisi)
        }

        for (i in 0 until wadah.childCount) {
            val viewKartu = wadah.getChildAt(i)
            val idKelompokKartu = (viewKartu.tag as? Int) ?: continue
            val wadahExpand = viewKartu.findViewById<LinearLayout>(R.id.wadahRingkasanExpand) ?: continue

            val harusTerbuka = (idKelompokKartu == idKartuTerbuka)
            val statusBaru = if (harusTerbuka) View.VISIBLE else View.GONE
            if (wadahExpand.visibility != statusBaru) {
                wadahExpand.visibility = statusBaru
            }
        }
    }

    private fun renderKelompokDiLayar() {
        val wadah = findViewById<LinearLayout>(R.id.wadahDaftarTugasApp)
        wadah.removeAllViews()

        if (DataTugas.daftarKelompok.isEmpty()) {
            val teksKosong = TextView(this).apply {
                text = "Belum ada daftar tugas.\nTekan tombol + di pojok kanan bawah."
                textSize = 15f
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.teks_sekunder))
                setPadding(0, 100, 0, 0)
                gravity = Gravity.CENTER
            }
            wadah.addView(teksKosong)
            return
        }

        val totalKartu = DataTugas.daftarKelompok.size
        val radiusPx = (26 * resources.displayMetrics.density).toInt()
        val modeGelap = DataTugas.isModeGelap(this)

        DataTugas.daftarKelompok.forEachIndexed { index, kelompok ->
            val viewKartu = layoutInflater.inflate(R.layout.layout_kartu_kelompok, wadah, false)
            viewKartu.tag = kelompok.id

            // Samakan jarak tumpukan tepat sebesar radius sudut atas (-26dp) agar menyatu lurus
            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            if (index > 0) {
                params.topMargin = -radiusPx
            }
            viewKartu.layoutParams = params

            val kartuRoot = viewKartu.findViewById<MaterialCardView>(R.id.kartuKelompokRoot)
            val kontenKartu = kartuRoot.getChildAt(0) as LinearLayout

            // Kartu paling bawah diberi sudut membulat & padding normal; kartu di atasnya lurus rata
            val isKartuTerakhir = (index == totalKartu - 1)
            val radiusAtas = radiusPx.toFloat()
            val radiusBawah = if (isKartuTerakhir) radiusPx.toFloat() else 0f

            kartuRoot.shapeAppearanceModel = kartuRoot.shapeAppearanceModel
                .toBuilder()
                .setTopLeftCornerSize(radiusAtas)
                .setTopRightCornerSize(radiusAtas)
                .setBottomLeftCornerSize(radiusBawah)
                .setBottomRightCornerSize(radiusBawah)
                .build()

            val padHorizontal = (22 * resources.displayMetrics.density).toInt()
            val padTop = (20 * resources.displayMetrics.density).toInt()
            val padBottom = ((if (isKartuTerakhir) 24 else 44) * resources.displayMetrics.density).toInt()
            kontenKartu.setPadding(padHorizontal, padTop, padHorizontal, padBottom)

            val teksJudul = viewKartu.findViewById<TextView>(R.id.teksJudulKartu)
            val teksInfo = viewKartu.findViewById<TextView>(R.id.teksInfoKartu)
            val teksBadge = viewKartu.findViewById<TextView>(R.id.teksBadgeSelesai)
            val btnLonceng = viewKartu.findViewById<ImageButton>(R.id.btnToggleNotifPanel)
            val toggle = viewKartu.findViewById<Switch>(R.id.toggleNotifikasi)

            val wadahExpand = viewKartu.findViewById<LinearLayout>(R.id.wadahRingkasanExpand)
            val garisPemisah = viewKartu.findViewById<View>(R.id.garisPemisahKartu)
            val teksRingkasan = viewKartu.findViewById<TextView>(R.id.teksRingkasanIsi)
            val teksPetunjuk = viewKartu.findViewById<TextView>(R.id.teksPetunjukBuka)

            // Gunakan warna acak yang tersimpan pada masing-masing kelompok
            kartuRoot.setCardBackgroundColor(DataTugas.ambilWarnaKartu(this, kelompok))
            if (modeGelap) {
                kartuRoot.strokeWidth = (2 * resources.displayMetrics.density).toInt()
                kartuRoot.strokeColor = DataTugas.ambilWarnaNeon(kelompok)
            } else {
                kartuRoot.strokeWidth = 0
            }

            val gelap = DataTugas.isWarnaGelap(this, kelompok)
            val warnaTeks = if (gelap) Color.WHITE else Color.parseColor("#1A1A1A")
            val warnaSubTeks = if (gelap) Color.parseColor("#E0E0E0") else Color.parseColor("#333333")

            teksJudul.setTextColor(warnaTeks)
            teksInfo.setTextColor(warnaSubTeks)
            teksBadge.setTextColor(warnaTeks)
            teksRingkasan.setTextColor(warnaTeks)
            teksPetunjuk.setTextColor(warnaSubTeks)
            garisPemisah.setBackgroundColor(if (gelap) Color.parseColor("#40FFFFFF") else Color.parseColor("#26000000"))

            // Isi data teks
            val kegiatanHariIni = kelompok.kegiatanHariIni()
            val totalKegiatan = kegiatanHariIni.size
            val jumlahSelesai = kegiatanHariIni.count { it.selesai }

            teksJudul.text = kelompok.judul
            teksInfo.text = "$totalKegiatan Kegiatan"
            teksBadge.text = "$jumlahSelesai Selesai"

            val teksStreak = viewKartu.findViewById<TextView>(R.id.teksStreakKartu)
            teksStreak.setTextColor(warnaSubTeks)
            val streak = petaStreak[kelompok.id] ?: 0
            teksStreak.visibility = if (streak > 0) View.VISIBLE else View.GONE
            teksStreak.text = "🔥 $streak hari berturut-turut"

            // Ikon Lonceng Kecil: mengatur tampil/tidaknya di panel notifikasi
            btnLonceng.setColorFilter(warnaTeks)
            btnLonceng.alpha = if (kelompok.tampilDiNotifikasi) 1.0f else 0.35f

            // Listener hanya memegang ID: objek kelompok bisa diganti saat data dimuat ulang
            val idKelompok = kelompok.id
            btnLonceng.setOnClickListener { gantiTampilDiNotifikasi(idKelompok) }

            // Siapkan teks ringkasan lebih awal agar siap saat dianimasikan memanjang
            val sb = StringBuilder()
            for (keg in kegiatanHariIni) {
                val teksFormatted = DataTugas.formatTeksKegiatan(keg)
                when {
                    keg.selesai -> sb.append("✓ <s>$teksFormatted</s><br>")
                    keg.tidakSelesai -> sb.append("✕ $teksFormatted (Terlewat)<br>")
                    else -> sb.append("• $teksFormatted<br>")
                }
            }
            teksRingkasan.text = Html.fromHtml(sb.toString().removeSuffix("<br>"), Html.FROM_HTML_MODE_LEGACY)
            wadahExpand.visibility = if (idKartuTerbuka == kelompok.id) View.VISIBLE else View.GONE

            // Status Switch On/Off di luar kartu
            toggle.setOnCheckedChangeListener(null)
            toggle.isChecked = kelompok.isNotifAktif

            toggle.setOnCheckedChangeListener { _, isChecked -> ubahStatusAktif(idKelompok, isChecked) }

            // Logika Sentuhan 1 (Memanjang dengan animasi halus) & Sentuhan 2 (Masuk Detail)
            viewKartu.setOnClickListener {
                if (idKartuTerbuka != kelompok.id) {
                    idKartuTerbuka = kelompok.id
                    waktuTerakhirExpand = System.currentTimeMillis()
                    perbaruiStatusExpandKartu(animasi = true)
                } else {
                    val intentDetail = Intent(this, DetailKelompokActivity::class.java).apply {
                        putExtra("ID_KELOMPOK", kelompok.id)
                    }
                    startActivity(intentDetail)
                }
            }

            // Tekan lama: menu duplikat / hapus kelompok
            viewKartu.setOnLongClickListener {
                AlertDialog.Builder(this)
                    .setTitle(kelompok.judul)
                    .setItems(arrayOf("Duplikat", "Hapus")) { _, pilihan ->
                        when (pilihan) {
                            0 -> duplikatKelompok(idKelompok)
                            1 -> konfirmasiHapus(idKelompok)
                        }
                    }
                    .show()
                return@setOnLongClickListener true
            }

            wadah.addView(viewKartu)
        }
    }
}