package io.github.mrsimkin.dndcustomaid.desktop

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import io.github.mrsimkin.dndcustomaid.dmui.DmSyncResult
import io.github.mrsimkin.dndcustomaid.dmui.DmWorkspaceScreen
import io.github.mrsimkin.dndcustomaid.shared.campaign.CampaignRepository
import io.github.mrsimkin.dndcustomaid.shared.content.InMemoryMediaBlobStore
import io.github.mrsimkin.dndcustomaid.shared.db.DesktopDatabaseFactory
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 2026-12-04, tablet walk held upright (800 dp): opening 📝 Notas squeezed the desk behind it to one
 * letter per line. On a narrow screen the panel opens over the desk, which keeps its width.
 */
@OptIn(ExperimentalTestApi::class)
class DmPanelOverNarrowTest {
    @Test
    fun onANarrowScreenThePanelOpensOverTheDeskInsteadOfSqueezingIt() =
        runDesktopComposeUiTest(width = 800, height = 1000) {
            val out = File("build/dm-desk-proofs").apply { mkdirs() }
            val dir = Files.createTempDirectory("dnd-custom-aid-panel-over-")
            val handle = DesktopDatabaseFactory(dir.resolve("panel.db").toFile()).create()
            val campaign = CampaignRepository(handle.database).createCampaign("Serpiente Vieja")
            val platform = DesktopDmPlatform(DesktopDmKeyValueStore(dir.resolve("dm.properties").toFile()))

            setContent {
                DesktopAppTheme(DesktopPreferences(themeChoice = DesktopThemeChoice.DARK)) {
                    DmWorkspaceScreen(
                        campaign = campaign, database = handle.database, mediaBlobs = InMemoryMediaBlobStore(), platform = platform,
                        accountId = null, onSync = { DmSyncResult(synced = true) }, onExitToCampaigns = {}, onOpenAppSettings = {},
                    )
                }
            }
            waitForIdle()
            val heading = "🛡 Grupo"
            val before = onAllNodesWithText(heading)[0].getUnclippedBoundsInRoot()

            onAllNodesWithText("📝 Notas")[0].performClick()
            waitForIdle()
            onAllNodesWithText("Guardar nota")[0].assertExists()
            val after = onAllNodesWithText(heading)[0].getUnclippedBoundsInRoot()
            assertEquals(before, after, "the desk keeps its layout with the panel open")

            val roots = onAllNodes(isRoot()).fetchSemanticsNodes().size
            ImageIO.write(onAllNodes(isRoot())[roots - 1].captureToImage().toAwtImage(), "png", out.resolve("panel_sobre_la_mesa.png"))
            handle.close()
        }
}
