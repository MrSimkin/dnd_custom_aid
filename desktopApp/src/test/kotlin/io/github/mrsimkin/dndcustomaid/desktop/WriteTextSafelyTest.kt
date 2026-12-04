package io.github.mrsimkin.dndcustomaid.desktop

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Saving over an older copy never leaves half a file, and never loses the old one. */
class WriteTextSafelyTest {
    @Test
    fun aNewCopyReplacesTheOldOneAndLeavesNothingBehind() {
        val folder = Files.createTempDirectory("dnd-custom-aid-safe-write-").toFile()
        val file = folder.resolve("copia.json")
        file.writeText("vieja")
        writeTextSafely(file, "nueva")
        assertEquals("nueva", file.readText())
        assertEquals(listOf("copia.json"), folder.list()!!.toList(), "sin archivos temporales")
    }

    @Test
    fun aFolderThatIsGoneIsSaidInWords() {
        val file = Files.createTempDirectory("dnd-custom-aid-safe-write-").resolve("no-existe").resolve("copia.json").toFile()
        val error = runCatching { writeTextSafely(file, "x") }.exceptionOrNull()!!
        assertTrue(fileErrorWords(error, file.name).startsWith("no se pudo abrir «copia.json»"), fileErrorWords(error, file.name))
    }

    @Test
    fun whenTheOldCopyIsHeldOpenItIsNeverLeftHalfWritten() {
        val folder = Files.createTempDirectory("dnd-custom-aid-safe-write-").toFile()
        val file = folder.resolve("copia.json")
        file.writeText("vieja")
        // Another program has it open. Depending on the system the swap waits for it or fails;
        // either way the file is whole, old or new, and no temporary file is left.
        val outcome = file.inputStream().use { runCatching { writeTextSafely(file, "nueva") } }
        val now = file.readText()
        if (outcome.isSuccess) assertEquals("nueva", now) else assertEquals("vieja", now)
        assertEquals(listOf("copia.json"), folder.list()!!.toList(), "sin archivos temporales")
    }
}
