package org.psychiatryreference.app

import android.widget.Toast
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.psychiatryreference.reference.Entry
import org.psychiatryreference.reference.ReferenceCatalog
import org.psychiatryreference.design.SoftAction
import org.psychiatryreference.design.SoftSurface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Reader(entry: Entry, catalog: ReferenceCatalog, settings: LocalSettings, accent: Color, back: () -> Unit, open: (Entry) -> Unit) {
    var section by rememberSaveable { mutableIntStateOf(0) }
    var showShare by rememberSaveable { mutableStateOf(false) }
    var shareMode by rememberSaveable { mutableIntStateOf(0) }
    var readerIndex by rememberSaveable { mutableIntStateOf(settings.readingPosition(entry.id)) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bookmarked = entry.id in settings.bookmarks
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        SoftAction("Back", onClick = back)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (entry.id in settings.pinned || settings.pinned.size < 4) {
                TextButton(onClick = { settings.togglePin(entry.id) }) {
                    Text(if (entry.id in settings.pinned) "Unpin" else "Pin")
                }
            }
            SoftAction(
                if (bookmarked) "Bookmarked" else "Bookmark",
                onClick = { settings.toggleBookmark(entry.id) },
                selected = bookmarked
            )
        }
    }
    val compact = section == 0 && readerIndex > 0
    Text(entry.title, style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
        maxLines = if (compact) 2 else Int.MAX_VALUE, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    if (!compact) {
        Text(entry.chapter, color = accent, style = MaterialTheme.typography.labelLarge)
        entry.bookCitation?.let { citation ->
            Text("DSM-5-TR · p. ${citation.page}", style = MaterialTheme.typography.labelMedium)
        }
    }
    val sectionNow = remember(entry, readerIndex) {
        val marks = readerSections(entry)
        val at = marks.indexOfLast { it.second <= readerIndex }.coerceAtLeast(0)
        val from = (marks[at].second - 1).coerceAtLeast(0)
        val to = ((marks.getOrNull(at + 1)?.second ?: entry.readingBlocks.size + 1) - 1)
            .coerceIn(from, entry.readingBlocks.size)
        entry.readingBlocks.subList(from, to).takeIf { it.isNotEmpty() }?.let { SharedSection(marks[at].first, it) }
    }
    val icd = entry.icdCitation
    if (icd != null) Text("ICD-11 MMS · ${entry.code}", style = MaterialTheme.typography.labelMedium)
    val sections = when {
        icd != null -> listOf("Description", "Source", "Important")
        entry.sourceText == null -> listOf("Criteria", "Specifiers", "Coding", "Source")
        else -> listOf("Criteria", "Source", "Important")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            TabRow(sections, section, accent) { section = it }
        }
        SoftAction("Share", onClick = { showShare = true })
    }
    if (showShare) ModalBottomSheet(onDismissRequest = { showShare = false }) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp)) {
                Text("Share reference", style = MaterialTheme.typography.titleLarge)
                Text(shareText(entry, false), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                val shareOptions = if (sectionNow == null) listOf("Citation", "Full entry") else listOf("Citation", "Full entry", "Section")
                val mode = shareMode.coerceIn(0, shareOptions.lastIndex)
                TabRow(shareOptions, mode, accent) {
                    shareMode = it
                }
                if (mode == 2 && sectionNow != null) Text(sectionNow.title, style = MaterialTheme.typography.labelMedium)
                for (target in ShareTarget.entries) {
                    TextButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            showShare = false
                            scope.launch {
                                try {
                                    shareEntry(context, entry, target, mode == 1, if (mode == 2) sectionNow else null)
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (_: Exception) {
                                    Toast.makeText(context, "Could not open the share destination.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    ) { Text(target.label) }
                }
            }
    }
    if (sections.getOrNull(section) == "Important") {
        ImportantPane(entry) { section = 0 }
        return
    }
    if (section == 0 && entry.sourceText != null) {
        ReadingPane(entry, settings, catalog.entries.firstOrNull { it.id == entry.relatedId }, open) { readerIndex = it }
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(start = 7.dp, end = 7.dp, top = 9.dp, bottom = 20.dp)) {
        item {
            SoftSurface(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val sourceText = entry.sourceText
                    if (sourceText != null) {
                        run {
                            val citation = entry.bookCitation
                            if (icd != null) {
                                Text("WHO ICD-11 MMS · 2018", style = MaterialTheme.typography.titleMedium)
                                CitationField("Chapter", icd.chapter)
                                CitationField("Diagnostic group", entry.chapter)
                                CitationField("ICD-11 code", entry.code)
                                icd.printedPage?.let { CitationField("Printed page", it.toString()) }
                                CitationField("PDF page", icd.pdfPage.toString())
                            } else if (citation != null) {
                                Text("DSM‑5‑TR", style = MaterialTheme.typography.titleMedium)
                                CitationField("Chapter", citation.chapter)
                                CitationField("Broad diagnostic rubric", citation.rubric)
                                CitationField("Printed page · start of diagnostic criteria", citation.page.toString())
                            } else {
                                Text("Imported Markdown", style = MaterialTheme.typography.titleMedium)
                                CitationField("Source heading", entry.chapter)
                                Text("Verified book pagination is unavailable for this source.")
                            }
                        }
                    } else when (section) {
                        0 -> {
                            Text("Demo criteria layout", style = MaterialTheme.typography.titleMedium)
                            Text("This entry demonstrates the reader layout. Licensed clinical criteria are pending.")
                            DemoRow("A", "Placeholder for a criterion and its nested requirements.")
                            DemoRow("B", "Placeholder for a qualifier or exclusion, where applicable.")
                        }
                        1 -> Text("This tab demonstrates where verified specifiers will appear.")
                        2 -> Text("${entry.code} · Demo identifier", style = MaterialTheme.typography.titleMedium)
                        3 -> Text("Demonstration dataset · Version 0.1\nClinical source and revision details will appear here for verified entries.")
                    }
                }
            }
        }
        if (section == 0) {
            val related = catalog.entries.firstOrNull { it.id == entry.relatedId }
            if (related != null) item {
                Text("Related entry", style = MaterialTheme.typography.titleSmall)
                EntryRow(related, true, open = open)
            }
        }
    }
}

@Composable
private fun CitationField(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun DemoRow(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        Text(value, fontSize = 17.sp)
    }
}

@Composable
internal fun SettingsPanel(tab: Int, settings: LocalSettings, accent: Color) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    when (tab) {
        0 -> {
            Text("Theme", style = MaterialTheme.typography.titleMedium)
            TabRow(listOf("System", "Light", "Dark"), settings.theme, accent, onSelect = settings::chooseTheme)
            Text("Reading size", style = MaterialTheme.typography.titleMedium)
            TabRow(listOf("Comfortable", "Large"), if (settings.largeReading) 1 else 0, accent) {
                settings.chooseReadingSize(it == 1)
            }
        }
        1 -> {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Keep recent history")
                Switch(checked = settings.historyEnabled, onCheckedChange = settings::setHistory)
            }
            TextButton(onClick = { confirming = true }, enabled = settings.recent.isNotEmpty()) { Text("Clear recent history") }
        }
        2 -> Text("Import a UTF-8 Markdown file to use it as the offline source for search and reading.")
    }
    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text("Clear recent history?") },
        text = { Text("This removes recently opened entries from this device.") },
        confirmButton = { TextButton(onClick = { settings.clearHistory(); confirming = false }) { Text("Clear") } },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text("Cancel") } }
    )
}
