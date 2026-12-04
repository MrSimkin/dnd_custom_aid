package io.github.mrsimkin.dndcustomaid.shared.content

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.mrsimkin.dndcustomaid.shared.campaign.CampaignRepository
import io.github.mrsimkin.dndcustomaid.shared.db.AppDatabase
import io.github.mrsimkin.dndcustomaid.shared.hosted.DmContentSnapshotCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

/**
 * A clock is the campaign's, not the device's (2026-12-03): one started on the tablet has to be on
 * the App de PC after a sync, like a PNJ or a scene.
 */
class ClockContentTest {
    private fun scenario(block: (AppDatabase, Uuid) -> Unit) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        AppDatabase.Schema.create(driver)
        val database = AppDatabase(driver)
        val campaign = CampaignRepository(database).createCampaign("Serpiente Vieja")
        try { block(database, campaign.id) } finally { driver.close() }
    }

    @Test
    fun aClockIsSavedWithItsPartsAndWhatItHangsFrom() = scenario { database, campaignId ->
        val clocks = ClockContentRepository(database)

        val clock = clocks.create(campaignId, "La guardia sospecha", ClockPayload(segments = 6, owner = "Mercado viejo"), 100)

        assertEquals("La guardia sospecha", clock.item.displayName)
        assertEquals(6, clock.payload.segments)
        assertEquals(0, clock.payload.filled)
        assertEquals("Mercado viejo", clock.payload.owner)
        assertEquals(listOf("La guardia sospecha"), clocks.listCampaign(campaignId).map { it.item.displayName })
    }

    @Test
    fun itMovesOnePartAtATimeAndNeverPastItsEnds() = scenario { database, campaignId ->
        val clocks = ClockContentRepository(database)
        val id = clocks.create(campaignId, "El ritual avanza", ClockPayload(segments = 4), 100).item.identity.id

        repeat(6) { clocks.tick(id, 1, 200) }
        assertEquals(4, clocks.clock(id)?.payload?.filled, "no pasa de lleno")

        repeat(9) { clocks.tick(id, -1, 300) }
        assertEquals(0, clocks.clock(id)?.payload?.filled, "no baja de vacío")
    }

    @Test
    fun aDeletedClockLeavesTheListAndWaitsInTheTrash() = scenario { database, campaignId ->
        val clocks = ClockContentRepository(database)
        val clock = clocks.create(campaignId, "El ritual avanza", ClockPayload(), 100)

        clocks.tombstone(clock.item.identity.id, clock.item.identity.revision, 200)

        assertTrue(clocks.listCampaign(campaignId).isEmpty())
        assertEquals(
            "El ritual avanza",
            ContentTrash(database)
                .list(io.github.mrsimkin.dndcustomaid.shared.spine.ContentScope.Campaign(campaignId))
                .single().item.displayName,
        )
    }

    @Test
    fun itTravelsLikeTheRestOfWhatTheDmPrepares() = scenario { database, campaignId ->
        val clocks = ClockContentRepository(database)
        val clock = clocks.create(campaignId, "La guardia sospecha", ClockPayload(segments = 8, filled = 3), 100)
        val codec = DmContentSnapshotCodec(database)

        val document = codec.export(clock.item.identity.id)

        assertEquals("CLOCK", document?.content?.family)
        assertTrue(document!!.payload.toString().contains("\"filled\":3"), document.payload.toString())

        // What travels, read back on the other device, is the same clock.
        val other = ClockContentRepository(database)
        codec.applyHostedState(
            document.copy(content = document.content.copy(id = Uuid.random())),
            hostedDeletedAtEpochSeconds = null,
        )
        assertEquals(listOf(3, 3), other.listCampaign(campaignId).map { it.payload.filled })
    }

    @Test
    fun aClockWithNonsenseSizeIsRefused() {
        assertTrue(runCatching { ClockPayload(segments = 1) }.isFailure)
        assertTrue(runCatching { ClockPayload(segments = 4, filled = 5) }.isFailure)
    }
}
