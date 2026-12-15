package org.psychiatryreference.reference

sealed interface ReaderBlock {
    data class Prose(val text: String, val heading: Boolean = false) : ReaderBlock
    data class ListItem(val label: String, val depth: Int, val text: String) : ReaderBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : ReaderBlock
}

object CriteriaLayout {
    private val tags = Regex("""</?(?:div|span|p|br|strong|em)(?:\s[^>]*)?\s*/?>""", RegexOption.IGNORE_CASE)
    private val marker = Regex("""^(\s*)([0-9]+[.)]|[A-Za-z][.)]|[-+*])\s+(.+)$""")
    private val rule = Regex("""^:?-{3,}:?$""")
    private val letteredTitles = setOf(
        "Depressive Disorder Due to Another Medical Condition",
        "Substance/Medication-Induced Depressive Disorder"
    )

    fun parse(source: String, title: String): List<ReaderBlock> {
        val lines = source.lines().map { tags.replace(it, "").trimEnd() }
        val blocks = mutableListOf<ReaderBlock>()
        val counters = mutableMapOf<Int, Int>()
        val lettered = title in letteredTitles &&
            lines.count { marker.matchEntire(it)?.groupValues?.let { g -> g[1].isEmpty() && g[2] == "1." } == true } == 5
        var index = 0
        while (index < lines.size) {
            val line = lines[index++]
            val clean = line.trim()
            when {
                clean.isEmpty() || clean.matches(Regex("""[0-9]{1,4}""")) -> Unit
                clean.startsWith("|") -> {
                    val rows = mutableListOf(cells(clean))
                    while (index < lines.size && lines[index].trimStart().startsWith("|")) {
                        rows += cells(lines[index++].trim())
                    }
                    if (title == "Depressive Disorder Due to Another Medical Condition" &&
                        rows.first().firstOrNull() == "**F06.31**" && rows.last().firstOrNull() == "**F06.32**"
                    ) {
                        val first = rows.first().filter(String::isNotBlank).joinToString(" ")
                        val middle = rows.drop(1).dropLast(1).filterNot(::isRule)
                            .flatten().filter(String::isNotBlank).joinToString(" ")
                        val last = rows.last().filter(String::isNotBlank).joinToString(" ")
                        blocks += ReaderBlock.Prose(listOf(first, middle).filter(String::isNotBlank).joinToString(" "))
                        blocks += ReaderBlock.Prose(last)
                        val next = lines.drop(index).indexOfFirst(String::isNotBlank)
                        if (next >= 0 && lines[index + next].trimStart().startsWith("Criterion C)")) {
                            index += next
                            blocks[blocks.lastIndex] = ReaderBlock.Prose("$last ${lines[index++].trim()}")
                        }
                    } else {
                        val split = rows.indexOfFirst(::isRule)
                        val headers = if (split > 0) rows[split - 1].toMutableList() else mutableListOf()
                        val data = rows.filterIndexed { i, row -> i != split - 1 || split <= 0 }
                            .filterNot(::isRule).toMutableList()
                        if (headers.size == 4 && data.firstOrNull()?.let {
                            it.size == 4 && it.first().isBlank() && it.drop(1).all { cell -> cell == "**disorder**" }
                        } == true && (blocks.lastOrNull() as? ReaderBlock.Prose)?.text == "**With moderate or**") {
                            blocks.removeAt(blocks.lastIndex)
                            headers[2] = "**With moderate or** " + headers[2]
                            val suffix = data.removeAt(0)
                            for (column in 1..3) headers[column] += " " + suffix[column]
                        }
                        val merged = mutableListOf<List<String>>()
                        for (row in data) {
                            val previous = merged.lastOrNull()
                            if (previous != null && row.size == previous.size && row.size > 1 &&
                                row.drop(1).all(String::isBlank) && previous.first().count { it == '(' } >
                                previous.first().count { it == ')' } && row.first().endsWith(")")
                            ) {
                                merged[merged.lastIndex] = listOf(previous.first() + " " + row.first()) + previous.drop(1)
                            } else merged += row
                        }
                        blocks += ReaderBlock.Table(headers, merged)
                    }
                }
                else -> {
                    val item = marker.matchEntire(line)
                    if (item == null) {
                        val heading = clean.startsWith('#')
                        blocks += ReaderBlock.Prose(if (heading) clean.trimStart('#').trim() else clean, heading)
                    } else {
                        val (indent, token, body) = item.destructured
                        val depth = indent.length + 3 * indent.count { it == '\t' }
                        counters.keys.removeAll { it > depth }
                        val number = token.dropLast(1).toIntOrNull()
                        val label = if (number != null) {
                            val ordinal = if (number == 1) (counters[depth] ?: 0) + 1 else number
                            counters[depth] = ordinal
                            if (lettered && depth == 0) "${'A' + ordinal - 1}." else "$ordinal."
                        } else if (token in listOf("-", "+", "*")) "•" else token
                        blocks += ReaderBlock.ListItem(label, depth, body)
                    }
                }
            }
        }
        return blocks
    }

    private fun cells(line: String): List<String> =
        line.removePrefix("|").removeSuffix("|").split(Regex("""(?<!\\)\|""")).map(String::trim)

    private fun isRule(row: List<String>): Boolean = row.isNotEmpty() && row.all(rule::matches)
}
