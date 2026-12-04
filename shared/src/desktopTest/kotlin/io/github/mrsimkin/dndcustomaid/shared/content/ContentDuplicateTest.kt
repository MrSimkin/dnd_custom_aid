package io.github.mrsimkin.dndcustomaid.shared.content

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.mrsimkin.dndcustomaid.shared.campaign.CampaignRepository
import io.github.mrsimkin.dndcustomaid.shared.db.AppDatabase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.uuid.Uuid

/** «Duplicar»: the same sheet again, here, as the starting point for a variant. */
class ContentDuplicateTest {
    private fun scenario(block: (AppDatabase, Uuid) -> Unit) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        AppDatabase.Schema.create(driver)
        val database = AppDatabase(driver)
        val campaign = CampaignRepository(database).createCampaign("Serpiente Vieja")
        try { block(database, campaign.id) } finally { driver.close() }
    }

    @Test
    fun theDuplicateKeepsTheContentAndItsLinksAndSaysItIsACopy() = scenario { database, campaignId ->
        val places = PlaceContentRepository(database)
        val npcs = NpcContentRepository(database)
        val taller = places.createCampaign(campaignId, "Taller", PlacePayload(summary = "Humo"), 100)
        val barek = npcs.createCampaign(campaignId, "Barek Surn", NpcPayload(conceptRole = "Capataz"), 100)
        ContentLinksRepository(database).save(
            barek.item.identity.id,
            ContentLinks(placeIds = listOf(taller.item.identity.id)),
        )

        val copy = ContentCopy(database).duplicate(barek.item.identity.id, nowEpochSeconds = 200)

        assertNotEquals(barek.item.identity.id, copy.identity.id)
        assertEquals("Barek Surn (copia)", copy.displayName)
        assertEquals("Capataz", npcs.npc(copy.identity.id)?.payload?.conceptRole)
        assertEquals(
            listOf(taller.item.identity.id),
            ContentLinksRepository(database).links(copy.identity.id).placeIds,
            "en la misma campaña, lo que apuntaba sigue valiendo",
        )
    }

    @Test
    fun duplicatingTheDuplicateCountsInsteadOfPilingUpCopias() = scenario { database, campaignId ->
        val npcs = NpcContentRepository(database)
        val barek = npcs.createCampaign(campaignId, "Barek Surn", NpcPayload(), 100)
        val copies = ContentCopy(database)

        val first = copies.duplicate(barek.item.identity.id, 200)
        val second = copies.duplicate(first.identity.id, 300)
        val third = copies.duplicate(barek.item.identity.id, 400)

        assertEquals("Barek Surn (copia)", first.displayName)
        assertEquals("Barek Surn (copia 2)", second.displayName)
        assertEquals("Barek Surn (copia 3)", third.displayName)
    }
}
