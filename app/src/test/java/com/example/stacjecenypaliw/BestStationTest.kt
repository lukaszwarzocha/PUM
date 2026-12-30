package com.example.stacjecenypaliw

import com.example.stacjecenypaliw.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Duration
import java.time.Instant

class BestStationTest {
    private val now = Instant.parse("2026-12-30T12:00:00Z")
    private val home = Coordinates(50.0, 22.0)

    // Jeden stopień szerokości to ok. 111 km.
    private fun station(id: String, km: Double, grosze: Int?, days: Long = 1, unavailable: Set<Fuel> = emptySet()) = Station(
        id, id, "Rzeszów", "", Coordinates(50.0 + km / 111.19, 22.0), unavailable = unavailable,
        report = grosze?.let { PriceReport(mapOf(Fuel.PB95 to it), "Marek_K", now - Duration.ofDays(days)) }
    )

    private fun find(radius: Int, vararg stations: Station, fuel: Fuel = Fuel.PB95) =
        cheapestStations(stations.toList(), fuel, home, radius, now).map { it.station.id }

    @Test fun sortujeOdNajtanszejAPrzyRownejCenieOdBlizszej() {
        assertEquals(listOf("c", "a", "b"), find(10, station("b", 5.0, 640), station("a", 1.0, 640), station("c", 3.0, 620)))
    }

    @Test fun zwracaNajwyzejPiecStacji() {
        val many = (1..8).map { station("s$it", it.toDouble(), 700 - it) }.toTypedArray()
        assertEquals(listOf("s8", "s7", "s6", "s5", "s4"), find(10, *many))
    }

    @Test fun promienOgraniczaWyniki() {
        val far = station("a", 15.0, 600)
        assertTrue(find(10, far).isEmpty())
        assertEquals(listOf("a"), find(20, far))
    }

    @Test fun pomijaStacjeBezCenyIBezPaliwa() {
        assertTrue(find(50, station("a", 1.0, null), station("b", 1.0, 600, unavailable = setOf(Fuel.PB95))).isEmpty())
        assertTrue(find(50, station("a", 1.0, 600), fuel = Fuel.LPG).isEmpty())
    }

    @Test fun starszeCenySaNaKoncu() {
        val old = station("stara", 1.0, 500, days = 30)
        assertEquals(listOf("nowa", "stara"), find(10, old, station("nowa", 1.0, 640)))
        assertTrue(old.report!!.isOutdated(now))
        assertFalse(station("x", 1.0, 500, days = 14).report!!.isOutdated(now))
    }
}
