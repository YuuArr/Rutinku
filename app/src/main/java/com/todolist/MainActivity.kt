package com.todolist

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todolist.ui.AplikasiRutinku
import com.todolist.ui.RutinkuViewModel
import com.todolist.ui.tema.TemaRutinku

class MainActivity : ComponentActivity() {
    private val vm: RutinkuViewModel by viewModels()

    /** Kelompok yang diminta dibuka dari notifikasi/widget. */
    private var bukaKelompok by mutableStateOf<Int?>(null)
    private var bukaFokus by mutableStateOf(false)

    private val mintaIzinNotif = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) bacaIntent(intent)

        setContent {
            val tema by Setelan.tema(this).collectAsStateWithLifecycle()
            TemaRutinku(tema) {
                AplikasiRutinku(vm, bukaKelompok, bukaFokus, sudahDibuka = { bukaKelompok = null; bukaFokus = false })
            }
        }
        mintaIzinNotifikasiSekali()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        bacaIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        // Kejar reset harian yang terlewat, tandai kegiatan terlewat, pasang ulang alarm harian
        vm.pemeliharaan()
    }

    private fun bacaIntent(intent: Intent?) {
        val id = intent?.getIntExtra(Notifikasi.EXTRA_ID_KELOMPOK, -1) ?: -1
        if (id != -1) bukaKelompok = id
        if (intent?.getBooleanExtra(Fokus.EXTRA_BUKA_FOKUS, false) == true) bukaFokus = true
    }

    private fun mintaIzinNotifikasiSekali() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || Notifikasi.boleh(this)) return
        val prefs = getSharedPreferences("SetelanIzin", Context.MODE_PRIVATE)
        if (prefs.getBoolean("SUDAH_MINTA_NOTIF", false)) return
        prefs.edit().putBoolean("SUDAH_MINTA_NOTIF", true).apply()
        mintaIzinNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
