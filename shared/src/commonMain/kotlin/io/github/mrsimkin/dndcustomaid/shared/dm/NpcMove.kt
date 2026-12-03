package io.github.mrsimkin.dndcustomaid.shared.dm

import io.github.mrsimkin.dndcustomaid.shared.content.ContentLinksRepository
import io.github.mrsimkin.dndcustomaid.shared.content.ReusableContentFamily
import io.github.mrsimkin.dndcustomaid.shared.content.ReusableContentRepository
import io.github.mrsimkin.dndcustomaid.shared.db.AppDatabase
import kotlin.uuid.Uuid

/*
 * «Ahora está en…» (Mesa de Escena, 2026-12-03). Where a PNJ is can be written on either side: the
 * PNJ's own «dónde está», or the place's «quién atiende». Found in the Windows walk of 2026-12-03:
 * moving a PNJ only changed its own side, so the place it left still named it and the sheet showed
 * it in two places at once.
 *
 * A move therefore changes both sides: the PNJ points at its new place (or zone, or nowhere), and
 * no other place or zone of the campaign keeps it among the ones who are there.
 */
object NpcMove {
    /** Moves [npcId] to [targetId] — a place or a zone of [campaignId] — or to nowhere when null. */
    fun move(database: AppDatabase, campaignId: Uuid, npcId: Uuid, targetId: Uuid?) {
        val content = ReusableContentRepository(database)
        val links = ContentLinksRepository(database)
        val places = content.listCampaign(campaignId, ReusableContentFamily.PLACE).map { it.identity.id }.toSet()
        val zones = content.listCampaign(campaignId, ReusableContentFamily.ZONE).map { it.identity.id }.toSet()
        require(targetId == null || targetId in places || targetId in zones) {
            "Ese sitio no es un lugar ni una zona de esta campaña."
        }

        database.transaction {
            val own = links.links(npcId)
            links.save(
                npcId,
                own.copy(
                    placeIds = listOfNotNull(targetId?.takeIf { it in places }),
                    zoneIds = listOfNotNull(targetId?.takeIf { it in zones }),
                ),
            )
            // The place or zone it left must stop naming it, or it shows in two places at once.
            (places + zones).filter { it != targetId }.forEach { where ->
                val there = links.links(where)
                if (npcId in there.npcIds) links.save(where, there.copy(npcIds = there.npcIds - npcId))
            }
        }
    }
}
