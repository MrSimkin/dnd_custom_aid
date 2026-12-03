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
    private fun card(version: SrdVersion): String {
        val file = File("../androidApp/src/main/assets/srd/quick_reference_es.json")
        assertTrue(file.exists(), "falta ${file.absolutePath}")
        return parseSrdQuickReference(file.readText())
            .cards.first { it.id == "estados" }
            .sections(version)
            .joinToString("\n") { it.text }
    }

    private val card: String by lazy { card(SrdVersion.SRD_5_1) }

    @Test
    fun everyConditionOfTheDeskHasItsTextInBothEditions() {
        SrdVersion.entries.forEach { version ->
            val help = conditionHelp(card(version))
            val missing = COMBAT_CONDITIONS.filter { it !in help }
            assertEquals(emptyList(), missing, "estados sin texto en el SRD ${version.key}")
        }
    }

    @Test
    fun theEditionWithoutHeadingsKeepsItsOpeningLine() {
        val grabbed = conditionHelp(card(SrdVersion.SRD_5_2_1), "Agarrado")!!
        assertTrue(grabbed.startsWith("Mientras tengas el estado de agarrado", ignoreCase = true), grabbed.take(80))
        assertTrue(!grabbed.contains("estado de apresado", ignoreCase = true), "se metió el estado siguiente")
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
