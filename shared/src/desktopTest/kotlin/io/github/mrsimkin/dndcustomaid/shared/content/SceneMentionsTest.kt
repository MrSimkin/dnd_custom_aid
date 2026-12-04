package io.github.mrsimkin.dndcustomaid.shared.content

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.mrsimkin.dndcustomaid.shared.campaign.CampaignRepository
import io.github.mrsimkin.dndcustomaid.shared.db.AppDatabase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

/**
 * The owner's scenes name their PNJ and places without linking them (Windows walk of 2026-12-03).
 * One tap links what the scene names, and nothing it does not.
 */
class SceneMentionsTest {
    private fun scenario(block: (AppDatabase, Uuid) -> Unit) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        AppDatabase.Schema.create(driver)
        val database = AppDatabase(driver)
        val campaign = CampaignRepository(database).createCampaign("Serpiente Vieja")
        try { block(database, campaign.id) } finally { driver.close() }
    }

    @Test
    fun itFindsWhatTheSceneNamesPnjFirstAndLinksIt() = scenario { database, campaignId ->
        val npcs = NpcContentRepository(database)
        val places = PlaceContentRepository(database)
        val oren = npcs.createCampaign(campaignId, "Oren Tarsis", NpcPayload(), 10).item.identity.id
        npcs.createCampaign(campaignId, "Lio", NpcPayload(), 10)
        npcs.createCampaign(campaignId, "Hesper Vaun", NpcPayload(), 10)
        val decoro = places.createCampaign(campaignId, "El Decoro", PlacePayload(), 10).item.identity.id
        val scene = SceneContentRepository(database).createCampaign(
            campaignId,
            "Congreso sin togas",
            ScenePayload(purpose = "En El Decoro, Oren Tarsis interrumpe y Lio defiende su tesis."),
            10,
        ).item.identity.id
        val mentions = SceneMentions(database)

        assertEquals(listOf("Oren Tarsis", "El Decoro"), mentions.unlinked(scene).map { it.name })

        mentions.linkAll(scene)

        val links = ContentLinksRepository(database).links(scene)
        assertEquals(listOf(oren), links.npcIds)
        assertEquals(listOf(decoro), links.placeIds)
        assertTrue(mentions.unlinked(scene).isEmpty(), "lo enlazado ya no se ofrece")
    }

    @Test
    fun itKeepsWhatTheSceneAlreadyLinked() = scenario { database, campaignId ->
        val places = PlaceContentRepository(database)
        val npcs = NpcContentRepository(database)
        val first = places.createCampaign(campaignId, "Patio Húmedo", PlacePayload(), 10).item.identity.id
        val oren = npcs.createCampaign(campaignId, "Oren Tarsis", NpcPayload(), 10).item.identity.id
        val scene = SceneContentRepository(database).createCampaign(
            campaignId, "La llegada", ScenePayload(purpose = "Oren Tarsis llega tarde."), 10,
        ).item.identity.id
        ContentLinksRepository(database).save(scene, ContentLinks(placeIds = listOf(first)))

        SceneMentions(database).linkAll(scene)

        val links = ContentLinksRepository(database).links(scene)
        assertEquals(listOf(first), links.placeIds, "el lugar que ya tenía se queda")
        assertEquals(listOf(oren), links.npcIds)
    }

    @Test
    fun aOneWordNameIsNeverEnough() {
        assertTrue(!SceneMentions.namedIn("lio defiende su tesis", "Lio"))
        assertTrue(SceneMentions.namedIn("oren tarsis interrumpe", "Oren Tarsis"))
        assertTrue(!SceneMentions.namedIn("oren interrumpe", "Oren Tarsis"))
    }
}

/** The Mesa de Escena shows the PNJ a scene names even before anyone links them. */
class SceneIndexNamedTest {
    @Test
    fun aSceneSheetKnowsWhoItNamesAndDoesNotRepeatWhoIsLinked() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        AppDatabase.Schema.create(driver)
        val database = AppDatabase(driver)
        val campaignId = CampaignRepository(database).createCampaign("Serpiente Vieja").id
        val npcs = NpcContentRepository(database)
        npcs.createCampaign(campaignId, "Oren Tarsis", NpcPayload(), 10)
        val ysmera = npcs.createCampaign(campaignId, "Ysmera Vall", NpcPayload(), 10).item.identity.id
        npcs.createCampaign(campaignId, "Lio", NpcPayload(), 10)
        val scene = SceneContentRepository(database).createCampaign(
            campaignId,
            "Congreso sin togas",
            ScenePayload(purpose = "Oren Tarsis interrumpe; Ysmera Vall arbitra; Lio defiende su tesis."),
            10,
        ).item.identity.id
        ContentLinksRepository(database).save(scene, ContentLinks(npcIds = listOf(ysmera)))

        val index = io.github.mrsimkin.dndcustomaid.shared.dm.SceneIndex.load(database, campaignId)

        assertEquals(listOf("Oren Tarsis"), index.npcsNamedIn(scene).map { it.item.displayName }, "Ysmera ya está enlazada y Lio es una sola palabra")
        driver.close()
    }
}
