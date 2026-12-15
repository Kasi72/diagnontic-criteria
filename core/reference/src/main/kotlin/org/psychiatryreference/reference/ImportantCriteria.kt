package org.psychiatryreference.reference

data class ImportantClause(
    val wording: String,
    val duration: String? = null,
    val minimum: Int? = null,
    val total: Int? = null,
    val check: Boolean = false
)

/** Extractive reading aid. A number applies only to the list introduced by its source clause. */
object ImportantCriteria {
    private val numbers = listOf("zero", "one", "two", "three", "four", "five", "six", "seven",
        "eight", "nine", "ten", "eleven", "twelve", "thirteen")
    private val number = """(?:\d{1,2}|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|thirteen)"""
    private val count = Regex(
        """(?:\bat least\s+($number)|\b($number)\s*(?:\(\s*or more\s*\)|or more))\s+(?:out\s+of|of)\s+(?:(?:the|these)\s+)?(?:($number)\s+)?(?:(?:following|listed)\b|symptoms\b|items\b|criteria\b)""",
        RegexOption.IGNORE_CASE
    )
    private val duration = Regex(
        """\b(?:(?:at least|no more than|less than|more than|up to|within|over|for|during|before|after|same|approximately)\s+(?:the\s+)?)?(?:$number|a few|several)\s*(?:[-–]\s*)?(?:hours?|days?|weeks?|months?|years?|minutes?)\b(?:\s*\(\s*or more\s*\))?""",
        RegexOption.IGNORE_CASE
    )
    private val timingWords = Regex(
        """\b(?:onset|duration|persistent|acute|episodic|in remission|nearly every day|most days|sudden|short period of time|within minutes)\b""",
        RegexOption.IGNORE_CASE
    )
    private val checks = Regex(
        """\b(?:exclusions?|inclusions?|rule(?:d)? out|not better explained|not attributable|not (?:due to|a manifestation|exclusively|superimposed|occur|count|be counted|be present)|must(?: not)?|required|requires|at least one of|one or both|there has never|absence of|clinically significant (?:distress|impairment)|significant (?:distress|impairment)|do not include|does not apply|not restricted|cannot be|either\s+\(?1\)?)\b""",
        RegexOption.IGNORE_CASE
    )
    private val numbered = Regex("""^([ \t]*)(\d{1,2})[.)]\s+(.+)""")
    private val pairedAlternatives = Regex("""\bone or both of the following\s*:""", RegexOption.IGNORE_CASE)
    private val marker = Regex("""^(?:\d{1,2}[.)]|[A-Z][.)]|[-+*])\s+""")
    private val markup = Regex("""</?(?:div|span|p|br)(?:\s[^>]*)?\s*/?>""", RegexOption.IGNORE_CASE)
    private val links = Regex("""\[([^]]+)]\([^)]*\)""")
    private val page = Regex("""^(?:#{1,6}\s+)?\d{1,4}$""")

    fun extract(source: String): List<ImportantClause> {
        val lines = source.lines().map { markup.replace(it, "").trimEnd() }
        val result = mutableListOf<ImportantClause>()
        for ((index, raw) in lines.withIndex()) {
            val cleaned = clean(raw)
            if (cleaned.isBlank() || page.matches(cleaned) || cleaned.startsWith('|')) continue
            val threshold = count.find(cleaned)
            val timing = duration.findAll(cleaned)
                .map { it.value.replace(Regex("""(\d+)-\s+"""), "$1-") }
                .distinct().joinToString(" · ").ifEmpty { null }
            val timeClause = timing != null || timingWords.containsMatchIn(cleaned) &&
                (cleaned.length < 100 || cleaned.contains("short period of time", true) ||
                    cleaned.contains("within minutes", true))
            val mandatory = checks.containsMatchIn(cleaned)
            if (threshold == null && !timeClause && !mandatory) continue
            val pair = pairedAlternatives.find(cleaned)?.let { alternatives(lines, index + 1, raw) }.orEmpty()
            val minimum = threshold?.let { value(it.groupValues[1].ifEmpty { it.groupValues[2] }) }
                ?: 1.takeIf { pair.size == 2 }
            val listedTotal = threshold?.groupValues?.get(3)?.let(::value)
            val total = listedTotal ?: if (pair.size == 2 && threshold == null) 2
            else if (threshold != null && threshold.value.contains("following", true)) {
                listSize(lines, index + 1, numbered.matchEntire(raw)?.groupValues?.get(1)?.length ?: 0)
            } else null
            val continuation = lines.asSequence().drop(index + 1).firstOrNull {
                it.isNotBlank() && !page.matches(it.trim())
            }?.trim()?.takeIf { it.firstOrNull()?.isLowerCase() == true && !it.startsWith('|') }
            val nextLine = lines.asSequence().drop(index + 1).firstOrNull { it.isNotBlank() }?.trim()
            val wording = if (pair.size == 2) cleaned + "\n1. " + pair[0] + "\n2. " + pair[1]
                else if (continuation != null) cleaned + " " + clean(continuation)
                else if (cleaned.endsWith(':') && nextLine != null &&
                    Regex("""^(?:exclusions?|inclusions?):$""", RegexOption.IGNORE_CASE).matches(cleaned) &&
                    numbered.matchEntire(nextLine) == null && !nextLine.startsWith('#')
                ) cleaned + " " + clean(nextLine) else cleaned
            result += ImportantClause(wording, timing ?: if (timeClause) "" else null,
                minimum, total?.takeIf { minimum != null && it >= minimum }, mandatory)
        }
        return result.distinct()
    }

    private fun clean(text: String): String = links.replace(text) { it.groupValues[1] }
        .trim().trimStart('#').trim().replace(marker, "").replace("**", "").trim()

    private fun value(token: String): Int? = token.toIntOrNull()
        ?: numbers.indexOf(token.lowercase(java.util.Locale.ROOT)).takeIf { it >= 1 }

    private fun alternatives(lines: List<String>, start: Int, introduction: String): List<String> {
        val parentDepth = numbered.matchEntire(introduction)?.groupValues?.get(1)?.length ?: 0
        if (listSize(lines, start, parentDepth) != 2) return emptyList()
        val next = lines.asSequence().drop(start).filter(String::isNotBlank).take(2)
            .mapNotNull(numbered::matchEntire).toList()
        if (next.size != 2 || next.any { it.groupValues[1].length <= parentDepth }) return emptyList()
        return next.map { clean(it.groupValues[3]) }
    }

    private fun listSize(lines: List<String>, start: Int, introducingIndent: Int): Int? {
        var expected = 1
        var indent = -1
        for (i in start until lines.size) {
            val raw = lines[i]
            val text = raw.trim()
            if (text.isBlank() || page.matches(text)) continue
            val item = numbered.matchEntire(raw)
            if (item == null) {
                if ((expected == 1 && text.startsWith("**Note:**")) || text.firstOrNull()?.isLowerCase() == true) continue
                return null
            }
            val depth = item.groupValues[1].length
            val ordinal = item.groupValues[2].toIntOrNull() ?: return null
            if (indent == -1) {
                if (depth < introducingIndent || ordinal != 1) return null
                indent = depth
            }
            if (depth > indent) continue
            if (depth < indent || (ordinal == 1 && expected > 1)) break
            if (ordinal != expected) return null
            expected++
        }
        return (expected - 1).takeIf { it >= 2 }
    }
}
