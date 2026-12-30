package com.example.stacjecenypaliw.data

enum class ThemeMode(val label: String) {
    LIGHT("Jasny"), DARK("Ciemny"), SYSTEM("Systemowy")
}

/** Paliwa bez [optionalPrice] wymagają ceny albo oznaczenia „Brak na tej stacji”. */
enum class Fuel(val label: String, val optionalPrice: Boolean = false) {
    PB95("Benzyna 95"),
    PB98("Benzyna 98", optionalPrice = true),
    ON("Diesel"),
    ON_PLUS("Diesel ON+", optionalPrice = true),
    LPG("LPG")
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val fuels: Set<Fuel> = setOf(Fuel.PB95, Fuel.LPG),
    val showAllFuels: Boolean = false,
    val radiusKm: Int = 20
) {
    val visibleFuels: List<Fuel>
        get() = Fuel.entries.filter { showAllFuels || it in fuels }.ifEmpty { listOf(Fuel.PB95) }
}

data class Session(
    val userId: String? = null,
    val guest: Boolean = false,
    val username: String = "",
    val email: String = ""
) {
    val driverId get() = userId?.let { "account_$it" }
    val loggedIn: Boolean get() = userId != null
    val authenticated: Boolean get() = loggedIn || guest
}
