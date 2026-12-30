package com.example.stacjecenypaliw.data

import java.time.Duration
import java.time.Instant

val SEARCH_RADII = listOf(10, 20, 50, 100)
const val BEST_COUNT = 5
private val FRESH: Duration = Duration.ofDays(14)

/** Otwarte wyszukiwanie najtańszych stacji. Bez pozycji czekamy jeszcze na GPS. */
data class BestSearch(val radiusKm: Int, val fuel: Fuel, val origin: Coordinates? = null)

fun PriceReport.isOutdated(now: Instant = Instant.now()): Boolean = Duration.between(time, now) > FRESH

/** Najtańsze stacje w promieniu. Ceny starsze niż 14 dni są za świeżymi, przy równej cenie wygrywa bliższa. */
fun cheapestStations(
    stations: List<Station>, fuel: Fuel, origin: Coordinates, radiusKm: Int, now: Instant = Instant.now()
): List<StationResult> = matchingStations(stations, "", origin)
    .filter { row ->
        row.station.price(fuel) != null && fuel !in row.station.unavailable && row.distance!! <= radiusKm
    }
    .sortedWith(
        compareBy<StationResult> { it.station.report!!.isOutdated(now) }
            .thenBy { it.station.price(fuel) }.thenBy { it.distance }
    )
    .take(BEST_COUNT).toList()
