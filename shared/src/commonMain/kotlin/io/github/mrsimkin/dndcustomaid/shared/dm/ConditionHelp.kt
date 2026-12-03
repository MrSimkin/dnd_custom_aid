package io.github.mrsimkin.dndcustomaid.shared.dm

/*
 * What a condition does, read from the SRD the App already carries (PRODUCT §10.4: the Combat Desk
 * is a tactical reminder). The DM marks «Paralizado» on a creature and, at the table, has to
 * remember what that means — the text is in the quick reference's «Estados» card, as a heading per
 * condition followed by its bullets. This cuts out the part that belongs to one condition.
 *
 * Nothing is rewritten here: what the DM reads is the SRD's own wording, with its attribution.
 */

/** The text of one condition, or null when the card does not describe it. */
fun conditionHelp(cardText: String, condition: String): String? {
    val names = COMBAT_CONDITIONS
    val lines = cardText.lines()
    // Normally the name is a heading on its own line. In the text pulled out of the SRD PDF a
    // heading sometimes ends up glued to the end of the line above it, so that counts too.
    val start = lines.indexOfFirst { it.trim().equals(condition, ignoreCase = true) }
        .takeIf { it >= 0 }
        ?: lines.indexOfFirst { it.trimEnd().endsWith(condition, ignoreCase = true) && it.trim() != condition }
    if (start < 0) return null
    val rest = lines.drop(start + 1)
    val end = rest.indexOfFirst { line ->
        names.any { it.equals(line.trim(), ignoreCase = true) || line.trimEnd().endsWith(it, ignoreCase = true) }
    }
    val body = (if (end < 0) rest else rest.take(end))
        .joinToString("\n")
        .trim()
    return body.takeIf { it.isNotBlank() }
}

/** Every condition the card describes, by name. */
fun conditionHelp(cardText: String): Map<String, String> =
    COMBAT_CONDITIONS.mapNotNull { name -> conditionHelp(cardText, name)?.let { name to it } }.toMap()
