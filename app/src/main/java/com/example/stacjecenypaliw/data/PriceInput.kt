package com.example.stacjecenypaliw.data

/** Cena litra w groszach: od 1,00 do 20,00 zł (tak samo sprawdza ją funkcja serwerowa). */
const val MIN_PRICE = 100
const val MAX_PRICE = 2000
fun isPlausiblePrice(grosze: Int) = grosze in MIN_PRICE..MAX_PRICE

fun parseGrosze(input: String, amount: Boolean = false): Int? {
    val normalized = input.trim().replace(',', '.')
    val digits = if (amount) 5 else 2
    if (!Regex("[0-9]{1,$digits}([.][0-9]{1,2})?").matches(normalized)) return null
    return normalized.toBigDecimal().movePointRight(2).intValueExact().takeIf { it in 1..(if (amount) 9999999 else 9999) }
}
