package com.example.stacjecenypaliw

import com.example.stacjecenypaliw.data.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.Instant

class StationsTest {
    private val point = Coordinates(50.04, 22.00)
    private val time = Instant.parse("2026-12-06T07:40:00Z")
    private val report = PriceReport(mapOf(Fuel.PB95 to 638, Fuel.ON to 652), "Marek_K", time, 3)
    private val a = Station("a", "Orlen", "Rzeszów", "Lwowska 12", point, report = report)
    private val b = Station("b", "BP", "Łódź", "Główna 1", Coordinates(51.76, 19.46),
        report = report.copy(grosze = mapOf(Fuel.PB95 to 629, Fuel.ON to 660)))
    private val c = Station("c", "Shell", "Poznań", "Polna", Coordinates(52.4, 16.9),
        unavailable = setOf(Fuel.LPG))

    private fun ids(
        query: String = "", fuel: Fuel = Fuel.PB95,
        sort: Sort = Sort.PRICE, origin: Coordinates? = null
    ) = searchStations(listOf(c, b, a), query, fuel, sort, origin).map { it.station.id }

    @Test fun onPlusMaOsobnaCeneIFiltr() {
        val fields = mapOf("author" to "Marek_K", "prices" to mapOf("ON" to 660L, "ON_PLUS" to 689L))
        val station = requireNotNull(mergeStation(b.id, b, fields, time))
        assertEquals(660, station.price(Fuel.ON))
        assertEquals(689, station.price(Fuel.ON_PLUS))
        assertNull(a.price(Fuel.ON_PLUS))
        val byPremium = searchStations(listOf(a, station), "", Fuel.ON_PLUS, Sort.PRICE, null)
        assertEquals("b", byPremium.first().station.id)
        assertEquals(listOf(Fuel.PB98, Fuel.ON_PLUS), Fuel.entries.filter { it.optionalPrice })
    }

    @Test fun szukaniePoMiescieNazwieIAdresie() {
        assertEquals(listOf("a"), ids(" RZESZOW, 12   orl "))
        assertEquals(listOf("b"), ids("glowna ŁÓDŹ"))
        assertTrue(ids("rzeszow shell").isEmpty())
    }

    @Test fun sortowaniePoCeniePomijaBrakiNaPoczatku() {
        assertEquals(listOf("b", "a", "c"), ids())
        assertEquals(listOf("a", "b", "c"), ids(fuel = Fuel.ON))
    }

    @Test fun brakPaliwaToNieToSamoCoBrakCeny() {
        assertEquals(setOf("a", "b"), ids(fuel = Fuel.LPG).toSet())
    }

    @Test fun sortowaniePoOdleglosciIOdmowaZgody() {
        assertEquals(listOf("a", "b", "c"), ids(sort = Sort.DISTANCE, origin = point))
        assertEquals(ids(), ids(sort = Sort.DISTANCE))
    }

    @Test fun odlegloscWKilometrach() {
        assertEquals(0.0, point.distanceKm(point), 1e-8)
        assertEquals(111.195, point.distanceKm(Coordinates(51.04, 22.0)), 0.002)
        assertEquals("300 m", 0.3.distanceLabel())
        assertEquals("1,2 km", 1.2.distanceLabel())
    }

    @Test fun cenyIGodzinyPolskie() {
        assertEquals("6,09", 609.priceLabel())
        assertEquals("06.12.2026, 08:40", report.dateLabel())
        assertEquals("01.07.2026, 02:00", report.copy(time = Instant.parse("2026-07-01T00:00:00Z")).dateLabel())
    }

    @Test fun wyborPaliwZachowujeKolejnosc() {
        val prefs = AppSettings(fuels = setOf(Fuel.LPG, Fuel.PB95))
        assertEquals(listOf(Fuel.PB95, Fuel.LPG), prefs.visibleFuels)
        assertEquals(Fuel.entries.toList(), prefs.copy(showAllFuels = true).visibleFuels)
        assertEquals(listOf(Fuel.PB95), AppSettings(fuels = emptySet()).visibleFuels)
    }

    @Test fun dokumentUzupelniaStacjeLokalna() {
        val fields = mapOf("author" to "Marek_K", "prices" to mapOf("LPG" to 309L), "confirmations" to 2L)
        val station = requireNotNull(mergeStation(c.id, c, fields, time))
        assertEquals(309, station.price(Fuel.LPG))
        assertEquals(2, station.report?.confirmations)
        assertEquals(c.point, station.point)
        assertFalse(Fuel.LPG in station.unavailable)
    }

    @Test fun niepoprawnePolaNieTworzaFalszywychCen() {
        val fields = mapOf("prices" to mapOf("ON" to -1, "PB95" to 6.38, "LPG" to 0, "PB98" to "7"))
        assertNull(mergeStation("a", a, fields, time)?.report)
        assertNull(mergeStation("a", a, mapOf("prices" to mapOf("PB95" to 650)), null)?.report)
        assertNull(mergeStation("b", null, fields, time))
        assertNull(parseStation("n1\tNaN\t0\tOrlen\t\t\t0\t-"))
    }

    @Test fun niezaleznaStacjaZChmuryIOceny() {
        val fields = mapOf(
            "name" to "Stacja", "lat" to 50.04, "lon" to 22.00,
            "ratings" to mapOf("service" to 4.5, "cleanliness" to 4, "queues" to 3.5, "count" to 10,
                "comments" to listOf(mapOf("stars" to 4, "text" to "OK"), mapOf("stars" to 6, "text" to "Błąd")))
        )
        val station = requireNotNull(mergeStation("id", null, fields, null))
        assertEquals(point, station.point)
        assertEquals("OK", station.ratings?.comments?.single()?.text)
        assertNull(mergeStation("id", null, fields + ("lat" to 90), null))
    }

    @Test fun opisStacjiNieZastepujeBrakujacegoAdresuWspolrzednymi() {
        val s = a.copy(street = "", city = "")
        assertTrue(s.address.startsWith("Brak adresu"))
        assertEquals("Buk 7", s.copy(city = "Buk", street = "Buk 7", nearby = false).address)
        assertTrue(s.copy(city = "Buk", nearby = true).address.contains("Okolice"))
    }

    @Test fun katalogBezDuplikatowUszkodzonychWierszyIPustychNazw() {
        val lines = File("../functions/catalog/stations.tsv").readLines()
        val stations = lines.map { requireNotNull(parseStation(it)) }
        assertEquals(lines.size, stations.distinctBy { it.id }.size)
        assertTrue(stations.all { it.city.isNotBlank() && it.address.isNotBlank() })
        assertTrue(stations.all { it.name.isNotBlank() && it.point.lat in 48.9..54.95 && it.point.lon in 14.0..24.3 })
        assertTrue(stations.any { it.city == "Rzeszów" })
        assertTrue(stations.any { it.city == "Gdańsk" })
    }
}
