package com.example.stacjecenypaliw.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "stacje_prefs")

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.dataStore
    private val theme = stringPreferencesKey("theme_mode")
    private val dynamic = booleanPreferencesKey("dynamic_color")
    private val fuels = stringSetPreferencesKey("fuels")
    private val showAll = booleanPreferencesKey("show_all_fuels")
    private val radius = intPreferencesKey("search_radius_km")
    private val guest = booleanPreferencesKey("guest")
    private val defaults = AppSettings()

    private fun selected(p: Preferences) =
        Fuel.entries.filter { it.name in p[fuels].orEmpty() }.toSet().ifEmpty { defaults.fuels }

    private val preferences = store.data.catch {
        if (it is IOException) emit(emptyPreferences()) else throw it
    }

    val settings = preferences.map { p ->
        AppSettings(
            themeMode = ThemeMode.entries.find { it.name == p[theme] } ?: defaults.themeMode,
            dynamicColor = p[dynamic] ?: defaults.dynamicColor,
            fuels = selected(p),
            showAllFuels = p[showAll] ?: false,
            radiusKm = p[radius]?.takeIf { it in SEARCH_RADII } ?: defaults.radiusKm
        )
    }

    // Starszy zapis sesji nie jest dowodem zalogowania do Firebase.
    suspend fun restoreGuest(): Boolean {
        val p = preferences.first()
        if (p.asMap().keys.any { it.name in setOf("logged_in", "username", "email") }) {
            store.edit {
                it.remove(booleanPreferencesKey("logged_in"))
                it.remove(stringPreferencesKey("username"))
                it.remove(stringPreferencesKey("email"))
            }
        }
        return p[guest] == true
    }

    suspend fun setGuest(value: Boolean) { store.edit { it[guest] = value } }
    suspend fun setThemeMode(mode: ThemeMode) { store.edit { it[theme] = mode.name } }
    suspend fun setDynamicColor(value: Boolean) { store.edit { it[dynamic] = value } }
    suspend fun setRadius(km: Int) { store.edit { it[radius] = km } }
    suspend fun setShowAllFuels(value: Boolean) { store.edit { it[showAll] = value } }

    suspend fun toggleFuel(fuel: Fuel) {
        store.edit { p ->
            val current = selected(p)
            val updated = if (fuel in current) current - fuel else current + fuel
            if (updated.isNotEmpty()) p[fuels] = updated.map { it.name }.toSet()
        }
    }
}
