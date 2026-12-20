# Stacje i Ceny Paliw

Aplikacja dla kierowców na Androida 8.0 lub nowszego. Pozwala wyszukać stację po nazwie, adresie lub mieście, porównać ceny i otworzyć trasę w nawigacji. Interfejs powstał w Kotlinie z użyciem Jetpack Compose i Material Design 3.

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
