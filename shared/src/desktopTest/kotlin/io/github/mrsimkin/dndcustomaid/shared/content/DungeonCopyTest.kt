package io.github.mrsimkin.dndcustomaid.shared.content

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.mrsimkin.dndcustomaid.shared.campaign.CampaignRepository
import io.github.mrsimkin.dndcustomaid.shared.db.AppDatabase
import io.github.mrsimkin.dndcustomaid.shared.spine.ContentScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

/** A dungeon is its zones: copying or duplicating it must bring them, with their passages. */
class DungeonCopyTest {
    private class World(val database: AppDatabase, val from: Uuid, val to: Uuid, val dungeon: DungeonContent, val zoneIds: List<Uuid>)

    private fun world(block: (World) -> Unit) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        AppDatabase.Schema.create(driver)
        val database = AppDatabase(driver)
        val campaigns = CampaignRepository(database)
        val from = campaigns.createCampaign("Serpiente Vieja").id
        val to = campaigns.createCampaign("Campus Celeste").id
        val dungeons = DungeonContentRepository(database)
        val torre = dungeons.create(from, "La Torre", DungeonPayload(summary = "Trece zonas."), 10)
        val atrio = dungeons.addZone(from, torre, "1. Atrio", 0.2, 0.1, 10).item.identity.id
        val patio = dungeons.addZone(from, torre, "2. Patio", 0.6, 0.3, 10).item.identity.id
        val links = ContentLinksRepository(database)
        links.save(atrio, links.links(atrio).copy(passages = listOf(ZonePassage(patio, secret = true, label = "trampilla"))))
        val encounter = EncounterContentRepository(database).createCampaign(from, "Patrulla", EncounterPayload(), 10).item.identity.id
        links.save(patio, links.links(patio).copy(encounterIds = listOf(encounter)))
        try {
            block(World(database, from, to, dungeons.dungeon(torre.item.identity.id)!!, listOf(atrio, patio)))
        } finally {
            driver.close()
        }
    }

    private fun zonesOf(w: World, campaign: Uuid, dungeonId: Uuid): List<DungeonPlanZone> {
        val dungeons = DungeonContentRepository(w.database)
        return dungeons.zonesOf(campaign, dungeons.dungeon(dungeonId)!!)
    }

    @Test
    fun aDungeonCopiedToAnotherCampaignArrivesWithItsZonesAndPassages() = world { w ->
        val copy = DungeonCopy(w.database).copyTo(w.dungeon.item.identity.id, w.to, 200)

        assertEquals(ContentScope.Campaign(w.to), copy.identity.scope)
        val zones = zonesOf(w, w.to, copy.identity.id)
        assertEquals(listOf("1. Atrio", "2. Patio"), zones.map { it.zone.displayName })
        assertTrue(zones.none { it.zone.identity.id in w.zoneIds }, "las zonas son nuevas")
        val atrio = zones.first { it.zone.displayName == "1. Atrio" }
        val patio = zones.first { it.zone.displayName == "2. Patio" }
        assertEquals(0.2, atrio.links.diagramX)
        assertEquals(listOf(patio.zone.identity.id), atrio.links.passages.map { it.toZoneId }, "el pasaje apunta a la zona nueva")
        assertTrue(atrio.links.passages.single().secret)
        assertTrue(patio.links.encounterIds.isEmpty(), "el encuentro vive en la otra campaña")
        // The original is untouched.
        assertEquals(2, zonesOf(w, w.from, w.dungeon.item.identity.id).size)
    }

    @Test
    fun aDuplicateKeepsItsZonesNamesAndEncounters() = world { w ->
        val copy = DungeonCopy(w.database).duplicate(w.dungeon.item.identity.id, 200)

        assertEquals("La Torre (copia)", copy.displayName)
        val zones = zonesOf(w, w.from, copy.identity.id)
        assertEquals(listOf("1. Atrio", "2. Patio"), zones.map { it.zone.displayName }, "«(copia)» es del dungeon, no de cada sala")
        assertEquals(1, zones.first { it.zone.displayName == "2. Patio" }.links.encounterIds.size)
        assertEquals(2, zonesOf(w, w.from, w.dungeon.item.identity.id).size, "el original conserva las suyas")
    }
}
