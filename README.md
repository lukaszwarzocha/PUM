# Stacje i Ceny Paliw

[Konfiguracja mapy i funkcji społecznościowych](URUCHOMIENIE.md)

## Opis projektu

Projekt na Androida napisany w Kotlinie z użyciem Jetpack Compose i Material Design 3.
Aplikacja pomaga porównać ceny paliw na stacjach w Polsce. Na mapie i liście można znaleźć
stację po nazwie, adresie lub mieście, wybrać paliwo i posortować wyniki według ceny lub odległości.
Karta stacji prowadzi do szczegółów i nawigacji zewnętrznej.

### Uruchomienie

Otwórz folder główny w Android Studio. Użyj JDK 17, Android SDK 34 oraz urządzenia lub
emulatora z Androidem 8.0 (API 26) lub nowszym. W repozytorium jest Gradle Wrapper 8.7.

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

Na Linuxie i macOS użyj `./gradlew testDebugUnitTest assembleDebug`. APK jest w
`app/build/outputs/apk/debug/`. Dostępne są mapa, profil oraz ustawienia paliw i wyglądu.
Po zalogowaniu możesz zgłaszać ceny, wystawiać oceny i weryfikować wpisy. Statystyki i terminy pozostają wyłączone.

- Bez konfiguracji Firebase wybierz **Przeglądaj mapę bez konta**. Widoczne w tym trybie ceny,
  potwierdzenia, komentarze i oceny na dziewięciu stacjach są przykładowe. Mapa startuje w Rzeszowie.
- [Konfiguracja Firebase i lokalnych emulatorów](FIREBASE.md) włącza rejestrację, logowanie
  oraz reset hasła. Aplikacja odczytuje wtedy dane stacji z Firestore i pomija przykładowe ceny.
- Ustawienia pod ikoną koła zębatego określają dostępne filtry. Na mapie dotknij nazwy paliwa,
  aby wybrać cenę na znacznikach i kryterium sortowania listy. Punkt bez liczby oznacza brak ceny.
- Lokalizacja jest opcjonalna. Po dotknięciu ikony pinezki lub wybraniu odległości aplikacja pobiera
  jedną pozycję i liczy odległości w linii prostej. Współrzędne użytkownika pozostają w pamięci aplikacji.
- Katalog stacji jest częścią aplikacji. Firestore przechowuje odczytane dane w pamięci podręcznej.
  Bez klucza Google uproszczony plan Rzeszowa i okolic jest dostępny od razu. Po pobraniu kafli widać dokładną mapę. Poza tym obszarem nowe kafle wymagają sieci.
  Plan `rzeszow.webp` powstał z danych © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright) na licencji ODbL 1.0, z [wyciągu Geofabrik](https://download.geofabrik.de/europe/poland/podkarpackie.html) z 16.12.2026. Pokazuje wybrane drogi, wody, zieleń i miejscowości. Lista działa również offline.

### Dane i licencja

Dane stacji i podkład mapy © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright).
Katalog [stations.tsv](app/src/main/assets/stations.tsv) jest udostępniony na licencji
[ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/). Źródłem jest publiczny
[Overpass API](https://overpass-api.de/) z 13.12.2026 r. Wybrano obiekty `amenity=fuel` w Polsce,
pomijając m.in. obiekty oznaczone jako prywatne, wyłączone z użytku lub w budowie.
Katalog zawiera 8 681 punktów. Może zawierać nieaktualne lub niepełne dane.

Pola TSV w kolejności to identyfikator OSM z prefiksem n/w/r, szerokość, długość, nazwa,
miejscowość, ulica z numerem, znacznik przybliżenia i paliwa oznaczone jako niedostępne.
Gdy brakuje miejscowości, opis „okolice” wskazuje miejscowość najbliższego obiektu ze znanym
adresem w promieniu ok. 8 km. W pozostałych przypadkach podano współrzędne.
Dane demonstracyjne z [example.json](app/src/main/assets/example.json) są fikcyjne.

## Założenia projektu

Grupa docelowa: kierowcy samochodów osobowych.

Problem: ceny paliw na stacjach potrafią różnić się o kilkadziesiąt groszy na litrze, a kierowcy nie mają jednego, wiarygodnego i aktualnego źródła informacji, gdzie w okolicy zatankują najtaniej.

## Wymagania funkcjonalne

1. **Mapa stacji i cen** - mapa stacji z całej Polski z cenami benzyny, diesla i LPG, filtrowanie według ustawienia "Moje paliwo" (jedno lub kilka paliw), lista stacji według ceny i odległości oraz ekran szczegółów stacji.
2. **Dzienna aktualizacja cen** - zalogowany użytkownik może dodać jeden wpis dziennie na każdej stacji, z cenami wszystkich paliw (wymagane), wybierając stację z listy najbliższych lub z wyszukiwarki. Wpis można edytować do końca dnia i opcjonalnie dołączyć zdjęcie cennika. Do dodania wpisu nie jest potrzebna ocena stacji.
3. **Oceny i weryfikacja (opcjonalne)** - użytkownik może dodatkowo ocenić stację (obsługa, czystość, kolejki) z komentarzem, ale nie musi, bo cenę można zgłosić bez korzystania z obsługi stacji. Można też potwierdzić lub zgłosić błędną cenę. Cena jest wyświetlana z datą aktualizacji i liczbą potwierdzeń.
4. **Konto użytkownika** - rejestracja i logowanie, profil z historią własnych wpisów oraz ustawienia: wybór paliw, motyw jasny, ciemny lub systemowy.
5. **Moduły dla kierowcy** - statystyki tankowań dla wybranych aut oraz przypomnienia o przeglądzie technicznym i ubezpieczeniu z walidacją dat.

## Wymagania niefunkcjonalne

1. **Aktualność i wiarygodność danych** - każda cena jest pokazywana z datą dodania i liczbą potwierdzeń, a ograniczenie do jednego wpisu dziennie na użytkownika i stację ogranicza nadużycia.
2. **Wydajność i działanie przy słabym internecie** - aplikacja dąży do szybkiego uruchamiania i płynnego działania mapy, a dane stacji są przechowywane w lokalnej pamięci podręcznej, więc podstawowe funkcje działają także przy ograniczonej łączności.
3. **Użyteczność i bezpieczeństwo** - interfejs w pełni oparty na Material Design 3.
