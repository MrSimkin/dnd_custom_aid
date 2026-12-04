package io.github.mrsimkin.dndcustomaid.desktop

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.mrsimkin.dndcustomaid.shared.campaign.Campaign
import io.github.mrsimkin.dndcustomaid.shared.campaign.CampaignRepository
import io.github.mrsimkin.dndcustomaid.shared.character.CharacterRepository
import io.github.mrsimkin.dndcustomaid.shared.character.CharacterSheet
import io.github.mrsimkin.dndcustomaid.shared.content.CreatureContentRepository
import io.github.mrsimkin.dndcustomaid.shared.content.EncounterContent
import io.github.mrsimkin.dndcustomaid.shared.content.EncounterContentRepository
import io.github.mrsimkin.dndcustomaid.shared.content.EncounterParticipant
import io.github.mrsimkin.dndcustomaid.shared.content.EncounterParticipantReadiness
import io.github.mrsimkin.dndcustomaid.shared.content.EncounterPayload
import io.github.mrsimkin.dndcustomaid.shared.content.ReusableContentFamily
import io.github.mrsimkin.dndcustomaid.shared.content.ReusableContentRepository
import io.github.mrsimkin.dndcustomaid.shared.db.AppDatabase
import io.github.mrsimkin.dndcustomaid.shared.dm.EncounterDifficulty
import io.github.mrsimkin.dndcustomaid.shared.dm.EncounterDifficultyLevel
import io.github.mrsimkin.dndcustomaid.shared.dm.EncounterDifficultyVerdict
import io.github.mrsimkin.dndcustomaid.shared.spine.CampaignMembershipStatus
import io.github.mrsimkin.dndcustomaid.shared.spine.CampaignRole
import io.github.mrsimkin.dndcustomaid.shared.spine.ContentScope
import io.github.mrsimkin.dndcustomaid.shared.spine.IntegratedSpineRepository
import io.github.mrsimkin.dndcustomaid.shared.spine.Revision
import io.github.mrsimkin.dndcustomaid.shared.spine.RevisionDecision
import kotlin.uuid.Uuid

internal data class DesktopEncounterFilters(
    val query: String = "",
    val tag: String = "",
)

internal data class DesktopEncounterParticipantSource(
    val id: Uuid,
    val family: ReusableContentFamily,
    val displayName: String,
)

internal fun filterDesktopEncounters(
    encounters: List<EncounterContent>,
    filters: DesktopEncounterFilters,
): List<EncounterContent> {
    val query = filters.query.trim().lowercase()
    val tag = filters.tag.trim().lowercase()

    return encounters
        .distinctBy { it.item.identity.id }
        .filter { content ->
            tag.isEmpty() || content.payload.tags.any { it.lowercase().contains(tag) }
        }
        .filter { content ->
            query.isEmpty() || buildList {
                add(content.item.displayName)
                add(content.payload.summary)
                add(content.payload.environment)
                add(content.payload.context)
                add(content.payload.dmGuidance)
                add(content.payload.notes)
                addAll(content.payload.tags)
                content.payload.participants.forEach { participant ->
                    add(participant.label)
                    add(participant.condition)
                    add(participant.overrides)
                    add(participant.notes)
                    add(participant.readiness.name)
                }
            }.any { it.lowercase().contains(query) }
        }
        .sortedWith { a, b -> compareValues(encounterScopeSortKey(a), encounterScopeSortKey(b)).takeIf { it != 0 } ?: io.github.mrsimkin.dndcustomaid.shared.content.NaturalOrder.compare(a.item.displayName, b.item.displayName) }
}

class DesktopEncounterManagerController(
    database: AppDatabase,
    private val nowEpochSeconds: () -> Long = { System.currentTimeMillis() / 1000L },
) {
    private val campaignRepository = CampaignRepository(database)
    private val spine = IntegratedSpineRepository(database)
    private val reusableContent = ReusableContentRepository(database)
    private val encounters = EncounterContentRepository(database, reusableContent)
    private val creatures = CreatureContentRepository(database, reusableContent)
    private val characters = CharacterRepository(database)

    /** Owner's G (2026-11-20): the levels at the table, to weigh an encounter against them. */
    fun partyLevels(campaignId: Uuid?): List<Int> =
        campaignId?.let { characters.listCharacters(it).map(CharacterSheet::totalLevel) }.orEmpty()

    /** Every creature's challenge rating, read once for the whole list. */
    fun challengeRatings(campaignId: Uuid?, ownerAccountId: Uuid?): Map<Uuid, String> {
        val items = campaignId?.let { reusableContent.listCampaign(it, ReusableContentFamily.CREATURE) }.orEmpty() +
            ownerAccountId?.let { reusableContent.listPersonal(it, ReusableContentFamily.CREATURE) }.orEmpty()
        return items.mapNotNull { item ->
            runCatching { creatures.creature(item.identity.id) }.getOrNull()
                ?.let { it.item.identity.id to it.payload.challengeRating }
        }.toMap()
    }

    fun personalOwnerAccountId(): Uuid? {
        val activeCampaignId = campaignRepository.activeCampaign()?.id
        val campaignIds = buildList {
            activeCampaignId?.let(::add)
            campaignRepository.listCampaigns().forEach { campaign ->
                if (campaign.id != activeCampaignId) add(campaign.id)
            }
        }

        return campaignIds
            .flatMap(spine::memberships)
            .asSequence()
            .filter { membership ->
                membership.role == CampaignRole.DM &&
                    membership.status == CampaignMembershipStatus.ACTIVE
            }
            .map { it.accountId }
            .distinct()
            .toList()
            .singleOrNull()
    }

    fun personalEncounters(ownerAccountId: Uuid): List<EncounterContent> =
        reusableContent.listPersonal(ownerAccountId, ReusableContentFamily.ENCOUNTER)
            .mapNotNull { encounters.encounter(it.identity.id) }

    fun campaignEncounters(campaignId: Uuid): List<EncounterContent> =
        reusableContent.listCampaign(campaignId, ReusableContentFamily.ENCOUNTER)
            .mapNotNull { encounters.encounter(it.identity.id) }

    fun encounter(id: Uuid): EncounterContent? = encounters.encounter(id)

    internal fun participantSources(scope: ContentScope): List<DesktopEncounterParticipantSource> {
        val items = when (scope) {
            is ContentScope.Personal ->
                reusableContent.listPersonal(scope.ownerAccountId, ReusableContentFamily.CREATURE) +
                    reusableContent.listPersonal(scope.ownerAccountId, ReusableContentFamily.NPC)
            is ContentScope.Campaign ->
                reusableContent.listCampaign(scope.campaignId, ReusableContentFamily.CREATURE) +
                    reusableContent.listCampaign(scope.campaignId, ReusableContentFamily.NPC)
            is ContentScope.Official, ContentScope.System -> emptyList()
        }
        return items
            .map { item ->
                DesktopEncounterParticipantSource(
                    id = item.identity.id,
                    family = item.family,
                    displayName = item.displayName,
                )
            }
            .sortedWith { a, b -> compareValues(encounterFamilySortKey(a.family), encounterFamilySortKey(b.family)).takeIf { it != 0 } ?: io.github.mrsimkin.dndcustomaid.shared.content.NaturalOrder.compare(a.displayName, b.displayName) }
    }

    fun createPersonal(ownerAccountId: Uuid, displayName: String): EncounterContent =
        encounters.createPersonal(
            ownerAccountId = ownerAccountId,
            rawDisplayName = displayName,
            payload = EncounterPayload(),
            nowEpochSeconds = nowEpochSeconds(),
        )

    fun createCampaign(campaignId: Uuid, displayName: String): EncounterContent =
        encounters.createCampaign(
            campaignId = campaignId,
            rawDisplayName = displayName,
            payload = EncounterPayload(),
            nowEpochSeconds = nowEpochSeconds(),
        )

    /**
     * Owner, 2026-11-18: what is prepared can be deleted. It leaves a tombstone, so it also goes
     * from the tablet when syncing, and waits in «Papelera» in case it was a mistake.
     */
    fun delete(current: EncounterContent): RevisionDecision =
        encounters.tombstone(
            id = current.item.identity.id,
            expectedRevision = current.item.identity.revision,
            deletedAtEpochSeconds = nowEpochSeconds(),
        )

    fun update(
        id: Uuid,
        expectedRevision: Revision,
        displayName: String,
        payload: EncounterPayload,
    ): RevisionDecision = encounters.update(
        id = id,
        expectedRevision = expectedRevision,
        rawDisplayName = displayName,
        payload = payload,
        updatedAtEpochSeconds = nowEpochSeconds(),
    )

    fun copyPersonalToCampaign(sourceId: Uuid, campaignId: Uuid): EncounterContent =
        encounters.copyPersonalToCampaign(
            sourceId = sourceId,
            campaignId = campaignId,
            copiedAtEpochSeconds = nowEpochSeconds(),
        )
}

@Composable
internal fun DesktopEncounterManagerScreen(
    controller: DesktopEncounterManagerController,
    activeCampaign: Campaign?,
    onQaEvent: (String) -> Unit,
    /** Opens on this object, when the search sent the DM here. */
    initialSelectedId: Uuid? = null,
) {
    var refreshVersion by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var tagFilter by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var selectedId by remember(initialSelectedId) { mutableStateOf(initialSelectedId) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val ownerAccountId = remember(refreshVersion, activeCampaign?.id) {
        controller.personalOwnerAccountId()
    }
    val personalEncounters = remember(refreshVersion, ownerAccountId) {
        ownerAccountId?.let(controller::personalEncounters).orEmpty()
    }
    val campaignEncounters = remember(refreshVersion, activeCampaign?.id) {
        activeCampaign?.id?.let(controller::campaignEncounters).orEmpty()
    }
    val selected = remember(refreshVersion, selectedId) {
        selectedId?.let(controller::encounter)
    }
    val participantSources = remember(refreshVersion, selected?.item?.identity?.id, selected?.item?.identity?.revision?.value) {
        selected?.let { controller.participantSources(it.item.identity.scope) }.orEmpty()
    }
    var draft by remember(selected?.item?.identity?.id, selected?.item?.identity?.revision?.value) {
        mutableStateOf(selected?.let(EncounterDraft::from))
    }

    fun refresh(selectId: Uuid? = selectedId) {
        selectedId = selectId
        refreshVersion += 1
    }

    // Owner's G: what this party can take, and what each creature is worth.
    val partyLevels = remember(refreshVersion, activeCampaign?.id) { controller.partyLevels(activeCampaign?.id) }
    val challengeRatings = remember(refreshVersion, activeCampaign?.id, ownerAccountId) {
        controller.challengeRatings(activeCampaign?.id, ownerAccountId)
    }

    val visibleEncounters = filterDesktopEncounters(
        encounters = personalEncounters + campaignEncounters,
        filters = DesktopEncounterFilters(query = query, tag = tagFilter),
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Buscar") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = tagFilter,
                onValueChange = { tagFilter = it },
                label = { Text("Etiqueta") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("Nuevo encuentro") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                enabled = newName.isNotBlank() && activeCampaign != null,
                onClick = {
                    runCatching { controller.createCampaign(requireNotNull(activeCampaign).id, newName) }
                        .onSuccess { created ->
                            newName = ""
                            statusMessage = "Encuentro creado en ${activeCampaign?.name}."
                            onQaEvent("Encounter Manager: encuentro de campaña creado ${created.item.identity.id}")
                            refresh(created.item.identity.id)
                        }
                        .onFailure { statusMessage = it.message ?: "No se pudo crear el encuentro de campaña." }
                },
            ) { Text("＋ Crear") }
        }

        statusMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

        HorizontalDivider()

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EncounterList(
                    searching = query.isNotBlank(),
                partyLevels = partyLevels,
                challengeRatings = challengeRatings,
                encounters = visibleEncounters,
                selectedId = selectedId,
                onSelect = {
                    selectedId = it
                    statusMessage = null
                },
                modifier = Modifier.width(330.dp).fillMaxHeight(),
            )
            VerticalDivider()
            if (selected == null || draft == null) {
                Column(
                    modifier = Modifier.weight(1f).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Selecciona un encuentro para abrirlo.", style = MaterialTheme.typography.titleLarge)
                    Text("${campaignEncounters.size} en esta campaña.")
                }
            } else {
                EncounterEditor(
                    onMessage = { statusMessage = it },
                    onChanged = { refresh() },
                    partyLevels = partyLevels,
                    challengeRatings = challengeRatings,
                    onDelete = {
                        controller.delete(selected)
                        statusMessage = "«" + selected.item.displayName + "» quedó en la papelera."
                        onQaEvent("Encounter Manager: borrado " + selected.item.identity.id)
                        refresh(null)
                    },
                    content = selected,
                    draft = requireNotNull(draft),
                    participantSources = participantSources,
                    activeCampaign = activeCampaign,
                    onDraftChange = { draft = it },
                    onSave = {
                        val currentDraft = requireNotNull(draft)
                        runCatching {
                            controller.update(
                                id = selected.item.identity.id,
                                expectedRevision = selected.item.identity.revision,
                                displayName = currentDraft.displayName,
                                payload = currentDraft.toPayload(),
                            )
                        }.onSuccess { decision ->
                            when (decision) {
                                is RevisionDecision.Accepted -> {
                                    statusMessage = "Cambios guardados."
                                    onQaEvent("Encounter Manager: encuentro actualizado ${selected.item.identity.id}")
                                    refresh(selected.item.identity.id)
                                }
                                is RevisionDecision.Stale -> {
                                    statusMessage = "El encuentro cambió desde que fue abierto. Se recargó la versión actual."
                                    refresh(selected.item.identity.id)
                                }
                                is RevisionDecision.Deleted -> {
                                    statusMessage = "El encuentro fue eliminado y no puede ser sobrescrito."
                                    refresh(null)
                                }
                            }
                        }.onFailure { statusMessage = it.message ?: "No se pudo guardar el encuentro." }
                    },
                    onCopyToCampaign = {
                        val campaign = activeCampaign
                        if (campaign == null) {
                            statusMessage = "Selecciona una campaña activa antes de copiar."
                        } else {
                            runCatching { controller.copyPersonalToCampaign(selected.item.identity.id, campaign.id) }
                                .onSuccess { copied ->
                                    statusMessage = "Traído a ${campaign.name} junto con sus criaturas y PNJ."
                                    onQaEvent("Encounter Manager: encuentro copiado a campaña ${copied.item.identity.id}")
                                    refresh(copied.item.identity.id)
                                }
                                .onFailure { statusMessage = it.message ?: "No se pudo copiar el encuentro." }
                        }
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun EncounterList(
    partyLevels: List<Int>,
    challengeRatings: Map<Uuid, String>,
    encounters: List<EncounterContent>,
    searching: Boolean,
    selectedId: Uuid?,
    onSelect: (Uuid) -> Unit,
    modifier: Modifier,
) {
    LazyColumn(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Text("Encuentros (${encounters.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (encounters.isEmpty()) {
            item { EmptyList(searching = searching, nothingYet = "Aún no hay encuentros preparados.", howToCreate = "Escribe un nombre en «Nuevo encuentro» y toca «＋ Crear»; en el combate también puedes armarlos con «Elegir o armar encuentro».") }
        }
        items(encounters, key = { it.item.identity.id.toString() }) { content ->
            val selected = content.item.identity.id == selectedId
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onSelect(content.item.identity.id) },
                elevation = androidx.compose.material3.CardDefaults.cardElevation(if (selected) 6.dp else 1.dp),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(content.item.displayName, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                    Text(
                        listOf(encounterScopeLabel(content.item.identity.scope), "${content.payload.participants.size} participantes o grupos").filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    DesktopDifficultyLine(
                        EncounterDifficulty.of(
                            partyLevels = partyLevels,
                            creatures = EncounterDifficulty.challengeRatings(content.payload.participants) { id -> challengeRatings[id] },
                        ),
                    )
                    if (content.payload.environment.isNotBlank()) {
                        Text(content.payload.environment, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

/**
 * Owner's G: «Difícil para 4 PJ · 1800 PX ajustados», with the verdict's own colour. The App says
 * what it counted; the DM decides.
 */
@Composable
internal fun DesktopDifficultyLine(verdict: EncounterDifficultyVerdict) {
    Text(
        verdict.spanishSummary(),
        style = MaterialTheme.typography.bodySmall,
        color = when {
            verdict.unknown || verdict.partySize == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
            verdict.level == EncounterDifficultyLevel.DEADLY -> MaterialTheme.colorScheme.error
            verdict.level == EncounterDifficultyLevel.HARD -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
}

@Composable
private fun EncounterEditor(
    content: EncounterContent,
    onMessage: (String) -> Unit,
    /** After a duplicate, the list beside the editor reloads. */
    onChanged: () -> Unit,
    partyLevels: List<Int>,
    challengeRatings: Map<Uuid, String>,
    draft: EncounterDraft,
    participantSources: List<DesktopEncounterParticipantSource>,
    activeCampaign: Campaign?,
    onDraftChange: (EncounterDraft) -> Unit,
    onSave: () -> Unit,
    onCopyToCampaign: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier,
) {
    val sourceLabels = participantSources.associate { it.id to it.displayName }
    val validParticipants = draft.participants.all { it.sourceContentId != null || it.label.isNotBlank() }

    LazyColumn(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Editor de Encuentro", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
                if (content.item.identity.scope is ContentScope.Personal && activeCampaign != null) {
                    Button(onClick = onCopyToCampaign) { Text("Traer a esta campaña") }
                }
                // Critical review, points 4 and 6: reusing between campaigns is a copy, not a shared object.
                CopyToCampaignButton(content.item, onMessage, onChanged)
                DeleteContentButton(name = draft.displayName, what = "este encuentro", onDelete = onDelete)
                Button(
                    onClick = onSave,
                    enabled = draft.displayName.isNotBlank() && validParticipants,
                ) { Text("Guardar") }
            }
        }

        item { EncounterField("Nombre", draft.displayName, true) { onDraftChange(draft.copy(displayName = it)) } }
        item { EncounterField("Resumen", draft.summary, false, 3) { onDraftChange(draft.copy(summary = it)) } }
        item { EncounterField("Entorno", draft.environment, false, 3) { onDraftChange(draft.copy(environment = it)) } }
        item { EncounterField("Contexto", draft.context, false, 4) { onDraftChange(draft.copy(context = it)) } }
        item { EncounterField("Guía DM", draft.dmGuidance, false, 4) { onDraftChange(draft.copy(dmGuidance = it)) } }
        item { EncounterField("Etiquetas (coma o línea)", draft.tags, false, 2) { onDraftChange(draft.copy(tags = it)) } }
        item { EncounterField("Notas", draft.notes, false, 4) { onDraftChange(draft.copy(notes = it)) } }

        item {
            HorizontalDivider()
            Text("Participantes / grupos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            DesktopDifficultyLine(
                EncounterDifficulty.of(
                    partyLevels = partyLevels,
                    creatures = draft.participants.flatMap { participant ->
                        List(participant.quantity.coerceAtLeast(1)) { participant.sourceContentId?.let { challengeRatings[it] }.orEmpty() }
                    },
                ),
            )
            Text(
                "Añade grupos libres o referencias a criaturas/PNJ del mismo ámbito. Las anulaciones siguientes sólo pertenecen a este encuentro.",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(
                onClick = {
                    onDraftChange(
                        draft.copy(
                            participants = draft.participants + EncounterParticipantDraft(label = "Nuevo participante"),
                        ),
                    )
                },
            ) { Text("Añadir grupo libre") }
        }

        if (participantSources.isNotEmpty()) {
            item {
                Text("Añadir desde biblioteca", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            items(participantSources, key = { "source-${it.id}" }) { source ->
                TextButton(
                    onClick = {
                        onDraftChange(
                            draft.copy(
                                participants = draft.participants + EncounterParticipantDraft(
                                    sourceContentId = source.id,
                                    label = source.displayName,
                                ),
                            ),
                        )
                    },
                ) {
                    Text("+ ${encounterFamilyLabel(source.family)}: ${source.displayName}")
                }
            }
        }

        itemsIndexed(draft.participants) { index, participant ->
            EncounterParticipantEditor(
                index = index,
                participant = participant,
                sourceLabel = participant.sourceContentId?.let { sourceLabels[it] },
                onChange = { changed ->
                    onDraftChange(
                        draft.copy(
                            participants = draft.participants.mapIndexed { candidateIndex, candidate ->
                                if (candidateIndex == index) changed else candidate
                            },
                        ),
                    )
                },
                onRemove = {
                    onDraftChange(
                        draft.copy(participants = draft.participants.filterIndexed { candidateIndex, _ -> candidateIndex != index }),
                    )
                },
            )
        }
    }
}

@Composable
private fun EncounterParticipantEditor(
    index: Int,
    participant: EncounterParticipantDraft,
    sourceLabel: String?,
    onChange: (EncounterParticipantDraft) -> Unit,
    onRemove: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth(), elevation = androidx.compose.material3.CardDefaults.cardElevation(1.dp)) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Participante ${index + 1}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onRemove) { Text("Eliminar") }
            }

            participant.sourceContentId?.let {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Fuente: ${sourceLabel ?: "Referencia no disponible"}", modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = {
                            onChange(
                                participant.copy(
                                    sourceContentId = null,
                                    label = participant.label.ifBlank { sourceLabel ?: "Participante" },
                                ),
                            )
                        },
                    ) { Text("Quitar vínculo") }
                }
            }

            EncounterField("Etiqueta", participant.label, true) { onChange(participant.copy(label = it)) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Cantidad: ${participant.quantity}", modifier = Modifier.weight(1f))
                Button(
                    enabled = participant.quantity > 1,
                    onClick = { onChange(participant.copy(quantity = participant.quantity - 1)) },
                ) { Text("−") }
                Button(onClick = { onChange(participant.copy(quantity = participant.quantity + 1)) }) { Text("+") }
            }

            Text("Preparación", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EncounterParticipantReadiness.entries.forEach { readiness ->
                    if (participant.readiness == readiness) {
                        Button(onClick = { onChange(participant.copy(readiness = readiness)) }) {
                            Text(encounterReadinessLabel(readiness))
                        }
                    } else {
                        TextButton(onClick = { onChange(participant.copy(readiness = readiness)) }) {
                            Text(encounterReadinessLabel(readiness))
                        }
                    }
                }
            }

            EncounterField("Condición", participant.condition, false, 2) { onChange(participant.copy(condition = it)) }
            EncounterField("Anulaciones para este encuentro", participant.overrides, false, 3) { onChange(participant.copy(overrides = it)) }
            EncounterField("Notas", participant.notes, false, 3) { onChange(participant.copy(notes = it)) }
        }
    }
}

@Composable
private fun EncounterField(
    label: String,
    value: String,
    singleLine: Boolean,
    lines: Int = 1,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = singleLine,
        minLines = if (singleLine) 1 else lines,
    )
}

private data class EncounterDraft(
    val displayName: String,
    val summary: String,
    val environment: String,
    val context: String,
    val dmGuidance: String,
    val participants: List<EncounterParticipantDraft>,
    val tags: String,
    val notes: String,
) {
    fun toPayload(): EncounterPayload = EncounterPayload(
        summary = summary,
        environment = environment,
        context = context,
        dmGuidance = dmGuidance,
        participants = participants.map(EncounterParticipantDraft::toParticipant),
        tags = tags.split(',', '\n').map(String::trim).filter(String::isNotEmpty),
        notes = notes,
    )

    companion object {
        fun from(content: EncounterContent): EncounterDraft = EncounterDraft(
            displayName = content.item.displayName,
            summary = content.payload.summary,
            environment = content.payload.environment,
            context = content.payload.context,
            dmGuidance = content.payload.dmGuidance,
            participants = content.payload.participants.map(EncounterParticipantDraft::from),
            tags = content.payload.tags.joinToString(", "),
            notes = content.payload.notes,
        )
    }
}

private data class EncounterParticipantDraft(
    val sourceContentId: Uuid? = null,
    val label: String = "",
    val quantity: Int = 1,
    val readiness: EncounterParticipantReadiness = EncounterParticipantReadiness.EXPECTED,
    val condition: String = "",
    val overrides: String = "",
    val notes: String = "",
) {
    fun toParticipant(): EncounterParticipant = EncounterParticipant(
        sourceContentId = sourceContentId,
        label = label.trim(),
        quantity = quantity,
        readiness = readiness,
        condition = condition,
        overrides = overrides,
        notes = notes,
    )

    companion object {
        fun from(participant: EncounterParticipant): EncounterParticipantDraft = EncounterParticipantDraft(
            sourceContentId = participant.sourceContentId,
            label = participant.label,
            quantity = participant.quantity,
            readiness = participant.readiness,
            condition = participant.condition,
            overrides = participant.overrides,
            notes = participant.notes,
        )
    }
}

private fun encounterScopeSortKey(content: EncounterContent): Int = when (content.item.identity.scope) {
    is ContentScope.Personal -> 0
    is ContentScope.Campaign -> 1
    else -> 2
}

private fun encounterScopeLabel(scope: ContentScope): String = when (scope) {
    is ContentScope.Personal -> "De tu biblioteca anterior"
    is ContentScope.Campaign -> ""
    is ContentScope.Official -> "Oficial / SRD"
    ContentScope.System -> "Sistema"
}

private fun encounterFamilySortKey(family: ReusableContentFamily): Int = when (family) {
    ReusableContentFamily.CREATURE -> 0
    ReusableContentFamily.NPC -> 1
    else -> 2
}

private fun encounterFamilyLabel(family: ReusableContentFamily): String = when (family) {
    ReusableContentFamily.CREATURE -> "Criatura"
    ReusableContentFamily.NPC -> "PNJ"
    else -> family.name
}

private fun encounterReadinessLabel(readiness: EncounterParticipantReadiness): String = when (readiness) {
    EncounterParticipantReadiness.EXPECTED -> "Esperado"
    EncounterParticipantReadiness.RESERVE -> "Reserva"
    EncounterParticipantReadiness.CONDITIONAL -> "Condicional"
}
