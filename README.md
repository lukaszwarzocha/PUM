# Stacje i Ceny Paliw

## Opis projektu

Społecznościowa aplikacja mobilna na system Android (Kotlin, Jetpack Compose, Material Design 3, Android 8.0 lub nowszy), w której kierowcy codziennie aktualizują ceny paliw na stacjach w całej Polsce. Mapa pokazuje stacje wraz z cenami paliw (benzyna, diesel, LPG), dzięki czemu łatwo znaleźć najtańszą stację w okolicy. Dodatkowo aplikacja oferuje moduły pomocnicze: statystyki tankowań (spalanie, koszty) oraz przypomnienia o przeglądzie technicznym i ubezpieczeniu.

Projekt jest realizowany indywidualnie na zajęcia „Programowanie urządzeń mobilnych” (Uniwersytet Rzeszowski).

**Grupa docelowa:** kierowcy samochodów osobowych.

**Problem:** kierowca zna cenę paliwa na stacji, na której tankuje, ale nie wie, ile kosztuje na innych stacjach w okolicy lub na trasie. Ceny potrafią różnić się o kilkadziesiąt groszy na litrze, a kierowcy nie mają jednego, wiarygodnego i aktualnego źródła informacji, gdzie w okolicy zatankują najtaniej.

## Wymagania funkcjonalne

1. **Mapa stacji i cen** - mapa stacji z całej Polski z cenami benzyny, diesla i LPG, filtrowanie według ustawienia „Moje paliwo” (jedno lub kilka paliw), lista stacji według ceny i odległości oraz ekran szczegółów stacji.
2. **Dzienna aktualizacja cen** - zalogowany użytkownik może dodać jeden wpis dziennie na każdej stacji, z cenami wszystkich paliw (wymagane), wybierając stację z listy najbliższych lub z wyszukiwarki. Wpis można edytować do końca dnia i opcjonalnie dołączyć zdjęcie cennika. Do dodania wpisu nie jest potrzebna ocena stacji.
3. **Oceny i weryfikacja (opcjonalne)** - użytkownik może dodatkowo ocenić stację (obsługa, czystość, kolejki) z komentarzem, ale nie musi, bo cenę można zgłosić bez korzystania z obsługi stacji. Można też potwierdzić lub zgłosić błędną cenę. Cena jest wyświetlana z datą aktualizacji, liczbą potwierdzeń i liczbą zgłoszeń błędu.
4. **Konto użytkownika** - rejestracja i logowanie, tryb gościa, profil z historią własnych wpisów oraz ustawienia: wybór paliw, motyw jasny, ciemny lub systemowy.
5. **Moduły dla kierowcy** - statystyki tankowań dla wybranych aut oraz przypomnienia o przeglądzie technicznym i ubezpieczeniu z walidacją dat.

## Wymagania niefunkcjonalne

1. **Aktualność i wiarygodność danych** - każda cena jest pokazywana z datą dodania, liczbą potwierdzeń i zgłoszeń błędu. Ograniczenie do jednego wpisu dziennie na użytkownika i stację oraz kontrola zakresu ceny (od 1,00 do 20,00 zł/l, po stronie aplikacji i serwera) ograniczają nadużycia i literówki.
2. **Wydajność i działanie przy słabym internecie** - aplikacja dąży do szybkiego uruchamiania i płynnego działania mapy, a katalog stacji jest wbudowany w aplikację i przechowywany w pamięci podręcznej, więc podstawowe funkcje działają także przy ograniczonej łączności.
3. **Użyteczność i bezpieczeństwo** - interfejs w pełni oparty na Material Design 3 (jasny i ciemny motyw), walidacja formularzy, prośba o uprawnienia dopiero wtedy, gdy są potrzebne, a zapis cen, ocen i potwierdzeń wyłącznie przez funkcję serwerową z regułami Firestore.

## Plan realizacji

Wszystkie cztery etapy są zrealizowane.

1. **Podstawa i konto** - projekt, motyw Material Design 3, nawigacja, logowanie i rejestracja, ustawienia (moje paliwo, motyw).
2. **Mapa i stacje** - Firebase, mapa, lista stacji, filtr paliw, szczegóły stacji, lokalna pamięć podręczna.
3. **Aktualizacja cen** - wpis ceny (jeden dziennie na stację, edycja do północy), najbliższe stacje, zdjęcie cennika, oceny, potwierdzenia i zgłoszenia błędów, historia aktywności w profilu.
4. **Moduły dla kierowcy i wykończenie** - auta, tankowania z potwierdzeniem, statystyki spalania i kosztów, terminy z powiadomieniami, alert niższej ceny, testy jednostkowe i dokumentacja.

## Uruchomienie

Zacznij od [instrukcji uruchomienia](URUCHOMIENIE.md). Znajdziesz tam szybki start na telefonie po Wi-Fi, przygotowanie lokalnego Firebase, zachowanie danych między uruchomieniami i test zapisu ceny.

Do kompilacji użyj JDK 21 i Android SDK 34. W PowerShell uruchom poniższe polecenie w folderze z plikiem `settings.gradle.kts`.

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug lintDebug
```

Na Linuxie i macOS użyj `./gradlew`. Wynik to `app/build/outputs/apk/debug/app-debug.apk`.

| Tryb | Dostępne funkcje |
|---|---|
| Gość | Mapa, lista, wyszukiwanie, filtry, GPS, szczegóły i zmiana motywu. |
| Profil testowy kierowcy | Dodatkowo własne auta, tankowania, wykres i terminy. Dostępny w debug bez Firebase. Nie tworzy konta w chmurze. |
| Konto Firebase | Wszystkie moduły, zgłoszenia i oceny, zdjęcia cenników, weryfikacja wpisów, prywatna historia oraz alerty cenowe. |

Jeżeli aplikacja pamięta tryb gościa, wybierz **Profil → Wróć do ekranu startowego**. Wersja lokalna zawiera dziewięć przykładowych cenników w Rzeszowie. Konfigurację własnego projektu w chmurze opisuje [FIREBASE.md](FIREBASE.md).

## Ceny paliw

Wybierz stację i otwórz **Zaktualizuj cenę**. Podaj cenę benzyny 95 i zwykłego diesla. Wpisz cenę LPG albo zaznacz jego brak. **Benzyna 98** i **Diesel ON+** są opcjonalne. Możesz podać jedną z tych cen, obie lub żadną. Puste pole oznacza brak aktualnej ceny. W ustawieniach mapy możesz wybrać Diesel i Diesel ON+ niezależnie.

## Statystyki i terminy

1. Wybierz **Statystyki → Dodaj auto**. Po zapisaniu lub zmianie auta jego paliwa stają się filtrami mapy. Pojemność baku i zbiornika LPG jest opcjonalna. Służy do sprawdzania wpisów.
2. Przy tankowaniu wpisz kwotę, cenę litra i przebieg. Przy koncie Firebase możesz użyć ostatniej ceny zgłoszonej dzisiaj dla danego paliwa. Litry wynikają z podzielenia kwoty przez cenę. Zatankowanie ponad pojemność i nietypowy przyrost licznika wymagają potwierdzenia, gdy podano pojemność. Cofnięcie licznika jest niedozwolone.
3. Pierwsze pełne tankowanie wyznacza początek pomiaru. Następne pełne tankowanie zamyka cykl. Aplikacja sumuje litry oraz koszty po drodze, łącznie z końcowym tankowaniem. PB95 i PB98 korzystają ze wspólnego baku benzyny. ON i ON+ korzystają ze wspólnego baku diesla. LPG ma osobny zbiornik.
4. Średnia z maksymalnie pięciu zamkniętych cykli to 100 × suma litrów / suma kilometrów. Zmiana porównuje dwa ostatnie cykle. Wykres pokazuje do sześciu cykli. Koszt 100 km uwzględnia wszystkie zamknięte cykle danego zbiornika. Wydatki miesięczne obejmują każde tankowanie wybranego auta w danym miesiącu.
5. W **Terminach** wybierz przegląd, OC lub inny rodzaj. Przypomnienie może wypaść od dziś do dnia końca ważności włącznie. Daty są liczone według czasu polskiego. Możesz edytować i usuwać terminy.

Dane auta, tankowań i terminów są zapisywane lokalnie przez DataStore, oddzielnie dla każdego użytkownika. Nie synchronizują się między urządzeniami. Odinstalowanie aplikacji usuwa te dane.

### Powiadomienia

Zezwól na powiadomienia systemowe. Android JobScheduler sprawdza terminy okresowo, a aplikacja również przy otwieraniu profilu i po zapisaniu danych. System może opóźnić sprawdzenie. Zapis terminu działa także po odmowie uprawnienia. Wylogowanie zatrzymuje przypomnienia danego użytkownika.

Na koncie Firebase w ustawieniach można włączyć przypomnienie o zgłoszeniu ceny po 17.00. Alert niższej ceny działa podczas korzystania z aplikacji po określeniu pozycji GPS na mapie. Porównuje najniższą znaną cenę wybranego paliwa w promieniu 5 km z kolejnymi aktualizacjami. Nie wymaga dostępu do lokalizacji w tle.

## Mapa

Bez klucza Google aplikacja korzysta z OpenStreetMap. Gdy brakuje kafli, wyświetla lokalny plan Rzeszowa lub uproszczoną mapę Polski z głównymi drogami, rzekami i nazwami miejscowości. Do pobrania nowych szczegółowych map ulic potrzebny jest internet. Przy dużym zbliżeniu na obszar bez głównych dróg należy oddalić mapę lub wybrać „Odśwież”. Wyszukiwanie stacji działa również offline. Pozycja GPS jest opcjonalna. Odległość jest liczona w linii prostej.

### Opcjonalne Google Maps


1. W Google Cloud wybierz projekt, włącz rozliczenia i Maps SDK for Android. Utwórz klucz ograniczony do tego SDK oraz aplikacji Android com.example.stacjecenypaliw z odciskiem SHA-1 z polecenia .\gradlew.bat signingReport.
2. Dopisz w lokalnym pliku local.properties w folderze projektu linię MAPS_API_KEY=TWÓJ_KLUCZ bez cudzysłowów. Zachowaj linię sdk.dir. Nie publikuj tego pliku. Zsynchronizuj Gradle i zbuduj ponownie.
3. Pusty lub pominięty klucz wybiera podkład OpenStreetMap. Dla Google Maps użyj urządzenia z usługami Google Play. Przy błędnym kluczu sprawdź w Logcat komunikat o autoryzacji lub usuń klucz i przebuduj.
https://developers.google.com/maps/documentation/android-sdk/config


## Dane i licencja

Android i funkcja serwerowa czytają jeden katalog `functions/catalog/stations.tsv`. Gradle dołącza ten katalog do zasobów APK. Plan `rzeszow.webp` powstał z danych OSM z [wyciągu Geofabrik](https://download.geofabrik.de/europe/poland/podkarpackie.html) z 16.12.2026.

Dane stacji i podkład mapy © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright).
Katalog [stations.tsv](functions/catalog/stations.tsv) jest udostępniony na licencji
[ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/). Źródłem jest publiczny
[Overpass API](https://overpass-api.de/) z 13.12.2026 r. Wybrano obiekty `amenity=fuel` w Polsce,
pomijając m.in. obiekty oznaczone jako prywatne, wyłączone z użytku lub w budowie.
Katalog zawiera 8 681 punktów. Może zawierać nieaktualne lub niepełne dane.

Pola TSV w kolejności to identyfikator OSM z prefiksem n/w/r, szerokość, długość, nazwa,
miejscowość, ulica z numerem, znacznik przybliżenia i paliwa oznaczone jako niedostępne.
Opis „Okolice miejscowości” oznacza lokalizację przybliżoną. Gdy w źródle brakowało adresu, w pierwszej kolejności użyto miejscowości z pobliskiego obiektu z adresem do ok. 8 km. Dla ostatnich 810 braków użyto najbliższej miejscowości z GeoNames. Nie zmieniono współrzędnych stacji ani ich identyfikatorów.

W pliku `polska.bin` znajdują się uproszczone geometrie dróg i rzek © OpenStreetMap contributors z [wyciągu Polski Geofabrik](https://download.geofabrik.de/europe/poland.html) z 17.12.2026, udostępnione na [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/). Do podpisów i uzupełnienia katalogu stacji wykorzystano [GeoNames](https://www.geonames.org/), [zbiór PL](https://download.geonames.org/export/dump/PL.zip) z 18.12.2026, [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Wybrano miejscowości, przeliczono ich położenie na Web Mercator i ustalono widoczność etykiet według liczby mieszkańców.

Dane demonstracyjne z [example.json](app/src/main/assets/example.json) są fikcyjne.
