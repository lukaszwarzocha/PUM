package com.example.stacjecenypaliw.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.stacjecenypaliw.AppViewModel
import com.example.stacjecenypaliw.data.AppSettings
import com.example.stacjecenypaliw.data.Session
import com.example.stacjecenypaliw.ui.screens.LoginScreen
import com.example.stacjecenypaliw.ui.screens.PlaceholderScreen
import com.example.stacjecenypaliw.ui.screens.ProfileScreen
import com.example.stacjecenypaliw.ui.screens.RegisterScreen
import com.example.stacjecenypaliw.ui.screens.SettingsScreen
import com.example.stacjecenypaliw.ui.theme.StacjeTheme

object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val MAP = "map"
    const val ADD_PRICE = "add_price"
    const val STATS = "stats"
    const val REMINDERS = "reminders"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
}

private data class TabItem(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    TabItem(Routes.MAP, "Mapa", Icons.Default.Place),
    TabItem(Routes.ADD_PRICE, "Dodaj cenę", Icons.Default.AddCircle),
    TabItem(Routes.STATS, "Statystyki", Icons.AutoMirrored.Filled.List),
    TabItem(Routes.REMINDERS, "Terminy", Icons.Default.Notifications),
    TabItem(Routes.PROFILE, "Profil", Icons.Default.Person)
)

@Composable
fun StacjeApp(vm: AppViewModel = viewModel()) {
    val settings by vm.settings.collectAsState()
    val session by vm.session.collectAsState()
    val s = settings
    val se = session

    if (s == null || se == null) {
        // Chwila na wczytanie ustawien z DataStore, zeby nie mignal zly motyw.
        Box(Modifier.fillMaxSize())
    } else {
        StacjeTheme(themeMode = s.themeMode, dynamicColor = s.dynamicColor) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                AppNav(vm = vm, settings = s, session = se)
            }
        }
    }
}

@Composable
private fun AppNav(vm: AppViewModel, settings: AppSettings, session: Session) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val start = remember { if (session.authenticated) Routes.MAP else Routes.LOGIN }

    fun goToMapAfterAuth(from: String) {
        nav.navigate(Routes.MAP) {
            popUpTo(from) { inclusive = true }
        }
    }

    Scaffold(
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo(Routes.MAP) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { inner ->
        NavHost(
            navController = nav,
            startDestination = start,
            modifier = Modifier.padding(inner)
        ) {
            composable(Routes.LOGIN) {
                LoginScreen(
                    onLogin = { email ->
                        vm.signIn(email)
                        goToMapAfterAuth(Routes.LOGIN)
                    },
                    onGuest = {
                        vm.continueAsGuest()
                        goToMapAfterAuth(Routes.LOGIN)
                    },
                    onRegister = { nav.navigate(Routes.REGISTER) }
                )
            }
            composable(Routes.REGISTER) {
                RegisterScreen(
                    onRegister = { username, email ->
                        vm.signUp(username, email)
                        nav.navigate(Routes.MAP) {
                            popUpTo(Routes.LOGIN) { inclusive = true }
                        }
                    },
                    onBack = { nav.popBackStack() }
                )
            }
            composable(Routes.MAP) {
                val fuels = if (settings.showAllFuels) {
                    "wszystkie paliwa"
                } else {
                    settings.fuels.joinToString(", ") { it.label }
                }
                PlaceholderScreen(
                    title = "Mapa stacji",
                    stage = "Etap 2",
                    extra = "Twoje paliwo: $fuels",
                    points = listOf(
                        "mapa stacji z całej Polski z cenami",
                        "filtr paliw zgodny z ustawieniem „Moje paliwo”",
                        "lista stacji wg ceny i odległości",
                        "ekran szczegółów stacji"
                    )
                )
            }
            composable(Routes.ADD_PRICE) {
                PlaceholderScreen(
                    title = "Dodaj cenę",
                    stage = "Etap 3",
                    points = listOf(
                        "jeden wpis dziennie z cenami wszystkich paliw",
                        "najbliższe stacje i wyszukiwarka",
                        "edycja wpisu do końca dnia",
                        "opcjonalne zdjęcie cennika",
                        "oceny i potwierdzenia cen"
                    )
                )
            }
            composable(Routes.STATS) {
                PlaceholderScreen(
                    title = "Statystyki",
                    stage = "Etap 4",
                    points = listOf(
                        "dodawanie aut i tankowań",
                        "spalanie metodą od pełnego baku do pełnego",
                        "koszty miesięczne i wykres"
                    )
                )
            }
            composable(Routes.REMINDERS) {
                PlaceholderScreen(
                    title = "Terminy",
                    stage = "Etap 4",
                    points = listOf(
                        "przypomnienia o przeglądzie i ubezpieczeniu",
                        "przypomnienie tydzień przed lub we własnym terminie",
                        "walidacja: nie później niż koniec ważności"
                    )
                )
            }
            composable(Routes.PROFILE) {
                ProfileScreen(
                    settings = settings,
                    session = session,
                    onThemeSelected = vm::setThemeMode,
                    onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                    onSignOut = {
                        vm.signOut()
                        nav.navigate(Routes.LOGIN) {
                            popUpTo(nav.graph.id) { inclusive = true }
                        }
                    },
                    onSignIn = {
                        nav.navigate(Routes.LOGIN) {
                            popUpTo(nav.graph.id) { inclusive = true }
                        }
                    }
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    settings = settings,
                    onToggleFuel = vm::toggleFuel,
                    onShowAllFuels = vm::setShowAllFuels,
                    onDynamicColor = vm::setDynamicColor,
                    onBack = { nav.popBackStack() }
                )
            }
        }
    }
}
