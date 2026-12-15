package org.psychiatryreference.reference

import java.util.Locale

data class BookCitation(val chapter: String, val rubric: String, val page: Int)
data class IcdCitation(val chapter: String, val printedPage: Int?, val pdfPage: Int)

data class Entry(
    val id: String,
    val title: String,
    val chapter: String,
    val aliases: List<String>,
    val code: String,
    val relatedId: String? = null,
    val sourceText: String? = null,
    val sourceLine: Int? = null,
    val sourceHeading: String? = null,
    val bookCitation: BookCitation? = null,
    val icdCitation: IcdCitation? = null,
    val mentionedCodes: Set<String> = emptySet(),
    val specifierCodes: Set<String> = emptySet()
) {
    val readingBlocks: List<ReaderBlock> by lazy { CriteriaLayout.parse(sourceText.orEmpty(), title) }
}

enum class SearchScope { All, Disorders, Codes }

class ReferenceCatalog(val entries: List<Entry>) {
    private data class Indexed(
        val entry: Entry, val names: List<String>, val codes: List<String>,
        val specifiers: List<String>, val mentions: List<String>
    )

    private val indexed = entries.map { entry ->
        Indexed(entry, (listOf(entry.title) + entry.aliases).map(::normalize),
            entry.code.split(',').map(::normalize).filter(String::isNotBlank),
            entry.specifierCodes.map(::normalize), entry.mentionedCodes.map(::normalize))
    }

    fun search(query: String, scope: SearchScope): List<Entry> {
        val target = normalize(query)
        if (target.isBlank()) return emptyList()
        val words = target.split(' ')
        return indexed.mapNotNull { (entry, names, codes, specifiers, mentions) ->
            val fields = when (scope) {
                SearchScope.All -> names + codes
                SearchScope.Disorders -> names
                SearchScope.Codes -> codes
            }
            val rank = when {
                target in fields -> 0
                scope != SearchScope.Disorders && target in specifiers -> 1
                scope != SearchScope.Disorders && target in mentions -> 2
                fields.any { it.startsWith(target) } -> 3
                fields.any { field -> words.all { it in field } } -> 4
                else -> return@mapNotNull null
            }
            entry to rank
        }.sortedWith(compareBy({ it.second }, { it.first.title }))
            .map { it.first }
    }

    private fun normalize(value: String): String = value.lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9]+"), " ").trim()
}

val demoCatalog = ReferenceCatalog(listOf(
    Entry("ocd", "Obsessive-Compulsive Disorder", "Obsessive-compulsive and related", listOf("OCD"), "DEMO-01", "ocpd"),
    Entry("ocpd", "Obsessive-Compulsive Personality Disorder", "Personality disorders", listOf("OCPD"), "DEMO-02"),
    Entry("bipolar-ii", "Bipolar II Disorder", "Bipolar and related", listOf("Bipolar 2"), "DEMO-03", "episode"),
    Entry("episode", "Hypomanic Episode", "Bipolar and related", listOf("Hypomania"), "DEMO-04"),
    Entry("mdd", "Major Depressive Disorder", "Depressive disorders", listOf("MDD", "Depression"), "DEMO-05"),
    Entry("pdd", "Persistent Depressive Disorder", "Depressive disorders", listOf("Dysthymia", "Depression"), "DEMO-06"),
    Entry("ptsd", "Posttraumatic Stress Disorder", "Trauma- and stressor-related", listOf("PTSD"), "DEMO-07"),
    Entry("adhd", "Attention-Deficit/Hyperactivity Disorder", "Neurodevelopmental disorders", listOf("ADHD"), "DEMO-08")
))
