package com.example.stacjecenypaliw.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.stacjecenypaliw.data.*

@Composable
internal fun StationHeading(row: StationResult, fuel: Fuel) {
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
            "${price.dateLabel()}  ·  ${price.author}  ·  Potwierdzenia (${price.confirmations})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
internal fun StationCard(
    row: StationResult, fuel: Fuel, fuels: List<Fuel>, compact: Boolean,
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
                StationHeading(row, fuel)
                OtherPrices(station, fuel, fuels)
                station.ratings?.let {
                    Text(
                        "Obsługa ${it.service.decimal()} ★     Czystość ${it.cleanliness.decimal()} ★",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary
                    )
                }
                PriceInfo(station)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onDetails, modifier = Modifier.weight(1f)) { Text("Szczegóły stacji") }
                    if (onPrice == null) Directions(station)
                    else OutlinedButton(onClick = { onPrice(station.id) }, modifier = Modifier.weight(1f)) {
                        Text("Zaktualizuj cenę")
                    }
                    IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Zamknij kartę") }
                }
            }
        }
    }
}

@Composable
private fun Directions(station: Station) {
    val context = LocalContext.current
    OutlinedButton(onClick = {
        val coords = "${station.point.lat},${station.point.lon}"
        val target = Uri.parse("geo:$coords?q=$coords(${Uri.encode(station.name)})")
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, target))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Brak aplikacji do nawigacji.", Toast.LENGTH_SHORT).show()
        }
    }) { Text("Nawiguj") }
}

@Composable
fun StationDetailsScreen(
    station: Station?, source: Source, fuel: Fuel, origin: Coordinates?,
    onBack: () -> Unit, community: @Composable (Station) -> Unit, onShowOnMap: (Station) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Wróć") }
            Text(station?.name ?: "Szczegóły stacji", style = MaterialTheme.typography.titleLarge)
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
            val order = listOf(Fuel.PB95, Fuel.ON, Fuel.LPG, Fuel.PB98)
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
                        Text("Potwierdzenia ceny (${report.confirmations})")
                    }
                }
            }
            community(station)
            val ratings = station.ratings
            if (ratings == null) {
                Text("Brak ocen użytkowników", style = MaterialTheme.typography.titleMedium)
            } else {
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Oceny użytkowników (${ratings.count})", style = MaterialTheme.typography.titleMedium)
                        Grade("Obsługa", ratings.service)
                        Grade("Czystość", ratings.cleanliness)
                        Grade("Kolejki", ratings.queues)
                    }
                }
                ratings.comments.forEach { comment ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                comment.author + "  ·  " + "★".repeat(comment.stars) + "☆".repeat(5 - comment.stars),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(comment.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            Text(station.point.label(), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
        }
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(onClick = { onShowOnMap(station) }, modifier = Modifier.weight(1f)) { Text("Pokaż na mapie") }
            Directions(station)
        }
    }
}

@Composable
private fun Grade(label: String, score: Double) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, Modifier.width(78.dp), style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(progress = { score.toFloat() / 5 }, modifier = Modifier.weight(1f).height(7.dp))
        Text(score.decimal(), style = MaterialTheme.typography.titleSmall)
    }
}
