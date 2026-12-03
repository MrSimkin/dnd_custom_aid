package io.github.mrsimkin.dndcustomaid.shared.dm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.uuid.Uuid

/**
 * PRODUCT §10.4: the Combat Desk tracks temporary hit points and concentration. The App keeps the
 * numbers and reminds the DM; it never rolls the saving throw for them.
 */
class CombatTemporaryHpTest {
    private val campaign = Uuid.parse("20000000-0000-4000-8000-000000000001")

    private fun combatWithOgre(): Pair<CombatDocument, Uuid> {
        val empty = CombatEngine.new(campaign, "Combate 1", 10)
        val doc = CombatEngine.addCustom(empty, "Ogro", maxHp = 30, armorClass = 11)
        return doc to doc.combatants.first().id
    }

    @Test
    fun damageEatsTheTemporaryPointsFirst() {
        val (start, ogre) = combatWithOgre()
        val shielded = CombatEngine.setTemporaryHp(start, ogre, 8)

        val hit = CombatEngine.damage(shielded, ogre, 5)
        assertEquals(3, hit.combatants.first().temporaryHp, "quedan 3 de escudo")
        assertEquals(30, hit.combatants.first().currentHp, "los PV reales no se tocan")

        val second = CombatEngine.damage(hit, ogre, 10)
        assertEquals(0, second.combatants.first().temporaryHp, "el escudo se rompe")
        assertEquals(23, second.combatants.first().currentHp, "solo lo que pasó del escudo")
    }

    @Test
    fun healingNeverBringsTheShieldBack() {
        val (start, ogre) = combatWithOgre()
        val broken = CombatEngine.damage(CombatEngine.setTemporaryHp(start, ogre, 5), ogre, 12)

        val healed = CombatEngine.heal(broken, ogre, 10, maxHp = 30)

        assertEquals(0, healed.combatants.first().temporaryHp)
        assertEquals(30, healed.combatants.first().currentHp)
    }

    @Test
    fun aNewShieldReplacesTheOldOneInsteadOfAddingToIt() {
        val (start, ogre) = combatWithOgre()
        val once = CombatEngine.setTemporaryHp(start, ogre, 8)

        val again = CombatEngine.setTemporaryHp(once, ogre, 5)

        assertEquals(5, again.combatants.first().temporaryHp)
    }

    @Test
    fun theConcentrationReminderIsTenOrHalfTheDamage() {
        val (start, ogre) = combatWithOgre()
        val casting = CombatEngine.setConcentrating(start, ogre, true).combatants.first()

        assertEquals(10, CombatEngine.concentrationCheck(casting, 7), "poco daño: la CD mínima es 10")
        assertEquals(11, CombatEngine.concentrationCheck(casting, 22), "mucho daño: la mitad")
        assertNull(CombatEngine.concentrationCheck(casting, 0), "sin daño no hay nada que recordar")
        assertNull(
            CombatEngine.concentrationCheck(start.combatants.first(), 22),
            "quien no concentra no tira nada",
        )
    }
}
