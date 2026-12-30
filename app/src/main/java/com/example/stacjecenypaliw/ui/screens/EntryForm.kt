package com.example.stacjecenypaliw.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.stacjecenypaliw.data.*
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.functions.FirebaseFunctionsException
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await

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

private val requiredFuels = Fuel.entries.filter { !it.optionalPrice }

/** Stan formularza. ViewModel zachowuje wpisane ceny i zdjęcie po obrocie ekranu. */
class EntryDraft : ViewModel() {
    var loaded by mutableStateOf(false)
    var prior by mutableStateOf<DocumentSnapshot?>(null)
    val prices = mutableStateMapOf<Fuel, String>()
    var missing by mutableStateOf(emptySet<Fuel>())
    var photo by mutableStateOf<ByteArray?>(null)
    var prefilled by mutableStateOf(false)
}

@Composable
fun EntryForm(station: Station, user: String, back: () -> Unit, done: () -> Unit) {
    val context=LocalContext.current
    val backend=FirebaseBackend.get(context) ?: return
    val scope=rememberCoroutineScope()
    val draft: EntryDraft=viewModel()
    val prices=draft.prices
    val day=rememberSaveable(station.id) { todayPL().toString() }
    val key="p_"+station.id+"_"+day
    val doc=backend.database.collection("profiles").document(user).collection("activity").document(key)
    var loading by remember { mutableStateOf(!draft.loaded) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(key,attempt) {
        if(draft.loaded) return@LaunchedEffect
        loading=true
        error=""
        try {
            val old=withTimeout(8_000) { doc.get().await() }
            if(old.exists()) {
                draft.prior=old
                val raw=old.get("prices") as? Map<*,*>
                for(f in Fuel.entries) prices[f]=(raw?.get(f.name) as? Number)?.toInt()?.priceLabel().orEmpty()
                draft.missing=requiredFuels.filter { it.name in (old.get("unavailable") as? List<*>).orEmpty() }.toSet()
                if(old.getBoolean("hasPhoto")==true) {
                    val saved=withTimeout(8_000) {
                        checkNotNull(doc.collection("files").document("board").get().await().getBlob("photo")?.toBytes())
                    }
                    // Nowe zdjęcie z aparatu mogło wrócić wcześniej niż zapisane z bazy.
                    if(draft.photo==null) draft.photo=saved
                }
            } else {
                draft.missing=requiredFuels.filter { it in station.unavailable }.toSet()
                // Nowy wpis zaczyna od ostatnich znanych cen stacji, więc wystarczy poprawić te, które się zmieniły.
                station.report?.let { report ->
                    for((fuel,grosze) in report.grosze) prices[fuel]=grosze.priceLabel()
                    draft.prefilled=report.grosze.isNotEmpty()
                }
            }
            draft.loaded=true
        } catch(_: TimeoutCancellationException) {
            error="Odczyt trwa zbyt długo. Sprawdź połączenie z bazą."
        } catch(e: CancellationException) { throw e }
        catch(_: Exception) { error="Nie udało się odczytać Twojego wpisu." }
        finally { loading=false }
    }
    fun pick(load: () -> Bitmap) {
        busy=true
        scope.launch {
            try { draft.photo=withContext(Dispatchers.IO) { jpeg(load()) }; error="" }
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
        if(busy || !draft.loaded) return
        if(todayPL().toString()!=day) {error="Zmienił się dzień. Wróć i otwórz nowy formularz.";return}
        val values=mutableMapOf<String,Int>()
        for(f in Fuel.entries) {
            val text=prices[f].orEmpty()
            if(f in draft.missing||(f.optionalPrice && text.isBlank()))continue
            if(text.isBlank()) { error="Uzupełnij wszystkie wymagane pola cen.";return }
            val value=parseGrosze(text)
            if(value==null) { error="Sprawdź pole "+f.label+". Wpisz np. 6,38.";return }
            if(!isPlausiblePrice(value)) { error=f.label+": cena musi mieścić się między 1,00 a 20,00 zł/l.";return }
            values[f.name]=value
        }
        if(values.isEmpty()) { error="Podaj cenę co najmniej jednego paliwa.";return }
        val payload=mutableMapOf<String,Any>("id" to station.id,"action" to "price","prices" to values,
            "unavailable" to draft.missing.map { it.name },"day" to day,"revision" to draft.prior?.getString("revision").orEmpty())
        draft.photo?.let {payload["photo"]=Base64.encodeToString(it,Base64.NO_WRAP)}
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
        BackTitle(if(draft.prior!=null) "Edytuj dzisiejszy wpis" else "Dodaj cenę",back)
        Text(station.name,style=MaterialTheme.typography.titleLarge)
        Text(station.address)
        if(loading) { LinearProgressIndicator(Modifier.fillMaxWidth());return@Column }
        if(!draft.loaded) { Text(error);Button(onClick={attempt++}) {Text("Ponów")};return@Column }
        Surface(color=MaterialTheme.colorScheme.primaryContainer,shape=RoundedCornerShape(16.dp)) {
            Text((draft.prior?.let {"Twój wpis z "+it.timeText()+". "} ?: "")+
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
        draft.photo?.let {
            Board(it)
            TextButton(enabled=!busy,onClick={draft.photo=null}) {Text("Usuń zdjęcie")}
        }
        Text("Ceny paliw",style=MaterialTheme.typography.titleMedium)
        if(draft.prefilled && draft.prior==null) Text("Wpisano ostatnie znane ceny tej stacji. Popraw te, które się zmieniły, i zapisz.")
        @Composable
        fun priceField(fuel: Fuel, modifier: Modifier) {
            OutlinedTextField(
                value = prices[fuel].orEmpty(),
                onValueChange = { prices[fuel] = it.take(5) },
                modifier = modifier,
                enabled = !busy && fuel !in draft.missing,
                singleLine = true,
                label = { Text(if (fuel.optionalPrice) fuel.label else "${fuel.label} *") },
                supportingText = if (fuel.optionalPrice) { { Text("Opcjonalnie") } } else null,
                suffix = { Text("zł/l") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
        }
        for (fuel in requiredFuels) {
            val absent = fuel in draft.missing
            Column {
                priceField(fuel, Modifier.fillMaxWidth())
                Row(
                    Modifier.fillMaxWidth().toggleable(absent, enabled = !busy, role = Role.Checkbox) { checked ->
                        draft.missing = if (checked) draft.missing + fuel else draft.missing - fuel
                    }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(absent, onCheckedChange = null, enabled = !busy)
                    Text("Brak na tej stacji", Modifier.padding(start = 8.dp))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            priceField(Fuel.PB98, Modifier.weight(1f))
            priceField(Fuel.ON_PLUS, Modifier.weight(1f))
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
        Button(enabled=!busy,onClick={save()},modifier=Modifier.fillMaxWidth()) {
            Text(when {busy->"Zapisywanie…";draft.prior!=null->"Zapisz zmiany";else->"Dodaj cenę"})
        }
        OutlinedButton(onClick=back,enabled=!busy,modifier=Modifier.fillMaxWidth()) {Text("Anuluj")}
    }
}
