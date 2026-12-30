package com.example.stacjecenypaliw.data

import java.time.LocalDate
import java.time.ZoneId

val warsaw: ZoneId = ZoneId.of("Europe/Warsaw")
fun todayPL(): LocalDate = LocalDate.now(warsaw)

/** Lokalne ustawienia powiadomień zapisane osobno dla każdego użytkownika. */
data class DriverSettings(
    val cheaper: Boolean = false, val daily: Boolean = false, val lastDaily: Long = -1
) {
    fun needsJob() = daily
}
