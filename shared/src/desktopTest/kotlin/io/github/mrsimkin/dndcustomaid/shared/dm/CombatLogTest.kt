package io.github.mrsimkin.dndcustomaid.shared.dm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

/** PRODUCT §11: live play may stay dirty, but afterwards the DM must be able to say what happened. */
class CombatLogTest {
    private val campaign = Uuid.parse("20000000-0000-4000-8000-000000000002")

    private fun combat() = CombatEngine.addCustom(
        CombatEngine.new(campaign, "Combate 1", 10),
        "Ogro",
        maxHp = 30,
        armorClass = 11,
    )

    @Test
    fun eachLineKeepsItsRoundAndTheOrderItHappenedIn() {
        val start = combat().copy(round = 2)

        val after = CombatEngine.log(CombatEngine.log(start, "Ogro recibe 7 de daño", 100), "Ogro queda Derribado", 110)

        assertEquals(listOf("Ogro recibe 7 de daño", "Ogro queda Derribado"), after.log.map { it.text })
        assertEquals(listOf(2, 2), after.log.map { it.round })
        assertEquals("Ronda 2 · Ogro recibe 7 de daño\nRonda 2 · Ogro queda Derribado", CombatEngine.logAsText(after))
    }

    @Test
    fun aLongFightKeepsTheLastLinesInsteadOfGrowingForEver() {
        var doc = combat()
        repeat(COMBAT_LOG_MAX + 25) { index -> doc = CombatEngine.log(doc, "golpe $index", 100L + index) }

        assertEquals(COMBAT_LOG_MAX, doc.log.size)
        assertEquals("golpe ${COMBAT_LOG_MAX + 24}", doc.log.last().text)
        assertTrue(doc.log.none { it.text == "golpe 0" }, "las primeras se van")
    }

    @Test
    fun anEmptyLineIsNotWorthRemembering() {
        val doc = CombatEngine.log(CombatEngine.log(combat(), "   ", 100), "", 110)

        assertTrue(doc.log.isEmpty())
        assertEquals("", CombatEngine.logAsText(doc))
    }

    @Test
    fun beforeTheFirstRoundTheLineHasNoRound() {
        val doc = CombatEngine.log(combat(), "Entra la patrulla", 100)

        assertEquals(0, doc.log.single().round)
        assertEquals("Entra la patrulla", CombatEngine.logAsText(doc))
    }
}
