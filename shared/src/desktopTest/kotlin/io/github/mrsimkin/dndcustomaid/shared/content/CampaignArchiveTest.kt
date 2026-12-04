package io.github.mrsimkin.dndcustomaid.shared.content

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.mrsimkin.dndcustomaid.shared.campaign.CampaignRepository
import io.github.mrsimkin.dndcustomaid.shared.character.CharacterRepository
import io.github.mrsimkin.dndcustomaid.shared.db.AppDatabase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

/**
 * Owner, 2026-11-18 («D»): a campaign can be saved to a file and brought back, on this computer or
 * on another one, with its content, its links and its PCs.
 */
class CampaignArchiveTest {
    private fun database(block: (AppDatabase) -> Unit) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        AppDatabase.Schema.create(driver)
        try { block(AppDatabase(driver)) } finally { driver.close() }
    }

    private fun fill(database: AppDatabase): Uuid {
        val campaign = CampaignRepository(database).createCampaign("Serpiente Vieja")
        val npcs = NpcContentRepository(database)
        val places = PlaceContentRepository(database)
        val barek = npcs.createCampaign(campaign.id, "Barek Surn", NpcPayload(conceptRole = "Capataz", secrets = "Falsea el conteo."), 100)
        val shop = places.createCampaign(campaign.id, "Punta y Compás", PlacePayload(summary = "Tienda de instrumentos"), 100)
        ContentLinksRepository(database).save(shop.item.identity.id, ContentLinks(npcIds = listOf(barek.item.identity.id)))
        CharacterRepository(database).createCharacter(campaign.id, "Arruk")
        return campaign.id
    }

    @Test
    fun aFileThatIsNotACopySaysSoInWords() {
        // Not JSON, JSON of another shape, an empty file and a copy of another program.
        listOf("hola", "{\"nombre\": 3}", "", "[1, 2, 3]").forEach { text ->
            val error = runCatching { parseCampaignArchive(text) }.exceptionOrNull()
            assertEquals("Ese archivo no es una copia de seguridad de la App, o está dañado.", error?.message, "con «$text»")
        }
    }

    @Test
    fun aCopyHoldsWhatTheCampaignHas() = database { database ->
        val campaignId = fill(database)

        val archive = CampaignArchiveService(database).save(campaignId, nowEpochSeconds = 500)

        assertEquals("Serpiente Vieja", archive.campaignName)
        assertEquals(2, archive.content.size)
        assertEquals(1, archive.characters.size)
        assertTrue(archive.spanishSummary().contains("1 PNJ"), archive.spanishSummary())
        val text = writeCampaignArchive(archive)
        assertEquals(archive, parseCampaignArchive(text), "the file reads back the same")
    }

    /** 2026-12-04: the campaign's clocks are content now, so a copy must carry them too. */
    @Test
    fun theCampaignsClocksGoInTheCopyAndComeBack() = database { source ->
        val campaignId = CampaignRepository(source).createCampaign("Serpiente Vieja").id
        ClockContentRepository(source).create(campaignId, "La guardia sospecha", ClockPayload(segments = 6, filled = 4), 100)
        val archive = CampaignArchiveService(source).save(campaignId, nowEpochSeconds = 500)

        assertTrue(archive.spanishSummary().contains("1 reloj"), archive.spanishSummary())

        database { target ->
            val fresh = CampaignRepository(target).createCampaign("Copia")
            CampaignArchiveService(target).restoreInto(parseCampaignArchive(writeCampaignArchive(archive)), fresh.id, 900)
            val clock = ClockContentRepository(target).listCampaign(fresh.id).single()
            assertEquals("La guardia sospecha", clock.item.displayName)
            assertEquals(4, clock.payload.filled)
            assertEquals(6, clock.payload.segments)
        }
    }

    @Test
    fun anotherComputerGetsTheCampaignWithItsLinks() = database { source ->
        val campaignId = fill(source)
        val archive = CampaignArchiveService(source).save(campaignId, nowEpochSeconds = 500)
        val text = writeCampaignArchive(archive)

        database { target ->
            val fresh = CampaignRepository(target).createCampaign("Serpiente Vieja (copia)")
            val report = CampaignArchiveService(target).restoreInto(parseCampaignArchive(text), fresh.id, 900)

            assertEquals(2, report.restored)
            assertEquals(1, report.characters)
            assertTrue(report.problems.isEmpty(), report.problems.toString())

            val content = ReusableContentRepository(target)
            val npc = content.listCampaign(fresh.id, ReusableContentFamily.NPC).single()
            val place = content.listCampaign(fresh.id, ReusableContentFamily.PLACE).single()
            assertEquals("Barek Surn", npc.displayName)
            assertEquals("Falsea el conteo.", NpcContentRepository(target).npc(npc.identity.id)?.payload?.secrets)
            assertEquals(
                listOf(npc.identity.id),
                ContentLinksRepository(target).links(place.identity.id).npcIds,
                "the place points at the PNJ of this computer",
            )
            assertEquals("Arruk", CharacterRepository(target).listCharacters(fresh.id).single().name)
        }
    }

    @Test
    fun recoveringTwiceNeverOverwritesWhatIsAlreadyThere() = database { database ->
        val campaignId = fill(database)
        val archive = CampaignArchiveService(database).save(campaignId, nowEpochSeconds = 500)
        val service = CampaignArchiveService(database)

        service.restoreInto(archive, campaignId, 900)
        val afterFirst = ReusableContentRepository(database).listCampaign(campaignId, ReusableContentFamily.NPC)
        service.restoreInto(archive, campaignId, 1_000)
        val afterSecond = ReusableContentRepository(database).listCampaign(campaignId, ReusableContentFamily.NPC)

        assertEquals(2, afterFirst.size, "the copy is added, the original stays")
        assertEquals(3, afterSecond.size)
        assertNotEquals(afterFirst.map { it.identity.id }.toSet(), afterSecond.map { it.identity.id }.toSet())
    }

    /**
     * Solidity, 2026-12-04: the recovery runs in one transaction and every piece in its own one
     * inside it. One damaged piece must not take the others with it: what the report says came back
     * must really be there.
     */
    @Test
    fun oneDamagedPieceDoesNotLoseTheRest() = database { database ->
        val campaignId = fill(database)
        val archive = CampaignArchiveService(database).save(campaignId, nowEpochSeconds = 500)
        // A hand-edited copy: the place carries the PNJ's id, so it clashes with it once inside
        // the database, where the recovery used to be undone whole.
        val npc = archive.content.single { it.content.family == "NPC" }
        val damaged = archive.copy(
            content = listOf(npc) + archive.content.filter { it !== npc }.map { it.copy(content = it.content.copy(id = npc.content.id)) },
        )
        val other = CampaignRepository(database).createCampaign("Otra mesa")

        val report = CampaignArchiveService(database).restoreInto(damaged, other.id, nowEpochSeconds = 600)

        assertEquals(1, report.problems.size, report.problems.toString())
        assertEquals(1, report.restored)
        assertEquals(1, report.characters)
        assertEquals(1, ReusableContentRepository(database).listCampaign(other.id).size, "the other object is really there")
        assertEquals(1, CharacterRepository(database).listCharacters(other.id).size, "and so is the PC")
    }

    @Test
    fun aFileThatIsNotACopyIsRefusedWithPlainWords() = database { _ ->
        val problem = runCatching { parseCampaignArchive("""{"format":"otra-cosa","version":1,"campaignName":"x","savedAtEpochSeconds":1}""") }
        assertTrue(problem.isFailure)
        assertTrue(problem.exceptionOrNull()?.message?.contains("no es una copia") == true, problem.exceptionOrNull()?.message.orEmpty())
    }
}
