package io.github.mrsimkin.dndcustomaid.shared.content

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.mrsimkin.dndcustomaid.shared.campaign.CampaignRepository
import io.github.mrsimkin.dndcustomaid.shared.db.AppDatabase
import io.github.mrsimkin.dndcustomaid.shared.spine.ContentScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

/**
 * «Copiar a otra campaña» (critical review, points 4 and 6). The copy is an independent object of
 * the other campaign: it keeps the content and its provenance, and from then on the two live their
 * own lives.
 */
class ContentCopyTest {
    private fun scenario(block: (AppDatabase, Uuid, Uuid) -> Unit) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        AppDatabase.Schema.create(driver)
        val database = AppDatabase(driver)
        val campaigns = CampaignRepository(database)
        val serpiente = campaigns.createCampaign("Serpiente Vieja")
        val otra = campaigns.createCampaign("Campus Celeste")
        try { block(database, serpiente.id, otra.id) } finally { driver.close() }
    }

    @Test
    fun theCopyKeepsTheContentAndSaysWhereItCameFrom() = scenario { database, from, to ->
        val npcs = NpcContentRepository(database)
        val barek = npcs.createCampaign(
            from,
            "Barek Surn",
            NpcPayload(conceptRole = "Capataz", secrets = "Falsea el conteo."),
            100,
        )

        val copied = ContentCopy(database).copy(barek.item.identity.id, to, nowEpochSeconds = 200)

        assertNotEquals(barek.item.identity.id, copied.item.identity.id, "es un objeto nuevo")
        assertEquals(ContentScope.Campaign(to), copied.item.identity.scope)
        assertEquals("Barek Surn", copied.item.displayName)
        assertEquals("Falsea el conteo.", npcs.npc(copied.item.identity.id)?.payload?.secrets)
        assertEquals(barek.item.identity.id, copied.item.identity.provenance?.sourceObjectId, "conserva de dónde vino")
    }

    @Test
    fun afterTheCopyTheTwoLiveTheirOwnLives() = scenario { database, from, to ->
        val npcs = NpcContentRepository(database)
        val barek = npcs.createCampaign(from, "Barek Surn", NpcPayload(conceptRole = "Capataz"), 100)
        val copied = ContentCopy(database).copy(barek.item.identity.id, to, nowEpochSeconds = 200)

        // Changing the copy never reaches the original.
        npcs.updatePayload(
            copied.item.identity.id,
            copied.item.identity.revision,
            NpcPayload(conceptRole = "Jefe de turno"),
            300,
        )
        assertEquals("Capataz", npcs.npc(barek.item.identity.id)?.payload?.conceptRole)
        assertEquals("Jefe de turno", npcs.npc(copied.item.identity.id)?.payload?.conceptRole)

        // Deleting the original never deletes the copy.
        val now = ReusableContentRepository(database).content(barek.item.identity.id)!!
        npcs.tombstone(now.identity.id, now.identity.revision, 400)
        assertTrue(ReusableContentRepository(database).listCampaign(to, ReusableContentFamily.NPC).size == 1)
    }

    @Test
    fun theCopyStartsWithoutTheLinksOfTheOtherCampaign() = scenario { database, from, to ->
        val npcs = NpcContentRepository(database)
        val places = PlaceContentRepository(database)
        val taller = places.createCampaign(from, "Taller", PlacePayload(summary = "Humo"), 100)
        val barek = npcs.createCampaign(from, "Barek Surn", NpcPayload(conceptRole = "Capataz"), 100)
        ContentLinksRepository(database).save(
            barek.item.identity.id,
            ContentLinks(placeIds = listOf(taller.item.identity.id)),
        )

        val copied = ContentCopy(database).copy(barek.item.identity.id, to, nowEpochSeconds = 200)

        assertTrue(
            ContentLinksRepository(database).links(copied.item.identity.id).placeIds.isEmpty(),
            "el taller vive en la otra campaña, así que la copia no lo apunta",
        )
    }

    @Test
    fun itRefusesToCopyIntoItsOwnCampaignAndOffersTheOthers() = scenario { database, from, to ->
        val barek = NpcContentRepository(database).createCampaign(from, "Barek Surn", NpcPayload(), 100)
        val copies = ContentCopy(database)

        assertTrue(runCatching { copies.copy(barek.item.identity.id, from, 200) }.isFailure)
        assertEquals(listOf(to), copies.otherCampaigns(barek.item.identity.id).map { it.id })
    }
}
