package com.example.stacjecenypaliw.data

/** Cena litra w groszach: od 1,00 do 20,00 zł (tak samo sprawdza ją funkcja serwerowa). */
const val MIN_PRICE = 100
const val MAX_PRICE = 2000
fun isPlausiblePrice(grosze: Int) = grosze in MIN_PRICE..MAX_PRICE

/** Zamienia tekst, np. „6,38”, na grosze. Zwraca null, gdy to nie jest poprawna kwota. */
fun parseGrosze(input: String): Int? {
    val normalized = input.trim().replace(',', '.')
    if (!Regex("[0-9]{1,2}([.][0-9]{1,2})?").matches(normalized)) return null
    return normalized.toBigDecimal().movePointRight(2).intValueExact().takeIf { it > 0 }
}
