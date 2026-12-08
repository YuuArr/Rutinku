package com.todolist.ui

import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.todolist.ui.kaca.ItemNav
import com.todolist.ui.kaca.LatarBercahaya
import com.todolist.ui.kaca.MARGIN_NAVIGASI_PIL
import com.todolist.ui.kaca.NavigasiPil
import com.todolist.ui.kaca.TombolGradasi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.automirrored.filled.ListAlt as ListAltPenuh
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

private enum class Tab(val rute: String, val label: String, val ikon: ImageVector, val ikonAktif: ImageVector) {
    HARI_INI("hari_ini", "Hari ini", Icons.Outlined.Today, Icons.Filled.Today),
    RUTINITAS("rutinitas", "Rutinitas", Icons.AutoMirrored.Outlined.ListAlt, Icons.AutoMirrored.Filled.ListAltPenuh),
    STATISTIK("statistik", "Statistik", Icons.Outlined.BarChart, Icons.Filled.BarChart),
    SETELAN("setelan", "Setelan", Icons.Outlined.Settings, Icons.Filled.Settings)
}

object Rute {
    fun detail(id: Int) = "detail/$id"
    fun edit(id: Int) = "edit/$id"
    fun fokus(idKelompok: Int = -1, idKegiatan: Int = -1) = "fokus?k=$idKelompok&g=$idKegiatan"
}

/**
 * Akar UI. [bukaKelompok] = ID kelompok dari notifikasi/widget yang ingin langsung dibuka
 * (dikonsumsi sekali lewat [sudahDibuka]).
 */
/** Lama tampil snackbar biasa dan snackbar dengan tombol Urungkan. */
private const val LAMA_PESAN_MS = 2_500L
private const val LAMA_URUNGKAN_MS = 5_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AplikasiRutinku(vm: RutinkuViewModel, bukaKelompok: Int?, bukaFokus: Boolean, sudahDibuka: () -> Unit) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val ditunda by vm.ditunda.collectAsStateWithLifecycle()

    val mintaPersetujuanAi by vm.mintaPersetujuanAi.collectAsStateWithLifecycle()

    // Pesan singkat: pesan baru langsung menggantikan yang lama (collectLatest membatalkan & menutupnya),
    // dan tiap pesan tertutup sendiri setelah beberapa detik
    LaunchedEffect(Unit) {
        vm.pesan.collectLatest {
            withTimeoutOrNull(LAMA_PESAN_MS) { snackbar.showSnackbar(it, duration = SnackbarDuration.Indefinite) }
        }
    }
    LaunchedEffect(Unit) {
        vm.urungan.collectLatest { (teks, u) ->
            val hasil = withTimeoutOrNull(LAMA_URUNGKAN_MS) {
                snackbar.showSnackbar(teks, actionLabel = "Urungkan", duration = SnackbarDuration.Indefinite)
            }
            if (hasil == SnackbarResult.ActionPerformed) vm.urungkan(u)
        }
    }
    LaunchedEffect(bukaKelompok, bukaFokus) {
        if (bukaFokus) {
            nav.navigate(Rute.fokus()) { launchSingleTop = true }
            sudahDibuka()
        } else if (bukaKelompok != null) {
            nav.navigate(Rute.detail(bukaKelompok)) { launchSingleTop = true }
            sudahDibuka()
        }
    }

    LatarBercahaya {
        NavHost(
            nav, startDestination = Tab.HARI_INI.rute,
            enterTransition = { fadeIn(tween(250)) + slideInHorizontally(tween(250)) { it / 8 } },
            exitTransition = { fadeOut(tween(200)) + slideOutHorizontally(tween(250)) { -it / 8 } },
            popEnterTransition = { fadeIn(tween(250)) + slideInHorizontally(tween(250)) { -it / 8 } },
            popExitTransition = { fadeOut(tween(200)) + slideOutHorizontally(tween(250)) { it / 8 } }
        ) {
            Tab.entries.forEach { tab ->
                composable(tab.rute) {
                    val gulirBilah = TopAppBarDefaults.pinnedScrollBehavior()
                    Scaffold(
                        modifier = Modifier.nestedScroll(gulirBilah.nestedScrollConnection),
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0),
                        topBar = {
                            if (tab != Tab.HARI_INI) TopAppBar(
                                title = { Text(tab.label, fontWeight = FontWeight.Bold) },
                                colors = warnaBilahKaca(), scrollBehavior = gulirBilah
                            )
                        },
                        bottomBar = { BilahNavigasi(nav, tab) },
                        floatingActionButton = {
                            if (tab == Tab.RUTINITAS) TombolGradasi(
                                "Rutinitas baru", Icons.Outlined.Add, onClick = { nav.navigate(Rute.edit(-1)) },
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        },
                        snackbarHost = { SnackbarHost(snackbar) }
                    ) { padding ->
                        when (tab) {
                            Tab.HARI_INI -> LayarHariIni(
                                vm, { nav.navigate(Rute.detail(it)) }, { k, g -> nav.navigate(Rute.fokus(k, g)) }, padding
                            )
                            Tab.RUTINITAS -> LayarRutinitas(vm, { nav.navigate(Rute.detail(it)) }, padding)
                            Tab.STATISTIK -> LayarStatistik(padding)
                            Tab.SETELAN -> LayarSetelan(vm, padding)
                        }
                    }
                }
            }
            composable("detail/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entri ->
                val id = entri.arguments?.getInt("id") ?: -1
                LayarDetail(
                    vm, id, kembali = { nav.popBackStack() }, ubah = { nav.navigate(Rute.edit(it)) },
                    fokus = { g -> nav.navigate(Rute.fokus(id, g)) }
                )
            }
            composable(
                "fokus?k={k}&g={g}",
                arguments = listOf(
                    navArgument("k") { type = NavType.IntType; defaultValue = -1 },
                    navArgument("g") { type = NavType.IntType; defaultValue = -1 }
                )
            ) { entri ->
                LayarFokus(
                    vm, entri.arguments?.getInt("k") ?: -1, entri.arguments?.getInt("g") ?: -1,
                    kembali = { nav.popBackStack() }
                )
            }
            composable("edit/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) {
                LayarEdit(kembali = { nav.popBackStack() })
            }
        }
    }

    DialogDitunda(ditunda, onTutup = vm::tutupDialogDitunda)
    if (mintaPersetujuanAi) DialogPersetujuanAi(vm::jawabPersetujuanAi)
}

@Composable
private fun BilahNavigasi(nav: NavHostController, aktif: Tab) {
    val entri by nav.currentBackStackEntryAsState()
    val rute = entri?.destination?.route ?: aktif.rute
    val terpilih = Tab.entries.indexOfFirst { it.rute == rute }.takeIf { it >= 0 } ?: aktif.ordinal
    NavigasiPil(
        item = Tab.entries.map { ItemNav(it.label, if (it.ordinal == terpilih) it.ikonAktif else it.ikon) },
        aktif = terpilih,
        onPilih = { i ->
            val tab = Tab.entries[i]
            if (i != terpilih) nav.navigate(tab.rute) {
                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        },
        modifier = Modifier.navigationBarsPadding().padding(bottom = MARGIN_NAVIGASI_PIL)
    )
}
