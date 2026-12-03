package io.github.mrsimkin.dndcustomaid.shared.content

import io.github.mrsimkin.dndcustomaid.shared.db.AppDatabase
import io.github.mrsimkin.dndcustomaid.shared.spine.ContentScope
import kotlin.uuid.Uuid

/*
 * What a scene names but does not link (Windows walk of 2026-12-03 with the owner's set). The forty
 * scenes of Campus Celeste write their PNJ and places in the text — «Oren Tarsis interrumpe», «en El
 * Decoro» — and link, at most, one place. So the Mesa de Escena could not say who is in a scene, and
 * printing a scene brought it alone.
 *
 * This finds, in the scene's own words, the PNJ and places of the campaign it names, so the DM can
 * link them with one tap. Only names of two words or more count: «Lio» or «Base» are too common to
 * be sure, and a wrong link is worse than a missing one.
 */

/** Something the scene names, and whether it is already linked. */
data class SceneMention(
    val id: Uuid,
    val name: String,
    val family: ReusableContentFamily,
)

class SceneMentions(
    private val database: AppDatabase,
    private val content: ReusableContentRepository = ReusableContentRepository(database),
    private val links: ContentLinksRepository = ContentLinksRepository(database),
    private val scenes: SceneContentRepository = SceneContentRepository(database, content),
) {
    /** The PNJ and places the scene names in its text and does not link yet, PNJ first. */
    fun unlinked(sceneId: Uuid): List<SceneMention> {
        val scene = scenes.scene(sceneId) ?: return emptyList()
        val campaignId = (scene.item.identity.scope as? ContentScope.Campaign)?.campaignId ?: return emptyList()
        val text = (listOf(scene.item.displayName, scene.payload.purpose, scene.payload.notes) + scene.payload.sections.values)
            .joinToString("\n")
            .lowercase()
        val own = links.links(sceneId)
        val linked = (own.npcIds + own.placeIds).toSet()

        fun named(family: ReusableContentFamily) = content.listCampaign(campaignId, family)
            .filter { it.identity.id !in linked }
            .filter { item -> namedIn(text, item.displayName) }
            .map { SceneMention(it.identity.id, it.displayName, family) }

        return named(ReusableContentFamily.NPC) + named(ReusableContentFamily.PLACE)
    }

    /** Links everything [unlinked] found; answers what it linked. */
    fun linkAll(sceneId: Uuid): List<SceneMention> {
        val found = unlinked(sceneId)
        if (found.isEmpty()) return found
        val own = links.links(sceneId)
        links.save(
            sceneId,
            own.copy(
                npcIds = (own.npcIds + found.filter { it.family == ReusableContentFamily.NPC }.map { it.id }).distinct(),
                placeIds = (own.placeIds + found.filter { it.family == ReusableContentFamily.PLACE }.map { it.id }).distinct(),
            ),
        )
        return found
    }

    companion object {
        /** A whole name of two words or more, written in [lowercaseText]. */
        fun namedIn(lowercaseText: String, name: String): Boolean {
            val clean = name.trim()
            return clean.split(Regex("\\s+")).size >= 2 && lowercaseText.contains(clean.lowercase())
        }
    }
}
