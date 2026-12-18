package com.example.stacjecenypaliw.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.stacjecenypaliw.data.*

@Composable
internal fun DriverForm(
    title: String, action: String, back: () -> Unit, save: () -> Unit, error: String?,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BackTitle(title, back)
        content()
        if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = save, modifier = Modifier.weight(1.35f)) { Text(action) }
            OutlinedButton(onClick = back, modifier = Modifier.weight(1f)) { Text("Anuluj") }
        }
    }
}

@Composable
internal fun Field(
    label: String, text: String, modifier: Modifier = Modifier,
    type: KeyboardType = KeyboardType.Text, change: (String) -> Unit
) {
    OutlinedTextField(text, { change(it.take(40)) }, modifier.fillMaxWidth(),
        label = { Text(label) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = type))
}

@Composable
private fun FuelChoices(options: List<Fuel>, selected: List<Fuel>, click: (Fuel) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { fuel ->
            FilterChip(fuel in selected, { click(fuel) }, { Text(fuel.label) })
        }
    }
}

@Composable
fun CarForm(back: () -> Unit, save: (Car) -> Unit) {
    var brand by rememberSaveable { mutableStateOf("") }
    var model by rememberSaveable { mutableStateOf("") }
    var year by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var tank by rememberSaveable { mutableStateOf("") }
    var gas by rememberSaveable { mutableStateOf("") }
    var fuels by rememberSaveable { mutableStateOf(listOf(Fuel.PB95)) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val petrol = fuels.any { it != Fuel.LPG }
    val lpg = Fuel.LPG in fuels

    fun capacity(value: String) = value.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.1..2000.0 }
    fun submit() {
        val number = year.toIntOrNull()
        error = when {
            brand.isBlank() || model.isBlank() -> "Podaj markę i model."
            number == null || number !in 1886..(todayPL().year + 1) -> "Sprawdź rok produkcji."
            fuels.isEmpty() -> "Wybierz przynajmniej jedno paliwo."
            petrol && tank.isNotBlank() && capacity(tank) == null -> "Sprawdź pojemność baku."
            lpg && gas.isNotBlank() && capacity(gas) == null -> "Sprawdź pojemność zbiornika LPG."
            else -> {
                save(Car(brand.trim(), model.trim(), number, name.trim(),
                    capacity(tank).takeIf { petrol }, capacity(gas).takeIf { lpg }, fuels))
                null
            }
        }
    }
    DriverForm("Dodaj auto", "Zapisz auto", back, ::submit, error) {
        Text("Statystyki liczymy osobno dla każdego auta.", style = MaterialTheme.typography.bodyMedium)
        Field("Marka", brand) { brand = it }
        Field("Model", model) { model = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Rok produkcji", year, Modifier.weight(1f), KeyboardType.Number) { year = it.take(4) }
            Field("Nazwa (opcjonalna)", name, Modifier.weight(1.3f)) { name = it }
        }
        Text("Paliwa w aucie", style = MaterialTheme.typography.titleMedium)
        FuelChoices(Fuel.entries, fuels) { fuels = if (it in fuels) fuels - it else fuels + it }
        Text("Wybór ustawi filtry na mapie.", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (petrol) Field("Bak (l)", tank, Modifier.weight(1f), KeyboardType.Decimal) { tank = it }
            if (lpg) Field("Zbiornik LPG (l)", gas, Modifier.weight(1f), KeyboardType.Decimal) { gas = it }
        }
        Text("Pojemność jest opcjonalna. Pomaga wykrywać pomyłki przy tankowaniu.",
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun FillForm(car: Car, data: Garage, user: String?, back: () -> Unit, save: (Fill) -> Unit) {
    val last = data.fills.lastOrNull { it.car == car.id }
    var fuel by rememberSaveable { mutableStateOf(last?.fuel ?: car.fuels.first()) }
    var amount by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    var km by rememberSaveable { mutableStateOf("") }
    var full by rememberSaveable { mutableStateOf(true) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<String?>(null) }
    val paid = parseGrosze(amount, amount = true)
    val unit = parseGrosze(price)
    val odometer = km.replace(" ", "").toIntOrNull()?.takeIf { it in 0..9999999 }
    val record = if (paid != null && unit != null && odometer != null)
        Fill(car.id, fuel, paid, unit, odometer, full) else null
    val history = remember(data.fills, fuel) { data.fills.forTank(car, fuel) }
    val today = todayPL().toString()
    val suggested = user?.let { activityRecords(it) }?.firstNotNullOfOrNull {
        if (it.getString("day") == today) it.getLong("prices." + fuel.name)?.toInt() else null
    }
    fun submit() {
        error = when {
            record == null -> "Podaj dodatnią kwotę, cenę za litr i stan licznika w km."
            last != null && record.km < last.km -> "Licznik nie może być niższy niż ${last.km} km."
            history.lastOrNull()?.km == record.km -> "Dla tego zbiornika podaj wyższy przebieg."
            else -> null
        }
        if (error != null || record == null) return
        confirm = record.warning(car, last)
        if (confirm == null) save(record)
    }
    DriverForm("Dodaj tankowanie", "Zapisz tankowanie", back, ::submit, error) {
        Text("${car.brand} • ${car.label}", style = MaterialTheme.typography.titleMedium)
        if (car.fuels.size > 1) FuelChoices(car.fuels, listOf(fuel)) {
            if (fuel != it) price = ""
            fuel = it
        } else Text(fuel.label)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Kwota (zł)", amount, Modifier.weight(1f), KeyboardType.Decimal) { amount = it }
            Field("Cena (zł/l)", price, Modifier.weight(1f), KeyboardType.Decimal) { price = it }
        }
        if (suggested != null) TextButton(onClick = { price = suggested.priceLabel() }) {
            Text("Użyj ceny z dzisiejszego wpisu (${suggested.priceLabel()} zł/l)")
        }
        Panel {
            Text(if (paid != null && unit != null) "Wyliczono ${(paid.toDouble()/unit).decimal()} l"
                else "Litry wyliczymy z kwoty i ceny.")
        }
        Field("Stan licznika (km)", km, type = KeyboardType.Number) { km = it.take(10) }
        SwitchRow("Zatankowano do pełna", "Pełny bak zamyka cykl pomiaru.", full, { full = it })
        val preview = if (record != null && full && history.any { it.full } && record.km > history.last().km)
            periods(history + record).lastOrNull() else null
        Panel(highlight = true) {
            Text("Podgląd wyniku", style = MaterialTheme.typography.titleSmall)
            Text(when {
                !full -> "Litry doliczymy przy kolejnym pełnym tankowaniu."
                preview != null -> "${preview.km} km od pełnego baku • ${preview.consumption.decimal()} l/100 km • ${preview.costPerKm.money()}/km"
                history.none { it.full } -> "Pierwsze pełne tankowanie rozpoczyna pomiar."
                else -> "Uzupełnij dane, żeby zobaczyć spalanie."
            })
        }
    }
    confirm?.let { message ->
        AlertDialog(onDismissRequest = { confirm = null }, title = { Text("Sprawdź tankowanie") },
            text = { Text(message) }, dismissButton = { TextButton(onClick = { confirm = null }) { Text("Popraw") } },
            confirmButton = { TextButton(onClick = { confirm = null; record?.let(save) }) { Text("Tak, zapisz") } })
    }
}
