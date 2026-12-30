package com.example.stacjecenypaliw.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stacjecenypaliw.StationsViewModel
import com.example.stacjecenypaliw.data.*
import com.example.stacjecenypaliw.ui.map.StationMap

@Composable
internal fun rememberLocate(vm: StationsViewModel): () -> Unit {
    val keyboard = LocalFocusManager.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        grants -> if (grants.values.any { it }) vm.locate() else vm.denied()
    }
    return {
        vm.clearMessage()
        keyboard.clearFocus()
        permission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
    }
}

@Composable
private fun rememberOpenBest(vm: StationsViewModel, radiusKm: Int): () -> Unit {
    val keyboard = LocalFocusManager.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        grants -> if (grants.values.any { it }) vm.openBest(radiusKm) else vm.bestDenied()
    }
    return {
        vm.clearMessage()
        keyboard.clearFocus()
        permission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
    }
}

// Trasa zaczyna się od bieżącej pozycji, więc najpierw prosimy o zgodę na lokalizację.
@Composable
private fun rememberRoute(vm: StationsViewModel): (Station) -> Unit {
    val keyboard = LocalFocusManager.current
    var target by rememberSaveable { mutableStateOf<String?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val station = vm.catalog.value.stations.find { it.id == target }
        target = null
        if (grants.values.none { it }) vm.routeDenied()
        else if (station != null) vm.startRoute(station)
    }
    return { station ->
        vm.clearMessage()
        keyboard.clearFocus()
        target = station.id
        permission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
    }
}

@Composable
fun MapScreen(
    vm: StationsViewModel,
    fuels: List<Fuel>,
    radiusKm: Int,
    onRadius: (Int) -> Unit,
    onSettings: () -> Unit,
    onPrice: ((String) -> Unit)?,
    onDetails: (String) -> Unit
) {
    val data by vm.catalog.collectAsStateWithLifecycle()
    val filters by vm.filters.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val selected by vm.selection.collectAsStateWithLifecycle()
    val focus by vm.focus.collectAsStateWithLifecycle()
    val list by vm.list.collectAsStateWithLifecycle()
    val locating by vm.locating.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val keyboard = LocalFocusManager.current
    val snacks = remember { SnackbarHostState() }
    val locate = rememberLocate(vm)
    val openBest = rememberOpenBest(vm, radiusKm)
    val bestSearch by vm.bestSearch.collectAsStateWithLifecycle()
    val bestStations by vm.bestStations.collectAsStateWithLifecycle()
    val startRoute = rememberRoute(vm)
    val route by vm.route.collectAsStateWithLifecycle()
    val routing by vm.routing.collectAsStateWithLifecycle()
    val fitRoute by vm.fitRoute.collectAsStateWithLifecycle()
    val routeRequest by vm.routeRequest.collectAsStateWithLifecycle()
    LaunchedEffect(routeRequest) {
        routeRequest?.let {
            vm.clearRouteRequest()
            startRoute(it)
        }
    }
    fun showMap(station: Station?) {
        keyboard.clearFocus()
        vm.select(station)
        vm.showList(false)
    }
    LaunchedEffect(fuels) {
        if (filters.fuel !in fuels) vm.setFuel(fuels.first())
    }
    LaunchedEffect(message) {
        message?.let {
            snacks.showSnackbar(it)
            vm.clearMessage()
        }
    }
    BackHandler(enabled = list || filters.query.isNotEmpty() || selected != null || route != null) {
        keyboard.clearFocus()
        when {
            list -> vm.showList(false)
            filters.query.isNotEmpty() -> vm.setQuery("")
            route != null -> vm.clearRoute()
            else -> vm.select(null)
        }
    }

    val rows = results.rows
    val selectedRow = remember(rows, selected) { rows.find { it.station.id == selected } }
    val loading = data.source == Source.LOADING || results.filters != filters
    val listState = rememberLazyListState()
    LaunchedEffect(results.filters) {
        if (vm.listedFilters != null && vm.listedFilters != results.filters) listState.scrollToItem(0)
        vm.listedFilters = results.filters
    }

    BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
        val compact = maxHeight < 475.dp
        if (!list) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    StationMap(
                        rows, results.filters, selected ?: route?.station?.id, vm.camera, focus, vm::clearFocus,
                        route, fitRoute, vm::routeFitted,
                        { vm.camera = it }, vm::tap, Modifier.fillMaxSize()
                    )
                    if (rows.isEmpty() && !loading) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.align(Alignment.Center).padding(top = 72.dp)
                        ) { Text("Brak pasujących stacji", Modifier.padding(12.dp)) }
                    }
                }
                val active = route
                if (active != null) {
                    RouteCard(active, compact, vm::clearRoute)
                } else if (selectedRow != null) {
                    StationCard(
                        selectedRow, results.filters.fuel, fuels, compact,
                        routing = routing, onRoute = { startRoute(selectedRow.station) },
                        onClose = { vm.select(null) },
                        onPrice = onPrice,
                        onDetails = { onDetails(selectedRow.station.id) }
                    )
                }
            }
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 10.dp)) {
            SearchBar(
                query = filters.query, list = list,
                onChange = {
                    vm.setQuery(it)
                    vm.showList(true)
                },
                onClear = { vm.setQuery("") },
                onSearch = {
                    if (rows.isNotEmpty() && !loading) showMap(rows.first().station)
                    else keyboard.clearFocus()
                },
                onToggle = {
                    keyboard.clearFocus()
                    if (list && filters.query.isNotBlank()) showMap(rows.firstOrNull()?.station)
                    else vm.showList(!list)
                }
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    fuels.forEach { fuel ->
                        FilterChip(
                            selected = fuel == filters.fuel, onClick = { vm.setFuel(fuel) },
                            label = { Text(fuel.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
                FilledTonalIconButton(onClick = onSettings) {
                    Icon(Icons.Default.Settings, "Wybierz paliwa")
                }
                FilledIconButton(onClick = locate, enabled = !locating) {
                    if (locating) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.Place, "Moja lokalizacja")
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SourceLabel(data.source, vm::retry) }
                if (!list) {
                    FilledTonalButton(onClick = openBest, enabled = !locating) {
                        Icon(Icons.Default.Star, null, Modifier.size(18.dp))
                        Text("Najtańsze w okolicy", Modifier.padding(start = 6.dp), maxLines = 1)
                    }
                }
            }
            if (loading || routing) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (list) {
                Row(
                    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Stacje (${rows.size})", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    FilterChip(filters.sort == Sort.PRICE, { vm.setSort(Sort.PRICE) }, { Text("Cena") })
                    FilterChip(filters.sort == Sort.DISTANCE, {
                        if (filters.origin == null) locate() else vm.setSort(Sort.DISTANCE)
                    }, { Text("Odległość") })
                }
                if (rows.isEmpty() && !loading) Text("Brak wyników. Zmień paliwo lub wpisz inną nazwę.")
                LazyColumn(
                    state = listState, modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(rows, key = { it.station.id }) { row ->
                        OutlinedCard(onClick = {
                            keyboard.clearFocus()
                            onDetails(row.station.id)
                        }) {
                            Column(Modifier.padding(12.dp)) {
                                StationHeading(row, results.filters.fuel)
                                OtherPrices(row.station, results.filters.fuel, fuels)
                                PriceInfo(row.station)
                                TextButton(onClick = { showMap(row.station) }) { Text("Pokaż na mapie") }
                            }
                        }
                    }
                    item { Text("Dane stacji © OpenStreetMap contributors • ODbL 1.0\nMiejscowości © GeoNames • CC BY 4.0\nPodkład mapy © OpenFreeMap, © OpenMapTiles, dane © OpenStreetMap contributors", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        SnackbarHost(snacks, Modifier.align(Alignment.BottomCenter))
        bestSearch?.let { search ->
            BestSheet(
                search, bestStations,
                onRadius = {
                    vm.setBestRadius(it)
                    onRadius(it)
                },
                onPick = vm::showBest, onClose = vm::closeBest
            )
        }
    }
}

@Composable
private fun SearchBar(
    query: String, list: Boolean, onChange: (String) -> Unit, onClear: () -> Unit, onSearch: () -> Unit, onToggle: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = CircleShape, shadowElevation = 4.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Search, null, Modifier.padding(horizontal = 14.dp))
            BasicTextField(
                value = query, onValueChange = { onChange(it.take(100)) },
                modifier = Modifier.weight(1f).padding(vertical = 14.dp),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                decorationBox = { field ->
                    Box {
                        if (query.isEmpty()) Text("Szukaj stacji lub miasta", style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant, maxLines = 1)
                        field()
                    }
                }
            )
            if (query.isNotEmpty()) IconButton(onClick = onClear) {
                Icon(Icons.Default.Close, "Wyczyść")
            }
            IconButton(onClick = onToggle) {
                Icon(
                    if (list) Icons.Default.Place else Icons.AutoMirrored.Filled.List,
                    if (list) "Mapa" else "Lista stacji"
                )
            }
        }
    }
}

@Composable
internal fun SourceLabel(source: Source, onRetry: (() -> Unit)? = null) {
    val label = source.label ?: return
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            if (onRetry != null && (source == Source.LOCAL || source == Source.ERROR)) {
                TextButton(onClick = onRetry) { Text("Ponów") }
            }
        }
    }
}

@Composable
internal fun NearbyAlerts(vm: StationsViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val filters by vm.filters.collectAsStateWithLifecycle()
    val origin = filters.origin ?: return
    val fuel = filters.fuel
    val catalog by vm.catalog.collectAsStateWithLifecycle()
    var best by remember(origin, fuel) { mutableStateOf<Int?>(null) }
    LaunchedEffect(origin, fuel, catalog) {
        if (catalog.source !in listOf(Source.SERVER, Source.EMULATOR)) return@LaunchedEffect
        val station = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            catalog.stations.asSequence().filter { it.price(fuel) != null && origin.distanceKm(it.point) <= 5 }
                .minByOrNull { it.price(fuel)!! }
        }
        val value = station?.price(fuel)
        if (value != null && best?.let { value < it } == true) {
            notifyDriver(context, "nearby", "Taniej w pobliżu • ${fuel.label}",
                "${station.name} • ${value.priceLabel()} zł/l • ${station.address}")
        }
        best = value
    }
}
