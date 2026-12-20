# Konta i dane stacji

Rejestrację obsługuje Firebase Authentication. Wpisy społecznościowe zapisuje funkcja `community`. Statystyki i terminy pozostają na urządzeniu.

## Lokalne testy z Firebase

[Instrukcja uruchomienia](URUCHOMIENIE.md) opisuje start emulatorów, połączenie telefonu przez Wi-Fi, przykładowe dane oraz sprawdzenie zapisu ceny. Do testów w projekcie `demo-pum` wystarczą lokalne usługi na komputerze.

| Usługa | Port | Zastosowanie |
|---|---|---|
| Authentication | 9099 | Rejestracja i logowanie. Link resetowania hasła pojawia się w terminalu emulatora. |
| Firestore | 8080 | Odczyt cen i aktywności użytkownika. |
| Functions | 5001 | Obsługa zgłoszeń przez funkcję `community`. |
| Emulator UI | 4000 | [Panel testowy na komputerze](http://127.0.0.1:4000/). |

Wariant debug z opcją `-PfirebaseWifi=true` ma końcówkę identyfikatora `.wifi` i korzysta z adresu `127.0.0.1` przez ADB. Dodatkowy parametr `-PwifiSeparate=true` zmienia końcówkę na `.wifi.plus`, co pozwala zainstalować osobno wydanie **PUM Wi-Fi ON+**. Opcja `-PfirebaseEmulators=true` służy do testów na wirtualnym telefonie z adresem komputera `10.0.2.2`. Lokalna aplikacja wysyła żądanie zgodne z protokołem callable do `demo-pum/us-central1/community` z tokenem użytkownika. W chmurze korzysta z SDK Functions.

## Własny projekt Firebase

1. W [konsoli Firebase](https://console.firebase.google.com/) zarejestruj aplikację Android z identyfikatorem `com.example.stacjecenypaliw`. Pobierz plik `google-services.json` i umieść go w `app/`, obok `app/build.gradle.kts`. Plik jest wykluczony z Git.
2. W sekcji **Authentication → Sign-in method** włącz **Email/Password**. Nazwa podawana przy rejestracji jest zapisywana jako `displayName`. Hasło obsługuje Firebase Auth.
3. Utwórz domyślną bazę **Cloud Firestore** w trybie produkcyjnym. W zakładce **Rules** wstaw zawartość [firestore.rules](firestore.rules) i opublikuj reguły w przeznaczonym do tego projektu środowisku. Reguły zezwalają na publiczny odczyt dokumentów `stations`, blokują zapis przez aplikację i pozwalają zalogowanej osobie czytać własną historię. Zdjęcie aktualnego cennika jest publiczne. W istniejącej bazie uwzględnij wcześniej używane reguły.
4. Zsynchronizuj Gradle i ponownie uruchom aplikację. W pustej bazie zobaczysz katalog bez cen. Możesz dodać dokument z poziomu konsoli. Aktualizacje kolekcji są odbierane na bieżąco.

### Wdrożenie funkcji

Użyj Node.js 22. Backend używa funkcji callable community w us-central1. Wdrożenie Firebase Functions wymaga planu Blaze. Sprawdź koszty, reguły i projekt docelowy. Nie zastępuj reguł innych aplikacji we wspólnej bazie. Kod administracyjny funkcji wykonuje zapis, a klient może czytać wyłącznie publiczne dane i własną historię.

    npm.cmd --prefix functions ci
    npm.cmd --prefix functions test
    npx.cmd firebase-tools@14.22.0 login
    npx.cmd firebase-tools@14.22.0 deploy --only "firestore:rules,functions:community" --project TWOJE_ID
    .\gradlew.bat clean testDebugUnitTest assembleDebug lintDebug

Wynik znajdziesz w app/build/outputs/apk/debug/app-debug.apk. Po zmianie z emulatorów na chmurę usuń właściwość firebaseEmulators. Nie wysyłaj kluczy kont serwisowych do aplikacji ani do Git.

### Format dokumentów

Identyfikator dokumentu `stations/{id}` odpowiada pierwszej kolumnie katalogu. Dla przykładu
`stations/w304699836` uzupełnia stację Orlen przy ul. Warszawskiej w Rzeszowie.
Przykład struktury do sprawdzenia na danych testowych przedstawia tabela.

| Pole | Typ Firestore | Znaczenie |
|---|---|---|
| prices | map | Pola liczbowe w **groszach za litr**, np. PB95 = 638, ON = 652, LPG = 309. Opcjonalne pola to `PB98` i `ON_PLUS` (Diesel ON+). |
| updatedAt | timestamp | Czas zgłoszenia. Przy braku poprawnej daty aplikacja pomija ceny. |
| author | string | Publiczny pseudonim, np. Marek_K. |
| confirmations | number | Liczba potwierdzeń, np. 3. |
| unavailable | array | Opcjonalna lista paliw, których nie ma, np. LPG. |
| ratings | map | Opcjonalne średnie service, cleanliness, queues od 1 do 5 i licznik count. Pole comments może zawierać listę map z author, stars i text. |

Ceny są niezależne. Przykładowo 6,21 zł/l za zwykły olej napędowy i 6,89 zł/l za ON+ to `"ON": 621` i `"ON_PLUS": 689`. Funkcja `community` zastępuje cały cennik. Wyczyszczenie pola opcjonalnego przy edycji usuwa jego cenę. Starsze wpisy bez `ON_PLUS` działają bez migracji.

Dla stacji spoza katalogu dodaj pola `name` (string), `lat`, `lon` (number) oraz opcjonalne
`city` i `street` (string). Nie umieszczaj adresów e-mail ani prywatnych danych w publicznych
dokumentach. Przy braku sieci aplikacja korzysta z lokalnego katalogu i kopii odczytów Firestore.

## Dokumentacja Firebase

[Instrukcja Firebase dla Androida](https://firebase.google.com/docs/android/setup)
· [Logowanie e-mailem](https://firebase.google.com/docs/auth/android/password-auth)
· [Pamięć podręczna Firestore](https://firebase.google.com/docs/firestore/manage-data/enable-offline)
