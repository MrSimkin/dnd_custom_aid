package io.github.mrsimkin.dndcustomaid.shared.content

import kotlin.test.Test
import kotlin.test.assertTrue

/** A broken package says so in words, with one short line of detail for whoever built it. */
class ContentBundleParseErrorTest {
    @Test
    fun aBrokenPackageSaysSoInWords() {
        listOf("hola", "", "{\"campaign\": ", "[1, 2]").forEach { text ->
            val message = runCatching { parseContentBundle(text) }.exceptionOrNull()?.message.orEmpty()
            assertTrue(message.startsWith("ese archivo no es un paquete de contenido válido."), "con «$text»: $message")
            assertTrue(message.lines().size == 1 && message.length < 260, "una sola línea corta: $message")
        }
    }
}
