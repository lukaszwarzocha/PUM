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
fun EntryForm(station: Station, user: String, review: Boolean, back: () -> Unit, done: () -> Unit) {
    val context=LocalContext.current
    val backend=FirebaseBackend.get(context) ?: return
    val scope=rememberCoroutineScope()
    val day=rememberSaveable(station.id) { todayPL().toString() }
    val key=if(review) "r_"+station.id else "p_"+station.id+"_"+day
    val doc=backend.database.collection("profiles").document(user).collection("activity").document(key)
    var loading by remember { mutableStateOf(true) }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var prior by remember { mutableStateOf<DocumentSnapshot?>(null) }
    val prices=remember { mutableStateMapOf<Fuel,String>() }
    val grades=remember { mutableStateMapOf<String,Int>() }
    var comment by remember { mutableStateOf("") }
    var noGas by remember { mutableStateOf(Fuel.LPG in station.unavailable) }
    var photo by remember { mutableStateOf<ByteArray?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(key,attempt) {
        loading=true
        error=""
        try {
            val old=withTimeout(8_000) { doc.get().await() }
            if(old.exists()) {
                prior=old
                if(review) {
                    for (field in listOf("service","cleanliness","queues"))
                        grades[field]=old.getLong(field)?.toInt() ?: 0
                    comment=old.getString("text").orEmpty()
                } else {
                    val raw=old.get("prices") as? Map<*,*>
                    for(f in Fuel.entries) prices[f]=(raw?.get(f.name) as? Number)?.toInt()?.priceLabel().orEmpty()
                    noGas=(old.get("unavailable") as? List<*>)?.contains("LPG")==true
                    if(old.getBoolean("hasPhoto")==true) photo=withTimeout(8_000) {
                        checkNotNull(doc.collection("files").document("board").get().await().getBlob("photo")?.toBytes())
                    }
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
    val fields=mapOf("service" to "Obsługa","cleanliness" to "Czystość","queues" to "Kolejki")
    fun save() {
        if(busy || !loaded) return
        val payload=mutableMapOf<String,Any>("id" to station.id)
        if(review) {
            if(fields.keys.any { (grades[it] ?: 0) !in 1..5 }) {error="Oceń każdą kategorię.";return}
            payload.putAll(grades)
            payload["action"]="review"
            payload["text"]=comment.trim()
        } else {
            if(todayPL().toString()!=day) {error="Zmienił się dzień. Wróć i otwórz nowy formularz.";return}
            val values=mutableMapOf<String,Int>()
            for(f in Fuel.entries) {
                val text=prices[f].orEmpty()
                if((f==Fuel.LPG && noGas)||(f.optionalPrice && text.isBlank()))continue
                val value=parseGrosze(text)
                if(value==null) { error="Sprawdź pole "+f.label+". Wpisz np. 6,38.";return }
                if(!isPlausiblePrice(value)) { error=f.label+": cena musi mieścić się między 1,00 a 20,00 zł/l.";return }
                values[f.name]=value
            }
            payload["action"]="price"
            payload["prices"]=values
            payload["noLpg"]=noGas
            payload["day"]=day
            payload["revision"]=prior?.getString("revision").orEmpty()
            photo?.let {payload["photo"]=Base64.encodeToString(it,Base64.NO_WRAP)}
        }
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
        BackTitle(if(review) "Oceń stację" else if(prior!=null) "Edytuj dzisiejszy wpis" else "Dodaj cenę",back)
        Text(station.name,style=MaterialTheme.typography.titleLarge)
        Text(station.address)
        if(loading) { LinearProgressIndicator(Modifier.fillMaxWidth());return@Column }
        if(!loaded) { Text(error);Button(onClick={attempt++}) {Text("Ponów")};return@Column }
        if(review) {
            for((field,label) in fields) {
                Text(label,style=MaterialTheme.typography.titleMedium)
                ChoiceGroup {
                    for(i in 1..5) {
                        FilterChip(enabled=!busy,selected=grades[field]==i,onClick={grades[field]=i},
                            label={Text(i.toString()+" ★")})
                    }
                }
            }
            OutlinedTextField(comment,{comment=it.take(500)},Modifier.fillMaxWidth(),
                label={Text("Komentarz (opcjonalnie)")},enabled=!busy,minLines=3)
        } else {
            Surface(color=MaterialTheme.colorScheme.primaryContainer,shape=RoundedCornerShape(16.dp)) {
                Text((prior?.let {"Twój wpis z "+it.timeText()+". "} ?: "")+
                    "Jeden wpis dziennie na stację. Możesz go edytować do północy czasu polskiego.",
                    Modifier.padding(14.dp))
            }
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
            Text("Publiczne zdjęcie cennika (opcjonalnie)")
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
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
        Button(enabled=!busy,onClick={save()},modifier=Modifier.fillMaxWidth()) {
            Text(when {busy->"Zapisywanie…";review->"Zapisz ocenę";prior!=null->"Zapisz zmiany";else->"Dodaj cenę"})
        }
        OutlinedButton(onClick=back,enabled=!busy,modifier=Modifier.fillMaxWidth()) {Text("Anuluj")}
    }
}

@Composable
fun CommunityInfo(station: Station, signed: Boolean, edit: () -> Unit, review: () -> Unit, login: () -> Unit) {
    val backend=FirebaseBackend.get(LocalContext.current) ?: return
    val scope=rememberCoroutineScope()
    var revision by remember(station.id) { mutableStateOf("") }
    var photo by remember(station.id) { mutableStateOf<ByteArray?>(null) }
    var message by remember(station.id) { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    DisposableEffect(station.id) {
        val ref=backend.database.collection("stations").document(station.id)
        val listener=ref.addSnapshotListener { snap,_ ->
            revision=snap?.getString("revision").orEmpty()
        }
        onDispose {listener.remove()}
    }
    LaunchedEffect(revision) {
        photo=null
        if(revision.isNotBlank()) {
            try {
                val board=backend.database.collection("stations").document(station.id)
                    .collection("photos").document("board").get().await()
                if(board.getString("revision")==revision) photo=board.getBlob("photo")?.toBytes()
            } catch(e: CancellationException) {throw e}
            catch(_: Exception) {message="Zdjęcie niedostępne."}
        }
    }
    photo?.let {Board(it)}
    if(!signed) {
        Text("Dodawanie cen i ocen wymaga konta.")
        OutlinedButton(onClick=login) { Text("Zaloguj się") }
        return
    }
    fun vote(kind:String) {
        sending=true
        scope.launch(Dispatchers.Main.immediate) {
            val result=submit(backend,mapOf("action" to "vote","vote" to kind,"id" to station.id,
                "revision" to revision)) { message=if(kind=="error") "Zgłoszono błąd." else "Potwierdzono cenę." }
            if(result.isNotEmpty()) message=result
            sending=false
        }
    }
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
        if(revision.isNotBlank()) ActionPair("Potwierdzam", { vote("confirm") },
            "Zgłoś błąd", { vote("error") }, enabled = !sending, outlined = true)
        if(message.isNotEmpty()) Text(message)
        ActionPair("Zaktualizuj cenę", edit, "Oceń stację", review)
    }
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
    var tab by rememberSaveable {mutableStateOf("price")}
    var limit by rememberSaveable(tab) {mutableIntStateOf(5)}
    Text("Moja aktywność",style=MaterialTheme.typography.titleMedium)
    val all=entries ?: run { LinearProgressIndicator(Modifier.fillMaxWidth());return }
    val sections=mapOf("price" to "Wpisy","review" to "Moje oceny","confirm" to "Potwierdzenia","error" to "Błędy")
    ChoiceGroup {
        for((kind,label) in sections) {
            val count=all.count {it.getString("kind")==kind}
            FilterChip(selected=tab==kind,onClick={tab=kind},label={Text(label+" ("+count+")")})
        }
    }
    val filtered=all.filter {it.getString("kind")==tab}
    if(filtered.isEmpty())Text("Brak wpisów w tej kategorii.")
    filtered.take(limit).forEach { doc ->
        val id=doc.getString("id").orEmpty()
        val station=stations[id]
        OutlinedCard(onClick={open(id)},modifier=Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(doc.timeText(),style=MaterialTheme.typography.labelMedium)
                Text(station?.let {it.name+" • "+it.address} ?: id,style=MaterialTheme.typography.titleSmall)
                if(tab=="review") {
                    Text("Obsługa "+doc.getLong("service")+"  ·  Czystość "+doc.getLong("cleanliness")+"  ·  Kolejki "+doc.getLong("queues"))
                    Text(doc.getString("text").orEmpty())
                } else Text(doc.priceText())
                if(tab=="price" && doc.getString("day")==todayPL().toString()) {
                    TextButton(onClick={edit(id)}) {Text("Edytuj")}
                }
            }
        }
    }
    if(filtered.size>limit)TextButton(onClick={limit+=10}){Text("Pokaż więcej")}
}
