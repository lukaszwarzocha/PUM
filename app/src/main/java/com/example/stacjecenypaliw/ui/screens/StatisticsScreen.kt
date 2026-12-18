package com.example.stacjecenypaliw.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.stacjecenypaliw.data.*
import java.util.Locale
import kotlin.math.abs

private val pl = Locale.forLanguageTag("pl-PL")
internal fun Number.money() = String.format(pl, "%.2f zł", toDouble())

@Composable
internal fun Panel(
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(if (highlight) 24.dp else 18.dp),
        color = if (highlight) colors.primaryContainer else colors.surface,
        border = if (highlight) null else BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp), content = content)
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun Chart(points: List<Period>) {
    val maximum = points.maxOf { it.consumption }
    Panel {
        Text("Spalanie • l/100 km", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            points.forEachIndexed { index, point ->
                val colors = MaterialTheme.colorScheme
                val last = index == points.lastIndex
                val height = (76 * point.consumption / maximum).toFloat().coerceAtLeast(3f)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(point.consumption.decimal(), style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (last) FontWeight.Bold else FontWeight.Normal)
                    Box(Modifier.padding(vertical = 5.dp).width(28.dp).height(height.dp)
                        .background(colors.primary.copy(alpha = if (last) 1f else .52f), RoundedCornerShape(5.dp)))
                    Text(point.day.asDate().take(5), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
fun StatisticsScreen(
    garage: Garage, user: String?, choose: (Car) -> Unit, add: () -> Unit, fill: () -> Unit
) {
    val car = garage.car
    val type = MaterialTheme.typography
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Statystyki", style = type.headlineSmall)
        if (car == null) {
            Column(Modifier.fillMaxWidth().padding(top = 110.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(26.dp)) {
                    Icon(Icons.Default.AddCircle, null, Modifier.padding(22.dp).size(40.dp))
                }
                Text("Najpierw dodaj swoje auto", style = type.titleLarge)
                Text("Spalanie i wydatki liczymy osobno dla każdego samochodu.")
                Button(onClick = add) { Text("Dodaj auto") }
            }
            return@Column
        }
        var expanded by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                FilledTonalButton(onClick = { expanded = true }, contentPadding = PaddingValues(horizontal = 10.dp)) {
                    Text(car.label, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.Default.ArrowDropDown, "Wybierz auto", Modifier.size(18.dp))
                }
                DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                    garage.cars.forEach {
                        DropdownMenuItem(text = { Text(listOf(it.nickname, it.brand, it.model, it.year.toString())
                            .filter(String::isNotBlank).joinToString(" ")) }, onClick = {
                            expanded = false
                            choose(it)
                        })
                    }
                }
            }
            OutlinedButton(onClick = add, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("+ Auto") }
            Button(onClick = fill, contentPadding = PaddingValues(horizontal = 12.dp)) { Text("Dodaj tankowanie") }
        }
        val vehicle = remember(garage.fills, car) { garage.fills.filter { it.car == car.id } }
        val tanks = car.fuels.distinctBy { it.tankGroup() }
        var tank by rememberSaveable(car.id, vehicle.size) { mutableStateOf(vehicle.lastOrNull()?.fuel ?: tanks.first()) }
        if (tanks.size > 1) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tanks.forEach { fuel ->
                    FilterChip(selected = fuel.tankGroup() == tank.tankGroup(), onClick = { tank = fuel },
                        label = { Text(if (fuel.tankGroup() == Fuel.PB95) "Benzyna" else fuel.label) })
                }
            }
        }
        val history = remember(vehicle, tank) { vehicle.forTank(car, tank) }
        val cycles = remember(history) { periods(history) }
        val mean = cycles.takeLast(5).averageConsumption()
        val latest = history.lastOrNull()
        Panel(highlight = true) {
            Text("Średnie spalanie • do 5 pełnych cykli", style = type.titleSmall)
            Text(mean?.let { it.decimal() + " l/100 km" } ?: "— l/100 km",
                style = type.headlineLarge, fontWeight = FontWeight.Bold)
            val delta = if (cycles.size >= 2) cycles.last().consumption - cycles[cycles.lastIndex - 1].consumption else null
            Text(when {
                latest == null -> "Dodaj pierwsze tankowanie do pełna."
                mean == null -> "Do obliczeń potrzebujemy dwóch pełnych tankowań."
                delta == null -> "Pierwszy pełny cykl"
                abs(delta) < .05 -> "Ostatni cykl bez zmian"
                else -> "Ostatni cykl o ${abs(delta).decimal()} " + (if (delta < 0) "mniej" else "więcej") + " niż poprzedni"
            }, style = type.bodySmall)
        }
        if (latest != null) {
            val distance = history.getOrNull(history.lastIndex - 1)?.let { latest.km - it.km }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Panel(Modifier.weight(1f)) {
                    Text("Ostatnie tankowanie", style = type.bodySmall)
                    Text("${latest.price.priceLabel()} zł/l", style = type.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${latest.litres.decimal()} l • ${latest.amount.priceLabel()} zł", style = type.bodySmall)
                }
                Panel(Modifier.weight(1f)) {
                    Text("Od poprzedniego", style = type.bodySmall)
                    Text(distance?.let { "$it km" } ?: "—", style = type.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Licznik ${latest.km} km", style = type.bodySmall)
                }
            }
        }
        if (cycles.isNotEmpty()) Chart(cycles.takeLast(6))
        val date = todayPL()
        val records = user?.let { activityRecords(it) }
        val lowest = remember(records, car, tank) {
            records?.filter { it.getString("kind") == "price" }?.flatMap { item ->
                car.fuels.filter { it.tankGroup() == tank.tankGroup() }.mapNotNull { item.getLong("prices." + it.name)?.toInt() }
            }?.minOrNull()
        }
        Panel {
            Metric("Wydatki w tym miesiącu", (garage.fills.monthlyAmount(car, date) / 100.0).money())
            Metric("Średni koszt na 100 km", cycles.averageCost()?.money() ?: "—")
            if (user != null) Metric("Najniższa zgłoszona cena", lowest?.let { it.priceLabel() + " zł/l" } ?: "—")
        }
        if (history.isNotEmpty()) {
            var show by rememberSaveable(car.id, tank) { mutableStateOf(false) }
            TextButton(onClick = { show = !show }) {
                Text(if (show) "Ukryj historię" else "Historia tankowań (${history.size})")
            }
            if (show) {
                var limit by remember { mutableIntStateOf(10) }
                history.asReversed().take(limit).forEach {
                    Panel {
                        Metric(it.day.asDate(), "${it.amount.priceLabel()} zł")
                        Text("${it.fuel.label} • ${it.litres.decimal()} l • ${it.km} km", style = type.bodyMedium)
                        Text(if (it.full) "Do pełna" else "Częściowe", style = type.labelMedium)
                    }
                }
                if (history.size > limit) TextButton(onClick = { limit += 10 }) { Text("Pokaż więcej") }
            }
        }
    }
}
