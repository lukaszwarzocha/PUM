package com.example.stacjecenypaliw.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stacjecenypaliw.StationsViewModel
import com.example.stacjecenypaliw.data.*
import kotlinx.coroutines.*

@Composable
fun ChooseStation(vm: StationsViewModel, back: () -> Unit, choose: (String) -> Unit) {
    val catalog by vm.catalog.collectAsStateWithLifecycle()
    val filters by vm.filters.collectAsStateWithLifecycle()
    val locating by vm.locating.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val locate = rememberLocate(vm)
    var query by rememberSaveable { mutableStateOf("") }
    // Null oznacza, że wyniki dopiero powstają. Dzięki temu lista wraca do poprzedniego miejsca.
    val found by produceState<Pair<String, List<StationResult>>?>(null, catalog, filters.origin, query) {
        value = "$query|${filters.origin}" to withContext(Dispatchers.Default) {
            matchingStations(catalog.stations, query, filters.origin)
                .sortedWith(compareBy<StationResult> { it.distance }.thenBy { it.station.city }.thenBy { it.station.name })
                .toList()
        }
    }
    val rows = found?.second
    val listState = rememberLazyListState()
    var listed by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(found?.first) {
        val current = found?.first ?: return@LaunchedEffect
        if (listed != null && listed != current) listState.scrollToItem(0)
        listed = current
    }
    Column(Modifier.fillMaxSize().imePadding().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BackTitle("Dodaj cenę",back)
        OutlinedTextField(query,{query=it.take(100)},Modifier.fillMaxWidth(),
            label={Text("Nazwa, miasto lub adres")},singleLine=true)
        FilledTonalButton(enabled = !locating, onClick = locate) { Text(if (locating) "Ustalam pozycję…" else "Najbliższe stacje") }
        message?.let { Text(it) }
        if (catalog.source == Source.LOADING || rows == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        else if (rows.isEmpty()) Text("Brak wyników. Zmień wyszukiwanie.")
        if (rows != null) LazyColumn(Modifier.weight(1f),state=listState,verticalArrangement=Arrangement.spacedBy(8.dp)) {
            items(rows,key={it.station.id}) { row ->
                OutlinedCard(onClick={choose(row.station.id)},modifier=Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(row.station.name, style=MaterialTheme.typography.titleMedium)
                        Text(row.station.address)
                        row.distance?.let { Text(it.distanceLabel(),color=MaterialTheme.colorScheme.primary) }
                    }
                }
            }
        }
    }
}
