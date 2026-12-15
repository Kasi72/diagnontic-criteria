package org.psychiatryreference.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.psychiatryreference.reference.Entry
import org.psychiatryreference.reference.ImportantCriteria
import org.psychiatryreference.reference.ReaderBlock

@Composable
internal fun ImportantPane(entry: Entry, openFull: () -> Unit) {
    val clauses = remember(entry.sourceText) {
        ImportantCriteria.extract(entry.sourceText.orEmpty()).sortedBy {
            when {
                it.minimum != null -> 0
                it.duration != null -> 1
                else -> 2
            }
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
    ) {
        item {
            Text("Important criteria", style = MaterialTheme.typography.titleMedium)
            Text("Selected source clauses. Review the full entry for context and additional criteria.",
                style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = openFull) { Text(if (entry.icdCitation == null) "Open full criteria" else "Open full description") }
        }
        if (clauses.isEmpty()) item {
            Text("No specific duration, count, or must-check clause was identified in this entry.")
        }
        items(clauses) { clause ->
            Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val minimum = clause.minimum
                    if (minimum != null) {
                        val headline = if (clause.total == null) "At least $minimum" else "At least $minimum of ${clause.total}"
                        Text(headline, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        if (clause.total == null) Text("No list total confirmed", style = MaterialTheme.typography.labelMedium)
                    }
                    clause.duration?.let {
                        Text(if (it.isEmpty()) "Timing or course" else "Timing · $it",
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    if (clause.check) Text("Must-check clause", style = MaterialTheme.typography.labelLarge)
                    SelectionContainer { CriteriaBlock(ReaderBlock.Prose(clause.wording)) }
                }
            }
        }
    }
}
