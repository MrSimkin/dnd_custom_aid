package io.github.mrsimkin.dndcustomaid.shared.content

/*
 * Names in the order a person reads them (2026-12-04). The DM numbers things — «Encuentro 2»,
 * «10. Celdas», «Patrulla 3» — and an alphabetical sort puts «Encuentro 10» before «Encuentro 2».
 * Here every run of digits counts as a number, wherever it is in the name, and the rest compares
 * without caring about upper or lower case.
 */
object NaturalOrder : Comparator<String> {
    private val chunks = Regex("""\d+|\D+""")

    override fun compare(a: String, b: String): Int {
        val left = chunks.findAll(a.trim().lowercase()).map { it.value }.toList()
        val right = chunks.findAll(b.trim().lowercase()).map { it.value }.toList()
        for (i in 0 until minOf(left.size, right.size)) {
            val x = left[i]
            val y = right[i]
            val bothNumbers = x[0].isDigit() && y[0].isDigit()
            val order = if (bothNumbers) {
                // Compare as numbers without overflowing: by length once the leading zeros are gone.
                val xs = x.trimStart('0').ifEmpty { "0" }
                val ys = y.trimStart('0').ifEmpty { "0" }
                if (xs.length != ys.length) xs.length - ys.length else xs.compareTo(ys)
            } else {
                x.compareTo(y)
            }
            if (order != 0) return order
        }
        return left.size - right.size
    }
}

/** Sorts by a name, in the order a person reads it. */
fun <T> List<T>.sortedNaturallyBy(name: (T) -> String): List<T> = sortedWith(compareBy(NaturalOrder, name))
