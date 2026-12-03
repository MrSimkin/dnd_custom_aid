package io.github.mrsimkin.dndcustomaid.shared.dm

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * PRODUCT §10.4: at the table the DM marks «Paralizado» and has to remember what it means. The App
 * already carries the SRD, so it can show the text instead of making them look it up.
 */
class ConditionHelpTest {
    private val card: String by lazy {
        val file = File("../androidApp/src/main/assets/srd/quick_reference_es.json")
        assertTrue(file.exists(), "falta ${file.absolutePath}")
        parseSrdQuickReference(file.readText())
            .cards.first { it.id == "estados" }
            .sections(SrdVersion.SRD_5_1)
            .joinToString("\n") { it.text }
    }

    @Test
    fun everyConditionOfTheDeskHasItsTextInTheSrd() {
        val help = conditionHelp(card)
        val missing = COMBAT_CONDITIONS.filter { it !in help }
        assertEquals(emptyList(), missing, "estados sin texto en el SRD")
    }

    @Test
    fun theTextIsTheOneOfThatConditionAndStopsAtTheNext() {
        val paralysed = conditionHelp(card, "Paralizado")!!
        assertTrue(paralysed.contains("incapacitada", ignoreCase = true), paralysed.take(120))
        assertTrue(!paralysed.contains("Petrificado"), "se metió el estado siguiente")
        assertTrue(paralysed.length in 50..2000, "largo raro: ${paralysed.length}")
    }

    @Test
    fun somethingThatIsNotAConditionHasNoText() {
        assertNull(conditionHelp(card, "Enamorado"))
        assertNull(conditionHelp("", "Cegado"))
    }
}
