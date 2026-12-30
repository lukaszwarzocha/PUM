package com.example.stacjecenypaliw.data

import com.example.stacjecenypaliw.BuildConfig
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

data class RoutePath(val points: List<Coordinates>, val meters: Double, val seconds: Double)
data class Route(val station: Station, val path: RoutePath)

class RouteException(message: String) : Exception(message)

// Publiczny serwer OSRM stowarzyszenia FOSSGIS, bez klucza API. Limit to jedno zapytanie na sekundę.
private const val ROUTE_SERVER = "https://routing.openstreetmap.de/routed-car"
private const val ROUTE_ERROR = "Nie udało się wyznaczyć trasy. Sprawdź internet i spróbuj ponownie."
private const val NO_ROUTE = "Brak drogi dojazdu do tej stacji."

class RouteService(private val server: String = ROUTE_SERVER) {
    private val http by lazy {
        OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).callTimeout(20, TimeUnit.SECONDS).build()
    }

    suspend fun find(from: Coordinates, to: Coordinates): RoutePath = suspendCancellableCoroutine { waiting ->
        val call = http.newCall(
            Request.Builder().url(routeUrl(server, from, to))
                .header("User-Agent", "Tankoo/${BuildConfig.VERSION_NAME} (https://github.com/lukaszwarzocha/PUM)").build()
        )
        waiting.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                waiting.resumeWith(Result.failure(RouteException(ROUTE_ERROR)))
            }

            override fun onResponse(call: Call, response: Response) {
                val result = runCatching { response.use { parseRoute(it.body?.string().orEmpty()) } }
                waiting.resumeWith(result.recoverCatching {
                    throw it as? RouteException ?: RouteException(ROUTE_ERROR)
                })
            }
        })
    }
}

// OSRM oczekuje kolejności długość, szerokość oraz kropki dziesiętnej niezależnie od języka telefonu.
fun routeUrl(server: String, from: Coordinates, to: Coordinates): String {
    fun Coordinates.text() = String.format(Locale.US, "%.6f,%.6f", lon, lat)
    return "$server/route/v1/driving/${from.text()};${to.text()}?overview=full&geometries=geojson"
}

fun parseRoute(text: String): RoutePath {
    val data = try {
        JsonParser.parseString(text) as? JsonObject ?: throw RouteException(ROUTE_ERROR)
    } catch (_: com.google.gson.JsonParseException) {
        throw RouteException(ROUTE_ERROR)
    }
    val code = data.get("code")?.takeIf { it.isJsonPrimitive }?.asString
    if (code == "NoRoute" || code == "NoSegment") throw RouteException(NO_ROUTE)
    if (code != "Ok") throw RouteException(ROUTE_ERROR)
    return try {
        val route = data.getAsJsonArray("routes").get(0).asJsonObject
        val points = route.getAsJsonObject("geometry").getAsJsonArray("coordinates").map {
            val pair = it.asJsonArray
            Coordinates(pair.get(1).asDouble, pair.get(0).asDouble)
        }
        if (points.size < 2) throw RouteException(ROUTE_ERROR)
        RoutePath(points, route.get("distance").asDouble, route.get("duration").asDouble)
    } catch (e: RuntimeException) {
        throw RouteException(ROUTE_ERROR)
    }
}

fun Double.durationLabel(): String {
    val minutes = (this / 60).roundToInt().coerceAtLeast(1)
    return if (minutes < 60) "$minutes min" else "${minutes / 60} h ${minutes % 60} min"
}

fun RoutePath.label(): String = "${(meters / 1000).distanceLabel()}  ·  ok. ${seconds.durationLabel()}"
