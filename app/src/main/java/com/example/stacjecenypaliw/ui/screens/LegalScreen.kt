package com.example.stacjecenypaliw.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp

private const val PROJECT_URL = "https://github.com/lukaszwarzocha/PUM"

private val terms = listOf(
    "Czym jest Tankoo" to "Tankoo to bezpłatny projekt studencki. Kierowcy podają w nim ceny paliw na stacjach w Polsce.",
    "Ceny są orientacyjne" to "Ceny wpisują użytkownicy, więc mogą być nieaktualne lub błędne. Wiążąca jest cena na stacji.",
    "Dodawanie cen" to "Do dodawania cen potrzebne jest konto. Podawaj tylko prawdziwe ceny. " +
        "Na każdej stacji możesz dodać jeden wpis dziennie i edytować go do północy.",
    "Zdjęcia" to "Dodawaj wyłącznie zdjęcia cennika. Nie fotografuj ludzi ani tablic rejestracyjnych. " +
        "Zdjęcie zobaczą wszyscy użytkownicy.",
    "Trasa i bezpieczeństwo" to "Trasa i czas przejazdu są orientacyjne i nie uwzględniają korków. " +
        "Stosuj się do znaków i nie obsługuj telefonu podczas jazdy.",
    "Usuwanie treści" to "Autor projektu może usunąć fałszywe ceny, niewłaściwe zdjęcia i konta, które łamią te zasady."
)

private val privacy = listOf(
    "Konto" to "Zapisujemy adres e-mail i nazwę użytkownika. Hasło obsługuje Firebase Authentication firmy Google, " +
        "aplikacja go nie przechowuje. E-maila nie pokazujemy innym użytkownikom.",
    "Wpisy" to "Ceny, zdjęcie cennika, data i nazwa użytkownika są publiczne. Pełną historię swoich wpisów widzisz tylko Ty. " +
        "Przed wysłaniem zdjęcie jest zmniejszane i traci dane o miejscu wykonania.",
    "Lokalizacja" to "Pobieramy ją po dotknięciu przycisku lokalizacji, wyszukiwania stacji lub trasy i tylko za Twoją zgodą. " +
        "Odległości liczy telefon. Pozycji nie zapisujemy w bazie.",
    "Trasa" to "Aby wyznaczyć trasę, aplikacja wysyła pozycję telefonu i stacji do serwera OSRM stowarzyszenia FOSSGIS. " +
        "Serwer zapisuje zapytania w swoich logach.",
    "Mapa" to "Podkład mapy pobiera się z OpenFreeMap. Serwer widzi adres IP i oglądany obszar mapy.",
    "Na telefonie" to "Preferowane paliwa, promień wyszukiwania, motyw i ustawienia powiadomień są zapisane tylko na tym urządzeniu.",
    "Usunięcie danych" to "Dane konta przechowujemy do czasu jego usunięcia. Aby usunąć konto lub wpisy, " +
        "napisz do autora przez stronę projektu."
)

/** Regulamin i polityka prywatności. Otwierane przy rejestracji i w ustawieniach. */
@Composable
internal fun LegalScreen(back: () -> Unit) {
    BackHandler(onBack = back)
    val uri = LocalUriHandler.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BackTitle("Regulamin i prywatność", back)
        LegalPart("Regulamin", terms)
        LegalPart("Polityka prywatności", privacy)
        TextButton(onClick = { uri.openUri(PROJECT_URL) }) { Text("Strona projektu i kontakt") }
        Text(
            "Obowiązuje od 24.12.2026", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun LegalPart(title: String, items: List<Pair<String, String>>) {
    Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
    items.forEach { (heading, text) ->
        Column {
            Text(heading, style = MaterialTheme.typography.titleSmall)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
