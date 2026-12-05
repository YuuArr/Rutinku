package com.todolist.ui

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
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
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
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AplikasiRutinku(vm: RutinkuViewModel, bukaKelompok: Int?, bukaFokus: Boolean, sudahDibuka: () -> Unit) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val ditunda by vm.ditunda.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.pesan.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(bukaKelompok, bukaFokus) {
        if (bukaFokus) {
            nav.navigate(Rute.fokus()) { launchSingleTop = true }
            sudahDibuka()
        } else if (bukaKelompok != null) {
            nav.navigate(Rute.detail(bukaKelompok)) { launchSingleTop = true }
            sudahDibuka()
        }
    }

    NavHost(nav, startDestination = Tab.HARI_INI.rute) {
        Tab.entries.forEach { tab ->
            composable(tab.rute) {
                Scaffold(
                    topBar = { TopAppBar(title = { Text(if (tab == Tab.HARI_INI) "Rutinku" else tab.label) }) },
                    bottomBar = { BilahNavigasi(nav, tab) },
                    floatingActionButton = {
                        if (tab == Tab.RUTINITAS) ExtendedFloatingActionButton(
                            onClick = { nav.navigate(Rute.edit(-1)) },
                            icon = { Icon(Icons.Outlined.Add, null) },
                            text = { Text("Rutinitas baru") }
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

    DialogDitunda(ditunda, onTutup = vm::tutupDialogDitunda)
}

@Composable
private fun BilahNavigasi(nav: NavHostController, aktif: Tab) {
    val entri by nav.currentBackStackEntryAsState()
    val rute = entri?.destination?.route ?: aktif.rute
    NavigationBar {
        Tab.entries.forEach { tab ->
            val terpilih = rute == tab.rute
            NavigationBarItem(
                selected = terpilih,
                onClick = {
                    if (!terpilih) nav.navigate(tab.rute) {
                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(if (terpilih) tab.ikonAktif else tab.ikon, contentDescription = null) },
                label = { Text(tab.label) }
            )
        }
    }
}
