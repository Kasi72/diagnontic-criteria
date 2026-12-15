package org.psychiatryreference.app

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.psychiatryreference.reference.MarkdownCatalog
import org.psychiatryreference.reference.BookCitation
import org.psychiatryreference.reference.ReferenceCatalog
import org.psychiatryreference.reference.demoCatalog
import java.io.File
import java.io.InputStream

internal class MarkdownSource(private val context: Context) {
    private val store = AtomicFile(File(context.filesDir, "criteria-source.md"))
    var catalog by mutableStateOf(demoCatalog)
        private set
    var icdCatalog by mutableStateOf<ReferenceCatalog?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(true)
        private set

    suspend fun restore() {
        try {
            icdCatalog = withContext(Dispatchers.IO) {
                try {
                    loadIcdCatalog(context)
                } catch (_: java.io.IOException) {
                    null
                } catch (_: org.json.JSONException) {
                    null
                }
            }
            val saved = withContext(Dispatchers.IO) {
                if (store.baseFile.exists()) store.openRead().use { parseReference(read(it)) }
                else try {
                    context.assets.open("criteria-source.md").use { parseReference(read(it), bundled = true) }
                } catch (_: java.io.FileNotFoundException) {
                    null
                }
            }
            if (saved != null) catalog = saved
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            message = "Could not open the saved source. Import the Markdown file again."
        } finally {
            busy = false
        }
    }

    suspend fun importFrom(uri: Uri) {
        if (busy) return
        busy = true
        try {
            catalog = withContext(Dispatchers.IO) {
                val bytes = context.contentResolver.openInputStream(uri)?.use(::read)
                    ?: error("Could not open that file.")
                val parsed = parseReference(bytes)
                val output = store.startWrite()
                try {
                    output.write(bytes.toByteArray(Charsets.UTF_8))
                    store.finishWrite(output)
                } catch (error: Exception) {
                    store.failWrite(output)
                    throw error
                }
                parsed
            }
            message = "Indexed ${catalog.entries.size} criteria entries from your Markdown."
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            message = error.message ?: "Could not import that Markdown file."
        } finally {
            busy = false
        }
    }

    private fun parseReference(markdown: String, bundled: Boolean = false): ReferenceCatalog {
        val catalog = MarkdownCatalog.parse(markdown)
        val citations = try {
            if (!bundled && context.assets.open("criteria-source.md").use(::read) != markdown) return catalog
            context.assets.open("criteria-citations.tsv").bufferedReader().useLines { lines ->
                lines.mapNotNull { line ->
                    val row = line.split('\t')
                    if (row.size != 4) return@mapNotNull null
                    val sourceLine = row[0].toIntOrNull() ?: return@mapNotNull null
                    val page = row[3].toIntOrNull() ?: return@mapNotNull null
                    sourceLine to BookCitation(row[1], row[2], page)
                }.toMap()
            }
        } catch (_: java.io.FileNotFoundException) {
            return catalog
        }
        return ReferenceCatalog(catalog.entries.map { entry ->
            val citation = citations[entry.sourceLine] ?: return@map entry
            entry.copy(chapter = citation.chapter, bookCitation = citation)
        })
    }

    private fun read(input: InputStream): String {
        val bytes = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16384)
        while (true) {
            val count = input.read(buffer)
            if (count == -1) break
            require(bytes.size() + count <= 24 * 1024 * 1024) { "Choose a Markdown file under 24 MB." }
            bytes.write(buffer, 0, count)
        }
        return Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes.toByteArray())).toString()
    }
}
