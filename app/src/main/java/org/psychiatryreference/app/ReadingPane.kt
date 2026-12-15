package org.psychiatryreference.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.psychiatryreference.reference.Entry
import org.psychiatryreference.reference.ReaderBlock

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReadingPane(entry: Entry, settings: LocalSettings, related: Entry?, open: (Entry) -> Unit,
    onPosition: (Int) -> Unit = {}) {
    val blocks = entry.readingBlocks
    val state = rememberLazyListState(
        settings.readingPosition(entry.id).coerceIn(0, blocks.size),
        settings.readingOffset(entry.id).coerceAtLeast(0)
    )
    val scope = rememberCoroutineScope()
    var finding by rememberSaveable { mutableStateOf(false) }
    var jumps by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val findFocus = remember { FocusRequester() }
    val results = remember(query, blocks) {
        if (query.isBlank()) emptyList()
        else blocks.flatMapIndexed { index, block ->
            List(block.readerMatchCount(query.trim())) { occurrence -> index to occurrence }
        }
    }
    val match = results.getOrNull(selected)
    fun savePosition() {
        val index = state.firstVisibleItemIndex
        settings.saveReadingPosition(entry.id, index.coerceAtMost(blocks.size),
            if (index <= blocks.size) state.firstVisibleItemScrollOffset else 0)
    }
    fun next() { if (results.isNotEmpty()) selected = (selected + 1) % results.size }
    LaunchedEffect(match) { if (match != null) state.scrollToItem(match.first + 1) }
    LaunchedEffect(state) {
        snapshotFlow { state.firstVisibleItemIndex }.collect { onPosition(it) }
    }
    DisposableEffect(entry.id, state) { onDispose { savePosition() } }
    LaunchedEffect(entry.id, state) {
        snapshotFlow { state.isScrollInProgress }.distinctUntilChanged().collect { if (!it) savePosition() }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = { finding = !finding; if (!finding) query = "" }) {
            Text(if (finding) "Close find" else "Find in entry")
        }
        TextButton(onClick = { jumps = true }) { Text("Jump to") }
    }
    if (finding) {
        LaunchedEffect(Unit) { findFocus.requestFocus() }
        OutlinedTextField(
            value = query, onValueChange = { query = it; selected = 0 },
            modifier = Modifier.fillMaxWidth().focusRequester(findFocus),
            singleLine = true, label = { Text("Find text or code") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { next() })
        )
        if (query.isNotBlank()) Row {
            Text(if (results.isEmpty()) "No matches" else "Match ${selected + 1} of ${results.size}", Modifier.weight(1f))
            TextButton(enabled = results.isNotEmpty(), onClick = { selected = (selected + results.size - 1) % results.size }) { Text("Previous") }
            TextButton(enabled = results.isNotEmpty(), onClick = { next() }) { Text("Next") }
        }
    }
    if (jumps) {
        val choices = readerSections(entry)
        val current = choices.lastOrNull { it.second <= state.firstVisibleItemIndex }
        ModalBottomSheet(onDismissRequest = { jumps = false }) {
                Text("Jump to section", Modifier.padding(horizontal = 24.dp), style = MaterialTheme.typography.titleLarge)
                LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                    itemsIndexed(choices) { _, (label, index) ->
                        TextButton(onClick = { jumps = false; scope.launch { state.scrollToItem(index) } },
                            modifier = Modifier.fillMaxWidth()) { Text(if (index == current?.second) "$label · Current" else label) }
                    }
                }
        }
    }
    LazyColumn(
        state = state,
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 14.dp)
    ) {
        item {
            Text(entry.sourceHeading ?: "Overview", style = MaterialTheme.typography.titleMedium)
            if (blocks.isEmpty()) Text("This entry has no separate description in the supplied edition.")
        }
        itemsIndexed(blocks) { index, block ->
            SelectionContainer {
                CriteriaBlock(
                    block,
                    if (index == match?.first) Modifier.background(
                        MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.small
                    ).padding(8.dp) else Modifier,
                    matchQuery = query.trim(),
                    activeOccurrence = match?.takeIf { it.first == index }?.second ?: -1
                )
            }
        }
        if (related != null) item { EntryRow(related, true, open = open) }
    }
}

internal fun readerSections(entry: Entry): List<Pair<String, Int>> = buildList {
    add((entry.sourceHeading ?: "Overview") to 0)
    val blocks = entry.readingBlocks
    val specifier = blocks.indexOfFirst { it.visibleText().trimStart('*', '_').startsWith("Specify", true) }
    if (specifier >= 0) add("Specifiers" to specifier + 1)
    val coding = blocks.indexOfFirst {
        it is ReaderBlock.Table || it.visibleText().trimStart('*', '_').startsWith("Coding", true) ||
            it.visibleText().trimStart('*', '_').startsWith("Code ", true)
    }
    if (coding >= 0) add("Coding" to coding + 1)
    blocks.forEachIndexed { index, block ->
        if (block is ReaderBlock.Prose && block.heading) add(block.text to index + 1)
    }
}.distinctBy { it.second }.sortedBy { it.second }
