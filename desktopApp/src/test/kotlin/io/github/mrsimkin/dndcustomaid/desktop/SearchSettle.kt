package io.github.mrsimkin.dndcustomaid.desktop

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText

/** Waits for the screen and for a campaign search that runs off the screen's thread to finish. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.settleSearch() {
    waitForIdle()
    waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("Buscando…").fetchSemanticsNodes().isEmpty() }
    waitForIdle()
}
