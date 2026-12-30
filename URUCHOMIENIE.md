# Uruchomienie aplikacji Tankoo

Instrukcja dla Windows i PowerShell. Otwórz w Android Studio folder `PUM`, w którym są `gradlew.bat` i `firebase.json`. Wykonuj polecenia w tym folderze. Jeśli dopiero pobierasz projekt, zacznij od [przygotowania środowiska](#przygotowanie).

## Szybki start na telefonie po Wi-Fi

1. **Uruchom lokalny Firebase** w pierwszym terminalu i zostaw go otwartego. Jeśli usługi już działają, przejdź do punktu 2.

   ```powershell
   npx.cmd --yes --package=node@22 --package=firebase-tools@14.22.0 firebase emulators:start --only "auth,firestore,functions" --project demo-pum --import .firebase/demo-pum --export-on-exit .firebase/demo-pum
   ```

2. Poczekaj na `All emulators ready`. W tabeli powinny być widoczne Authentication, Firestore i Functions. Otwórz [panel Firebase](http://127.0.0.1:4000/). Jeśli baza jest pusta, możesz [wczytać przykładowe ceny](#dane-testowe).
3. Połącz telefon i komputer z tą samą zaufaną siecią Wi-Fi. Włącz na telefonie **Debugowanie bezprzewodowe**. Sprawdź, czy Android Studio widzi telefon. Zatrzymaj wirtualny telefon i odłącz pozostałe urządzenia ADB.
4. **Połącz aplikację z komputerem**, przekieruj porty i zainstaluj wariant Wi-Fi według sekcji [Telefon z Androidem](#telefon).
5. Zaloguj się do **Tankoo Wi-Fi** albo załóż konto testowe. Używaj fikcyjnych danych. Podczas testu pozostaw włączony komputer, lokalny Firebase i połączenie ADB.

### Jak zachować konta i ceny do następnego uruchomienia

Naciśnij **Ctrl+C** jeden raz w terminalu Firebase i poczekaj na `Export complete` oraz zakończenie pracy emulatorów. Potem wyłącz debugowanie bezprzewodowe. Polecenie z punktu 1 przy kolejnym starcie odczyta konta i dane Firestore z `.firebase/demo-pum`. Ten folder jest pomijany przez Git. Zachowaj go przy aktualizacji projektu.

Jeśli wcześniej uruchomiono Firebase bez eksportu, dodanie tych opcji nie odzyska utraconych danych. W pustej bazie trzeba ponownie zarejestrować konto. Ustawienia pozostają w danych aplikacji na telefonie.

<a id="przygotowanie"></a>
## Przygotowanie środowiska

- W Android Studio otwórz **SDK Manager**. Zainstaluj **Android SDK Platform 34** oraz **Android SDK Platform-Tools**. Poczekaj na synchronizację Gradle.
- W **Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK** wybierz **JDK 21**. Projekt używa Gradle 8.7. Jeśli terminal nadal wybiera Javę 25, sprawdź `JAVA_HOME` i `Path`, a następnie otwórz terminal ponownie.
- Zainstaluj Node.js z npm. Polecenia korzystają z Node.js 22 przez `npx.cmd`, więc można pozostawić zainstalowaną inną wersję Node.js. Pierwsze pobranie narzędzi i zależności wymaga internetu.
- Lokalny projekt `demo-pum` działa bez konta w konsoli Firebase i bez pliku `google-services.json`.

### Sprawdzenie narzędzi i folderu

```powershell
Get-Location
Test-Path .\gradlew.bat
Test-Path .\firebase.json
java -version
node -v
npm.cmd -v
.\gradlew.bat --version
```

Oba polecenia `Test-Path` powinny zwrócić `True`. W przeciwnym razie sprawdź, czy po rozpakowaniu nie powstał dodatkowy poziom `PUM\PUM`.

### Zależności funkcji

Przy zatrzymanym Firebase wykonaj poniższe polecenia przed pierwszym startem, po zmianie zależności albo gdy brakuje folderu `functions/node_modules`.

```powershell
npx.cmd --yes --package=node@22 npm --prefix functions ci
npx.cmd --yes node@22 --test functions/community.test.js
```

Uruchom Firebase poleceniem z sekcji **Szybki start**. Instalację zależności i testy można pominąć przy kolejnych zwykłych uruchomieniach.

<a id="dane-testowe"></a>
### Dane testowe

W [panelu Firestore](http://127.0.0.1:4000/firestore) sprawdź kolekcję `stations`. Jeśli chcesz wypełnić pustą bazę, otwórz **drugi terminal** w folderze projektu i wykonaj poniższe polecenie.

```powershell
node tools/seed-emulator.mjs
```

Skrypt zapisuje dziewięć przykładowych dokumentów stacji. Ponowne uruchomienie może nadpisać ceny zmienione na tych stacjach. Pełny katalog stacji jest już w aplikacji. Konta tworzy się przez formularz rejestracji.

<a id="telefon"></a>
## Telefon z Androidem

Na telefonie z Androidem 11 lub nowszym włącz **Opcje programistyczne → Debugowanie bezprzewodowe**. W Android Studio wybierz **Pair Devices Using Wi-Fi** i sparuj urządzenie kodem QR lub kodem parowania. Zamiast tego możesz podłączyć telefon kablem i włączyć **Debugowanie USB**. Dalsze kroki są takie same.

W drugim terminalu wykonaj poniższe polecenia. Jeśli Android SDK jest w innym miejscu, dostosuj ścieżkę do `adb.exe` zgodnie z Android SDK Location w Android Studio.

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb devices
```

Gdy na liście jest dokładnie jeden telefon ze statusem `device`, w tym samym oknie ustaw przekierowania i sprawdź ich listę.

```powershell
& $adb reverse tcp:9099 tcp:9099
& $adb reverse tcp:8080 tcp:8080
& $adb reverse tcp:5001 tcp:5001
& $adb reverse --list
```

Przy pierwszej instalacji lub po zmianie kodu zbuduj i zainstaluj aplikację. Otwórz **Tankoo Wi-Fi** na telefonie.

```powershell
.\gradlew.bat -PfirebaseWifi=true installDebug
```

Jeśli telefon blokuje instalację z komputera (np. Xiaomi bez karty SIM), zbuduj APK, skopiuj go na telefon i zainstaluj z folderu Pobrane.

```powershell
.\gradlew.bat -PfirebaseWifi=true assembleDebug
& $adb push app\build\outputs\apk\debug\app-debug.apk /sdcard/Download/Tankoo.apk
```

Po ponownym połączeniu wystarczy przywrócić przekierowania i uruchomić aplikację. Wariant Wi-Fi ma identyfikator `com.example.stacjecenypaliw.wifi`, więc instaluje się obok zwykłej aplikacji. Przy konflikcie podpisów odinstaluj starszą wersję. Usuwa to tylko lokalne ustawienia, a konta i ceny zostają w Firebase.

## Pozostałe warianty

| Wariant | Jak uruchomić |
|---|---|
| Emulator Android Studio z lokalną bazą | Uruchom Firebase i wirtualny telefon. W drugim terminalu wykonaj `.\gradlew.bat -PfirebaseEmulators=true installDebug` i otwórz aplikację. Adres komputera to `10.0.2.2`. |
| Demo bez serwera | Bez `app/google-services.json` uruchom zwykły wariant debug przyciskiem Run lub poleceniem `.\gradlew.bat installDebug`. Dostępne jest przeglądanie mapy z przykładowymi cenami. |
| Własny projekt w chmurze | Konfigurację kont, bazy i funkcji opisuje [FIREBASE.md](FIREBASE.md). |

Zwykły przycisk Run bez dodatkowych właściwości Gradle uruchamia aplikację **Tankoo**. Do testów przez przekierowania ADB otwieraj **Tankoo Wi-Fi**.

## Sprawdzenie zapisu ceny

1. Zaloguj się i wybierz **Ceny** lub **Zaktualizuj cenę** na karcie stacji.
2. Wpisz ceny benzyny 95, diesla i LPG. Jeśli stacja nie ma któregoś z tych paliw, zaznacz pod polem **Brak na tej stacji**. Ostatni wiersz ma dwa niezależne pola. Zostaw **Benzyna 98** puste, a w **Diesel ON+** wpisz np. `6,89`. Wybierz **Dodaj cenę**.
3. Sprawdź cenę wybranego paliwa na mapie, a następnie **Profil → Moje wpisy**. W Firestore możesz sprawdzić dokument stacji. Przy cenie 6,89 zł/l zobaczysz `prices.ON_PLUS` równe `689`. W ustawieniach mapy zaznacz **Diesel ON+** i wybierz filtr. Otwórz ponownie formularz na tej samej stacji i sprawdź obie ceny diesla.
4. Jeśli po około 12 sekundach zabraknie potwierdzenia, sprawdź historię i log Functions przed ponowieniem. Serwer mógł zapisać cenę mimo braku odpowiedzi.

## Najczęstsze problemy

| Objaw | Co sprawdzić |
|---|---|
| `Incompatible Gradle JVM version` | Wybierz JDK 21 w Android Studio. Porównaj z `java -version` i `.\gradlew.bat --version` w PowerShell. |
| Brak `gradlew.bat` | Otwórz terminal obok plików `settings.gradle.kts` i `gradlew.bat`. |
| `INSTALL_FAILED_USER_RESTRICTED` | Potwierdź instalację na odblokowanym telefonie lub zainstaluj APK ręcznie. |
| Telefon zniknął z listy | Sprawdź sieć Wi-Fi i debugowanie bezprzewodowe. Po połączeniu powtórz przekierowania ADB. |
| Rejestracja działa, cena się nie zapisuje | Sprawdź [Auth 9099](http://127.0.0.1:4000/auth), [Firestore 8080](http://127.0.0.1:4000/firestore) i [Functions 5001](http://127.0.0.1:4000/functions). Sprawdź, czy terminal pokazuje funkcję `community` i czy telefon ma wszystkie trzy przekierowania. |
| Zapis odrzucony mimo poprawnych danych | Po aktualizacji projektu uruchom ponownie Firebase i zainstaluj nową aplikację. Aplikacja i funkcja `community` muszą pochodzić z tej samej wersji. |
| Widać wyłącznie przykładowe dane | Uruchomiono wariant bez Firebase. Otwórz **Tankoo Wi-Fi** lub zbuduj wariant z `-PfirebaseWifi=true`. |
| Mapa jest pusta, widać tylko ceny | Sprawdź internet w telefonie. Podkład mapy pobiera się z OpenFreeMap. |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | Odinstaluj z telefonu starszą wersję aplikacji i zainstaluj ponownie. |
| Trasa się nie wyznacza | Włącz lokalizację i sprawdź internet. Trasę liczy zewnętrzny serwer OSRM. |

## Kontrola projektu

Testy jednostkowe, budowanie APK i Android Lint dla wariantu telefonu można uruchomić bez podłączania urządzenia.

```powershell
.\gradlew.bat -PfirebaseWifi=true testDebugUnitTest assembleDebug lintDebug
npx.cmd --yes node@22 --test functions/community.test.js
```

Gotowy plik APK znajdziesz w `app/build/outputs/apk/debug/app-debug.apk`.
