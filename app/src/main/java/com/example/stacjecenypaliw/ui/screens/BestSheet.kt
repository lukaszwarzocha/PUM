package com.example.stacjecenypaliw.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stacjecenypaliw.data.*

/** Panel z najtańszymi stacjami w wybranym promieniu. Dotknięcie stacji pokazuje ją na mapie. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BestSheet(
    search: BestSearch, stations: List<StationResult>?,
    onRadius: (Int) -> Unit, onPick: (Station) -> Unit, onClose: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Najtańsze w okolicy: ${search.fuel.label}", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SEARCH_RADII.forEach { km ->
                    FilterChip(selected = km == search.radiusKm, onClick = { onRadius(km) }, label = { Text("$km km") })
                }
            }
            when {
                stations == null -> {
                    Text(if (search.origin == null) "Ustalam Twoją pozycję…" else "Wczytuję ceny…")
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                stations.isEmpty() -> Text("Brak cen tego paliwa w promieniu ${search.radiusKm} km. Wybierz większy promień.")
                else -> stations.forEach { row ->
                    OutlinedCard(onClick = { onPick(row.station) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            StationHeading(row, search.fuel)
                            PriceInfo(row.station)
                            if (row.station.report?.isOutdated() == true) Text(
                                "Cena starsza niż 14 dni", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
            Text(
                "Odległość w linii prostej. Dotknij stacji, aby zobaczyć ją na mapie.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
