package com.example.stacjecenypaliw.data

enum class ThemeMode(val label: String) {
    LIGHT("Jasny"),
    DARK("Ciemny"),
    SYSTEM("Systemowy")
}

enum class Fuel(val label: String) {
    PB95("Benzyna 95"),
    PB98("Benzyna 98"),
    ON("Diesel"),
    LPG("LPG")
}

/** Ustawienia aplikacji zapisywane lokalnie (DataStore). */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val fuels: Set<Fuel> = setOf(Fuel.PB95),
    val showAllFuels: Boolean = false
)

/** Stan sesji uzytkownika. W etapie 1 to atrapa, w etapie 2 zastapi ja Firebase Authentication. */
data class Session(
    val loggedIn: Boolean = false,
    val guest: Boolean = false,
    val username: String = "",
    val email: String = ""
) {
    val authenticated: Boolean get() = loggedIn || guest
}
