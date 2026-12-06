package com.example.stacjecenypaliw

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.stacjecenypaliw.data.AppSettings
import com.example.stacjecenypaliw.data.Fuel
import com.example.stacjecenypaliw.data.Session
import com.example.stacjecenypaliw.data.SettingsRepository
import com.example.stacjecenypaliw.data.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = SettingsRepository(application)

    /** null = jeszcze nie wczytano z DataStore. */
    val settings: StateFlow<AppSettings?> =
        repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val session: StateFlow<Session?> =
        repo.session.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repo.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { repo.setDynamicColor(enabled) }
    }

    fun setShowAllFuels(enabled: Boolean) {
        viewModelScope.launch { repo.setShowAllFuels(enabled) }
    }

    fun toggleFuel(fuel: Fuel) {
        viewModelScope.launch { repo.toggleFuel(fuel) }
    }

    fun signIn(email: String) {
        viewModelScope.launch { repo.signIn(email) }
    }

    fun signUp(username: String, email: String) {
        viewModelScope.launch { repo.signUp(username, email) }
    }

    fun continueAsGuest() {
        viewModelScope.launch { repo.continueAsGuest() }
    }

    fun signOut() {
        viewModelScope.launch { repo.signOut() }
    }
}
