package io.github.mrsimkin.dndcustomaid.shared.content

import io.github.mrsimkin.dndcustomaid.shared.campaign.CampaignRepository
import io.github.mrsimkin.dndcustomaid.shared.db.AppDatabase
import io.github.mrsimkin.dndcustomaid.shared.hosted.DmContentProvenanceDocument
import io.github.mrsimkin.dndcustomaid.shared.hosted.DmContentScopeDocument
import io.github.mrsimkin.dndcustomaid.shared.hosted.DmContentSnapshotCodec
import io.github.mrsimkin.dndcustomaid.shared.spine.ContentScope
import kotlin.uuid.Uuid

/*
 * «Copiar a otra campaña» (critical review, points 4 and 6: there is one library, and reusing
 * something between campaigns is a copy, not a shared object).
 *
 * The copy is a new, independent object of the other campaign (AGENTS §3): it keeps the content and
 * where it came from, and from then on the two live their own lives — editing one never changes the
 * other, and deleting one never deletes the other.
 */

/** What was copied, and where it landed. */
data class CopiedContent(
    val item: ReusableContentItem,
    val sourceId: Uuid,
    val targetCampaignId: Uuid,
)

class ContentCopy(
    private val database: AppDatabase,
    private val content: ReusableContentRepository = ReusableContentRepository(database),
    private val codec: DmContentSnapshotCodec = DmContentSnapshotCodec(database, content),
    private val links: ContentLinksRepository = ContentLinksRepository(database),
    private val campaigns: CampaignRepository = CampaignRepository(database),
) {
    /** The campaigns this object can be copied into: all of them except the one it is already in. */
    fun otherCampaigns(id: Uuid): List<io.github.mrsimkin.dndcustomaid.shared.campaign.Campaign> {
        val own = (content.content(id)?.identity?.scope as? ContentScope.Campaign)?.campaignId
        return campaigns.listCampaigns().filter { it.id != own }
    }

    /**
     * Copies [id] into [campaignId] as a new object. Its links are not carried over: what it
     * pointed at lives in the other campaign, and pointing across campaigns is exactly what the
     * copy exists to avoid.
     */
    fun copy(
        id: Uuid,
        campaignId: Uuid,
        nowEpochSeconds: Long,
        newId: Uuid = Uuid.random(),
    ): CopiedContent {
        require(nowEpochSeconds >= 0) { "Copy time must not be negative." }
        val source = requireNotNull(content.content(id)) { "Lo que quieres copiar ya no está en este aparato." }
        val from = source.identity.scope
        require(!(from is ContentScope.Campaign && from.campaignId == campaignId)) {
            "Eso ya está en esa campaña."
        }
        requireNotNull(campaigns.campaign(campaignId)) { "Esa campaña no existe en este aparato." }
        val document = requireNotNull(codec.export(id)) { "No se pudo leer lo que tenía el objeto." }

        database.transaction {
            codec.applyHostedState(
                document.copy(
                    content = document.content.copy(
                        id = newId,
                        scope = DmContentScopeDocument(kind = "CAMPAIGN", ref = campaignId),
                        provenance = DmContentProvenanceDocument(
                            sourceObjectId = id,
                            sourceScopeKind = when (from) {
                                is ContentScope.Campaign -> "CAMPAIGN"
                                is ContentScope.Personal -> "PERSONAL"
                                is ContentScope.Official -> "OFFICIAL"
                                ContentScope.System -> "SYSTEM"
                            },
                            sourceScopeRef = when (from) {
                                is ContentScope.Campaign -> from.campaignId.toString()
                                is ContentScope.Personal -> from.ownerAccountId.toString()
                                is ContentScope.Official -> from.sourceKey
                                ContentScope.System -> null
                            },
                            copiedAtEpochSeconds = nowEpochSeconds,
                        ),
                        createdAtEpochSeconds = nowEpochSeconds,
                        updatedAtEpochSeconds = nowEpochSeconds,
                    ),
                ),
                hostedDeletedAtEpochSeconds = null,
            )
            // The copy starts with no links: the other campaign has its own places and scenes.
            links.save(newId, ContentLinks())
        }
        return CopiedContent(
            item = requireNotNull(content.content(newId)),
            sourceId = id,
            targetCampaignId = campaignId,
        )
    }
}
