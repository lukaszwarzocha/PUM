package com.example.stacjecenypaliw.data

import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.*

data class Coordinates(val lat: Double, val lon: Double) {
    fun distanceKm(other: Coordinates): Double {
        val dLat = Math.toRadians(other.lat - lat)
        val dLon = Math.toRadians(other.lon - lon)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat)) *
            cos(Math.toRadians(other.lat)) * sin(dLon / 2).pow(2)
        return 12_742 * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }
}

data class PriceReport(
    val grosze: Map<Fuel, Int>,
    val author: String,
    val time: Instant
)

data class Station(
    val id: String,
    val name: String,
    val city: String,
    val street: String,
    val point: Coordinates,
    val nearby: Boolean = false,
    val unavailable: Set<Fuel> = emptySet(),
    val report: PriceReport? = null
) {
    val address: String get() {
        val place = when {
            city.isBlank() -> ""
            nearby -> "Okolice miejscowości $city"
            street.startsWith("$city ", ignoreCase = true) -> ""
            else -> city
        }
        return listOf(street, place).filter(String::isNotBlank).joinToString(", ")
            .ifEmpty { "Brak adresu • zobacz na mapie" }
    }
    val searchKey = "$name $city $street".normalized()
    fun price(fuel: Fuel): Int? = report?.grosze?.get(fuel)
}

/** Paliwo, przy którym stacja jest widoczna na mapie. Null, gdy nie ma żadnego z wybranych. */
fun Station.fuelToShow(current: Fuel, chosen: List<Fuel>): Fuel? =
    if (current !in unavailable) current
    else chosen.find { price(it) != null } ?: chosen.find { it !in unavailable }

fun String.normalized(): String = lowercase(Locale.ROOT).map { char ->
    val index = "ąćęłńóśźż".indexOf(char)
    when {
        index >= 0 -> "acelnoszz"[index]
        char.isLetterOrDigit() -> char
        else -> ' '
    }
}.joinToString("")

private val polish = Locale.forLanguageTag("pl-PL")
private val dateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm", polish)
    .withZone(warsaw)
fun Instant.dateLabel(): String = dateFormat.format(this)
fun PriceReport.dateLabel(): String = time.dateLabel()
fun Int.priceLabel(): String = "${this / 100},${(this % 100).toString().padStart(2, '0')}"
fun Double.decimal(): String = String.format(polish, "%.1f", this)
fun Double.distanceLabel(): String = if (this < 1) "${(this * 1000).roundToInt()} m" else "${decimal()} km"

enum class Sort { PRICE, DISTANCE }
data class StationResult(val station: Station, val distance: Double?)

fun searchStations(
    stations: List<Station>,
    query: String,
    fuel: Fuel,
    sort: Sort,
    origin: Coordinates?
): List<StationResult> {
    val rows = matchingStations(stations, query, origin).filter { fuel !in it.station.unavailable }
    val byPrice = compareBy<StationResult> { it.station.price(fuel) ?: Int.MAX_VALUE }
    val byDistance = compareBy<StationResult> { it.distance ?: Double.MAX_VALUE }
    val ordering = if (sort == Sort.DISTANCE && origin != null) {
        byDistance.then(byPrice)
    } else byPrice.then(byDistance)
    return rows.sortedWith(ordering.thenBy { it.station.city }.thenBy { it.station.name }).toList()
}

fun parseStation(line: String): Station? {
    val parts = line.split('\t')
    if (parts.size != 8) return null
    val lat = parts[1].toDoubleOrNull()?.takeIf { it in -90.0..90.0 } ?: return null
    val lon = parts[2].toDoubleOrNull()?.takeIf { it in -180.0..180.0 } ?: return null
    return Station(
        parts[0], parts[3], parts[4], parts[5], Coordinates(lat, lon), parts[6] == "1",
        Fuel.entries.filter { it.name in parts[7].split(',') }.toSet()
    )
}


// Skróty z adresów. W katalogu ulice są zwykle zapisane bez nich.
private val streetWords = setOf("ul", "ulica", "al", "aleja", "aleje", "os", "osiedle", "pl", "plac")

fun matchingStations(stations: List<Station>, query: String, origin: Coordinates?): Sequence<StationResult> {
    val typed = query.normalized().split(' ').filter(String::isNotEmpty)
    val words = typed.filter { it !in streetWords }.ifEmpty { typed }
    return stations.asSequence().filter { station -> words.all { it in station.searchKey } }
        .map { StationResult(it, origin?.distanceKm(it.point)) }
}
