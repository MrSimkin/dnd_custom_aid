package io.github.mrsimkin.dndcustomaid.desktop

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Without internet the DM reads what happened, not the network library's class names. */
class ConnectionErrorWordsTest {
    @Test
    fun noInternetIsSaidInWords() {
        val words = connectionErrorWords(java.nio.channels.UnresolvedAddressException())
        assertTrue(words.startsWith("no hay internet"), words)
        assertTrue(connectionErrorWords(java.net.UnknownHostException("dnd-custom-aid-api.example")).startsWith("no hay internet"))
        assertTrue(connectionErrorWords(java.net.ConnectException("Connection refused: connect")).startsWith("el servidor no respondió"))
        assertTrue(connectionErrorWords(java.net.SocketTimeoutException("Read timed out")).startsWith("el servidor no respondió"))
        assertTrue(connectionErrorWords(java.io.IOException("Broken pipe")).startsWith("se cortó la conexión"))
    }

    @Test
    fun theServersOwnSentenceGoesThrough() {
        assertEquals("La invitación venció.", connectionErrorWords(IllegalStateException("La invitación venció.")))
        assertEquals("algo salió mal al hablar con el servidor.", connectionErrorWords(IllegalStateException()))
    }
}
