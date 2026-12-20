package com.example.stacjecenypaliw.ui.screens

import android.app.NotificationManager
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.stacjecenypaliw.data.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private val kinds = listOf("Przegląd techniczny", "Ubezpieczenie OC", "Inne")
private val offsets = listOf("Tydzień przed", "3 dni przed", "Własna data")

@Composable
internal fun NotificationStatus() {
    val context = LocalContext.current
    var blocked by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        blocked = !context.getSystemService(NotificationManager::class.java).areNotificationsEnabled() ||
            (android.os.Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED)
        onPauseOrDispose { }
    }
    if (blocked) {
        TextButton(onClick = {
            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
        }) { Text("Powiadomienia wyłączone • Otwórz ustawienia") }
    }
}

@Composable
fun DeadlinesScreen(items: List<Deadline>, edit: (String) -> Unit, remove: (Deadline) -> Unit) {
    var deleting by remember { mutableStateOf<Deadline?>(null) }
    var day by remember { mutableLongStateOf(todayPL().toEpochDay()) }
    LifecycleResumeEffect(Unit) {
        day = todayPL().toEpochDay()
        onPauseOrDispose { }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Terminy", style = MaterialTheme.typography.headlineSmall)
        Text("Przypomnienia o przeglądzie technicznym i ubezpieczeniu.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (items.isNotEmpty()) NotificationStatus()
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (items.isEmpty()) item {
                Panel(highlight = true) {
                    Text("Brak terminów", style = MaterialTheme.typography.titleMedium)
                    Text("Dodaj datę ważności i wybierz, kiedy chcesz dostać przypomnienie.")
                }
            }
            items(items, key = { it.id }) { item ->
                val left = item.end - day
                val colors = MaterialTheme.colorScheme
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(item.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Surface(shape = RoundedCornerShape(10.dp), color = when {
                            left <= 7 -> colors.errorContainer
                            left <= 45 -> colors.tertiaryContainer
                            else -> colors.primaryContainer
                        }) {
                            Text(when {
                                left < 0 -> "po terminie"
                                left == 0L -> "dzisiaj"
                                left == 1L -> "jutro"
                                else -> "za $left dni"
                            }, Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Text("Koniec ważności  ${item.end.asDate()}", style = MaterialTheme.typography.bodyMedium)
                    Text("Przypomnienie  ${item.remind.asDate()}", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { edit(item.id) }) { Text("Edytuj") }
                        TextButton(onClick = { deleting = item }) { Text("Usuń", color = colors.error) }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { edit("new") }, modifier = Modifier.align(Alignment.End),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Icon(Icons.Default.Add, null)
            Spacer(Modifier.width(10.dp))
            Text("Dodaj przypomnienie")
        }
    }
    deleting?.let { item ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Usunąć przypomnienie?") },
            text = { Text("${item.title} • ${item.end.asDate()}") },
            confirmButton = { TextButton(onClick = { remove(item); deleting = null }) { Text("Tak, usuń") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Anuluj") } })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(label: String, text: String, change: (String) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    OutlinedTextField(text, { change(it.take(10)) }, Modifier.fillMaxWidth(), label = { Text(label) },
        placeholder = { Text("dd.mm.rrrr") }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        trailingIcon = {
            IconButton(onClick = { picking = true }) { Icon(Icons.Default.DateRange, "Kalendarz • $label") }
        })
    if (picking) {
        val start = parseDay(text)?.let(LocalDate::ofEpochDay) ?: todayPL()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = start.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        change(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay().asDate())
                    }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Anuluj") } }
        ) { DatePicker(state = state) }
    }
}

@Composable
fun DeadlineForm(old: Deadline?, back: () -> Unit, save: (Deadline) -> Unit) {
    var kind by rememberSaveable { mutableIntStateOf(if (old == null) 0 else kinds.indexOf(old.title).let { if (it < 0) 2 else it }) }
    var other by rememberSaveable { mutableStateOf(if (kind == 2) old?.title.orEmpty() else "") }
    var end by rememberSaveable { mutableStateOf(old?.end?.asDate().orEmpty()) }
    var custom by rememberSaveable { mutableStateOf(old?.remind?.asDate().orEmpty()) }
    var option by rememberSaveable { mutableIntStateOf(when {
        old == null || old.end - old.remind == 7L -> 0
        old.end - old.remind == 3L -> 1
        else -> 2
    }) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val expiry = parseDay(end)
    val remind = when (option) {
        0 -> expiry?.minus(7)
        1 -> expiry?.minus(3)
        else -> parseDay(custom)
    }
    fun submit() {
        val title = if (kind == 2) other.trim().ifBlank { "Inne" } else kinds[kind]
        val now = todayPL().toEpochDay()
        if (!validDates(expiry, remind, now)) {
            error = when {
                expiry == null || remind == null -> "Wpisz poprawne daty w formacie dd.mm.rrrr."
                remind > expiry -> "Przypomnienie nie może wypadać po końcu ważności."
                else -> "Wybierz przypomnienie na dziś lub później."
            }
            return
        }
        val item = Deadline(title, checkNotNull(expiry), checkNotNull(remind))
        save(if (old == null) item else item.copy(id = old.id, sent = old.sent && old.remind == remind))
    }
    DriverForm(if (old == null) "Nowe przypomnienie" else "Edytuj termin", "Zapisz termin", back, ::submit, error) {
        Text("Rodzaj", style = MaterialTheme.typography.titleMedium)
        kinds.forEachIndexed { index, value ->
            Row(Modifier.fillMaxWidth().clickable { kind = index }.heightIn(min = 46.dp),
                verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = kind == index, onClick = null, modifier = Modifier.padding(end = 12.dp))
                Text(value)
            }
        }
        if (kind == 2) Field("Nazwa (opcjonalna)", other) { other = it }
        DateField("Koniec ważności", end) { end = it }
        Text("Kiedy przypomnieć?", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            offsets.forEachIndexed { index, title ->
                FilterChip(option == index, { option = index }, { Text(title) })
            }
        }
        if (option == 2) DateField("Data przypomnienia", custom) { custom = it }
        else remind?.let { Text("Przypomnienie  ${it.asDate()}") }
    }
}
