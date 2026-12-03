package io.github.mrsimkin.dndcustomaid.shared.dm

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.mrsimkin.dndcustomaid.shared.campaign.CampaignRepository
import io.github.mrsimkin.dndcustomaid.shared.content.ContentLinks
import io.github.mrsimkin.dndcustomaid.shared.content.ContentLinksRepository
import io.github.mrsimkin.dndcustomaid.shared.content.NpcContentRepository
import io.github.mrsimkin.dndcustomaid.shared.content.NpcPayload
import io.github.mrsimkin.dndcustomaid.shared.content.PlaceContentRepository
import io.github.mrsimkin.dndcustomaid.shared.content.PlacePayload
import io.github.mrsimkin.dndcustomaid.shared.content.ZoneContentRepository
import io.github.mrsimkin.dndcustomaid.shared.content.ZonePayload
import io.github.mrsimkin.dndcustomaid.shared.db.AppDatabase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

/**
 * Windows walk of 2026-12-03: after «Ahora está en…» the PNJ showed in its new place *and* in the
 * one it left, because the old place still listed it among «quién atiende».
 */
class NpcMoveTest {
    private fun scenario(block: (AppDatabase, Uuid) -> Unit) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        AppDatabase.Schema.create(driver)
        val database = AppDatabase(driver)
        val campaign = CampaignRepository(database).createCampaign("Serpiente Vieja")
        try { block(database, campaign.id) } finally { driver.close() }
    }

    @Test
    fun aMovedPnjIsInOnePlaceOnlyEvenWhenTheOldPlaceNamedIt() = scenario { database, campaignId ->
        val places = PlaceContentRepository(database)
        val links = ContentLinksRepository(database)
        val cortinas = places.createCampaign(campaignId, "Las Cortinas de Vapor", PlacePayload(), 10).item.identity.id
        val patio = places.createCampaign(campaignId, "Patio de rieles", PlacePayload(), 10).item.identity.id
        val bellor = NpcContentRepository(database).createCampaign(campaignId, "Bellor Drast", NpcPayload(), 10)
        val id = bellor.item.identity.id
        // As the owner's set has it: the place names the PNJ, the PNJ names the place.
        links.save(cortinas, ContentLinks(npcIds = listOf(id)))
        links.save(id, ContentLinks(placeIds = listOf(cortinas), groups = listOf("Personal de los baños")))

        NpcMove.move(database, campaignId, id, patio)

        val index = SceneIndex.load(database, campaignId)
        assertEquals(listOf("Patio de rieles"), index.whereIs(index.npc(id)!!), "solo en el sitio nuevo")
        assertEquals(emptyList(), links.links(cortinas).npcIds, "el sitio viejo ya no lo nombra")
        assertEquals(listOf("Personal de los baños"), links.links(id).groups, "lo demás del PNJ no se toca")
    }

    @Test
    fun aZoneWorksLikeAPlaceAndNowhereEmptiesBothSides() = scenario { database, campaignId ->
        val zones = ZoneContentRepository(database)
        val links = ContentLinksRepository(database)
        val patio = zones.createCampaign(campaignId, "3. Patio de rieles", ZonePayload(), 10).item.identity.id
        val bellor = NpcContentRepository(database).createCampaign(campaignId, "Bellor Drast", NpcPayload(), 10).item.identity.id

        NpcMove.move(database, campaignId, bellor, patio)
        assertEquals(listOf(patio), links.links(bellor).zoneIds)
        assertTrue(links.links(bellor).placeIds.isEmpty())

        NpcMove.move(database, campaignId, bellor, null)
        assertTrue(links.links(bellor).zoneIds.isEmpty() && links.links(bellor).placeIds.isEmpty())
    }

    @Test
    fun somethingThatIsNotAPlaceIsRefused() = scenario { database, campaignId ->
        val bellor = NpcContentRepository(database).createCampaign(campaignId, "Bellor Drast", NpcPayload(), 10).item.identity.id
        val other = NpcContentRepository(database).createCampaign(campaignId, "Otro PNJ", NpcPayload(), 10).item.identity.id

        assertTrue(runCatching { NpcMove.move(database, campaignId, bellor, other) }.isFailure)
    }
}
