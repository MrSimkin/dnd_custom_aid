package io.github.mrsimkin.dndcustomaid.desktop

/**
 * What went wrong with a file, in words (solidity, 2026-12-04). A failure while writing or reading
 * a file said what Java said, with the whole path («D:\…\copia.json (Acceso denegado)»). This says
 * what to check instead. The App's own messages (a file that is not a copy, a copy from a newer
 * version) are already sentences and go through as they are.
 *
 * Used by the backup, the PDF of a card and «Imprimir todo…», and the handout import.
 */
internal fun fileErrorWords(error: Throwable, fileName: String): String {
    val raw = error.message.orEmpty()
    // Windows locks a file another program has open, typically a PDF left open in the reader.
    if (raw.contains("otro proceso") || raw.contains("another process")) {
        return "«$fileName» está abierto en otro programa (por ejemplo, el lector de PDF). Ciérralo y prueba de nuevo."
    }
    return when (error) {
        is java.nio.file.AccessDeniedException ->
            "no hay permiso para usar «$fileName». Prueba en otra carpeta, por ejemplo Documentos."
        is java.io.FileNotFoundException, is java.nio.file.NoSuchFileException ->
            "no se pudo abrir «$fileName». Puede que la carpeta ya no exista o que no haya permiso; prueba en otra carpeta."
        is java.io.IOException ->
            "falló el disco al usar «$fileName». Revisa que haya espacio y prueba de nuevo."
        else -> error.message?.takeIf { it.isNotBlank() } ?: "algo salió mal con «$fileName»."
    }
}

/**
 * Writes a file without ever leaving half of it (solidity, 2026-12-04). Saving a backup over an
 * older one used to write in place: a full disk or a USB stick pulled out halfway lost the old copy
 * too. The text goes to a temporary file beside it first, and replaces the old one only when it is
 * complete.
 */
internal fun writeTextSafely(file: java.io.File, text: String) {
    val folder = file.absoluteFile.parentFile
    if (folder == null || !folder.isDirectory) throw java.nio.file.NoSuchFileException(folder?.path ?: file.path)
    val temporary = java.io.File.createTempFile(".${file.name}.", ".tmp", folder)
    try {
        temporary.writeText(text)
        try {
            java.nio.file.Files.move(
                temporary.toPath(), file.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
            java.nio.file.Files.move(temporary.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        }
    } finally {
        temporary.delete()
    }
}
