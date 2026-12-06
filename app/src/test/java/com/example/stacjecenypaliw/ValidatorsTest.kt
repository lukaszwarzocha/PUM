package com.example.stacjecenypaliw

import com.example.stacjecenypaliw.util.Validators
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidatorsTest {

    @Test
    fun email_poprawny() {
        assertTrue(Validators.isValidEmail("marek@example.com"))
        assertTrue(Validators.isValidEmail("  jan.kowalski+test@poczta.pl  "))
    }

    @Test
    fun email_niepoprawny() {
        assertFalse(Validators.isValidEmail(""))
        assertFalse(Validators.isValidEmail("marek"))
        assertFalse(Validators.isValidEmail("marek@"))
        assertFalse(Validators.isValidEmail("marek@example"))
        assertFalse(Validators.isValidEmail("@example.com"))
    }

    @Test
    fun haslo_poprawne() {
        assertNull(Validators.passwordError("haslo1234"))
    }

    @Test
    fun haslo_za_krotkie() {
        assertNotNull(Validators.passwordError("abc1"))
    }

    @Test
    fun haslo_bez_cyfry() {
        assertNotNull(Validators.passwordError("samelitery"))
    }

    @Test
    fun nazwa_uzytkownika_poprawna() {
        assertNull(Validators.usernameError("Marek_K"))
    }

    @Test
    fun nazwa_uzytkownika_niepoprawna() {
        assertNotNull(Validators.usernameError("ab"))
        assertNotNull(Validators.usernameError("a".repeat(21)))
        assertNotNull(Validators.usernameError("marek k"))
        assertNotNull(Validators.usernameError("marek!"))
    }
}
