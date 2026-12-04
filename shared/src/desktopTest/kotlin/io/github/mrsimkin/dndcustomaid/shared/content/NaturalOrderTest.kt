package io.github.mrsimkin.dndcustomaid.shared.content

import kotlin.test.Test
import kotlin.test.assertEquals

/** «Encuentro 2» comes before «Encuentro 10», wherever the number sits in the name. */
class NaturalOrderTest {
    @Test
    fun numbersCountAsNumbersAnywhereInTheName() {
        val names = listOf("Encuentro 10", "encuentro 2", "Encuentro 1", "Encuentro de combate 1", "Encuentro 9")
        assertEquals(
            listOf("Encuentro 1", "encuentro 2", "Encuentro 9", "Encuentro 10", "Encuentro de combate 1"),
            names.sortedWith(NaturalOrder),
        )
    }

    @Test
    fun aLeadingNumberAndPlainNamesStillSortAsExpected() {
        assertEquals(
            listOf("2. Caseta", "10. Celdas", "Atrio", "atrio norte"),
            listOf("10. Celdas", "atrio norte", "Atrio", "2. Caseta").sortedWith(NaturalOrder),
        )
    }

    @Test
    fun longNumbersDoNotOverflow() {
        assertEquals(
            listOf("Sala 9", "Sala 0099999999999999999998", "Sala 99999999999999999999"),
            listOf("Sala 99999999999999999999", "Sala 9", "Sala 0099999999999999999998").sortedWith(NaturalOrder),
        )
    }
}
