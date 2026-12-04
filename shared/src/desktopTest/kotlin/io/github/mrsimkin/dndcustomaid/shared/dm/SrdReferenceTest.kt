package io.github.mrsimkin.dndcustomaid.shared.dm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Critical review, point 11: a creature taken from the SRD says where it came from, so the DM can
 * compare it with the original instead of trusting what was extracted.
 */
class SrdReferenceTest {
    @Test
    fun itFindsTheReferenceAdoptingAnSrdMonsterLeaves() {
        assertEquals("SRD 5.1, p. 123", srdReferenceOf("Empuja hacia el borde · SRD 5.1, p. 123"))
        assertEquals("SRD 5.2.1, p. 7", srdReferenceOf("SRD 5.2.1, p. 7"))
        assertEquals("SRD 5.1, p. 45", srdReferenceOf("srd 5.1 , p.  45"))
    }

    @Test
    fun aCreatureOfTheDmsOwnHasNoReference() {
        assertNull(srdReferenceOf(""))
        assertNull(srdReferenceOf("Se la inventó el DM en la mesa."))
        assertNull(srdReferenceOf("Manual propio, página 12"))
    }

    @Test
    fun theNotesKeepWhatTheDmWroteAndLoseTheReference() {
        assertEquals("Empuja hacia el borde", notesWithoutSrdReference("Empuja hacia el borde · SRD 5.1, p. 123"))
        assertEquals("", notesWithoutSrdReference("SRD 5.1, p. 123"))
        assertEquals("Lo de siempre", notesWithoutSrdReference("Lo de siempre"))
    }
}
