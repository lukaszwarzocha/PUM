package com.example.stacjecenypaliw.data

import android.content.Context
import com.example.stacjecenypaliw.BuildConfig
import com.google.firebase.firestore.MetadataChanges
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*

enum class Source(val label: String?) {
    LOADING(null), SERVER(null), CACHE("Pamięć podręczna"), DEMO("Przykładowe ceny"),
    LOCAL("Brak połączenia z bazą"), EMULATOR("Emulator Firebase"), ERROR("Nie udało się wczytać stacji")
}

data class Catalog(val stations: List<Station> = emptyList(), val source: Source = Source.LOADING)

class StationRepository(private val context: Context) {
    private val backend = FirebaseBackend.get(context)

    // Ostatnio wczytane ceny. Po powrocie do aplikacji pokazujemy je, dopóki nie przyjdą nowe.
    @Volatile
    private var latest: List<Station>? = null

    fun observe(): Flow<Catalog> = flow {
        val local = context.assets.open("stations.tsv").bufferedReader().useLines { lines ->
            lines.mapNotNull(::parseStation).associateBy { it.id }
        }
        if (backend == null) {
            emit(Catalog(demoStations(local), Source.DEMO))
        } else {
            // Lokalny katalog pozostaje dostępny także przy pierwszym uruchomieniu offline.
            emit(Catalog(latest ?: local.values.toList(), Source.CACHE))
            emitAll(remote(local))
        }
    }.catch { e ->
        if (e is IOException) emit(Catalog(source = Source.ERROR)) else throw e
    }.flowOn(Dispatchers.IO)

    private fun demoStations(local: Map<String, Station>): List<Station> {
        val content = context.assets.open("example.json").bufferedReader().use { it.readText() }
        val examples = org.json.JSONObject(content)
        return local.values.map { station ->
            val item = examples.optJSONObject(station.id) ?: return@map station
            val data = item.keys().asSequence().associateWith { jsonValue(item.get(it)) }
            mergeStation(station.id, station, data, Instant.parse(item.getString("updatedAt"))) ?: station
        }
    }

    private fun remote(local: Map<String, Station>): Flow<Catalog> = callbackFlow {
        val listener = checkNotNull(backend).database.collection("stations")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) close(error)
                else if (snapshot != null) trySend(snapshot)
            }
        awaitClose { listener.remove() }
    }.map { snapshot ->
        val merged = local.toMutableMap()
        for (doc in snapshot.documents) {
            val time = (doc.get("updatedAt") as? com.google.firebase.Timestamp)
                ?.let { Instant.ofEpochSecond(it.seconds, it.nanoseconds.toLong()) }
            val station = mergeStation(doc.id, local[doc.id], doc.data.orEmpty(), time)
            if (station != null) merged[doc.id] = station
        }
        val source = when {
            snapshot.metadata.isFromCache -> Source.CACHE
            BuildConfig.FIREBASE_EMULATORS -> Source.EMULATOR
            else -> Source.SERVER
        }
        Catalog(merged.values.toList().also { latest = it }, source)
    }.catch { emit(Catalog(latest ?: local.values.toList(), Source.LOCAL)) }
}

private fun jsonValue(value: Any): Any = when (value) {
    is org.json.JSONObject -> value.keys().asSequence().associateWith { jsonValue(value.get(it)) }
    is org.json.JSONArray -> List(value.length()) { jsonValue(value.get(it)) }
    else -> value
}
