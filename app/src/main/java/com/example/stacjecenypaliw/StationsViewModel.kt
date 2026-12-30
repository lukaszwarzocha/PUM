package com.example.stacjecenypaliw

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.stacjecenypaliw.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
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
    private val routes = RouteService()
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
    // Filtry, dla których lista jest już przewinięta. Powrót ze stacji nie zmienia miejsca na liście.
    var listedFilters: Filters? = null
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

    // Panel „Najtańsze w okolicy”. Null w wynikach oznacza, że trwa ustalanie pozycji lub wczytywanie cen.
    private val _bestSearch = MutableStateFlow<BestSearch?>(null)
    val bestSearch = _bestSearch.asStateFlow()
    val bestStations = combine(catalog, _bestSearch) { data, search ->
        val origin = search?.origin
        if (origin == null || data.source == Source.LOADING) null
        else cheapestStations(data.stations, search.fuel, origin, search.radiusKm)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, whileVisible, null)
    private var locationJob: Job? = null

    // Trasa: prośba (np. ze szczegółów stacji), obliczanie, wynik i jednorazowe dopasowanie widoku mapy.
    private val _routeRequest = MutableStateFlow<Station?>(null)
    val routeRequest = _routeRequest.asStateFlow()
    private val _routing = MutableStateFlow(false)
    val routing = _routing.asStateFlow()
    private val _route = MutableStateFlow<Route?>(null)
    val route = _route.asStateFlow()
    private val _fitRoute = MutableStateFlow(false)
    val fitRoute = _fitRoute.asStateFlow()
    private var routeJob: Job? = null

    fun retry() { refresh.update { it + 1 } }
    fun setQuery(query: String) { _filters.update { it.copy(query = query) } }
    fun setFuel(fuel: Fuel) { _filters.update { it.copy(fuel = fuel) } }
    fun setSort(sort: Sort) { _filters.update { it.copy(sort = sort) } }
    fun clearMessage() { _message.value = null }
    fun clearFocus() { _focus.value = null }

    fun requestRoute(station: Station) { _routeRequest.value = station }
    fun clearRouteRequest() { _routeRequest.value = null }
    fun routeFitted() { _fitRoute.value = false }

    fun clearRoute() {
        routeJob?.cancel()
        routeJob = null
        _routing.value = false
        _route.value = null
        _fitRoute.value = false
    }

    fun startRoute(station: Station) {
        clearRoute()
        _list.value = false
        _selection.value = station.id
        _routing.value = true
        routeJob = viewModelScope.launch {
            try {
                val fresh = locator.locate()
                val from = fresh ?: _filters.value.origin
                if (from == null) {
                    _message.value = "Brak pozycji. Włącz lokalizację, aby wyznaczyć trasę."
                    return@launch
                }
                if (fresh == null) _message.value = "Brak nowej pozycji. Trasa od ostatniej znanej."
                else _filters.update { it.copy(origin = fresh) }
                _route.value = Route(station, routes.find(from, station.point))
                _selection.value = station.id
                _fitRoute.value = true
            } catch (e: RouteException) {
                _message.value = e.message
            } finally {
                // Po anulowaniu stan ustawia clearRoute, a nowa trasa może już być liczona.
                if (isActive) _routing.value = false
            }
        }
    }

    /** Dotknięcie na mapie: wyśrodkowuje stację, ale nie zmienia przybliżenia. */
    fun tap(station: Station?) {
        select(station)
        if (station != null) _focus.value = Camera(station.point, camera.zoom)
    }

    /** Pokazuje stację na mapie także wtedy, gdy ukrywa ją wpisana fraza lub wybrane paliwo. */
    fun showOnMap(station: Station, fuels: List<Fuel>) {
        val current = _filters.value.fuel
        val fuel = station.fuelToShow(current, fuels)
        if (fuel == null) _message.value = "Ta stacja nie ma paliw wybranych w ustawieniach."
        _filters.update { it.copy(query = "", fuel = fuel ?: current) }
        _list.value = false
        select(station)
    }

    fun select(station: Station?) {
        // Dotknięcie pustej mapy nie kasuje trasy. Kończy ją przycisk, „wstecz” lub wybór innej stacji.
        if (station == null && _route.value != null) return
        if (station == null || station.id != _route.value?.station?.id) clearRoute()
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

    fun routeDenied() {
        _message.value = "Do wyznaczenia trasy potrzebna jest zgoda na lokalizację."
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

    fun bestDenied() {
        _message.value = "Do wyszukania stacji w okolicy potrzebna jest zgoda na lokalizację."
    }

    /** Otwiera panel z najtańszymi stacjami w promieniu od bieżącej pozycji. */
    fun openBest(radiusKm: Int) {
        if (_locating.value) return
        _locating.value = true
        _bestSearch.value = BestSearch(radiusKm, _filters.value.fuel)
        locationJob = viewModelScope.launch {
            try {
                val fresh = locator.locate()
                val from = fresh ?: _filters.value.origin
                if (from == null) {
                    _bestSearch.value = null
                    _message.value = "Brak pozycji. Włącz lokalizację, aby wyszukać stacje."
                    return@launch
                }
                _filters.update { it.copy(origin = from) }
                _bestSearch.update { it?.copy(origin = from) }
            } finally {
                _locating.value = false
            }
        }
    }

    fun setBestRadius(radiusKm: Int) { _bestSearch.update { it?.copy(radiusKm = radiusKm) } }

    fun closeBest() {
        if (_bestSearch.value?.origin == null) locationJob?.cancel()
        _bestSearch.value = null
    }

    fun showBest(station: Station) {
        closeBest()
        showOnMap(station, listOf(_filters.value.fuel))
    }

    fun reset() {
        locationJob?.cancel()
        clearRoute()
        clearRouteRequest()
        _bestSearch.value = null
        _list.value = false
        _filters.value = Filters()
        _selection.value = DEFAULT_STATION
        _focus.value = null
        _message.value = null
        camera = Camera()
        listedFilters = null
    }
}
