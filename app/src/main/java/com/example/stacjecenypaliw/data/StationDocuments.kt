package com.example.stacjecenypaliw.data

import java.time.Instant

private fun Any?.numberIn(range: IntRange): Int? {
    val n = this as? Number ?: return null
    return n.toInt().takeIf { it in range && it.toDouble() == n.toDouble() }
}

private fun Any?.text(limit: Int) = (this as? String)?.trim()?.take(limit)?.takeIf { it.isNotBlank() }

// Dokument może uzupełnić wpis OSM lub zawierać komplet danych nowej stacji.
fun mergeStation(id: String, local: Station?, data: Map<String, Any?>, time: Instant?): Station? {
    val name = data["name"].text(100) ?: local?.name ?: return null
    val city = data["city"].text(100)
    val lat = (data["lat"] as? Number)?.toDouble()
    val lon = (data["lon"] as? Number)?.toDouble()
    val point = if (lat != null && lat in 48.9..54.95 && lon != null && lon in 14.0..24.3) {
        Coordinates(lat, lon)
    } else local?.point ?: return null
    val rawPrices = data["prices"] as? Map<*, *>
    val prices = Fuel.entries.mapNotNull { fuel ->
        rawPrices?.get(fuel.name).numberIn(1..9999)?.let { fuel to it }
    }.toMap()
    val report = if (time != null && prices.isNotEmpty()) {
        PriceReport(prices, data["author"].text(20) ?: "Kierowca", time,
            data["confirmations"].numberIn(0..Int.MAX_VALUE) ?: 0,
            data["errors"].numberIn(0..Int.MAX_VALUE) ?: 0)
    } else null
    val missing = (data["unavailable"] as? List<*>)?.let { fields ->
        Fuel.entries.filter { it.name in fields }.toSet()
    } ?: local?.unavailable.orEmpty()
    return Station(
        id, name, city ?: local?.city.orEmpty(),
        data["street"].text(150) ?: local?.street.orEmpty(), point,
        nearby = city == null && local?.nearby == true,
        unavailable = missing - report?.grosze.orEmpty().keys,
        report = report, ratings = parseRatings(data["ratings"])
    )
}

private fun parseRatings(raw: Any?): Ratings? {
    val map = raw as? Map<*, *> ?: return null
    fun grade(key: String) = (map[key] as? Number)?.toDouble()?.takeIf { it in 1.0..5.0 }
    val comments = (map["comments"] as? List<*>).orEmpty().take(10).mapNotNull { value ->
        val item = value as? Map<*, *> ?: return@mapNotNull null
        Comment(item["author"].text(20) ?: "Kierowca",
            item["stars"].numberIn(1..5) ?: return@mapNotNull null,
            item["text"].text(500) ?: return@mapNotNull null)
    }
    return Ratings(
        grade("service") ?: return null, grade("cleanliness") ?: return null,
        grade("queues") ?: return null, map["count"].numberIn(1..Int.MAX_VALUE) ?: return null,
        comments
    )
}
