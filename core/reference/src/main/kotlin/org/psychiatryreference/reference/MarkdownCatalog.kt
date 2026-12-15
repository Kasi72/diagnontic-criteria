package org.psychiatryreference.reference

import java.util.Locale

/** Indexes explicit criteria blocks while retaining their source line breaks and list markers. */
object MarkdownCatalog {
    private val heading = Regex("""^ {0,3}(#{1,6})\s+(.+?)\s*#*\s*$""")
    private val criteriaHeading = Regex("""^Diagnostic Criteria(?:\b.*)?$""", RegexOption.IGNORE_CASE)
    private val code = Regex("""\b[A-Z][0-9]{2}(?:\.[A-Z0-9]{1,4})?\b""")
    private val specifierCode = Regex(
        """^\s*(?:\|\s*)?(?:\*\*)?([A-Z][0-9]{2}\.[A-Z0-9]{1,4})(?:\*\*)?\s*(?:\|\s*)?(?:\*\*)?With\b""",
        RegexOption.MULTILINE
    )
    private val fence = Regex("""^ {0,3}(`{3,}|~{3,}).*$""")
    private val continuationStarts = listOf(
        "Intellectual Developmental Disorder (Intellectual",
        "Substance/Medication-Induced Bipolar and Related",
        "Bipolar and Related Disorder Due to Another Medical",
        "Substance/Medication-Induced Obsessive-Compulsive",
        "Obsessive-Compulsive and Related Disorder Due to",
        "Functional Neurological Symptom Disorder (Conversion",
        "Psychological Factors Affecting Other Medical",
        "Major or Mild Neurocognitive Disorder Due to",
        "Substance/Medication-Induced Major or Mild"
    )

    private data class Heading(val level: Int, val title: String, val line: Int)

    fun parse(markdown: String): ReferenceCatalog {
        val lines = markdown.removePrefix("\uFEFF").lines()
        val headings = mutableListOf<Heading>()
        var activeFence: String? = null
        for ((index, line) in lines.withIndex()) {
            val marker = fence.matchEntire(line)?.groupValues?.get(1)
            if (marker != null) {
                val active = activeFence
                if (active == null) activeFence = marker
                else if (marker.first() == active.first() && marker.length >= active.length &&
                    line.trim() == marker
                ) activeFence = null
                continue
            }
            if (activeFence != null) continue
            val match = heading.matchEntire(line) ?: continue
            headings += Heading(match.groupValues[1].length, match.groupValues[2], index)
        }

        val parents = mutableListOf<Heading>()
        val entries = mutableListOf<Entry>()
        val idCounts = mutableMapOf<String, Int>()
        for ((index, current) in headings.withIndex()) {
            while (parents.lastOrNull()?.level?.let { it >= current.level } == true) {
                parents.removeAt(parents.lastIndex)
            }
            if (criteriaHeading.matches(current.title) && !current.title.equals("Diagnostic Criteria and Codes", true)) {
                val disorder = parents.lastOrNull() ?: continue
                val nextHeading = headings.asSequence().drop(index + 1).firstOrNull { it.level <= current.level }
                val body = lines.subList(current.line + 1, nextHeading?.line ?: lines.size).joinToString("\n").trim('\n', '\r')
                if (body.isBlank()) continue
                val originalTitle = disorder.title.removeSurrounding("**")
                val prior = headings.getOrNull(index - 2)
                val title = if (prior != null && prior.line < disorder.line &&
                    prior.level == disorder.level && prior.title != originalTitle &&
                    lines.subList(prior.line + 1, disorder.line).all(String::isBlank) &&
                    continuationStarts.any { prior.title.startsWith(it) }
                ) "${prior.title} $originalTitle" else originalTitle
                val chapter = parents.getOrNull(parents.lastIndex - 1)?.title ?: "Imported reference"
                val key = "$chapter/$originalTitle".lowercase(Locale.ROOT)
                val occurrence = (idCounts[key] ?: 0) + 1
                idCounts[key] = occurrence
                entries += Entry(
                    id = "md:$key:$occurrence",
                    title = title,
                    chapter = chapter,
                    aliases = demoCatalog.entries.firstOrNull { it.title.equals(title, true) }?.aliases.orEmpty(),
                    code = code.findAll(current.title).map { it.value }.distinct().joinToString(", "),
                    sourceText = body,
                    sourceLine = current.line + 1,
                    sourceHeading = current.title,
                    mentionedCodes = code.findAll(body).map { it.value }.toSet(),
                    specifierCodes = specifierCode.findAll(body).map { it.groupValues[1] }.toSet()
                )
            }
            parents += current
        }
        require(entries.isNotEmpty()) { "No Diagnostic Criteria headings found under disorder headings." }
        return ReferenceCatalog(entries)
    }
}
