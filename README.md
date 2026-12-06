# Stacje i Ceny Paliw

## Opis projektu

Społecznościowa aplikacja mobilna na system Android (Kotlin, Android Studio), w której kierowcy codziennie aktualizują ceny paliw na stacjach w całej Polsce. Mapa pokazuje stacje wraz z cenami paliw (benzyna, diesel, LPG), dzięki czemu łatwo znaleźć najtańszą stację w okolicy. Dodatkowo aplikacja oferuje moduły pomocnicze: statystyki tankowań (spalanie, koszty) oraz przypomnienia o przeglądzie technicznym i ubezpieczeniu.

Grupa docelowa: kierowcy samochodów osobowych.

Problem: ceny paliw na stacjach potrafią różnić się o kilkadziesiąt groszy na litrze, a kierowcy nie mają jednego, wiarygodnego i aktualnego źródła informacji, gdzie w okolicy zatankują najtaniej.

## Wymagania funkcjonalne

1. **Mapa stacji i cen** - mapa stacji z całej Polski z cenami benzyny, diesla i LPG, filtrowanie według ustawienia "Moje paliwo" (jedno lub kilka paliw), lista stacji według ceny i odległości oraz ekran szczegółów stacji.
2. **Dzienna aktualizacja cen** - zalogowany użytkownik może dodać jeden wpis dziennie na każdej stacji, z cenami wszystkich paliw (wymagane), wybierając stację z listy najbliższych lub z wyszukiwarki. Wpis można edytować do końca dnia i opcjonalnie dołączyć zdjęcie cennika. Do dodania wpisu nie jest potrzebna ocena stacji.
3. **Oceny i weryfikacja (opcjonalne)** - użytkownik może dodatkowo ocenić stację (obsługa, czystość, kolejki) z komentarzem, ale nie musi, bo cenę można zgłosić bez korzystania z obsługi stacji. Można też potwierdzić lub zgłosić błędną cenę. Cena jest wyświetlana z datą aktualizacji i liczbą potwierdzeń.
4. **Konto użytkownika** - rejestracja i logowanie, profil z historią własnych wpisów oraz ustawienia: wybór paliw, motyw jasny, ciemny lub systemowy.
5. **Moduły dla kierowcy** - statystyki tankowań dla wybranych aut oraz przypomnienia o przeglądzie technicznym i ubezpieczeniu z walidacją dat.

## Wymagania niefunkcjonalne

1. **Aktualność i wiarygodność danych** - każda cena jest pokazywana z datą dodania i liczbą potwierdzeń, a ograniczenie do jednego wpisu dziennie na użytkownika ogranicza nadużycia.
2. **Wydajność i działanie przy słabym internecie** - aplikacja dąży do szybkiego uruchamiania i płynnego działania mapy, a dane stacji są przechowywane w lokalnej pamięci podręcznej, więc podstawowe funkcje działają także przy ograniczonej łączności.
3. **Użyteczność i bezpieczeństwo** - interfejs w pełni oparty na Material Design 3.

## Plan realizacji

1. **Podstawa i konto** - projekt, motyw Material Design 3, nawigacja, logowanie i rejestracja, ustawienia (moje paliwo, motyw).
2. **Mapa i stacje** - Firebase, mapa, lista stacji, filtr paliw, szczegóły stacji, lokalna pamięć podręczna.
1. **Aktualność i wiarygodność danych** - każda cena jest pokazywana z datą dodania i liczbą potwierdzeń, a ograniczenie do jednego wpisu dziennie na użytkownika i stację ogranicza nadużycia.
