package com.example.stacjecenypaliw.util

/** Walidacja pol formularzy logowania i rejestracji (testowana jednostkowo). */
object Validators {

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun isValidEmail(email: String): Boolean = EMAIL_REGEX.matches(email.trim())

    /** Zwraca komunikat bledu albo null, gdy nazwa jest poprawna. */
    fun usernameError(username: String): String? {
        val t = username.trim()
        return when {
            t.length < 3 -> "Nazwa musi mieć co najmniej 3 znaki"
            t.length > 20 -> "Nazwa może mieć maksymalnie 20 znaków"
            !t.all { it.isLetterOrDigit() || it == '_' } ->
                "Dozwolone są litery, cyfry i podkreślenie"
            else -> null
        }
    }

    /** Zwraca komunikat bledu albo null, gdy haslo jest poprawne. */
    fun passwordError(password: String): String? = when {
        password.length < 8 -> "Hasło musi mieć co najmniej 8 znaków"
        !password.any { it.isDigit() } -> "Hasło musi zawierać cyfrę"
        else -> null
    }
}
