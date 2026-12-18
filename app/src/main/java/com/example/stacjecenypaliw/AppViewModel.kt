package com.example.stacjecenypaliw

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.stacjecenypaliw.data.*
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class AuthState(val busy: Boolean = false, val error: String? = null, val notice: String? = null)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = SettingsRepository(application)
    private val backend = FirebaseBackend.get(application)
    val accountsEnabled = backend != null

    val settings: StateFlow<AppSettings?> =
        repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _session = MutableStateFlow<Session?>(null)
    val session = _session.asStateFlow()
    private val _auth = MutableStateFlow(AuthState())
    val auth = _auth.asStateFlow()

    private val listener = FirebaseAuth.AuthStateListener {
        if (!_auth.value.busy && _session.value?.guest == false) {
            _session.value = backend?.currentSession() ?: Session()
        }
    }

    private val drivers = DriverStore(application)
    private val driverId = session.filterNotNull().map { it.driverId }.distinctUntilChanged()
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val garage = driverId.flatMapLatest { id ->
        if (id == null) flowOf(null) else drivers.observe(id).map { id to it }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun checkAlerts() { viewModelScope.launch { drivers.check() } }

    fun demo() {
        if (BuildConfig.DEBUG && !accountsEnabled) _session.value = Session(demo = true, username = "Kierowca")
    }

    fun updateDriver(change: (Garage) -> Garage) {
        val id = session.value?.driverId ?: return
        viewModelScope.launch {
            drivers.change(id, change)
        }
    }

    fun chooseCar(car: Car) {
        updateDriver { data ->
            val cars = if (data.cars.any { it.id == car.id }) data.cars else data.cars + car
            data.copy(cars = cars, selected = car.id)
        }
        viewModelScope.launch { repo.chooseFuels(car.fuels) }
    }

    init {
        viewModelScope.launch {
            driverId.collect { id ->
                drivers.activate(id)
                if (id != null) drivers.check()
            }
        }

        viewModelScope.launch {
            val guest = try { repo.restoreGuest() } catch (_: IOException) { false }
            _session.value = backend?.currentSession() ?: Session(guest = guest)
            backend?.auth?.addAuthStateListener(listener)
        }
    }

    override fun onCleared() {
        backend?.auth?.removeAuthStateListener(listener)
        super.onCleared()
    }

    fun setThemeMode(mode: ThemeMode) { viewModelScope.launch { repo.setThemeMode(mode) } }
    fun setDynamicColor(value: Boolean) { viewModelScope.launch { repo.setDynamicColor(value) } }
    fun setShowAllFuels(value: Boolean) { viewModelScope.launch { repo.setShowAllFuels(value) } }
    fun toggleFuel(fuel: Fuel) { viewModelScope.launch { repo.toggleFuel(fuel) } }

    fun clearMessage() {
        if (!_auth.value.busy) _auth.value = AuthState()
    }

    fun signIn(email: String, password: String) = accountAction {
        auth.signInWithEmailAndPassword(email, password).await()
        null
    }

    fun signUp(username: String, email: String, password: String) = accountAction {
        register(username, email, password)
        null
    }

    fun resetPassword(email: String) = accountAction {
        auth.sendPasswordResetEmail(email).await()
        "Jeśli konto istnieje, otrzymasz e-mail z linkiem do zmiany hasła."
    }

    private fun accountAction(action: suspend FirebaseBackend.() -> String?) {
        val service = backend ?: return
        if (_auth.value.busy) return
        _auth.value = AuthState(busy = true)
        viewModelScope.launch {
            try {
                _auth.value = AuthState(notice = service.action())
                _session.value = service.currentSession() ?: Session()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = when {
                    service.auth.currentUser != null -> {
                        service.auth.signOut()
                        "Konto powstało, ale zapis nazwy nie powiódł się. Zaloguj się e-mailem."
                    }
                    e is FirebaseNetworkException -> "Sprawdź połączenie z internetem i spróbuj ponownie."
                    e is FirebaseTooManyRequestsException -> "Zbyt wiele prób. Spróbuj ponownie później."
                    e is FirebaseAuthWeakPasswordException -> "Wybierz silniejsze hasło."
                    e is FirebaseAuthUserCollisionException -> "Ten e-mail jest już używany. Zaloguj się."
                    else -> "Nie udało się połączyć z kontem. Sprawdź adres e-mail i hasło."
                }
                _auth.value = AuthState(error = message)
            }
        }
    }

    fun continueAsGuest() = changeSession(guest = true)
    fun signOut() = changeSession(guest = false)

    private fun changeSession(guest: Boolean) {
        if (_auth.value.busy) return
        viewModelScope.launch {
            backend?.auth?.signOut()
            _auth.value = AuthState()
            _session.value = Session(guest = guest)
            try { repo.setGuest(guest) } catch (_: IOException) {
                // Dostęp do mapy nie wymaga zapisu na dysku.
            }
        }
    }
}
