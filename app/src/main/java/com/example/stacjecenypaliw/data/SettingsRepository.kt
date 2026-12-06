package com.example.stacjecenypaliw.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "stacje_prefs")

/**
 * Lokalne przechowywanie ustawien i (atrapy) sesji w DataStore.
 * Dane stacji i cen beda w kolejnych etapach (Room + serwer).
 */
class SettingsRepository(context: Context) {

    private val store = context.applicationContext.dataStore

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val DYNAMIC = booleanPreferencesKey("dynamic_color")
        val FUELS = stringSetPreferencesKey("fuels")
        val SHOW_ALL = booleanPreferencesKey("show_all_fuels")
        val LOGGED_IN = booleanPreferencesKey("logged_in")
        val GUEST = booleanPreferencesKey("guest")
        val USERNAME = stringPreferencesKey("username")
        val EMAIL = stringPreferencesKey("email")
    }

    val settings: Flow<AppSettings> = store.data.map { p ->
        val fuels = p[Keys.FUELS]
            ?.mapNotNull { name -> Fuel.values().firstOrNull { it.name == name } }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: setOf(Fuel.PB95)
        AppSettings(
            themeMode = p[Keys.THEME]
                ?.let { name -> ThemeMode.values().firstOrNull { it.name == name } }
                ?: ThemeMode.SYSTEM,
            dynamicColor = p[Keys.DYNAMIC] ?: true,
            fuels = fuels,
            showAllFuels = p[Keys.SHOW_ALL] ?: false
        )
    }

    val session: Flow<Session> = store.data.map { p ->
        Session(
            loggedIn = p[Keys.LOGGED_IN] ?: false,
            guest = p[Keys.GUEST] ?: false,
            username = p[Keys.USERNAME] ?: "",
            email = p[Keys.EMAIL] ?: ""
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[Keys.THEME] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        store.edit { it[Keys.DYNAMIC] = enabled }
    }

    suspend fun setShowAllFuels(enabled: Boolean) {
        store.edit { it[Keys.SHOW_ALL] = enabled }
    }

    /** Przelacza paliwo, ale zawsze zostawia co najmniej jedno wybrane. */
    suspend fun toggleFuel(fuel: Fuel) {
        store.edit { p ->
            val current = p[Keys.FUELS] ?: setOf(Fuel.PB95.name)
            val updated = if (fuel.name in current) current - fuel.name else current + fuel.name
            if (updated.isNotEmpty()) p[Keys.FUELS] = updated
        }
    }

    suspend fun signIn(email: String) {
        store.edit { p ->
            val storedName = p[Keys.USERNAME].orEmpty()
            val storedEmail = p[Keys.EMAIL].orEmpty()
            val name = if (storedName.isNotBlank() && storedEmail == email) {
                storedName
            } else {
                email.substringBefore('@')
            }
            p[Keys.EMAIL] = email
            p[Keys.USERNAME] = name
            p[Keys.LOGGED_IN] = true
            p[Keys.GUEST] = false
        }
    }

    suspend fun signUp(username: String, email: String) {
        store.edit { p ->
            p[Keys.USERNAME] = username
            p[Keys.EMAIL] = email
            p[Keys.LOGGED_IN] = true
            p[Keys.GUEST] = false
        }
    }

    suspend fun continueAsGuest() {
        store.edit { p ->
            p[Keys.GUEST] = true
            p[Keys.LOGGED_IN] = false
        }
    }

    suspend fun signOut() {
        store.edit { p ->
            p[Keys.LOGGED_IN] = false
            p[Keys.GUEST] = false
        }
    }
}
