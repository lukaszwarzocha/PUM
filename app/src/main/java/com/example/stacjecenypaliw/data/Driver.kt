package com.example.stacjecenypaliw.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.UUID

val warsaw: ZoneId = ZoneId.of("Europe/Warsaw")
fun todayPL(): LocalDate = LocalDate.now(warsaw)
private val datePattern = DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT)
fun Long.asDate(): String = LocalDate.ofEpochDay(this).format(datePattern)
fun parseDay(text: String): Long? = runCatching { LocalDate.parse(text.trim(), datePattern).toEpochDay() }.getOrNull()

data class Car(
    val brand: String, val model: String, val year: Int, val nickname: String,
    val tank: Double?, val gasTank: Double?, val fuels: List<Fuel>,
    val id: String = UUID.randomUUID().toString()
) {
    val label get() = nickname.ifBlank { "$model $year" }
    fun capacity(fuel: Fuel) = if (fuel == Fuel.LPG) gasTank else tank
}

data class Fill(
    val car: String, val fuel: Fuel, val amount: Int, val price: Int,
    val km: Int, val full: Boolean, val day: Long = todayPL().toEpochDay()
) {
    val litres get() = amount.toDouble() / price
}

data class Period(val km: Int, val litres: Double, val cost: Long, val day: Long) {
    val consumption get() = 100 * litres / km
    val costPerKm get() = cost / 100.0 / km
}

// Warianty benzyny i diesla dzielą odpowiedni bak. LPG ma niezależny cykl.
fun Fuel.tankGroup() = when (this) {
    Fuel.PB98 -> Fuel.PB95
    Fuel.ON_PLUS -> Fuel.ON
    else -> this
}
fun List<Fill>.forTank(car: Car, fuel: Fuel) =
    filter { it.car == car.id && it.fuel.tankGroup() == fuel.tankGroup() }

fun periods(history: List<Fill>): List<Period> = buildList {
    var start: Int? = null
    var litres = 0.0
    var cost = 0L
    for (fill in history) {
        litres += fill.litres
        cost += fill.amount
        if (!fill.full) continue
        val distance = fill.km - (start ?: fill.km)
        if (distance > 0) add(Period(distance, litres, cost, fill.day))
        start = fill.km
        litres = 0.0
        cost = 0
    }
}

fun List<Period>.averageConsumption(): Double? = takeIf { it.isNotEmpty() }?.let {
    it.sumOf { p -> p.litres } * 100 / it.sumOf { p -> p.km.toLong() }
}
fun List<Period>.averageCost(): Double? = takeIf { it.isNotEmpty() }?.let {
    it.sumOf { p -> p.cost }.toDouble() / it.sumOf { p -> p.km.toLong() }
}
fun List<Fill>.monthlyAmount(car: Car, date: LocalDate): Long {
    val first = date.withDayOfMonth(1)
    val range = first.toEpochDay() until first.plusMonths(1).toEpochDay()
    return filter { it.car == car.id && it.day in range }.sumOf { it.amount.toLong() }
}
fun Fill.warning(car: Car, previous: Fill?): String? {
    val capacity = car.capacity(fuel) ?: return null
    return when {
        litres > capacity -> "Wpisano ${litres.decimal()} l, a zbiornik auta ${car.label} ma ${capacity.decimal()} l. Na pewno tyle zatankowano?"
        previous != null && (km - previous.km !in 1..3000) ->
            "Poprzedni stan licznika to ${previous.km} km. Czy nowy odczyt $km km jest poprawny?"
        else -> null
    }
}

data class Deadline(
    val title: String, val end: Long, val remind: Long,
    val id: String = UUID.randomUUID().toString(), val sent: Boolean = false
) {
    fun due(day: Long) = !sent && day in remind..end
}
fun validDates(end: Long?, remind: Long?, now: Long) =
    end != null && remind != null && remind in now..end

data class Garage(
    val cars: List<Car> = emptyList(), val selected: String = "",
    val fills: List<Fill> = emptyList(), val deadlines: List<Deadline> = emptyList(),
    val cheaper: Boolean = false, val daily: Boolean = false, val lastDaily: Long = -1
) {
    val car get() = cars.find { it.id == selected } ?: cars.firstOrNull()
    fun save(item: Deadline) = copy(deadlines = (deadlines.filterNot { it.id == item.id } + item).sortedBy { it.end })
    fun needsJob() = daily || deadlines.any { !it.sent && it.end >= todayPL().toEpochDay() }
}
