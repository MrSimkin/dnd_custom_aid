package io.github.mrsimkin.dndcustomaid.desktop

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import io.github.mrsimkin.dndcustomaid.dmui.DmSyncResult
import io.github.mrsimkin.dndcustomaid.dmui.DmWorkspaceScreen
import io.github.mrsimkin.dndcustomaid.shared.campaign.CampaignRepository
import io.github.mrsimkin.dndcustomaid.shared.character.CharacterRepository
import io.github.mrsimkin.dndcustomaid.shared.content.InMemoryMediaBlobStore
import io.github.mrsimkin.dndcustomaid.shared.db.DesktopDatabaseFactory
import io.github.mrsimkin.dndcustomaid.shared.dm.CombatEngine
import io.github.mrsimkin.dndcustomaid.shared.dm.DmCombatRepository
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Combat Desk as a tactical reminder (PRODUCT §10.4 and §11): temporary hit points, the
 * concentration reminder, what a condition does, and «Registro». The Desk is the same code on the
 * tablet and on Windows, so this drives the real screen.
 */
@OptIn(ExperimentalTestApi::class)
class DmCombatAssistantTest {
    @Test
    fun theDeskRemembersTheShieldTheConcentrationTheConditionsAndWhatHappened() =
        runDesktopComposeUiTest(width = 1500, height = 980) {
            val out = File("build/dm-desk-proofs").apply { mkdirs() }
            val dir = Files.createTempDirectory("dnd-custom-aid-combat-assistant-")
            val handle = DesktopDatabaseFactory(dir.resolve("combate.db").toFile()).create()
            val database = handle.database
            val campaign = CampaignRepository(database).createCampaign("Serpiente Vieja")
            CharacterRepository(database).createCharacter(campaign.id, "Arruk")

            // A fight already under way: one ogre, concentrating.
            val prepared = CombatEngine.addCustom(
                CombatEngine.new(campaign.id, "Puente", 10),
                "Ogro del taller",
                maxHp = 30,
                armorClass = 11,
            )
            val ogre = prepared.combatants.first().id
            val active = CombatEngine.start(
                CombatEngine.rollInitiative(CombatEngine.setConcentrating(prepared, ogre, true), Random(7)),
            )
            DmCombatRepository(database).save(active, 20)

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

            onAllNodesWithText("⚔ Puente")[0].performClick()
            waitForIdle()
            onAllNodesWithText("Ogro del taller")[0].performClick()
            waitForIdle()

            // The shield takes the first blow, and the real hit points stay put.
            onAllNodesWithText("Número")[0].performTextInput("5")
            onAllNodesWithText("PV temp")[0].performClick()
            waitForIdle()
            onAllNodesWithText("30 / 30 PV  +5 temp")[0].assertExists()
            onAllNodesWithText("Número")[0].performTextInput("8")
            onAllNodesWithText("Daño")[0].performClick()
            waitForIdle()
            onAllNodesWithText("27 / 30 PV")[0].assertExists()
            // Concentration: the App says what to roll and never rolls it.
            onAllNodesWithText("salvación de Constitución CD 10", substring = true)[0].assertExists()
            shot("k1_escudo_y_concentracion")
            onAllNodesWithText("Listo")[0].performClick()

            // A condition, and what it means, in the SRD's own words.
            onAllNodesWithText("Paralizado")[0].performClick()
            waitForIdle()
            onAllNodesWithText("Qué hacen estos estados", substring = true)[0].performClick()
            waitForIdle()
            onAllNodesWithText("incapacitada", substring = true)[0].assertExists()
            onAllNodesWithText("SRD 5.1, CC BY 4.0")[0].assertExists()
            shot("k2_que_hace_el_estado")

            // «Registro»: what happened, in order.
            val saved = DmCombatRepository(database).combat(active.id)!!
            assertEquals(
                listOf("Ogro del taller recibe 8 de daño", "Ogro del taller queda Paralizado"),
                saved.log.map { it.text },
            )
            assertTrue(saved.log.all { it.round == 1 }, "cada línea con su ronda: ${saved.log.map { it.round }}")
            assertEquals(5 - 5, saved.combatants.first().temporaryHp, "el escudo se gastó entero")
            assertEquals(27, saved.combatants.first().currentHp)
            onAllNodesWithText("Registro (2)", substring = true)[0].performClick()
            waitForIdle()
            onAllNodesWithText("Ronda 1 · Ogro del taller queda Paralizado")[0].assertExists()
            // «Ahora actúa» reminds what it carries when its turn comes.
            onAllNodesWithText("Paralizado · Concentración")[0].assertExists()
            shot("k3_registro")
            handle.close()
        }

    /**
     * Tablet walk of 0.7.0-preqa.7, held upright: the hit point buttons ran off the right edge, so
     * «+5» could not be reached and «Fijar PV» broke into one letter per line.
     */
    @Test
    fun onANarrowScreenEveryHitPointButtonStaysInReach() = runDesktopComposeUiTest(width = 800, height = 1250) {
        val dir = Files.createTempDirectory("dnd-custom-aid-combat-narrow-")
        val handle = DesktopDatabaseFactory(dir.resolve("combate.db").toFile()).create()
        val database = handle.database
        val campaign = CampaignRepository(database).createCampaign("Serpiente Vieja")
        val prepared = CombatEngine.addCustom(CombatEngine.new(campaign.id, "Puente", 10), "Ogro", maxHp = 68, armorClass = 11)
        DmCombatRepository(database).save(CombatEngine.start(CombatEngine.rollInitiative(prepared, Random(7))), 20)
        val platform = DesktopDmPlatform(DesktopDmKeyValueStore(dir.resolve("dm.properties").toFile()))
        setContent {
            DesktopAppTheme(DesktopPreferences(themeChoice = DesktopThemeChoice.DARK)) {
                DmWorkspaceScreen(
                    campaign = campaign, database = database, mediaBlobs = InMemoryMediaBlobStore(), platform = platform,
                    accountId = null, onSync = { DmSyncResult(synced = true) }, onExitToCampaigns = {}, onOpenAppSettings = {},
                )
            }
        }
        onAllNodesWithText("⚔ Puente")[0].performClick()
        waitForIdle()
        onAllNodesWithText("Ogro")[0].performClick()
        waitForIdle()

        listOf("+5", "Fijar PV", "PV temp").forEach { label ->
            val bounds = onAllNodesWithText(label)[0].getUnclippedBoundsInRoot()
            assertTrue(bounds.right <= 800.dp, "«$label» se sale por la derecha: ${bounds.right}")
            assertTrue(bounds.bottom - bounds.top <= 60.dp, "«$label» se parte en varias líneas: ${bounds.bottom - bounds.top}")
        }
        // «0» writes nothing in «Registro»: Daño and Curar wait for a real number; Fijar PV takes 0.
        onAllNodesWithText("Número")[0].performTextInput("0")
        waitForIdle()
        onAllNodesWithText("Daño")[0].assertIsNotEnabled()
        onAllNodesWithText("Curar")[0].assertIsNotEnabled()
        onAllNodesWithText("Fijar PV")[0].assertIsEnabled()
        handle.close()
    }
}
