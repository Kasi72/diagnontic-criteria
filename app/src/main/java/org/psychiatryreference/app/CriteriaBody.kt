package org.psychiatryreference.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextLayoutResult
import org.psychiatryreference.reference.ReaderBlock

private val emphasis = Regex("""\*\*(.+?)\*\*|__(.+?)__|(?<!\w)_(.+?)_(?!\w)|(?<!\*)\*([^*]+?)\*(?!\*)|<sup>([^<]+)</sup>""")
private val escaped = Regex("""\\([\[\]()*_|\\])""")
internal val LocalLargeReading = staticCompositionLocalOf { false }

private fun formatted(text: String, query: String = "", highlight: SpanStyle = SpanStyle(),
    active: SpanStyle = highlight, activeOccurrence: Int = -1) = buildAnnotatedString {
    val clean = escaped.replace(text) { it.groupValues[1] }
    var offset = 0
    for (match in emphasis.findAll(clean)) {
        append(clean.substring(offset, match.range.first))
        val bold = match.groups[1] != null || match.groups[2] != null
        val style = when {
            match.groups[5] != null -> SpanStyle(baselineShift = BaselineShift.Superscript)
            bold -> SpanStyle(fontWeight = FontWeight.SemiBold)
            else -> SpanStyle(fontStyle = FontStyle.Italic)
        }
        withStyle(style) {
            append(match.groupValues.drop(1).first(String::isNotEmpty))
        }
        offset = match.range.last + 1
    }
    append(clean.substring(offset))
    if (query.isNotEmpty()) {
        val rendered = toAnnotatedString().text
        matchingOffsets(rendered, query).forEachIndexed { index, start ->
            addStyle(if (index == activeOccurrence) active else highlight, start, start + query.length)
        }
    }
}

@Composable
internal fun CriteriaBlock(block: ReaderBlock, modifier: Modifier = Modifier, matchQuery: String = "",
    activeOccurrence: Int = -1) {
    val colors = MaterialTheme.colorScheme
    val highlight = SpanStyle(color = colors.onTertiaryContainer, background = colors.tertiaryContainer)
    val active = SpanStyle(color = colors.onPrimary, background = colors.primary)
    val render = { text: String -> formatted(text, matchQuery, highlight, active, activeOccurrence) }
    val base = MaterialTheme.typography.bodyLarge
    val scale = if (LocalLargeReading.current) 1.16f else 1f
    val bodyStyle = base.copy(
        fontSize = base.fontSize * scale,
        lineHeight = base.lineHeight * scale,
        textAlign = TextAlign.Justify,
        lineBreak = LineBreak.Paragraph
    )
    Column(modifier.fillMaxWidth()) {
        when (block) {
            is ReaderBlock.Prose -> MatchedText(
                render(block.text), Modifier.fillMaxWidth(),
                if (block.heading) MaterialTheme.typography.titleSmall else bodyStyle, matchQuery, activeOccurrence
            )
            is ReaderBlock.ListItem -> Row(
                Modifier.fillMaxWidth().padding(start = (block.depth.coerceAtMost(12) * 3).dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(block.label, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                MatchedText(render(block.text), Modifier.weight(1f), bodyStyle, matchQuery, activeOccurrence)
            }
            is ReaderBlock.Table -> CodingRows(block, bodyStyle, render)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MatchedText(text: AnnotatedString, modifier: Modifier, style: TextStyle, query: String, occurrence: Int) {
    if (occurrence < 0) {
        Text(text, modifier, style = style)
        return
    }
    val requester = remember { BringIntoViewRequester() }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val offset = remember(text.text, query, occurrence) { matchingOffsets(text.text, query).getOrNull(occurrence) }
    LaunchedEffect(layout, offset) {
        val result = layout
        if (result != null && offset != null && offset < result.layoutInput.text.length) {
            requester.bringIntoView(result.getBoundingBox(offset))
        }
    }
    Text(text, modifier.bringIntoViewRequester(requester), style = style, onTextLayout = { layout = it })
}

@Composable
private fun CodingRows(table: ReaderBlock.Table, bodyStyle: TextStyle, render: (String) -> androidx.compose.ui.text.AnnotatedString) {
    var filtering by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf("") }
    val rows = table.rows.filter { filter.isBlank() || it.any { cell -> formatted(cell).text.contains(filter.trim(), true) } }
    val clipboard = LocalClipboardManager.current
    val codePattern = Regex("[A-Z0-9]{3,5}(?:\\.[A-Z0-9]+)?")
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (table.rows.size >= 6) TextButton(onClick = {
                filtering = !filtering
                if (!filtering) filter = ""
            }) { Text(if (filtering) "Clear table filter" else "Filter coding table") }
            if (filtering) OutlinedTextField(filter, { filter = it }, Modifier.fillMaxWidth(),
                singleLine = true, label = { Text("Substance, severity or code") })
            if (rows.isEmpty()) Text("No matching rows")
            rows.forEachIndexed { index, row ->
                if (index > 0) HorizontalDivider()
                if (table.headers.isEmpty()) {
                    Text(
                        render(row.filter(String::isNotBlank).joinToString(" ")),
                        modifier = Modifier.fillMaxWidth(),
                        style = bodyStyle
                    )
                } else {
                    row.forEachIndexed { column, cell ->
                        if (cell.isBlank()) return@forEachIndexed
                        val header = table.headers.getOrNull(column).orEmpty()
                        when {
                            column == 0 && header.isBlank() ->
                                Text(render(cell), style = MaterialTheme.typography.titleSmall)
                            header.isBlank() -> Text(render(cell))
                            else -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(render(header), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                Column(Modifier.weight(1f)) {
                                    Text(render(cell), style = MaterialTheme.typography.bodyMedium)
                                    val code = formatted(cell).text.trim()
                                    if (codePattern.matches(code) && code.any(Char::isDigit)) {
                                        TextButton(onClick = {
                                            val qualifier = row.firstOrNull().orEmpty()
                                            clipboard.setText(AnnotatedString(listOf(code, formatted(qualifier).text,
                                                formatted(header).text).filter(String::isNotBlank).distinct().joinToString(" · ")))
                                        }) { Text("Copy") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun ReaderBlock.visibleText(): String = when (this) {
    is ReaderBlock.Prose -> text
    is ReaderBlock.ListItem -> text
    is ReaderBlock.Table -> (headers + rows.flatten()).joinToString(" ")
}

internal fun ReaderBlock.matchesReaderQuery(query: String): Boolean = when (this) {
    is ReaderBlock.Prose, is ReaderBlock.ListItem ->
        formatted(visibleText()).text.contains(query, ignoreCase = true)
    is ReaderBlock.Table -> {
        val rendered = if (headers.isEmpty()) rows.map { it.joinToString(" ") } else headers + rows.flatten()
        rendered.any { formatted(it).text.contains(query, ignoreCase = true) }
    }
}

private fun matchingOffsets(text: String, query: String): List<Int> = buildList {
    if (query.isEmpty()) return@buildList
    var start = text.indexOf(query, ignoreCase = true)
    while (start >= 0) {
        add(start)
        start = text.indexOf(query, start + query.length, ignoreCase = true)
    }
}

internal fun ReaderBlock.readerMatchCount(query: String): Int = when (this) {
    is ReaderBlock.Table -> if (matchesReaderQuery(query)) 1 else 0
    else -> matchingOffsets(formatted(visibleText()).text, query).size
}
