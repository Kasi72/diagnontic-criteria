package org.psychiatryreference.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.psychiatryreference.reference.Entry

@Composable
internal fun ComparePane(entries: List<Entry>, settings: LocalSettings, accent: Color, open: (Entry) -> Unit) {
    val saved = entries.filter { it.id in settings.bookmarks || it.id in settings.pinned }
    val dsm = saved.filter { it.icdCitation == null }
    val icd = saved.filter { it.icdCitation != null }
    var first by rememberSaveable { mutableStateOf<String?>(null) }
    var second by rememberSaveable { mutableStateOf<String?>(null) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val left = dsm.firstOrNull { it.id == first }
    val right = icd.firstOrNull { it.id == second }
    val states = rememberSaveableStateHolder()
    if (left == null || right == null) {
        Text("Choose one saved entry from each catalog.", style = MaterialTheme.typography.bodyMedium)
        ComparePicker("DSM-5-TR", dsm, left) { first = it.id }
        ComparePicker("ICD-11", icd, right) { second = it.id }
        return
    }
    TabRow(listOf("DSM-5-TR", "ICD-11"), selected, accent) { selected = it }
    val entry = if (selected == 0) left else right
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = { first = null; second = null }) { Text("Change entries") }
        TextButton(onClick = { open(entry) }) { Text("Open full entry") }
    }
    Text(entry.title, style = MaterialTheme.typography.titleMedium)
    entry.bookCitation?.let { Text("DSM-5-TR · p. ${it.page}") }
    entry.icdCitation?.let { Text("ICD-11 MMS 2018 · ${entry.code} · PDF p. ${it.pdfPage}") }
    states.SaveableStateProvider(entry.id) { ReadingPane(entry, settings, null, open) }
}

@Composable
private fun ComparePicker(label: String, entries: List<Entry>, selected: Entry?, choose: (Entry) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }, enabled = entries.isNotEmpty()) {
            Text(selected?.title ?: if (entries.isEmpty()) "Save a $label entry first" else "Choose $label")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            entries.forEach { entry ->
                DropdownMenuItem(
                    text = { Text(entry.title) },
                    onClick = { expanded = false; choose(entry) },
                    modifier = Modifier.widthIn(max = 320.dp)
                )
            }
        }
    }
}
