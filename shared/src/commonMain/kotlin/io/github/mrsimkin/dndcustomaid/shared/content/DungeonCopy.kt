package io.github.mrsimkin.dndcustomaid.shared.content

import io.github.mrsimkin.dndcustomaid.shared.db.AppDatabase
import io.github.mrsimkin.dndcustomaid.shared.spine.ContentScope
import kotlin.uuid.Uuid

/*
 * A dungeon is its zones (2026-12-04). «Copiar a otra campaña» and «Duplicar» copied the dungeon
 * object alone, so the copy arrived as an empty plan: the zones stayed behind, pointing at the
 * original. A dungeon now travels whole — every zone, where it sits on the plan, and the passages
 * between them, re-pointed at the new zones.
 *
 * Into another campaign the zones lose their encounters (those live in the other campaign); a
 * duplicate in the same campaign keeps them.
 */
class DungeonCopy(
    private val database: AppDatabase,
    private val content: ReusableContentRepository = ReusableContentRepository(database),
    private val copies: ContentCopy = ContentCopy(database, content),
    private val links: ContentLinksRepository = ContentLinksRepository(database),
    private val dungeons: DungeonContentRepository = DungeonContentRepository(database, content),
) {
    /** Copies the dungeon and its zones into [campaignId]; answers the new dungeon. */
    fun copyTo(dungeonId: Uuid, campaignId: Uuid, nowEpochSeconds: Long): ReusableContentItem {
        val (_, members) = sourceOf(dungeonId)
        var result: ReusableContentItem? = null
        database.transaction {
            val copied = copies.copy(dungeonId, campaignId, nowEpochSeconds).item
            carryZones(members, copied, nowEpochSeconds, keepEncounters = false) { zoneId ->
                copies.copy(zoneId, campaignId, nowEpochSeconds).item
            }
            result = copied
        }
        return checkNotNull(result)
    }

    /** The same dungeon again, here, with its zones; answers the new dungeon. */
    fun duplicate(dungeonId: Uuid, nowEpochSeconds: Long): ReusableContentItem {
        val (_, members) = sourceOf(dungeonId)
        var result: ReusableContentItem? = null
        database.transaction {
            val copied = copies.duplicate(dungeonId, nowEpochSeconds)
            carryZones(members, copied, nowEpochSeconds, keepEncounters = true) { zoneId ->
                // A zone of the copy keeps its own name: «(copia)» belongs to the dungeon, not to
                // every one of its rooms.
                val zone = copies.duplicate(zoneId, nowEpochSeconds)
                val original = content.content(zoneId)?.displayName ?: zone.displayName
                database.reusableContentQueries.updateReusableContentName(original, nowEpochSeconds, zone.identity.id.toString())
                content.content(zone.identity.id) ?: zone
            }
            result = copied
        }
        return checkNotNull(result)
    }

    private fun sourceOf(dungeonId: Uuid): Pair<DungeonContent, List<DungeonPlanZone>> {
        val source = requireNotNull(dungeons.dungeon(dungeonId)) { "Ese dungeon ya no está en este aparato." }
        val campaignId = requireNotNull((source.item.identity.scope as? ContentScope.Campaign)?.campaignId) {
            "Solo se copian los dungeons de una campaña."
        }
        return source to dungeons.zonesOf(campaignId, source)
    }

    /** Copies every zone, then points each at the new dungeon and its passages at the new zones. */
    private fun carryZones(
        members: List<DungeonPlanZone>,
        dungeon: ReusableContentItem,
        nowEpochSeconds: Long,
        keepEncounters: Boolean,
        copyZone: (Uuid) -> ReusableContentItem,
    ) {
        val newIds = members.associate { member -> member.zone.identity.id to copyZone(member.zone.identity.id).identity.id }
        members.forEach { member ->
            val old = member.links
            links.save(
                newIds.getValue(member.zone.identity.id),
                ContentLinks(
                    dungeon = dungeon.displayName,
                    dungeonId = dungeon.identity.id,
                    diagramX = old.diagramX,
                    diagramY = old.diagramY,
                    passages = old.passages.mapNotNull { passage ->
                        newIds[passage.toZoneId]?.let { passage.copy(toZoneId = it) }
                    },
                    encounterIds = if (keepEncounters) old.encounterIds else emptyList(),
                    mapHandoutId = if (keepEncounters) old.mapHandoutId else null,
                ),
            )
        }
    }
}
