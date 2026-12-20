package com.example.stacjecenypaliw.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stacjecenypaliw.StationsViewModel
import com.example.stacjecenypaliw.data.*
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayOutputStream
import java.io.File

private fun DocumentSnapshot.timeText() = getTimestamp("updatedAt")?.toDate()?.toInstant()
    ?.dateLabel().orEmpty()
private fun DocumentSnapshot.priceText() = (get("prices") as? Map<*,*>)?.entries
    ?.joinToString("  ·  ") { (key, value) ->
        val label = if (key == Fuel.ON_PLUS.name) "ON+" else key.toString()
        label + " " + ((value as? Number)?.toInt()?.priceLabel() ?: "—")
    }.orEmpty()

private suspend fun submit(backend: FirebaseBackend, payload: Map<String,Any>, done: () -> Unit): String {
    val unreachable = if (com.example.stacjecenypaliw.BuildConfig.FIREBASE_EMULATORS)
        "Brak potwierdzenia zapisu. Sprawdź usługę Functions na porcie 5001 i połączenie z komputerem."
    else "Brak potwierdzenia zapisu. Sprawdź połączenie i historię wpisów."
    val error = try {
        withTimeoutOrNull(12_000) { backend.post(payload) } ?: unreachable
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseFunctionsException) {
        when (e.code) {
            FirebaseFunctionsException.Code.FAILED_PRECONDITION -> e.message ?: "Sprawdź dane."
            FirebaseFunctionsException.Code.UNAUTHENTICATED -> "Zaloguj się ponownie."
            else -> unreachable
        }
    } catch (_: Exception) {
        unreachable
    }
    if (error.isEmpty()) withContext(Dispatchers.Main.immediate) { done() }
    return error
}

@Composable
fun ChooseStation(vm: StationsViewModel, back: () -> Unit, choose: (String) -> Unit) {
    val catalog by vm.catalog.collectAsStateWithLifecycle()
    val filters by vm.filters.collectAsStateWithLifecycle()
    val locating by vm.locating.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val locate = rememberLocate(vm)
    var query by rememberSaveable { mutableStateOf("") }
    val rows by produceState<List<StationResult>>(emptyList(), catalog, filters.origin, query) {
        value = withContext(Dispatchers.Default) {
            matchingStations(catalog.stations, query, filters.origin)
                .sortedWith(compareBy<StationResult> { it.distance }.thenBy { it.station.city }.thenBy { it.station.name })
                .toList()
        }
    }
    Column(Modifier.fillMaxSize().imePadding().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BackTitle("Dodaj cenę",back)
        OutlinedTextField(query,{query=it.take(100)},Modifier.fillMaxWidth(),
            label={Text("Nazwa, miasto lub adres")},singleLine=true)
        FilledTonalButton(enabled = !locating, onClick = locate) { Text(if (locating) "Ustalam pozycję…" else "Najbliższe stacje") }
        message?.let { Text(it) }
        if (catalog.source == Source.LOADING) LinearProgressIndicator(Modifier.fillMaxWidth())
        else if (rows.isEmpty()) Text("Brak wyników. Zmień wyszukiwanie.")
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            items(rows,key={it.station.id}) { row ->
                OutlinedCard(onClick={choose(row.station.id)},modifier=Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(row.station.name, style=MaterialTheme.typography.titleMedium)
                        Text(row.station.address)
                        row.distance?.let { Text(it.distanceLabel(),color=MaterialTheme.colorScheme.primary) }
                    }
                }
            }
        }
    }
}

/** Wczytuje zdjęcie z podanego adresu, zmniejsza je do ok. 2048 px i obraca zgodnie z EXIF. */
private fun loadBitmap(context: Context, uri: Uri): Bitmap {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    val options = BitmapFactory.Options().apply { inSampleSize = 1 }
    while (maxOf(bounds.outWidth, bounds.outHeight) / options.inSampleSize > 2048) options.inSampleSize *= 2
    val bitmap = checkNotNull(resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) })
    val orientation = resolver.openInputStream(uri)?.use {
        android.media.ExifInterface(it).getAttributeInt(
            android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL)
    } ?: android.media.ExifInterface.ORIENTATION_NORMAL
    val degrees = when (orientation) {
        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    if (degrees == 0f) return bitmap
    val matrix = android.graphics.Matrix().apply { postRotate(degrees) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

private fun jpeg(input: Bitmap): ByteArray {
    val factor = minOf(1.0,1280.0/maxOf(input.width,input.height))
    val image = Bitmap.createScaledBitmap(input,(input.width*factor).toInt().coerceAtLeast(1),
        (input.height*factor).toInt().coerceAtLeast(1),true)
    for (quality in listOf(85,70,55,40,25)) {
        val out=ByteArrayOutputStream()
        if (image.compress(Bitmap.CompressFormat.JPEG,quality,out) && out.size()<=300000) return out.toByteArray()
    }
    error("Za duże zdjęcie")
}

@Composable
private fun Board(bytes: ByteArray) {
    val photo by produceState<Bitmap?>(null,bytes) {
        value=withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(bytes,0,bytes.size) }
    }
    photo?.let { image ->
        var expanded by remember { mutableStateOf(false) }
        Image(image.asImageBitmap(),"Zdjęcie cennika",
            Modifier.fillMaxWidth().height(if(expanded) 360.dp else 150.dp).clickable { expanded=!expanded })
    }
}

@Composable
fun EntryForm(station: Station, user: String, back: () -> Unit, done: () -> Unit) {
    val context=LocalContext.current
    val backend=FirebaseBackend.get(context) ?: return
    val scope=rememberCoroutineScope()
    val day=rememberSaveable(station.id) { todayPL().toString() }
    val key="p_"+station.id+"_"+day
    val doc=backend.database.collection("profiles").document(user).collection("activity").document(key)
    var loading by remember { mutableStateOf(true) }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var prior by remember { mutableStateOf<DocumentSnapshot?>(null) }
    val prices=remember { mutableStateMapOf<Fuel,String>() }
    var noGas by remember { mutableStateOf(Fuel.LPG in station.unavailable) }
    var photo by remember { mutableStateOf<ByteArray?>(null) }
    var prefilled by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(key,attempt) {
        loading=true
        error=""
        try {
            val old=withTimeout(8_000) { doc.get().await() }
            if(old.exists()) {
                prior=old
                val raw=old.get("prices") as? Map<*,*>
                for(f in Fuel.entries) prices[f]=(raw?.get(f.name) as? Number)?.toInt()?.priceLabel().orEmpty()
                noGas=(old.get("unavailable") as? List<*>)?.contains("LPG")==true
                if(old.getBoolean("hasPhoto")==true) photo=withTimeout(8_000) {
                    checkNotNull(doc.collection("files").document("board").get().await().getBlob("photo")?.toBytes())
                }
            } else {
                // Nowy wpis zaczyna od ostatnich znanych cen stacji, więc wystarczy poprawić te, które się zmieniły.
                station.report?.let { report ->
                    for((fuel,grosze) in report.grosze) prices[fuel]=grosze.priceLabel()
                    prefilled=report.grosze.isNotEmpty()
                }
            }
            loaded=true
        } catch(_: TimeoutCancellationException) {
            error="Odczyt trwa zbyt długo. Sprawdź połączenie z bazą."
        } catch(e: CancellationException) { throw e }
        catch(_: Exception) { error="Nie udało się odczytać Twojego wpisu." }
        finally { loading=false }
    }
    fun pick(load: () -> Bitmap) {
        busy=true
        scope.launch {
            try { photo=withContext(Dispatchers.IO) { jpeg(load()) }; error="" }
            catch(e: CancellationException) { throw e }
            catch(_: Exception) { error="Nie udało się wczytać zdjęcia. Wybierz inny obraz." }
            finally { busy=false }
        }
    }
    val gallery=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if(uri!=null) pick { loadBitmap(context,uri) }
    }
    // Aparat zapisuje zdjęcie w pełnej rozdzielczości w pamięci podręcznej aplikacji (FileProvider).
    var shot by rememberSaveable { mutableStateOf<Uri?>(null) }
    val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri=shot
        if(saved && uri!=null) pick { loadBitmap(context,uri) }
    }
    fun save() {
        if(busy || !loaded) return
        if(todayPL().toString()!=day) {error="Zmienił się dzień. Wróć i otwórz nowy formularz.";return}
        val values=mutableMapOf<String,Int>()
        for(f in Fuel.entries) {
            val text=prices[f].orEmpty()
            if((f==Fuel.LPG && noGas)||(f.optionalPrice && text.isBlank()))continue
            if(text.isBlank()) { error="Uzupełnij wszystkie wymagane pola cen.";return }
            val value=parseGrosze(text)
            if(value==null) { error="Sprawdź pole "+f.label+". Wpisz np. 6,38.";return }
            if(!isPlausiblePrice(value)) { error=f.label+": cena musi mieścić się między 1,00 a 20,00 zł/l.";return }
            values[f.name]=value
        }
        val payload=mutableMapOf<String,Any>("id" to station.id,"action" to "price","prices" to values,
            "noLpg" to noGas,"day" to day,"revision" to prior?.getString("revision").orEmpty())
        photo?.let {payload["photo"]=Base64.encodeToString(it,Base64.NO_WRAP)}
        busy=true
        error=""
        scope.launch(Dispatchers.Main.immediate) {
            try {
                error=submit(backend,payload,done)
            } finally { busy=false }
        }
    }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        BackTitle(if(prior!=null) "Edytuj dzisiejszy wpis" else "Dodaj cenę",back)
        Text(station.name,style=MaterialTheme.typography.titleLarge)
        Text(station.address)
        if(loading) { LinearProgressIndicator(Modifier.fillMaxWidth());return@Column }
        if(!loaded) { Text(error);Button(onClick={attempt++}) {Text("Ponów")};return@Column }
        Surface(color=MaterialTheme.colorScheme.primaryContainer,shape=RoundedCornerShape(16.dp)) {
            Text((prior?.let {"Twój wpis z "+it.timeText()+". "} ?: "")+
                "Jeden wpis dziennie na stację. Możesz go edytować do północy czasu polskiego.",
                Modifier.padding(14.dp))
        }
        Text("Zdjęcie cennika (opcjonalnie)",style=MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled=!busy,onClick={
                try {
                    val folder=File(context.cacheDir,"photos").apply { mkdirs() }
                    val uri=FileProvider.getUriForFile(context,context.packageName+".files",File(folder,"board.jpg"))
                    shot=uri
                    camera.launch(uri)
                } catch(_: Exception) {error="Aparat niedostępny."}
            }) {Text("Aparat")}
            OutlinedButton(enabled=!busy,onClick={gallery.launch("image/*")}) {Text("Galeria")}
        }
        photo?.let {
            Board(it)
            TextButton(enabled=!busy,onClick={photo=null}) {Text("Usuń zdjęcie")}
        }
        Text("Ceny paliw",style=MaterialTheme.typography.titleMedium)
        if(prefilled && prior==null) Text("Wpisano ostatnie znane ceny tej stacji. Popraw te, które się zmieniły, i zapisz.")
        @Composable
        fun priceField(fuel: Fuel, modifier: Modifier) {
            OutlinedTextField(
                value = prices[fuel].orEmpty(),
                onValueChange = { prices[fuel] = it.take(5) },
                modifier = modifier,
                enabled = !busy && !(fuel == Fuel.LPG && noGas),
                singleLine = true,
                label = { Text(if (fuel.optionalPrice) fuel.label else "${fuel.label} *") },
                supportingText = if (fuel.optionalPrice) { { Text("Opcjonalnie") } } else null,
                suffix = { Text("zł/l") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
        }
        for (fuel in listOf(Fuel.PB95, Fuel.ON, Fuel.LPG)) {
            priceField(fuel, Modifier.fillMaxWidth())
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            priceField(Fuel.PB98, Modifier.weight(1f))
            priceField(Fuel.ON_PLUS, Modifier.weight(1f))
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            Checkbox(noGas,{noGas=it},enabled=!busy);Text("Brak LPG na tej stacji")
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
        Button(enabled=!busy,onClick={save()},modifier=Modifier.fillMaxWidth()) {
            Text(when {busy->"Zapisywanie…";prior!=null->"Zapisz zmiany";else->"Dodaj cenę"})
        }
        OutlinedButton(onClick=back,enabled=!busy,modifier=Modifier.fillMaxWidth()) {Text("Anuluj")}
    }
}

@Composable
fun CommunityInfo(station: Station, signed: Boolean, edit: () -> Unit, login: () -> Unit) {
    val backend=FirebaseBackend.get(LocalContext.current)
    var photo by remember(station.id) { mutableStateOf<ByteArray?>(null) }
    var caption by remember(station.id) { mutableStateOf("") }
    if(backend!=null) DisposableEffect(station.id) {
        val listener=backend.database.collection("stations").document(station.id)
            .collection("photos").document("board").addSnapshotListener { snap,_ ->
                photo=snap?.takeIf { it.exists() }?.getBlob("photo")?.toBytes()
                caption=snap?.getString("author").orEmpty().let { author ->
                    val time=snap?.getTimestamp("updatedAt")?.toDate()?.toInstant()?.dateLabel().orEmpty()
                    listOf("Zdjęcie cennika",time,author).filter { it.isNotBlank() }.joinToString("  ·  ")
                }
            }
        onDispose {listener.remove()}
    }
    photo?.let {
        Text(caption,style=MaterialTheme.typography.bodySmall)
        Board(it)
    }
    if(!signed) {
        Text("Dodawanie cen i zdjęć wymaga konta.")
        OutlinedButton(onClick=login) { Text("Zaloguj się") }
        return
    }
    Button(onClick=edit,modifier=Modifier.fillMaxWidth()) { Text("Zaktualizuj cenę") }
}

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
