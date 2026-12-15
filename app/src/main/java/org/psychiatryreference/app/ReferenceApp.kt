package org.psychiatryreference.app

import android.os.Bundle
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.launch
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.psychiatryreference.design.ReferenceTheme
import org.psychiatryreference.design.SoftSurface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import org.psychiatryreference.reference.*

private enum class Destination(val title: String, val light: Color, val dark: Color) {
    Search("DSM-5", Color(0xFF006B63), Color(0xFF8CE1D4)),
    Browse("Browse", Color(0xFF4653A3), Color(0xFFB6BEFF)),
    Saved("Saved", Color(0xFF75416C), Color(0xFFF0B4DC)),
    Settings("Settings", Color(0xFF46596A), Color(0xFFBBCDDF)),
    Icd("ICD-11", Color(0xFF255C87), Color(0xFF9BD1FF)),
    Assessment("Assessments", Color(0xFF006B63), Color(0xFF8CE1D4))
}

@Composable
internal fun ReferenceApp(settings: LocalSettings, source: MarkdownSource) {
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { source.importFrom(uri) }
    }
    val chooseSource = { picker.launch(arrayOf("*/*")) }
    LaunchedEffect(source) { source.restore() }
    val catalog = source.catalog
    val icdCatalog = source.icdCatalog
    val allEntries = remember(catalog, icdCatalog) {
        ReferenceCatalog(catalog.entries + icdCatalog?.entries.orEmpty())
    }
    val dark = when (settings.theme) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    var destinationIndex by rememberSaveable { mutableIntStateOf(0) }
    var searchTab by rememberSaveable { mutableIntStateOf(0) }
    var browseTab by rememberSaveable { mutableIntStateOf(0) }
    var savedTab by rememberSaveable { mutableIntStateOf(0) }
    var settingsTab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var bothCatalogs by rememberSaveable { mutableStateOf(false) }
    var trail by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val destination = Destination.entries[destinationIndex]
    val accent = if (dark) destination.dark else destination.light
    val entry = allEntries.entries.firstOrNull { it.id == trail.lastOrNull() }
    val pageStates = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    val open: (Entry) -> Unit = {
        settings.visit(it.id)
        trail = ArrayList(trail + it.id)
    }
    val back = { trail = ArrayList(trail.dropLast(1)) }
    BackHandler(enabled = entry != null || destination in listOf(Destination.Settings, Destination.Assessment)) {
        if (entry != null) back() else destinationIndex = Destination.Search.ordinal
    }

    CompositionLocalProvider(LocalLargeReading provides settings.largeReading) { ReferenceTheme(dark) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (entry == null) {
                    val tabs = listOf(Destination.Search, Destination.Icd, Destination.Browse, Destination.Saved)
                    TabRow(
                        tabs.map { it.title }, tabs.indexOf(destination), accent,
                        Modifier.navigationBarsPadding().imePadding().padding(horizontal = 18.dp, vertical = 12.dp),
                        colors = tabs.map { if (dark) it.dark else it.light },
                        icons = listOf(Icons.Default.Search, Icons.Default.Info, Icons.AutoMirrored.Filled.List, Icons.Default.Favorite)
                    ) { destinationIndex = tabs[it].ordinal }
                }
            }
        ) { insets ->
            Column(
                Modifier.fillMaxSize().padding(insets).padding(start = 18.dp, end = 18.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (entry != null) {
                    pageStates.SaveableStateProvider("reader-${trail.size}-${entry.id}") {
                        Reader(entry, allEntries, settings, MaterialTheme.colorScheme.primary, back, open)
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when (destination) {
                                Destination.Icd -> "ICD-11 Reference"
                                Destination.Settings, Destination.Assessment, Destination.Browse, Destination.Saved -> destination.title
                                Destination.Search -> androidx.compose.ui.res.stringResource(R.string.app_name)
                            },
                            Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall
                        )
                        if (destination != Destination.Settings) IconButton(onClick = { destinationIndex = Destination.Settings.ordinal }) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                    }
                    Text(
                        when {
                            destination == Destination.Icd -> "WHO ICD-11 MMS · 2018"
                            catalog === demoCatalog -> "Demo edition"
                            destination == Destination.Assessment -> "DSM-5-TR · Cross-cutting symptom measures"
                            else -> "DSM-5-TR · ${catalog.entries.size} entries"
                        },
                        style = MaterialTheme.typography.labelMedium, color = accent
                    )
                    pageStates.SaveableStateProvider(destination.name) {
                        when (destination) {
                            Destination.Search -> {
                                SoftSurface(inset = true) {
                                    TextField(
                                        value = query, onValueChange = { query = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Search name, abbreviation or code") },
                                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = accent) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(onSearch = {
                                            if (bothCatalogs || searchTab != SearchScope.Disorders.ordinal) {
                                                exactCodeMatch(query, catalog, icdCatalog.takeIf { bothCatalogs })?.let(open)
                                            }
                                        }),
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = Color.Transparent,
                                            unfocusedContainerColor = Color.Transparent,
                                            focusedIndicatorColor = accent,
                                            unfocusedIndicatorColor = Color.Transparent
                                        ),
                                        trailingIcon = {
                                            if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("Clear") }
                                        }
                                    )
                                }
                                CatalogScope(bothCatalogs, { bothCatalogs = it })
                                if (!bothCatalogs) TabRow(listOf("All", "Disorders", "Codes"), searchTab, accent) { searchTab = it }
                                val results = remember(query, searchTab, catalog, bothCatalogs) {
                                    catalog.search(query, if (bothCatalogs) SearchScope.All else SearchScope.entries[searchTab])
                                }
                                if (query.isBlank()) {
                                    val last = settings.recent.firstNotNullOfOrNull { id -> allEntries.entries.firstOrNull { it.id == id } }
                                    if (last == null) {
                                        if (catalog === demoCatalog) {
                                            TextButton(onClick = chooseSource, enabled = !source.busy) { Text("Import criteria Markdown") }
                                            source.message?.let { Text(it) }
                                            Text("Try OCD, bipolar 2, or DEMO-07.")
                                        }
                                        TextButton(onClick = { destinationIndex = Destination.Browse.ordinal }) {
                                            Text("Browse chapters")
                                        }
                                    }
                                    HomeReferences(last, allEntries.entries.filter { it.id in settings.pinned }, open,
                                        ASSESSMENTS_PIN in settings.pinned) {
                                        destinationIndex = Destination.Assessment.ordinal
                                    }
                                } else if (bothCatalogs) {
                                    val icdHits = remember(query, icdCatalog) { icdCatalog?.search(query, SearchScope.All).orEmpty() }
                                    CombinedResults(results, icdHits, query, open)
                                } else if (results.isEmpty()) {
                                    Text("No matches. Try a disorder name, abbreviation, or demo code.")
                                } else {
                                    EntryList(results, open, query)
                                }
                            }
                            Destination.Browse -> {
                                TabRow(listOf("Chapters", "A–Z"), browseTab, accent) { browseTab = it }
                                if (browseTab == 0) ChapterList(catalog, open)
                                else EntryList(catalog.entries.sortedBy { it.title }, open)
                            }
                            Destination.Saved -> {
                                TabRow(listOf("Bookmarks", "Recent", "Compare"), savedTab, accent) { savedTab = it }
                                val ids = if (savedTab == 0) settings.bookmarks.toList().sorted() else settings.recent
                                val entries = ids.mapNotNull { id -> allEntries.entries.find { it.id == id } }
                                if (savedTab == 2) ComparePane(allEntries.entries, settings, accent, open)
                                else if (entries.isEmpty()) Text(if (savedTab == 0) "Bookmarked entries appear here." else "Recently opened entries appear here.")
                                else EntryList(entries, open)
                            }
                            Destination.Settings -> {
                                TabRow(listOf("Display", "Privacy", "Sources"), settingsTab, accent) { settingsTab = it }
                                if (settingsTab == 2) {
                                    SourcesPanel(catalog, icdCatalog, source.busy, source.message, chooseSource)
                                } else SettingsPanel(settingsTab, settings, accent)
                            }
                            Destination.Icd -> {
                                if (icdCatalog != null) IcdScreen(icdCatalog, catalog, bothCatalogs, { bothCatalogs = it }, accent, open)
                                else Text(if (source.busy) "Loading ICD-11…" else "The ICD-11 source is unavailable.")
                            }
                            Destination.Assessment -> AssessmentScreen(settings)
                        }
                    }
                }
            }
        }
    } }
}
