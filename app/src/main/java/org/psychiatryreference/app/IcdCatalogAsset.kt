package org.psychiatryreference.app

import android.content.Context
import org.json.JSONArray
import org.psychiatryreference.reference.Entry
import org.psychiatryreference.reference.IcdCitation
import org.psychiatryreference.reference.ReferenceCatalog

private val aliases = mapOf(
    "6A02" to listOf("autism", "ASD"),
    "6A05" to listOf("ADHD", "attention deficit hyperactivity disorder"),
    "6B00" to listOf("GAD", "generalized anxiety disorder"),
    "6B20" to listOf("OCD"),
    "6B40" to listOf("PTSD", "posttraumatic stress disorder"),
    "6B41" to listOf("complex PTSD", "CPTSD")
)

internal fun loadIcdCatalog(context: Context): ReferenceCatalog {
    val data = context.assets.open("icd11-mms-2018.json").bufferedReader().use { JSONArray(it.readText()) }
    return ReferenceCatalog(List(data.length()) { index ->
        val row = data.getJSONObject(index)
        val code = row.getString("code")
        val group = row.getString("group")
        val paragraphs = row.getJSONArray("paragraphs")
        Entry(
            id = "icd11:$code",
            title = row.getString("title"),
            chapter = group,
            aliases = aliases[code].orEmpty(),
            code = code,
            sourceText = List(paragraphs.length()) { paragraphs.getString(it) }.joinToString("\n\n"),
            sourceHeading = "Classification description",
            icdCitation = IcdCitation(row.getString("chapter"), row.optInt("printedPage").takeIf { it > 0 }, row.getInt("pdfPage"))
        )
    })
}
