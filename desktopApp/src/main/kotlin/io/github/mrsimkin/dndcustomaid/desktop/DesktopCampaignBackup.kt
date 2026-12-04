package io.github.mrsimkin.dndcustomaid.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.mrsimkin.dndcustomaid.shared.campaign.Campaign
import io.github.mrsimkin.dndcustomaid.shared.content.CampaignArchiveService
import io.github.mrsimkin.dndcustomaid.shared.content.parseCampaignArchive
import io.github.mrsimkin.dndcustomaid.shared.content.writeCampaignArchive
import io.github.mrsimkin.dndcustomaid.shared.db.AppDatabase
import io.github.mrsimkin.dndcustomaid.dmui.DmKeyValueStore
import io.github.mrsimkin.dndcustomaid.dmui.spanishDay
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * «Copia de seguridad» (owner, 2026-11-18): saving the open campaign to a file of your own, and
 * bringing it back here or on another computer. Recovering never overwrites: it adds the objects.
 */
@Composable
internal fun DesktopCampaignBackupCard(
    database: AppDatabase,
    campaign: Campaign,
    onMessage: (String) -> Unit,
    chooseFile: (save: Boolean, suggestedName: String?) -> File? = { save, suggested ->
        chooseFileWithExplorer(
            title = if (save) "Guardar la copia de seguridad" else "Elegir una copia de seguridad",
            purpose = "backups",
            campaignKey = null,
            extensions = listOf("json"),
            save = save,
            suggestedName = suggested,
        )
    },
    nowEpochSeconds: () -> Long = { System.currentTimeMillis() / 1000L },
    store: DmKeyValueStore? = null,
) {
    val service = remember(database) { CampaignArchiveService(database) }
    var busy by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val savedKey = "backup_saved_${campaign.id}"
    var lastSaved by remember(campaign.id, store) { mutableStateOf(store?.getString(savedKey)?.toLongOrNull()) }

    Card(modifier = Modifier.fillMaxWidth(), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.padding(desktopSpacing(16.dp)), verticalArrangement = Arrangement.spacedBy(desktopSpacing(8.dp))) {
            Text("Copia de seguridad de «${campaign.name}»", style = MaterialTheme.typography.titleMedium)
            Text(
                "Guarda en un archivo tuyo todo lo que tiene la campaña: lugares, PNJ, escenas, dungeons, " +
                    "encuentros, criaturas, handouts, notas y los PJ, con sus enlaces. Sirve para no perder el " +
                    "trabajo si pasa algo con este equipo, y para llevar la campaña a otro computador.",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (store != null) {
                val saved = lastSaved
                Text(
                    backupAgeLine(saved, nowEpochSeconds()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (saved == null || nowEpochSeconds() - saved > BACKUP_OLD_SECONDS) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(desktopSpacing(8.dp))) {
                // 2026-12-04 (real Windows walk): with a big campaign the copy took seconds to build
                // before the file dialog showed, with nothing on screen. The dialog comes first now,
                // and the copy is built and written in the background, saying so.
                OutlinedButton(enabled = busy == null, onClick = {
                    val now = nowEpochSeconds()
                    val name = "copia-" + campaign.name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-') +
                        "-" + formatPcEpoch(now).take(10) + ".json"
                    val file = chooseFile(true, name) ?: return@OutlinedButton
                    busy = "Guardando la copia…"
                    scope.launch {
                        val result = runCatching {
                            val archive = withContext(Dispatchers.IO) {
                                service.save(campaign.id, now).also { file.writeText(writeCampaignArchive(it)) }
                            }
                            store?.putString(savedKey, now.toString())
                            lastSaved = now
                            "Copia guardada en ${file.name}: ${archive.spanishSummary()}."
                        }
                        busy = null
                        onMessage(result.getOrElse { "No se pudo guardar la copia: ${backupErrorWords(it, file.name)}" })
                    }
                }) { Text("Guardar copia de seguridad…") }

                OutlinedButton(enabled = busy == null, onClick = {
                    val file = chooseFile(false, null) ?: return@OutlinedButton
                    busy = "Recuperando la copia…"
                    scope.launch {
                        val result = runCatching {
                            withContext(Dispatchers.IO) {
                                val archive = parseCampaignArchive(file.readText())
                                val report = service.restoreInto(archive, campaign.id, nowEpochSeconds())
                                "De «${archive.campaignName}»: ${report.spanishSummary()}"
                            }
                        }
                        busy = null
                        onMessage(result.getOrElse { "No se pudo recuperar: ${backupErrorWords(it, file.name)}" })
                    }
                }) { Text("Recuperar desde una copia…") }
            }
            busy?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
            Text(
                "Al recuperar, lo que trae la copia se agrega a la campaña abierta; nada de lo que ya tienes se pisa.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

private const val BACKUP_OLD_SECONDS = 14L * 24 * 3600

/** When the last copy was saved on this computer, in words; after two weeks it asks for a new one. */
internal fun backupAgeLine(savedEpochSeconds: Long?, nowEpochSeconds: Long): String {
    if (savedEpochSeconds == null) return "Aún no has guardado una copia de esta campaña en este computador."
    val days = ((nowEpochSeconds - savedEpochSeconds).coerceAtLeast(0) / (24 * 3600)).toInt()
    val ago = when (days) {
        0 -> "hoy"
        1 -> "ayer"
        else -> "hace $days días"
    }
    val base = "Última copia: ${spanishDay(savedEpochSeconds)} ($ago)."
    return if (nowEpochSeconds - savedEpochSeconds > BACKUP_OLD_SECONDS) "$base Conviene guardar otra." else base
}

/**
 * 2026-12-04 (solidity): a failure while writing or reading the file said what Java said, with the
 * full path («D:\…\copia.json (Acceso denegado)»). It says what to check instead. The App's own
 * messages (a file that is not a copy, a copy from a newer version) are already sentences.
 */
internal fun backupErrorWords(error: Throwable, fileName: String): String = when (error) {
    is java.nio.file.AccessDeniedException ->
        "no hay permiso para usar «$fileName». Prueba en otra carpeta, por ejemplo Documentos."
    is java.io.FileNotFoundException, is java.nio.file.NoSuchFileException ->
        "no se pudo abrir «$fileName». Puede que la carpeta ya no exista o que no haya permiso; prueba en otra carpeta."
    is java.io.IOException ->
        "falló el disco al usar «$fileName». Revisa que haya espacio y prueba de nuevo."
    else -> error.message ?: "algo salió mal con «$fileName»."
}
