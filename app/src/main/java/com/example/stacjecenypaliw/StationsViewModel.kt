package com.example.stacjecenypaliw

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.stacjecenypaliw.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

// Stacja zaznaczona domyślnie po uruchomieniu (OSM, Rzeszów).
private const val DEFAULT_STATION = "w304699836"

data class Filters(
    val query: String = "",
    val fuel: Fuel = Fuel.PB95,
    val sort: Sort = Sort.PRICE,
    val origin: Coordinates? = null
)

data class SearchResults(val rows: List<StationResult> = emptyList(), val filters: Filters = Filters())

data class Camera(val center: Coordinates = Coordinates(50.042, 21.997), val zoom: Double = 12.35)

class StationsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = StationRepository(application)
    private val locator = LocationProvider(application)
    private val whileVisible = SharingStarted.WhileSubscribed(5_000)
    private val refresh = MutableStateFlow(0)
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val catalog = refresh.flatMapLatest { repository.observe() }
        .stateIn(viewModelScope, whileVisible, Catalog())

    private val _filters = MutableStateFlow(Filters())
    val filters = _filters.asStateFlow()
    val results = combine(catalog, filters) { data, f ->
        SearchResults(searchStations(data.stations, f.query, f.fuel, f.sort, f.origin), f)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, whileVisible, SearchResults())

    var camera = Camera()
    private val _list = MutableStateFlow(false)
    val list = _list.asStateFlow()
    fun showList(value: Boolean) { _list.value = value }
    private val _focus = MutableStateFlow<Camera?>(null)
    val focus = _focus.asStateFlow()
    private val _selection = MutableStateFlow<String?>(DEFAULT_STATION)
    val selection = _selection.asStateFlow()
    private val _locating = MutableStateFlow(false)
    val locating = _locating.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private var locationJob: Job? = null

    fun retry() { refresh.update { it + 1 } }
    fun setQuery(query: String) { _filters.update { it.copy(query = query) } }
    fun setFuel(fuel: Fuel) { _filters.update { it.copy(fuel = fuel) } }
    fun setSort(sort: Sort) { _filters.update { it.copy(sort = sort) } }
    fun clearMessage() { _message.value = null }
    fun clearFocus() { _focus.value = null }

    fun select(station: Station?) {
        _selection.value = station?.id
        if (station != null) {
            // Po przeniesieniu do innego miasta pokazujemy również okoliczne drogi.
            val zoom = if (station.point.distanceKm(camera.center) > 15.0) 12.35 else maxOf(camera.zoom, 14.0)
            _focus.value = Camera(station.point, zoom)
        }
    }

    fun denied() {
        _message.value = "Bez lokalizacji możesz wyszukać stację lub miasto."
    }

    fun locate() {
        if (_locating.value) return
        _locating.value = true
        locationJob = viewModelScope.launch {
            try {
                val point = locator.locate()
                if (point == null) {
                    _message.value = "Brak pozycji. Włącz lokalizację lub wpisz miasto."
                } else {
                    _selection.value = null
                    _filters.update { it.copy(origin = point, sort = Sort.DISTANCE) }
                    _focus.value = Camera(point, 13.0)
                }
            } finally {
                _locating.value = false
            }
        }
    }

    fun reset() {
        locationJob?.cancel()
        _list.value = false
        _filters.value = Filters()
        _selection.value = DEFAULT_STATION
        _focus.value = null
        _message.value = null
        camera = Camera()
    }
}
