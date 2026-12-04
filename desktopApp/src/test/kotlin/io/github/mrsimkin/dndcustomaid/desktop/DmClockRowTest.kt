package io.github.mrsimkin.dndcustomaid.desktop

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import io.github.mrsimkin.dndcustomaid.dmui.ClockRow
import io.github.mrsimkin.dndcustomaid.dmui.clockCountLine
import io.github.mrsimkin.dndcustomaid.shared.dm.DungeonClock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.uuid.Uuid

/** 2026-12-04: a clock says how far it is in words, and ✕ asks before taking it away. */
@OptIn(ExperimentalTestApi::class)
class DmClockRowTest {
    @Test
    fun aClockSaysHowFarItIsAndAsksBeforeGoing() = runDesktopComposeUiTest(width = 700, height = 500) {
        assertEquals("3 de 6", clockCountLine(3, 6))
        assertEquals("¡Lleno! 6 de 6", clockCountLine(6, 6))

        var removed = 0
        setContent {
            ClockRow(
                DungeonClock(Uuid.random(), "La guardia despierta", 6, 6, perTurn = false),
                onMinus = {},
                onPlus = {},
                onRemove = { removed += 1 },
            )
        }
        onNodeWithText("¡Lleno! 6 de 6").assertExists()
        onNodeWithText("✕").performClick()
        waitForIdle()
        onNodeWithText("¿Quitar el reloj «La guardia despierta»?").assertExists()
        onNodeWithText("Cancelar").performClick()
        waitForIdle()
        assertEquals(0, removed)
        onNodeWithText("✕").performClick()
        waitForIdle()
        onNodeWithText("Quitar").performClick()
        waitForIdle()
        assertEquals(1, removed)
    }
}
