package com.example.stacjecenypaliw.ui

import android.os.Build
import android.content.pm.PackageManager
import android.Manifest.permission.POST_NOTIFICATIONS
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.example.stacjecenypaliw.AppViewModel
import com.example.stacjecenypaliw.StationsViewModel
import com.example.stacjecenypaliw.data.AppSettings
import com.example.stacjecenypaliw.data.Session
import com.example.stacjecenypaliw.ui.screens.*
import com.example.stacjecenypaliw.ui.theme.StacjeTheme

private object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val MAP = "map"
    const val STATION = "station/{id}"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
}

private data class TabItem(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    TabItem(Routes.MAP, "Mapa", Icons.Default.Place),
    TabItem("choose", "Ceny", Icons.Default.AddCircle),
    TabItem("stats", "Statystyki", Icons.AutoMirrored.Filled.List),
    TabItem("dates", "Terminy", Icons.Default.Notifications),
    TabItem(Routes.PROFILE, "Profil", Icons.Default.Person)
)

@Composable
fun StacjeApp(vm: AppViewModel = viewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    val preferences = settings ?: return
    val current = session ?: return
    StacjeTheme(preferences.themeMode, preferences.dynamicColor) {
        Surface(Modifier.fillMaxSize()) {
            // Nowa sesja ma własny stos nawigacji, także po wylogowaniu.
            key(current.authenticated, current.driverId) {
                if (current.authenticated) MainNav(vm, preferences, current) else LoginNav(vm)
            }
        }
    }
}

@Composable
private fun LoginNav(vm: AppViewModel) {
    val auth by vm.auth.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    NavHost(nav, Routes.LOGIN, Modifier.safeDrawingPadding()) {
        composable(Routes.LOGIN) {
            LoginScreen(
                state = auth, enabled = vm.accountsEnabled, onLogin = vm::signIn,
                onReset = vm::resetPassword, onGuest = vm::continueAsGuest, onDemo = vm::demo,
                onRegister = { vm.clearMessage(); nav.navigate(Routes.REGISTER) }
            )
        }
        composable(Routes.REGISTER) {
            RegisterScreen(
                state = auth, onRegister = vm::signUp,
                onBack = { vm.clearMessage(); nav.popBackStack() }
            )
        }
    }
}

@Composable
private fun MainNav(
    vm: AppViewModel,
    settings: AppSettings,
    session: Session,
    stations: StationsViewModel = viewModel()
) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val currentGarage by vm.garage.collectAsStateWithLifecycle()
    val garage = currentGarage?.takeIf { it.first == session.driverId }?.second
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) vm.checkAlerts()
    }
    fun requestAlerts() {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            permission.launch(POST_NOTIFICATIONS)
    }
    fun back() { nav.popBackStack() }
    if (garage?.cheaper == true && session.loggedIn) NearbyAlerts(stations)

    fun form(id: String, kind: String = "price") {
        if (session.loggedIn) nav.navigate("entry/" + kind + "/" + android.net.Uri.encode(id))
    }
    fun signOut() {
        stations.reset()
        vm.signOut()
    }
    Scaffold(
        bottomBar = {
            if (route != null && tabs.any { it.route == route }) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    tabs.forEach { tab ->
                        val destination = tab.route
                        NavigationBarItem(
                            selected = route == destination,
                            enabled = when (destination) {
                                "choose" -> session.loggedIn
                                "stats", "dates" -> garage != null
                                else -> true
                            },
                            onClick = {
                                if (destination != route) {
                                    nav.navigate(destination) {
                                        popUpTo(Routes.MAP) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = if (destination == "choose") "Dodaj cenę" else null) },
                            label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            nav, Routes.MAP,
            Modifier.padding(padding).consumeWindowInsets(padding)
        ) {
            composable("stats") {
                garage?.let { data ->
                    StatisticsScreen(data, session.userId, vm::chooseCar,
                        add = { nav.navigate("car") }, fill = { nav.navigate("fill") })
                }
            }
            composable("car") {
                CarForm(::back) { car ->
                    vm.chooseCar(car)
                    back()
                }
            }
            composable("fill") {
                garage?.let { data ->
                    data.car?.let { car ->
                        FillForm(car, data, session.userId, ::back) { fill ->
                            vm.updateDriver { it.copy(fills = it.fills + fill) }
                            back()
                        }
                    }
                }
            }
            composable("dates") {
                garage?.let { data ->
                    DeadlinesScreen(data.deadlines, edit = { nav.navigate("deadline/$it") }, remove = { item ->
                        vm.updateDriver { d -> d.copy(deadlines = d.deadlines.filterNot { it.id == item.id }) }
                        context.getSystemService(android.app.NotificationManager::class.java).cancel(item.id, 1)
                    })
                }
            }
            composable("deadline/{id}") { entry ->
                garage?.let { data ->
                    val old = data.deadlines.find { it.id == entry.arguments?.getString("id") }
                    DeadlineForm(old, ::back) { item ->
                        vm.updateDriver { it.save(item) }
                        requestAlerts()
                        back()
                    }
                }
            }
            composable("choose") {
                if (session.loggedIn) ChooseStation(stations, { nav.popBackStack() }) { form(it) }
            }
            composable("entry/{kind}/{id}") { entry ->
                val data by stations.catalog.collectAsStateWithLifecycle()
                val id = entry.arguments?.getString("id")
                val station = data.stations.find { it.id == id }
                val uid = session.userId
                if (station != null && uid != null) {
                    EntryForm(station,uid,entry.arguments?.getString("kind") == "review",
                        back = { nav.popBackStack() },
                        done = {
                            if (nav.currentBackStackEntry == entry) {
                                nav.popBackStack()
                                if (nav.currentDestination?.route == "choose") {
                                    nav.popBackStack(Routes.MAP,false)
                                    stations.setQuery("")
                                    stations.showList(false)
                                    stations.select(station)
                                    nav.navigate("station/"+android.net.Uri.encode(station.id))
                                }
                            }
                        })
                } else if (data.source == com.example.stacjecenypaliw.data.Source.LOADING) {
                    LinearProgressIndicator()
                } else {
                    TextButton(onClick={nav.popBackStack()}) { Text("Brak stacji • Wróć") }
                }
            }
            composable(Routes.MAP) {
                MapScreen(
                    vm = stations, fuels = settings.visibleFuels,
                    onPrice = if (session.loggedIn) { id -> form(id) } else null,
                    onSettings = { nav.navigate(Routes.SETTINGS) },
                    onDetails = { id -> nav.navigate("station/${android.net.Uri.encode(id)}") }
                )
            }
            composable(
                Routes.STATION, arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { entry ->
                val data by stations.catalog.collectAsStateWithLifecycle()
                val filters by stations.filters.collectAsStateWithLifecycle()
                val id = entry.arguments?.getString("id")
                val station = remember(data.stations, id) { data.stations.find { it.id == id } }
                StationDetailsScreen(
                    station, data.source, filters.fuel, filters.origin,
                    onBack = { nav.popBackStack() },
                    community = { current ->
                        CommunityInfo(current,session.loggedIn,{form(current.id)},
                            {form(current.id,"review")},::signOut)
                    },
                    onShowOnMap = { point ->
                        stations.select(point)
                        stations.showList(false)
                        nav.popBackStack(Routes.MAP,false)
                    }
                )
            }
            composable(Routes.PROFILE) {
                ProfileScreen(
                    settings, session, vm.accountsEnabled,
                    activityContent = {
                        session.userId?.let { uid ->
                            MyActivity(uid,stations,{nav.navigate("station/"+android.net.Uri.encode(it))},{form(it)})
                        }
                    },
                    onThemeSelected = vm::setThemeMode,
                    onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                    onSignOut = ::signOut, onSignIn = ::signOut
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    settings, vm::toggleFuel, vm::setShowAllFuels, vm::setDynamicColor,
                    alerts = {
                        if (garage != null && session.loggedIn) {
                            HorizontalDivider(Modifier.padding(vertical = 16.dp))
                            Text("Powiadomienia", style = MaterialTheme.typography.titleSmall)
                            SwitchRow("Niższa cena w pobliżu", "Do 5 km od pozycji GPS na mapie, gdy korzystasz z aplikacji.",
                                garage.cheaper, { enabled ->
                                    if (enabled) requestAlerts()
                                    vm.updateDriver { it.copy(cheaper = enabled) }
                                })
                            SwitchRow("Przypomnienie o dodaniu ceny", "Raz dziennie po 17.00", garage.daily, { enabled ->
                                if (enabled) requestAlerts()
                                vm.updateDriver { it.copy(daily = enabled) }
                            })
                            if (garage.cheaper || garage.daily) NotificationStatus()
                        }
                    },
                    onSignOut = if (!session.guest) ::signOut else null,
                    onBack = { nav.popBackStack() }
                )
            }
        }
    }
}
