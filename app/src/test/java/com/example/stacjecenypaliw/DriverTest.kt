package com.example.stacjecenypaliw

import com.example.stacjecenypaliw.data.*
import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class DriverTest {
    private val car = Car("Škoda", "Octavia", 2017, "", 50.0, 40.0, listOf(Fuel.PB95, Fuel.LPG))
    private val day = LocalDate.of(2026, 12, 17)
    private val first = Fill(car.id, Fuel.PB95, 16000, 640, 80000, true, day.toEpochDay())
    private val partial = first.copy(amount = 6400, km = 80200, full = false)
    private val last = first.copy(amount = 18000, price = 600, km = 80500)

    @Test fun kwotaDopuszczaWiecejCyfrNizCena() {
        assertEquals(24500, parseGrosze("245,00", amount = true))
        assertEquals(38.40125, first.copy(amount = 24500, price = 638).litres, 0.00001)
        assertNull(parseGrosze("245"))
        assertNull(parseGrosze("245,555", amount = true))
    }

    @Test fun bezDwochPelnychBakowNieMaWyniku() {
        assertNull(periods(listOf(first, partial)).averageConsumption())
        assertNull(periods(listOf(partial, last)).averageCost())
    }

    @Test fun czescioweTankowaniaSumujaLitryIKwoty() {
        val p = periods(listOf(first, partial, last)).single()
        assertEquals(500, p.km)
        assertEquals(40.0, p.litres, 0.0)
        assertEquals(24400L, p.cost)
        assertEquals(8.0, p.consumption, 0.0001)
        assertEquals(0.488, p.costPerKm, 0.0001)
    }

    @Test fun sredniaJestWazonaDystansem() {
        val list = periods(listOf(first, last, last.copy(km = 80750)))
        assertEquals(8.0, list.averageConsumption()!!, 0.001)
        assertEquals(48.0, list.averageCost()!!, 0.001)
    }

    @Test fun oddzielneSamochodyIZbiorniki() {
        val other = car.copy(id = "2")
        val data = listOf(first, first.copy(car = other.id), partial.copy(fuel = Fuel.LPG), last.copy(fuel = Fuel.PB98))
        assertEquals(6.0, periods(data.forTank(car, Fuel.PB95)).single().consumption, 0.01)
        assertEquals(1, data.forTank(other, Fuel.PB95).size)
        assertTrue(periods(data.forTank(car, Fuel.LPG)).isEmpty())
    }

    @Test fun dieselIOnPlusMajaWspolnyBak() {
        val diesel = car.copy(fuels = listOf(Fuel.ON, Fuel.ON_PLUS))
        val data = listOf(first.copy(fuel = Fuel.ON), partial.copy(fuel = Fuel.ON_PLUS), last.copy(fuel = Fuel.ON))
        assertEquals(data, data.forTank(diesel, Fuel.ON_PLUS))
        assertEquals(8.0, periods(data.forTank(diesel, Fuel.ON)).single().consumption, 0.001)
        assertTrue(data.forTank(diesel, Fuel.PB95).isEmpty())
    }

    @Test fun miesiacObejmujeWszystkiePaliwaAleTylkoJednoAuto() {
        val fills = listOf(first, partial.copy(fuel = Fuel.LPG), last.copy(car = "2"),
            last.copy(day = day.withDayOfMonth(1).minusDays(1).toEpochDay()),
            last.copy(day = day.withDayOfMonth(1).plusMonths(1).toEpochDay()))
        assertEquals(22400L, fills.monthlyAmount(car, day))
    }

    @Test fun ostrzezenieTylkoPrzyZnanejPojemnosci() {
        val fill = last.copy(amount = 27000)
        assertNull(fill.warning(car, first))
        assertNotNull(fill.copy(fuel = Fuel.LPG).warning(car, first))
        assertNotNull(fill.copy(km = 84000).warning(car, first))
        assertNull(fill.copy(km = 84000).warning(car.copy(tank = null), first))
    }

    @Test fun niepoprawneDatyNiePrzechodza() {
        assertNull(parseDay("29.02.2026"))
        assertNull(parseDay("31.04.2027"))
        assertEquals("29.02.2028", parseDay("29.02.2028")!!.asDate())
        assertFalse(validDates(12, 13, 10))
        assertFalse(validDates(12, 9, 10))
        assertTrue(validDates(12, 12, 10))
        assertTrue(validDates(12, 10, 10))
    }

    @Test fun powiadomienieTylkoRazWOkresieWaznosci() {
        val d = Deadline("OC", 12, 10)
        assertFalse(d.due(9))
        assertTrue(d.due(10))
        assertTrue(d.due(12))
        assertFalse(d.due(13))
        assertFalse(d.copy(sent = true).due(11))
    }

    @Test fun edycjaNiePowielaTerminu() {
        val d = Deadline("OC", 20, 13)
        val data = Garage().save(d).save(Deadline("Przegląd", 15, 8)).save(d.copy(end = 14))
        assertEquals(listOf(14L, 15L), data.deadlines.map { it.end })
    }

    @Test fun zapisIOdczytDanychKierowcy() {
        val data = Garage(listOf(car), car.id, listOf(first, partial), listOf(Deadline("OC", 20, 17)))
        val gson = Gson()
        assertEquals(data, gson.fromJson(gson.toJson(data), Garage::class.java))
        assertNotEquals(Session(demo = true).driverId, Session(userId = "local").driverId)
        assertNull(Session(guest = true).driverId)
    }
}
