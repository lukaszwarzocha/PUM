package com.example.stacjecenypaliw

import com.example.stacjecenypaliw.data.parseGrosze
import org.junit.Assert.*
import org.junit.Test

class PriceTest {
    @Test fun poprawneKwoty() {
        assertEquals(638, parseGrosze("6,38"))
        assertEquals(650, parseGrosze("6.5"))
        assertEquals(700, parseGrosze("7"))
        assertEquals(1, parseGrosze("0,01"))
    }
    @Test fun bledneKwoty() {
        for (invalid in listOf("", "0", "0,00", "-1", "3,456", "NaN", "100", "3..1"))
            assertNull(parseGrosze(invalid))
    }
}
