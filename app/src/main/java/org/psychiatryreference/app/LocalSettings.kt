package org.psychiatryreference.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray

internal class LocalSettings(context: Context) {
    private val prefs = context.getSharedPreferences("reference", Context.MODE_PRIVATE)
    var theme by mutableIntStateOf(prefs.getInt("theme", 0))
        private set
    var largeReading by mutableStateOf(prefs.getBoolean("large_reading", false))
        private set
    var historyEnabled by mutableStateOf(prefs.getBoolean("history_enabled", true))
        private set
    var bookmarks by mutableStateOf(prefs.getStringSet("bookmarks", emptySet()).orEmpty().toSet())
        private set
    var pinned by mutableStateOf(prefs.getStringSet("pinned", emptySet()).orEmpty().toSet())
        private set
    var recent by mutableStateOf(loadRecent())
        private set

    private fun loadRecent(): List<String> {
        val current = prefs.getString("recent_json", null)
        if (current != null) {
            val json = JSONArray(current)
            return List(json.length()) { json.getString(it) }
        }
        // Old IDs may contain commas, so recognize boundaries by the next ID prefix.
        return prefs.getString("recent", "").orEmpty()
            .split(Regex(",(?=(?:md:|icd11:|ocd[p]?|bipolar-ii|episode|mdd|pdd|ptsd|adhd)(?:[,/:]|$))"))
            .filter(String::isNotBlank)
    }

    fun chooseTheme(value: Int) {
        theme = value
        prefs.edit().putInt("theme", value).apply()
    }

    fun chooseReadingSize(large: Boolean) {
        largeReading = large
        prefs.edit().putBoolean("large_reading", large).apply()
    }

    fun setHistory(enabled: Boolean) {
        historyEnabled = enabled
        if (!enabled) {
            recent = emptyList()
            clearReadingPositions()
        }
        prefs.edit().putBoolean("history_enabled", enabled).remove("recent")
            .putString("recent_json", JSONArray(recent).toString()).apply()
    }

    fun visit(id: String) {
        if (!historyEnabled) return
        recent = (listOf(id) + recent.filterNot { it == id }).take(20)
        prefs.edit().remove("recent").putString("recent_json", JSONArray(recent).toString()).apply()
    }

    fun toggleBookmark(id: String) {
        bookmarks = if (id in bookmarks) bookmarks - id else bookmarks + id
        prefs.edit().putStringSet("bookmarks", bookmarks).apply()
    }

    fun togglePin(id: String) {
        if (id !in pinned && pinned.size >= 4) return
        pinned = if (id in pinned) pinned - id else pinned + id
        prefs.edit().putStringSet("pinned", pinned).apply()
    }

    fun clearHistory() {
        recent = emptyList()
        prefs.edit().remove("recent").remove("recent_json").apply()
        clearReadingPositions()
    }

    fun readingPosition(id: String): Int = if (historyEnabled) prefs.getInt("position:$id", 0) else 0

    fun readingOffset(id: String): Int = if (historyEnabled) prefs.getInt("position-offset:$id", 0) else 0

    fun saveReadingPosition(id: String, position: Int, offset: Int) {
        if (historyEnabled && (readingPosition(id) != position || readingOffset(id) != offset)) {
            prefs.edit().putInt("position:$id", position).putInt("position-offset:$id", offset).apply()
        }
    }

    private fun clearReadingPositions() {
        val edit = prefs.edit()
        prefs.all.keys.filter { it.startsWith("position:") || it.startsWith("position-offset:") }.forEach(edit::remove)
        edit.apply()
    }
}
