package org.psychiatryreference.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.psychiatryreference.design.SoftSurface
import org.psychiatryreference.reference.Entry
import org.psychiatryreference.reference.ReferenceCatalog

@Composable
internal fun TabRow(
    labels: List<String>,
    selected: Int,
    accent: Color,
    modifier: Modifier = Modifier,
    colors: List<Color>? = null,
    icons: List<ImageVector>? = null,
    onSelect: (Int) -> Unit
) {
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        labels.forEachIndexed { index, label ->
            val active = selected == index
            val color = colors?.get(index) ?: accent
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            SoftSurface(
                Modifier.weight(1f).fillMaxHeight().selectable(
                    selected = active, role = Role.Tab, onClick = { onSelect(index) },
                    interactionSource = interaction, indication = null
                ),
                inset = active || pressed, accent = if (active) color else Color.Unspecified
            ) {
                Column(
                    Modifier.align(Alignment.Center).heightIn(min = if (icons == null) 48.dp else 62.dp).padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
                ) {
                    icons?.get(index)?.let {
                        Icon(it, contentDescription = null, modifier = Modifier.size(21.dp), tint = color)
                    }
                    Text(label, style = MaterialTheme.typography.labelMedium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        color = if (active) color else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
internal fun EntryRow(entry: Entry, raised: Boolean = false, query: String = "", open: (Entry) -> Unit) {
    val click = Modifier.fillMaxWidth().clickable(role = Role.Button) { open(entry) }
    val text: @Composable () -> Unit = {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(entry.title, style = MaterialTheme.typography.titleMedium)
            if (entry.icdCitation != null) {
                Text("ICD-11 · ${entry.code}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            } else if (query.isNotBlank() && entry.mentionedCodes.any { it.equals(query.trim(), true) } &&
                entry.code.split(',').none { it.trim().equals(query.trim(), true) }) {
                val role = if (entry.specifierCodes.any { it.equals(query.trim(), true) }) "Specifier code" else "Code mentioned in entry"
                Text("${query.trim().uppercase()} · $role", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            } else if (entry.code.isNotBlank()) {
                Text(entry.code, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            }
            Text(entry.chapter, style = MaterialTheme.typography.bodySmall)
        }
    }
    if (raised) SoftSurface(click) { text() }
    else Column(click) { text(); HorizontalDivider() }
}

@Composable
internal fun EntryList(entries: List<Entry>, open: (Entry) -> Unit, query: String = "") {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 9.dp)
    ) {
        items(entries, key = { it.id }) { EntryRow(it, query = query, open = open) }
    }
}

@Composable
internal fun CatalogScope(both: Boolean, onChange: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = !both, onClick = { onChange(false) }, label = { Text("Current catalog") })
        FilterChip(selected = both, onClick = { onChange(true) }, label = { Text("Both catalogs") })
    }
}

internal fun exactCodeMatch(query: String, vararg catalogs: ReferenceCatalog?): Entry? {
    val code = query.trim()
    if (code.isEmpty()) return null
    return catalogs.filterNotNull().flatMap { it.entries }.filter {
        it.code.split(',').any { primary -> primary.trim().equals(code, true) } ||
            it.specifierCodes.any { specifier -> specifier.equals(code, true) }
    }.singleOrNull()
}

@Composable
internal fun CombinedResults(dsm: List<Entry>, icd: List<Entry>, query: String, open: (Entry) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
        for ((label, hits) in listOf("DSM-5-TR" to dsm, "ICD-11 MMS" to icd)) {
            item(key = label) {
                Text("$label · ${hits.size}", Modifier.padding(top = 12.dp, bottom = 6.dp),
                    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                if (hits.isEmpty()) Text("No matches", style = MaterialTheme.typography.bodySmall)
            }
            items(hits, key = { it.id }) { EntryRow(it, query = query, open = open) }
        }
    }
}

@Composable
internal fun HomeReferences(last: Entry?, pinned: List<Entry>, open: (Entry) -> Unit,
    assessmentsPinned: Boolean, assessments: () -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (last != null) {
            item { Text("Continue reading", style = MaterialTheme.typography.titleSmall) }
            item { EntryRow(last, raised = true, open = open) }
        }
        if (pinned.isNotEmpty() || assessmentsPinned) {
            item { Text("Pinned references", style = MaterialTheme.typography.titleSmall) }
            items(pinned, key = { it.id }) { EntryRow(it, open = open) }
            if (assessmentsPinned) item { TextButton(onClick = assessments) { Text("Cross-cutting assessments") } }
        }
        if (!assessmentsPinned) item { TextButton(onClick = assessments) { Text("Cross-cutting assessments") } }
    }
}

@Composable
internal fun ChapterList(catalog: ReferenceCatalog, open: (Entry) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    val groups = catalog.entries.groupBy { it.chapter }.toSortedMap()
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(horizontal = 7.dp, vertical = 9.dp)) {
        groups.forEach { (chapter, entries) ->
            item(key = chapter) {
                SoftSurface(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) {
                        expanded = if (expanded == chapter) null else chapter
                    },
                    inset = expanded == chapter
                ) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(chapter, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text(if (expanded == chapter) "−" else "+")
                    }
                }
            }
            if (expanded == chapter) items(entries, key = { it.id }) { EntryRow(it, open = open) }
        }
    }
}
