package com.example.stacjecenypaliw

import com.example.stacjecenypaliw.data.*
import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

class RouteTest {
    private val answer = """{"code":"Ok","routes":[{"distance":12345.6,"duration":930.2,
        "geometry":{"type":"LineString","coordinates":[[21.99,50.04],[22.0,50.05],[22.01,50.06]]}}],"waypoints":[]}"""

    private fun error(text: String) = assertThrows(RouteException::class.java) { parseRoute(text) }.message!!

    @Test fun adresMaDlugoscPrzedSzerokosciaIKropke() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("pl-PL"))
            assertEquals(
                "https://x/route/v1/driving/21.997000,50.042000;19.460000,51.760000?overview=full&geometries=geojson",
                routeUrl("https://x", Coordinates(50.042, 21.997), Coordinates(51.76, 19.46))
            )
        } finally { Locale.setDefault(before) }
    }

    @Test fun odczytujePunktyDystansICzas() {
        val path = parseRoute(answer)
        assertEquals(listOf(Coordinates(50.04, 21.99), Coordinates(50.05, 22.0), Coordinates(50.06, 22.01)), path.points)
        assertEquals("12,3 km  ·  ok. 16 min", path.label())
    }

    @Test fun brakDrogiMaOsobnyKomunikat() {
        assertTrue(error("""{"code":"NoRoute","message":"Impossible route"}""").startsWith("Brak drogi"))
        assertTrue(error("""{"code":"NoSegment"}""").startsWith("Brak drogi"))
    }

    @Test fun uszkodzonaOdpowiedzNieZamykaAplikacji() {
        listOf("", "<html>502</html>", "[]", "{}", "{\"code\":null}", "{\"code\":\"Ok\"}", "{\"code\":\"Ok\",\"routes\":[]}",
            "{\"code\":\"Ok\",\"routes\":[{}]}", answer.replace(",[22.0,50.05],[22.01,50.06]", ""), answer.dropLast(40))
            .forEach { assertTrue(it, error(it).startsWith("Nie udało się")) }
    }

    @Test fun czasPrzejazdu() {
        assertEquals("1 min", 5.0.durationLabel())
        assertEquals("59 min", 3540.0.durationLabel())
        assertEquals("1 h 0 min", 3590.0.durationLabel())
        assertEquals("2 h 5 min", 7500.0.durationLabel())
    }
}
