package com.example.stacjecenypaliw.data

fun parseGrosze(input: String, amount: Boolean = false): Int? {
    val normalized = input.trim().replace(',', '.')
    val digits = if (amount) 5 else 2
    if (!Regex("[0-9]{1,$digits}([.][0-9]{1,2})?").matches(normalized)) return null
    return normalized.toBigDecimal().movePointRight(2).intValueExact().takeIf { it in 1..(if (amount) 9999999 else 9999) }
}
