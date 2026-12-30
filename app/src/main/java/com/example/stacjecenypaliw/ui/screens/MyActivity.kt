package com.example.stacjecenypaliw.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stacjecenypaliw.StationsViewModel
import com.example.stacjecenypaliw.data.*
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import kotlinx.coroutines.*

internal fun DocumentSnapshot.timeText() = getTimestamp("updatedAt")?.toDate()?.toInstant()
    ?.dateLabel().orEmpty()
private fun DocumentSnapshot.priceText() = (get("prices") as? Map<*,*>)?.entries
    ?.joinToString("  ·  ") { (key, value) ->
        val label = if (key == Fuel.ON_PLUS.name) "ON+" else key.toString()
        label + " " + ((value as? Number)?.toInt()?.priceLabel() ?: "—")
    }.orEmpty()

@Composable
internal fun activityRecords(user: String): List<DocumentSnapshot>? {
    val backend = FirebaseBackend.get(LocalContext.current) ?: return emptyList()
    var entries by remember(user) { mutableStateOf<List<DocumentSnapshot>?>(null) }
    DisposableEffect(user) {
        val listener = backend.database.collection("profiles").document(user).collection("activity")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, e -> entries = if (e == null) snap?.documents else emptyList() }
        onDispose { listener.remove() }
    }
    return entries
}

@Composable
fun MyActivity(user:String,vm:StationsViewModel,open:(String)->Unit,edit:(String)->Unit) {
    val catalog by vm.catalog.collectAsStateWithLifecycle()
    val stations=remember(catalog) { catalog.stations.associateBy { it.id } }
    val entries = activityRecords(user)
    var limit by rememberSaveable {mutableIntStateOf(5)}
    Text("Moje wpisy",style=MaterialTheme.typography.titleMedium)
    val all=(entries ?: run { LinearProgressIndicator(Modifier.fillMaxWidth());return })
        .filter {it.getString("kind")=="price"}
    if(all.isEmpty())Text("Nie dodano jeszcze żadnej ceny.")
    all.take(limit).forEach { doc ->
        val id=doc.getString("id").orEmpty()
        val station=stations[id]
        OutlinedCard(onClick={open(id)},modifier=Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(doc.timeText(),style=MaterialTheme.typography.labelMedium)
                Text(station?.let {it.name+" • "+it.address} ?: id,style=MaterialTheme.typography.titleSmall)
                Text(doc.priceText())
                if(doc.getString("day")==todayPL().toString()) {
                    TextButton(onClick={edit(id)}) {Text("Edytuj")}
                }
            }
        }
    }
    if(all.size>limit)TextButton(onClick={limit+=10}){Text("Pokaż więcej")}
}
