package io.github.mrsimkin.dndcustomaid.desktop

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import io.github.mrsimkin.dndcustomaid.dmui.DmSyncResult
import io.github.mrsimkin.dndcustomaid.dmui.DmWorkspaceScreen
import io.github.mrsimkin.dndcustomaid.shared.campaign.CampaignRepository
import io.github.mrsimkin.dndcustomaid.shared.content.ClockContentRepository
import io.github.mrsimkin.dndcustomaid.shared.content.InMemoryMediaBlobStore
import io.github.mrsimkin.dndcustomaid.shared.db.DesktopDatabaseFactory
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A clock is the campaign's, not the device's (2026-12-03). This drives the real panel — the same
 * one the tablet shows — and checks that what it writes is campaign content, so a sync carries it.
 */
@OptIn(ExperimentalTestApi::class)
class DmClocksTest {
    @Test
    fun aClockMadeAtTheTableBelongsToTheCampaignAndShowsOnTheEscritorio() =
        runDesktopComposeUiTest(width = 1500, height = 980) {
            val out = File("build/dm-desk-proofs").apply { mkdirs() }
            val dir = Files.createTempDirectory("dnd-custom-aid-clocks-")
            val handle = DesktopDatabaseFactory(dir.resolve("relojes.db").toFile()).create()
            val database = handle.database
            val campaign = CampaignRepository(database).createCampaign("Serpiente Vieja")
            val platform = DesktopDmPlatform(DesktopDmKeyValueStore(dir.resolve("dm.properties").toFile()))

            setContent {
                DesktopAppTheme(DesktopPreferences(themeChoice = DesktopThemeChoice.DARK)) {
                    DmWorkspaceScreen(
                        campaign = campaign, database = database, mediaBlobs = InMemoryMediaBlobStore(), platform = platform,
                        accountId = null, onSync = { DmSyncResult(synced = true) }, onExitToCampaigns = {}, onOpenAppSettings = {},
                    )
                }
            }
            fun shot(name: String) {
                waitForIdle()
                val roots = onAllNodes(isRoot()).fetchSemanticsNodes().size
                ImageIO.write(onAllNodes(isRoot())[roots - 1].captureToImage().toAwtImage(), "png", out.resolve("$name.png"))
            }

            onAllNodesWithText("⏱ Relojes")[0].performClick()
            waitForIdle()
            onAllNodesWithText("Reloj nuevo")[0].performTextInput("La guardia sospecha")
            onAllNodesWithText("Agregar reloj")[0].performClick()
            waitForIdle()

            // It is campaign content, so it is what a sync carries.
            val clocks = ClockContentRepository(database)
            val saved = clocks.listCampaign(campaign.id).single()
            assertEquals("La guardia sospecha", saved.item.displayName)
            assertEquals(4, saved.payload.segments)
            assertEquals(0, saved.payload.filled)

            // Moving it writes to the campaign too.
            onAllNodesWithText("+")[0].performClick()
            waitForIdle()
            onAllNodesWithText("+")[0].performClick()
            waitForIdle()
            assertEquals(2, clocks.listCampaign(campaign.id).single().payload.filled)
            shot("c1_reloj_de_campana")

            // Past its half it is «Está por pasar» on the Escritorio.
            onAllNodesWithText("🏠 Escritorio")[0].performClick()
            waitForIdle()
            onAllNodesWithText("Está por pasar")[0].assertExists()
            onAllNodesWithText("La guardia sospecha 2/4")[0].assertExists()
            shot("c2_esta_por_pasar")
            handle.close()
        }
}
