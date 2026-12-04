package io.github.mrsimkin.dndcustomaid.desktop

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import io.github.mrsimkin.dndcustomaid.dmui.DeskContext
import io.github.mrsimkin.dndcustomaid.dmui.LocalDeskContext
import io.github.mrsimkin.dndcustomaid.dmui.LocalDmPlatform
import io.github.mrsimkin.dndcustomaid.dmui.NotesPanel
import io.github.mrsimkin.dndcustomaid.dmui.notesHereFirst
import io.github.mrsimkin.dndcustomaid.shared.campaign.CampaignRepository
import io.github.mrsimkin.dndcustomaid.shared.content.NoteContentRepository
import io.github.mrsimkin.dndcustomaid.shared.content.NoteContextKind
import io.github.mrsimkin.dndcustomaid.shared.content.NotePayload
import io.github.mrsimkin.dndcustomaid.shared.db.DesktopDatabaseFactory
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.uuid.Uuid

/** 2026-12-04: with a scene open, its notes come first and can be read alone. */
@OptIn(ExperimentalTestApi::class)
class DmNotesHereTest {
    @Test
    fun theNotesOfWhatIsOpenComeFirstAndCanBeReadAlone() = runDesktopComposeUiTest(width = 900, height = 900) {
        val dir = Files.createTempDirectory("dnd-custom-aid-notes-here-")
        val handle = DesktopDatabaseFactory(dir.resolve("notes.db").toFile()).create()
        val campaign = CampaignRepository(handle.database).createCampaign("Serpiente Vieja")
        val repo = NoteContentRepository(handle.database)
        val scene = Uuid.random()
        repo.create(campaign.id, NotePayload("El guardia aceptó el soborno.", NoteContextKind.CAMPAIGN, null, campaign.name), 100)
        repo.create(campaign.id, NotePayload("Los PJ no abrieron el cofre.", NoteContextKind.SCENE, scene, "La emboscada"), 200)

        val ordered = notesHereFirst(repo.listCampaign(campaign.id), scene)
        assertEquals("Los PJ no abrieron el cofre.", ordered.first().payload.text)

        setContent {
            CompositionLocalProvider(LocalDmPlatform provides DesktopDmPlatform(DesktopDmKeyValueStore(dir.resolve("dm.properties").toFile())), LocalDeskContext provides mutableStateOf(DeskContext(NoteContextKind.SCENE, scene, "La emboscada"))) {
                NotesPanel(campaign, handle.database, 0) {}
            }
        }
        onNodeWithText("El guardia aceptó el soborno.").assertExists()
        onNodeWithText("Solo de La emboscada (1)").performClick()
        waitForIdle()
        onNodeWithText("Los PJ no abrieron el cofre.").assertExists()
        assertEquals(0, onAllNodesWithText("El guardia aceptó el soborno.").fetchSemanticsNodes().size)
        handle.close()
    }
}
