package com.example.stacjecenypaliw.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.stacjecenypaliw.data.*

@Composable
internal fun StationHeading(row: StationResult, fuel: Fuel, onClose: (() -> Unit)? = null) {
    val station = row.station
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(station.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(station.address, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            row.distance?.let { Text("Ok. ${it.distanceLabel()} od Ciebie", style = MaterialTheme.typography.bodySmall) }
        }
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
            Text(
                station.price(fuel)?.let { "${it.priceLabel()} zł/l" } ?: "Brak ceny",
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(fuel.label, style = MaterialTheme.typography.labelMedium)
        }
        if (onClose != null) IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Zamknij kartę") }
    }
}

@Composable
internal fun OtherPrices(station: Station, selected: Fuel, fuels: List<Fuel>) {
    val extra = fuels.filter { it != selected }.mapNotNull { fuel ->
        station.price(fuel)?.let { "${fuel.label} ${it.priceLabel()} zł/l" }
    }
    if (extra.isNotEmpty()) Text(extra.joinToString("  ·  "), style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun PriceInfo(station: Station) {
    station.report?.let { price ->
        Text(
            "${price.dateLabel()}  ·  ${price.author}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
internal fun StationCard(
    row: StationResult, fuel: Fuel, fuels: List<Fuel>, compact: Boolean,
    routing: Boolean, onRoute: () -> Unit,
    onClose: () -> Unit, onPrice: ((String) -> Unit)?, onDetails: () -> Unit
) {
    val station = row.station
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
        shape = RoundedCornerShape(22.dp), shadowElevation = 5.dp
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (compact) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(station.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = onDetails) { Text("Szczegóły stacji") }
                    IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Zamknij kartę") }
                }
            } else {
                StationHeading(row, fuel, onClose)
                OtherPrices(station, fuel, fuels)
                PriceInfo(station)
                if (onPrice == null) OutlinedButton(onClick = onDetails, modifier = Modifier.fillMaxWidth()) { Text("Szczegóły stacji") }
                else ActionPair("Szczegóły stacji", onDetails, "Zaktualizuj cenę", { onPrice(station.id) })
                RouteButton(routing, onRoute)
            }
        }
    }
}

@Composable
private fun RouteButton(routing: Boolean, onRoute: () -> Unit) {
    FilledTonalButton(onClick = onRoute, enabled = !routing, modifier = Modifier.fillMaxWidth()) {
        Text(if (routing) "Wyznaczam trasę…" else "Wyznacz trasę", maxLines = 1)
    }
}

// Zastępuje kartę stacji, dopóki trasa jest na mapie.
@Composable
internal fun RouteCard(route: Route, compact: Boolean, onEnd: () -> Unit) {
    val uri = LocalUriHandler.current
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
        shape = RoundedCornerShape(22.dp), shadowElevation = 5.dp
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(route.path.label(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary)
                    Text("Do: ${route.station.name}", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (compact) IconButton(onClick = onEnd) { Icon(Icons.Default.Close, "Zakończ trasę") }
            }
            if (!compact) {
                Directions(route.station, "Zakończ trasę", onEnd)
                Text(
                    "Trasa: OSRM / FOSSGIS, dane © OpenStreetMap  ·  Zgłoś błąd mapy",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { uri.openUri("https://www.openstreetmap.org/fixthemap") }.padding(vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun Directions(station: Station, first: String, action: () -> Unit) {
    val context = LocalContext.current
    ActionPair(first, action, "Nawiguj", {
        val coords = "${station.point.lat},${station.point.lon}"
        val target = Uri.parse("geo:$coords?q=$coords(${Uri.encode(station.name)})")
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, target))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Brak aplikacji do nawigacji.", Toast.LENGTH_SHORT).show()
        }
    })
}

@Composable
fun StationDetailsScreen(
    station: Station?, source: Source, fuel: Fuel, origin: Coordinates?,
    onBack: () -> Unit, community: @Composable (Station) -> Unit, onShowOnMap: (Station) -> Unit,
    onRoute: (Station) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Wróć") }
            Text(station?.name ?: "Szczegóły stacji", style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (station == null) {
            if (source == Source.LOADING) LinearProgressIndicator(Modifier.fillMaxWidth())
            else Text("Nie znaleziono stacji.", Modifier.padding(16.dp))
            return
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(station.address + (origin?.let { "  ·  ok. ${it.distanceKm(station.point).distanceLabel()}" } ?: ""))
            SourceLabel(source)
            val order = listOf(Fuel.PB95, Fuel.ON, Fuel.PB98, Fuel.ON_PLUS, Fuel.LPG)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                order.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { type ->
                            val colors = MaterialTheme.colorScheme
                            Surface(
                                modifier = Modifier.weight(1f),
                                color = if (fuel == type) colors.primaryContainer else colors.surfaceContainer,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                    Text(type.label, style = MaterialTheme.typography.labelMedium)
                                    val price = station.price(type)
                                    Text(
                                        when {
                                            price != null -> "${price.priceLabel()} zł/l"
                                            type in station.unavailable -> "Brak paliwa"
                                            else -> "Brak ceny"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val report = station.report
                    if (report == null) {
                        Text("Brak zgłoszonych cen na tej stacji.")
                    } else {
                        Text("${report.dateLabel()}  ·  ${report.author}", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
            community(station)
            Spacer(Modifier.height(8.dp))
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            RouteButton(false) { onRoute(station) }
            Directions(station, "Pokaż na mapie") { onShowOnMap(station) }
        }
    }
}
