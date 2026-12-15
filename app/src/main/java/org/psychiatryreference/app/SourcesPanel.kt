package org.psychiatryreference.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.psychiatryreference.reference.ReferenceCatalog
import org.psychiatryreference.reference.demoCatalog

@Composable
internal fun SourcesPanel(
    dsm: ReferenceCatalog,
    icd: ReferenceCatalog?,
    loading: Boolean,
    message: String?,
    importSource: () -> Unit
) {
    val dsmChapters = remember(dsm) {
        dsm.entries.mapNotNull { it.bookCitation?.chapter }.groupingBy { it }.eachCount().toSortedMap()
    }
    val verified = dsmChapters.values.sum()
    val icdChapters = remember(icd) {
        icd?.entries.orEmpty().mapNotNull { it.icdCitation?.chapter }.groupingBy { it }.eachCount()
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            SourceCard(if (verified > 0) "DSM-5-TR" else "Diagnostic criteria source") {
                when {
                    loading && dsm === demoCatalog -> Text("Opening reference…")
                    dsm === demoCatalog -> Text("Sample entries available. No verified edition is loaded.")
                    verified == 0 -> Text("Imported Markdown · ${dsm.entries.size} entries · edition and printed pages unverified")
                    else -> {
                        Text("${dsm.entries.size} criteria entries · ${dsmChapters.size} chapters")
                        Text("$verified entries have printed page citations.", style = MaterialTheme.typography.bodySmall)
                        dsmChapters.forEach { (chapter, count) -> CoverageRow(chapter, count) }
                    }
                }
            }
        }
        item {
            SourceCard("WHO ICD-11 MMS · 2018") {
                if (icd == null) Text(if (loading) "Opening reference…" else "Source unavailable.")
                else {
                    Text("${icd.entries.size} codes across the three bundled chapters")
                    icdChapters.forEach { (chapter, count) ->
                        val no = when (chapter) {
                            "Mental, behavioural or neurodevelopmental disorders" -> "06"
                            "Sleep-wake disorders" -> "07"
                            "Conditions related to sexual health" -> "17"
                            else -> null
                        }
                        CoverageRow(if (no == null) chapter else "$no · $chapter", count)
                    }
                    Text("Entries can show printed and PDF page numbers.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            TextButton(onClick = importSource, enabled = !loading) { Text("Import or replace criteria Markdown") }
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun SourceCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun CoverageRow(label: String, count: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(count.toString(), style = MaterialTheme.typography.labelLarge)
    }
}
