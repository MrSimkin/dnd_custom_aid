package io.github.mrsimkin.dndcustomaid.shared.dm

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Critical review, point 6: the zones nobody placed used to pile up on the plan — after three rows
 * every one of them landed on the same line. Now they share a grid wide enough for all of them.
 */
class DungeonGridSlotTest {
    private fun slots(total: Int) = (0 until total).map { dungeonGridSlot(it, total) }

    @Test
    fun noTwoZonesLandOnTheSameSpot() {
        listOf(1, 2, 5, 9, 16, 25, 40).forEach { total ->
            val places = slots(total)
            assertEquals(total, places.distinct().size, "con $total zonas hay sitios repetidos")
        }
    }

    @Test
    fun theyStayInsideThePlanAndApart() {
        val places = slots(20)
        places.forEach { (x, y) ->
            assertTrue(x in 0.05..0.95 && y in 0.05..0.95, "($x, $y) se sale del plano")
        }
        // Far enough apart that two labels do not sit on top of each other.
        places.forEachIndexed { i, a ->
            places.drop(i + 1).forEach { b ->
                assertTrue(abs(a.first - b.first) > 0.05 || abs(a.second - b.second) > 0.05, "$a y $b quedan encima")
            }
        }
    }

    @Test
    fun aDungeonOfTwentyZonesUsesMoreThanThreeRows() {
        val rows = slots(20).map { it.second }.distinct()
        assertTrue(rows.size >= 4, "solo $rows filas: las de abajo se taparían")
    }

    @Test
    fun itAnswersSomethingSensibleForNonsense() {
        assertEquals(0.5 to 0.5, dungeonGridSlot(-1, 10))
        assertEquals(0.5 to 0.5, dungeonGridSlot(0, 0))
    }
}
