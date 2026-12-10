package com.example.pondovenda.shared.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class TextRulesTest {
    @Test
    fun normalizesProductCodesExactlyLikeAndroid() {
        assertEquals("0000000123", normalizeProductCode("ABC123"))
        assertEquals("9876543210", normalizeProductCode("9876543210"))
        assertEquals("0", displayProductCode(null))
    }

    @Test
    fun mapsAccessLevels() {
        assertEquals("Admin", accessRole("0"))
        assertEquals("Gerente", accessRole("1"))
        assertEquals("Vendedor", accessRole("2"))
        assertEquals("Visitante", accessRole("3"))
    }
}
