package io.github.mrsimkin.dndcustomaid.shared.content

import io.github.mrsimkin.dndcustomaid.shared.db.AppDatabase
import io.github.mrsimkin.dndcustomaid.shared.spine.Revision
import io.github.mrsimkin.dndcustomaid.shared.spine.RevisionDecision
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.uuid.Uuid

/*
 * The campaign's clocks (2026-12-03). A clock counts something that is coming: «La guardia
 * sospecha», «El ritual avanza». Until now they were kept in the device's own settings, so a clock
 * the DM started on the tablet did not exist on the App de PC and was lost when the device changed.
 *
 * A clock is the campaign's, like a PNJ or a scene, so it is DM content (family CLOCK) and travels
 * with everything else. The clocks of a dungeon run are a different thing and stay inside their
 * dungeon: those belong to that run, not to the campaign.
 */

@Serializable
data class ClockPayload(
    val segments: Int = 4,
    val filled: Int = 0,
    /** What it hangs from, in the DM's words: a place, a scene, or the campaign. */
    val owner: String = "",
) {
    init {
        require(segments in 2..12) { "Un reloj tiene entre 2 y 12 partes." }
        require(filled in 0..segments) { "Un reloj no puede estar más que lleno." }
    }
}

@Serializable
data class ClockContent(
    val item: ReusableContentItem,
    val payload: ClockPayload,
) {
    init {
        require(item.family == ReusableContentFamily.CLOCK) { "ClockContent must wrap CLOCK reusable content." }
    }
}

class ClockContentRepository(
    private val database: AppDatabase,
    private val reusableContent: ReusableContentRepository = ReusableContentRepository(database),
) {
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    fun create(
        campaignId: Uuid,
        name: String,
        payload: ClockPayload,
        nowEpochSeconds: Long,
        id: Uuid = Uuid.random(),
    ): ClockContent {
        require(name.isNotBlank()) { "Un reloj necesita un nombre." }
        var result: ClockContent? = null
        database.transaction {
            val item = reusableContent.createCampaign(campaignId, ReusableContentFamily.CLOCK, name, nowEpochSeconds, id)
            insertPayload(item.identity.id, payload)
            result = ClockContent(item, payload)
        }
        return checkNotNull(result)
    }

    fun clock(id: Uuid, includeDeleted: Boolean = false): ClockContent? {
        val item = reusableContent.content(id, includeDeleted) ?: return null
        if (item.family != ReusableContentFamily.CLOCK) return null
        return payload(id)?.let { ClockContent(item, it) }
    }

    /** The campaign's clocks, oldest first: the ones started earlier are usually the ones running. */
    fun listCampaign(campaignId: Uuid): List<ClockContent> =
        reusableContent.listCampaign(campaignId, ReusableContentFamily.CLOCK).mapNotNull { clock(it.identity.id) }
            .sortedBy { it.item.createdAtEpochSeconds }

    fun update(id: Uuid, expectedRevision: Revision, payload: ClockPayload, updatedAtEpochSeconds: Long): RevisionDecision =
        reusableContent.mutateContent(id, expectedRevision, updatedAtEpochSeconds) { current ->
            require(current.family == ReusableContentFamily.CLOCK) { "Clock updates require CLOCK reusable content." }
            updatePayloadRow(id, payload)
        }

    /** Moves the clock [delta] parts, within its own size. */
    fun tick(id: Uuid, delta: Int, nowEpochSeconds: Long): ClockContent? {
        val current = clock(id) ?: return null
        val next = current.payload.copy(filled = (current.payload.filled + delta).coerceIn(0, current.payload.segments))
        if (next == current.payload) return current
        update(id, current.item.identity.revision, next, nowEpochSeconds)
        return clock(id)
    }

    fun tombstone(id: Uuid, expectedRevision: Revision, deletedAtEpochSeconds: Long): RevisionDecision {
        val current = requireNotNull(reusableContent.content(id, includeDeleted = true)) { "Clock must exist before it can be deleted." }
        require(current.family == ReusableContentFamily.CLOCK) { "Clock deletion requires CLOCK reusable content." }
        return reusableContent.tombstone(id, expectedRevision, deletedAtEpochSeconds)
    }

    internal fun payload(id: Uuid): ClockPayload? =
        database.clockPayloadQueries.selectClockPayloadByContentId(id.toString()).executeAsOneOrNull()
            ?.let { runCatching { json.decodeFromString(ClockPayload.serializer(), it) }.getOrNull() }

    internal fun insertPayload(id: Uuid, payload: ClockPayload) {
        database.clockPayloadQueries.insertClockPayload(id.toString(), json.encodeToString(ClockPayload.serializer(), payload))
    }

    internal fun updatePayloadRow(id: Uuid, payload: ClockPayload) {
        database.clockPayloadQueries.updateClockPayload(json.encodeToString(ClockPayload.serializer(), payload), id.toString())
    }
}
