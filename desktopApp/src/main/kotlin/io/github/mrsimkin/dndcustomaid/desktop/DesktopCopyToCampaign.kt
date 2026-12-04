package io.github.mrsimkin.dndcustomaid.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.mrsimkin.dndcustomaid.dmui.handCursor
import io.github.mrsimkin.dndcustomaid.dmui.nowEpochSeconds
import io.github.mrsimkin.dndcustomaid.shared.content.ReusableContentItem

/**
 * «Copiar a otra campaña» (critical review, points 4 and 6: one library, and reusing something
 * between campaigns is a copy). The copy is a new object of the other campaign: editing or deleting
 * one never touches the other.
 */
@Composable
internal fun CopyToCampaignButton(
    item: ReusableContentItem,
    onMessage: (String) -> Unit,
    /** The list behind the editor reloads, so the duplicate shows at once. */
    onChanged: () -> Unit = {},
) {
    val controller = LocalDesktopContentLinks.current ?: return
    var open by remember(item.identity.id) { mutableStateOf(false) }
    val targets = remember(item.identity.id, open) {
        if (open) controller.copies.otherCampaigns(item.identity.id) else emptyList()
    }

    TextButton(
        onClick = {
            val outcome = runCatching { controller.copies.duplicate(item.identity.id, nowEpochSeconds()) }
            onMessage(
                outcome.fold(
                    onSuccess = { "Se creó «${it.displayName}» en esta campaña." },
                    onFailure = { it.message ?: "No se pudo duplicar." },
                ),
            )
            onChanged()
        },
        modifier = Modifier.handCursor(),
    ) { Text("Duplicar") }
    // 2026-12-04 (Windows walk): the menu opened at the top of the window. Kept in a Box with its
    // button, it opens under the button.
    Box {
    TextButton(onClick = { open = true }, modifier = Modifier.handCursor()) {
        Text("Copiar a otra campaña…")
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        if (targets.isEmpty()) {
            DropdownMenuItem(
                text = { Text("No hay otra campaña en este aparato.") },
                onClick = { open = false },
            )
        }
        targets.forEach { campaign ->
            DropdownMenuItem(
                text = { Text(campaign.name) },
                onClick = {
                    open = false
                    val outcome = runCatching {
                        controller.copies.copy(
                            item.identity.id,
                            campaign.id,
                            nowEpochSeconds(),
                        )
                    }
                    onMessage(
                        outcome.fold(
                            onSuccess = { "«${it.item.displayName}» quedó también en ${campaign.name}, como copia independiente." },
                            onFailure = { it.message ?: "No se pudo copiar." },
                        ),
                    )
                },
            )
        }
    }
    }
}
