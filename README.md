# Tankoo

## Opis projektu

Społecznościowa aplikacja mobilna na system Android (Kotlin, Jetpack Compose, Material Design 3, Android 8.0 lub nowszy), w której kierowcy codziennie aktualizują ceny paliw na stacjach w całej Polsce. Mapa pokazuje stacje wraz z cenami paliw (benzyna, diesel, LPG), dzięki czemu łatwo znaleźć najtańszą stację w okolicy.

Projekt jest realizowany indywidualnie na zajęcia „Programowanie urządzeń mobilnych” (Uniwersytet Rzeszowski).

**Grupa docelowa:** kierowcy samochodów osobowych.

**Problem:** kierowca zna cenę paliwa na stacji, na której tankuje, ale nie wie, ile kosztuje na innych stacjach w okolicy lub na trasie. Ceny potrafią różnić się o kilkadziesiąt groszy na litrze, a kierowcy nie mają jednego, wiarygodnego i aktualnego źródła informacji, gdzie w okolicy zatankują najtaniej.

## Wymagania funkcjonalne

1. **Mapa stacji i cen** - mapa stacji z całej Polski z cenami benzyny, diesla i LPG, filtrowanie według ustawienia „Preferowane paliwa” (jedno lub kilka paliw), lista stacji według ceny i odległości oraz ekran szczegółów stacji. Do wybranej stacji można wyznaczyć trasę samochodem z bieżącej pozycji, a także porównać pięć najtańszych stacji w okolicy.
2. **Dzienna aktualizacja cen** - zalogowany użytkownik może dodać jeden wpis dziennie na każdej stacji, z cenami benzyny 95, diesla i LPG (przy każdym z nich można zaznaczyć „Brak na tej stacji”), wybierając stację z listy najbliższych lub z wyszukiwarki. Wpis można edytować do końca dnia. Cena litra musi mieścić się w zakresie od 1,00 do 20,00 zł. Na górze formularza można dodać zdjęcie cennika z aparatu lub galerii. Formularz zaczyna od ostatnich znanych cen stacji, więc wystarczy poprawić te, które się zmieniły. Zdjęcie jest widoczne na ekranie stacji.
3. **Konto użytkownika** - rejestracja i logowanie, tryb gościa, profil z historią własnych wpisów, regulamin i polityka prywatności oraz ustawienia: wybór paliw, motyw jasny, ciemny lub systemowy.
4. **Powiadomienia (opcjonalne)** - alert o niższej cenie w pobliżu oraz przypomnienie o dodaniu ceny po 17.00.

## Wymagania niefunkcjonalne

1. **Aktualność i wiarygodność danych** - każda cena jest pokazywana z datą dodania i autorem. Ograniczenie do jednego wpisu dziennie na użytkownika i stację oraz kontrola zakresu ceny (od 1,00 do 20,00 zł/l, po stronie aplikacji i serwera) ograniczają nadużycia i literówki.
2. **Wydajność i działanie przy słabym internecie** - aplikacja dąży do szybkiego uruchamiania i płynnego działania mapy, katalog stacji jest wbudowany w aplikację, a ostatnio pobrane ceny zostają w pamięci podręcznej, więc podstawowe funkcje działają także przy ograniczonej łączności.
3. **Użyteczność i bezpieczeństwo** - interfejs w pełni oparty na Material Design 3 (jasny i ciemny motyw), walidacja formularzy, prośba o uprawnienia dopiero wtedy, gdy są potrzebne, a zapis cen i zdjęć wyłącznie przez funkcję serwerową z regułami Firestore.

## Plan realizacji

Wszystkie cztery etapy są zrealizowane.

1. **Podstawa i konto** - projekt, motyw Material Design 3, nawigacja, logowanie i rejestracja, ustawienia (preferowane paliwa, motyw).
2. **Mapa i stacje** - Firebase, mapa, lista stacji, filtr paliw, szczegóły stacji, lokalna pamięć podręczna, trasa do stacji.
3. **Aktualizacja cen** - wpis ceny (jeden dziennie na stację, edycja do północy), najbliższe stacje, zdjęcie cennika, formularz uzupełniony ostatnimi cenami, historia własnych wpisów w profilu.
4. **Powiadomienia i wykończenie** - alert niższej ceny, przypomnienie o dodaniu ceny, testy jednostkowe i dokumentacja.

## Uruchomienie

Zacznij od [instrukcji uruchomienia](URUCHOMIENIE.md). Znajdziesz tam szybki start na telefonie po Wi-Fi, przygotowanie lokalnego Firebase, zachowanie danych między uruchomieniami i test zapisu ceny.

Do kompilacji użyj JDK 21 i Android SDK 34. W PowerShell uruchom poniższe polecenie w folderze z plikiem `settings.gradle.kts`.

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug lintDebug
```

Na Linuxie i macOS użyj `./gradlew`. Wynik to `app/build/outputs/apk/debug/app-debug.apk`.

| Tryb | Dostępne funkcje |
|---|---|
| Gość | Mapa, lista, wyszukiwanie, filtry, GPS, najtańsze stacje w okolicy, trasa, szczegóły i ustawienia. |
| Konto Firebase | Wszystkie moduły, dodawanie cen i zdjęć cenników, prywatna historia wpisów oraz alerty cenowe. |

Jeżeli aplikacja pamięta tryb gościa, wybierz **Profil → Zaloguj się**. Wersja lokalna zawiera dziewięć przykładowych cenników w Rzeszowie, Krakowie i Warszawie. Konfigurację własnego projektu w chmurze opisuje [FIREBASE.md](FIREBASE.md).

## Struktura projektu

| Folder lub plik | Zawartość |
|---|---|
| `app/src/main/java/.../data` | Modele, katalog stacji, Firebase, lokalizacja, trasa, ustawienia i powiadomienia. |
| `app/src/main/java/.../ui` | Nawigacja, ekrany (`screens`), mapa (`map`) i motyw (`theme`). |
| `app/src/main/java/.../util` | Walidacja formularzy konta. |
| `app/src/test` | Testy jednostkowe aplikacji. |
| `functions` | Funkcja serwerowa zapisująca ceny, jej testy i katalog stacji. |
| `tools` | Skrypt z przykładowymi danymi dla emulatora Firebase. |
| `firestore.rules`, `firebase.json` | Reguły bazy i konfiguracja emulatorów. |

## Ceny paliw

Wybierz stację i otwórz **Zaktualizuj cenę**. Podaj ceny benzyny 95, zwykłego diesla i LPG. Jeśli stacja nie ma któregoś z nich, zaznacz pod polem **Brak na tej stacji**. Co najmniej jedna cena jest wymagana. Formularz jest wstępnie wypełniony ostatnimi cenami stacji, a opcjonalne zdjęcie cennika dodajesz z aparatu lub galerii. **Benzyna 98** i **Diesel ON+** są opcjonalne. Możesz podać jedną z tych cen, obie lub żadną. Puste pole oznacza brak aktualnej ceny. W ustawieniach mapy możesz wybrać Diesel i Diesel ON+ niezależnie.

## Ustawienia i powiadomienia

**Preferowane paliwa** wybierasz w ustawieniach. Mapa, lista i filtry pokazują ceny tylko tych paliw, chyba że włączysz „Pokaż wszystkie paliwa”. Wybór jest zapisywany na urządzeniu.

Powiadomienia są opcjonalne i działają po zezwoleniu na nie w systemie. Android JobScheduler sprawdza przypomnienie okresowo, a aplikacja również przy otwieraniu i po zapisaniu danych. System może opóźnić sprawdzenie. Wylogowanie zatrzymuje przypomnienia danego użytkownika.

Na koncie Firebase w ustawieniach można włączyć przypomnienie o zgłoszeniu ceny po 17.00. Alert niższej ceny działa podczas korzystania z aplikacji po określeniu pozycji GPS na mapie. Porównuje najniższą znaną cenę wybranego paliwa w promieniu 5 km z kolejnymi aktualizacjami. Nie wymaga dostępu do lokalizacji w tle.

## Mapa

Mapa korzysta z biblioteki [MapLibre](https://maplibre.org/) i wektorowego podkładu [OpenFreeMap](https://openfreemap.org/) (dane OpenStreetMap, schemat OpenMapTiles), bez klucza API. Styl mapy zmienia się razem z motywem aplikacji (jasny i ciemny). Ceny paliw wybranego typu są wyświetlane jako znaczniki na stacjach. Do pobrania map potrzebny jest internet. Wyszukiwanie stacji działa również offline. Pozycja GPS jest opcjonalna. Odległość na liście jest liczona w linii prostej.

Przycisk **Najtańsze w okolicy** na mapie otwiera listę pięciu najtańszych stacji dla wybranego paliwa w promieniu 10, 20, 50 lub 100 km od bieżącej pozycji. Każda pozycja pokazuje cenę, odległość, datę i autora wpisu. Dotknięcie stacji zaznacza ją na mapie. Ceny starsze niż 14 dni są oznaczone i trafiają na koniec listy.

**Wyznacz trasę** na karcie lub ekranie stacji rysuje na mapie drogę samochodem od bieżącej pozycji i podaje długość oraz orientacyjny czas przejazdu, bez korków. Przycisk **Nawiguj** otwiera stację w zewnętrznej aplikacji nawigacyjnej. Trasę liczy publiczny serwer [OSRM stowarzyszenia FOSSGIS](https://routing.openstreetmap.de/about.html), bez klucza API. Aplikacja wysyła do niego pozycję telefonu i stacji tylko po dotknięciu przycisku. Serwer dopuszcza najwyżej jedno zapytanie na sekundę i nie jest przeznaczony do intensywnego użycia, więc publiczne wydanie wymagałoby własnego serwera.

## Dane i licencja

Android i funkcja serwerowa czytają jeden katalog `functions/catalog/stations.tsv`. Gradle dołącza ten katalog do zasobów APK.

Dane stacji © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright). Podkład mapy © [OpenFreeMap](https://openfreemap.org/), © [OpenMapTiles](https://openmaptiles.org/), dane © OpenStreetMap contributors.
Katalog [stations.tsv](functions/catalog/stations.tsv) jest udostępniony na licencji
[ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/). Źródłem jest publiczny
[Overpass API](https://overpass-api.de/) z 13.12.2026 r. Wybrano obiekty `amenity=fuel` w Polsce,
pomijając m.in. obiekty oznaczone jako prywatne, wyłączone z użytku lub w budowie.
Katalog zawiera 8 681 punktów. Może zawierać nieaktualne lub niepełne dane.

Pola TSV w kolejności to identyfikator OSM z prefiksem n/w/r, szerokość, długość, nazwa,
miejscowość, ulica z numerem, znacznik przybliżenia i paliwa oznaczone jako niedostępne.
Opis „Okolice miejscowości” oznacza lokalizację przybliżoną. Gdy w źródle brakowało adresu, w pierwszej kolejności użyto miejscowości z pobliskiego obiektu z adresem do ok. 8 km. Dla ostatnich 810 braków użyto najbliższej miejscowości z GeoNames. Nie zmieniono współrzędnych stacji ani ich identyfikatorów.

Do uzupełnienia katalogu stacji wykorzystano [GeoNames](https://www.geonames.org/), CC BY 4.0.

Dane demonstracyjne z [example.json](app/src/main/assets/example.json) są fikcyjne.
