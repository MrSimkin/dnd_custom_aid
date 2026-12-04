package io.github.mrsimkin.dndcustomaid.shared.content

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.mrsimkin.dndcustomaid.shared.campaign.CampaignRepository
import io.github.mrsimkin.dndcustomaid.shared.db.AppDatabase
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Solidity, 2026-12-04: the Windows editors show these messages as they are. Erasing a PNJ's name
 * and saving said «NPC display name must not be blank.»; it says what to do, in Spanish.
 */
class EmptyNameMessagesTest {
    private fun database(block: (AppDatabase) -> Unit) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        AppDatabase.Schema.create(driver)
        try { block(AppDatabase(driver)) } finally { driver.close() }
    }

    @Test
    fun erasingANameAndSavingSaysWhatToDo() = database { database ->
        val campaignId = CampaignRepository(database).createCampaign("Serpiente Vieja").id
        val npcs = NpcContentRepository(database)
        val barek = npcs.createCampaign(campaignId, "Barek Surn", NpcPayload(), 10)
        val error = runCatching { npcs.update(barek.item.identity.id, barek.item.identity.revision, "   ", barek.payload, 20) }.exceptionOrNull()
        assertEquals("Falta el nombre: escribe uno antes de guardar.", error?.message)

        val note = runCatching { NoteContentRepository(database).create(campaignId, NotePayload(text = "  "), 30) }.exceptionOrNull()
        assertEquals("La nota está vacía: escribe algo antes de guardar.", note?.message)
    }
}
