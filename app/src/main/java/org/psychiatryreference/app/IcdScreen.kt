package org.psychiatryreference.app

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.psychiatryreference.design.SoftSurface
import org.psychiatryreference.reference.Entry
import org.psychiatryreference.reference.ReferenceCatalog
import org.psychiatryreference.reference.SearchScope

@Composable
internal fun IcdScreen(catalog: ReferenceCatalog, dsm: ReferenceCatalog, both: Boolean,
    onScope: (Boolean) -> Unit, accent: Color, open: (Entry) -> Unit) {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    TabRow(listOf("Search", "Groups"), mode, accent) { mode = it }
    if (mode == 1) {
        ChapterList(catalog, open)
        return
    }
    SoftSurface(inset = true) {
        TextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("ICD-11 name or code") },
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = accent) },
            trailingIcon = {
                if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("Clear") }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { exactCodeMatch(query, catalog, dsm.takeIf { both })?.let(open) }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = accent,
                unfocusedIndicatorColor = Color.Transparent
            )
        )
    }
    val hits = remember(catalog, query) { catalog.search(query, SearchScope.All) }
    CatalogScope(both, onScope)
    when {
        query.isBlank() -> Text("Search ${catalog.entries.size} entries. Try 6A20, ADHD, or insomnia.")
        both -> CombinedResults(remember(dsm, query) { dsm.search(query, SearchScope.All) }, hits, query, open)
        hits.isEmpty() -> Text("No ICD-11 matches. Try a diagnosis name or code.")
        else -> EntryList(hits, open, query)
    }
}
