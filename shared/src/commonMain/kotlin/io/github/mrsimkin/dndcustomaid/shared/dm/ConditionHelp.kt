package io.github.mrsimkin.dndcustomaid.shared.dm

/*
 * What a condition does, read from the SRD the App already carries (PRODUCT §10.4: the Combat Desk
 * is a tactical reminder). The DM marks «Paralizado» on a creature and, at the table, has to
 * remember what that means.
 *
 * The two SRD editions write it differently, and the text pulled out of the PDFs adds its own
 * quirks, so a condition's block starts in one of three shapes:
 *   - 5.1: the name alone on a line, as a heading («Paralizado»);
 *   - 5.1, when the extraction glued the heading to the line above («… realizadas por Derribado»);
 *   - 5.2.1: no headings at all, each block opening with «Mientras tengas el estado de paralizado…».
 *
 * Nothing is rewritten here: what the DM reads is the SRD's own wording, with its attribution.
 */

/** True when [line] opens the block of [condition], in any of the shapes above. */
private fun opensCondition(line: String, condition: String): Boolean {
    val clean = line.trim()
    if (clean.endsWith(condition, ignoreCase = true)) return true
    // 5.2.1 opens every block with «Mientras tengas el estado de X». Any other mention is prose
    // about a condition — «(el estado de derribado, por ejemplo…)», «Incapacitado. Tienes el
    // estado de incapacitado.» — and must not start a block.
    return clean.startsWith("Mientras", ignoreCase = true) &&
        clean.contains("estado de $condition", ignoreCase = true)
}

/** The text of one condition, or null when the card does not describe it. */
fun conditionHelp(cardText: String, condition: String): String? {
    val lines = cardText.lines()
    val start = lines.indexOfFirst { opensCondition(it, condition) }
    if (start < 0) return null
    // 5.2.1 keeps the first line («Mientras tengas el estado de…»); 5.1's heading adds nothing.
    val headingOnly = lines[start].trim().equals(condition, ignoreCase = true) ||
        lines[start].trim().endsWith(condition, ignoreCase = true)
    val rest = lines.drop(if (headingOnly) start + 1 else start)
    val body = rest.drop(if (headingOnly) 0 else 1)
    val end = body.indexOfFirst { line -> COMBAT_CONDITIONS.any { opensCondition(line, it) } }
    val kept = (if (end < 0) body else body.take(end))
    val whole = (if (headingOnly) kept else listOf(rest.first()) + kept).joinToString("\n").trim()
    return whole.takeIf { it.isNotBlank() }
}

/** Every condition the card describes, by name. */
fun conditionHelp(cardText: String): Map<String, String> =
    COMBAT_CONDITIONS.mapNotNull { name -> conditionHelp(cardText, name)?.let { name to it } }.toMap()
