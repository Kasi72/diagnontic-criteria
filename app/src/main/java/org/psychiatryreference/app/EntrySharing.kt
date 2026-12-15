package org.psychiatryreference.app

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.psychiatryreference.reference.Entry
import org.psychiatryreference.reference.ReaderBlock
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal enum class ShareTarget(val label: String) {
    WhatsApp("WhatsApp"), Word("Word"), Text("Text message"), Gmail("Gmail")
}

internal data class SharedSection(val title: String, val blocks: List<ReaderBlock>)

internal suspend fun shareEntry(context: Context, entry: Entry, target: ShareTarget, full: Boolean,
    section: SharedSection? = null) {
    val text = withContext(Dispatchers.Default) { shareText(entry, full, section) }
    val plain = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, entry.title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    when (target) {
        ShareTarget.WhatsApp -> context.openOrChoose(
            plain, Intent(plain).setPackage("com.whatsapp"), Intent(plain).setPackage("com.whatsapp.w4b")
        )
        ShareTarget.Gmail -> context.openOrChoose(plain, Intent(plain).setPackage("com.google.android.gm"))
        ShareTarget.Text -> context.openOrChoose(plain, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).apply {
            putExtra("sms_body", text)
        })
        ShareTarget.Word -> {
            val uri = withContext(Dispatchers.IO) { createWordDocument(context, entry, full, section) }
            val send = Intent(Intent.ACTION_SEND).apply {
                type = DOCX_TYPE
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(context.contentResolver, entry.title, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val word = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, DOCX_TYPE)
                setPackage("com.microsoft.office.word")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.openOrChoose(send, word)
        }
    }
}

private fun Context.openOrChoose(fallback: Intent, vararg preferred: Intent) {
    for (intent in preferred) {
        try {
            startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // Try the next installed target.
        }
    }
    startActivity(Intent.createChooser(fallback, "Share reference"))
}

internal fun shareText(entry: Entry, full: Boolean, section: SharedSection? = null): String = buildString {
    appendLine(entry.title)
    val icd = entry.icdCitation
    val book = entry.bookCitation
    when {
        icd != null -> {
            appendLine("WHO ICD-11 MMS (2018) · ${entry.code}")
            appendLine("Chapter: ${icd.chapter}")
            appendLine("Diagnostic group: ${entry.chapter}")
            icd.printedPage?.let { appendLine("Printed page: $it") }
            appendLine("PDF page: ${icd.pdfPage}")
        }
        book != null -> {
            appendLine("DSM-5-TR · p. ${book.page}")
            appendLine("Chapter: ${book.chapter}")
            appendLine("Diagnostic rubric: ${book.rubric}")
        }
        else -> appendLine(entry.chapter)
    }
    val source = entry.sourceText
    if ((!full && section == null) || source.isNullOrBlank()) return@buildString
    appendLine()
    appendLine(section?.title ?: entry.sourceHeading ?: "Diagnostic criteria")
    for (block in section?.blocks ?: entry.readingBlocks) {
        appendLine()
        when (block) {
            is ReaderBlock.Prose -> appendLine(plainText(block.text))
            is ReaderBlock.ListItem -> appendLine(
                " ".repeat(block.depth.coerceIn(0, 12)) + block.label + " " + plainText(block.text)
            )
            is ReaderBlock.Table -> for (row in block.rows) {
                val cells = row.mapIndexedNotNull { index, cell ->
                    if (cell.isBlank()) null else {
                        val heading = block.headers.getOrNull(index).orEmpty()
                        if (heading.isBlank()) plainText(cell) else "${plainText(heading)}: ${plainText(cell)}"
                    }
                }
                if (cells.isNotEmpty()) appendLine(cells.joinToString(" | "))
            }
        }
    }
}.trimEnd()

private fun plainText(value: String): String =
    value.replace(Regex("""</?sup>"""), "")
        .replace("**", "")
        .replace(Regex("""(?<!\w)_([^_]+)_(?!\w)"""), "$1")
        .replace(Regex("""\\([\[\]()*_|\\])"""), "$1")

private const val DOCX_TYPE = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

private fun createWordDocument(context: Context, entry: Entry, full: Boolean, section: SharedSection?): Uri {
    val directory = File(context.cacheDir, "shared-documents")
    check(directory.exists() || directory.mkdirs()) { "Unable to create a share document." }
    // Keep recent attachments available while the receiving app opens them.
    val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
    directory.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
    val name = entry.title.replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-').take(46).ifBlank { "reference" }
    val file = File.createTempFile("ref-$name-", ".docx", directory)
    ZipOutputStream(file.outputStream().buffered()).use { zip ->
        fun part(path: String, xml: String) {
            zip.putNextEntry(ZipEntry(path))
            zip.write(xml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        part("[Content_Types].xml", """
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
              <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
            </Types>
        """.trimIndent())
        part("_rels/.rels", """
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
            </Relationships>
        """.trimIndent())
        part("word/_rels/document.xml.rels", """
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
            </Relationships>
        """.trimIndent())
        part("word/styles.xml", """
            <w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/><w:pPr><w:spacing w:after="120" w:line="276" w:lineRule="auto"/></w:pPr><w:rPr><w:sz w:val="22"/></w:rPr></w:style>
              <w:style w:type="paragraph" w:styleId="Title"><w:name w:val="Title"/><w:basedOn w:val="Normal"/><w:pPr><w:keepNext/></w:pPr><w:rPr><w:b/><w:color w:val="155E56"/><w:sz w:val="34"/></w:rPr></w:style>
              <w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:basedOn w:val="Normal"/><w:pPr><w:keepNext/><w:spacing w:before="240" w:after="120"/><w:outlineLvl w:val="0"/></w:pPr><w:rPr><w:b/><w:color w:val="155E56"/><w:sz w:val="26"/></w:rPr></w:style>
            </w:styles>
        """.trimIndent())
        val paragraphs = buildString {
            shareText(entry, false).lines().forEachIndexed { index, line ->
                append(wordParagraph(line, style = if (index == 0) "Title" else null))
            }
            if ((full || section != null) && !entry.sourceText.isNullOrBlank()) {
                append(wordParagraph(section?.title ?: entry.sourceHeading ?: "Clinical reference", style = "Heading1"))
                for (block in section?.blocks ?: entry.readingBlocks) {
                    when (block) {
                        is ReaderBlock.Prose -> append(wordParagraph(block.text, style = if (block.heading) "Heading1" else null))
                        is ReaderBlock.ListItem -> append(wordParagraph("${block.label} ${block.text}", indent = block.depth))
                        is ReaderBlock.Table -> {
                            val rows = listOf(block.headers).filter { it.isNotEmpty() } + block.rows
                            val columns = rows.maxOfOrNull { it.size } ?: continue
                            append("<w:tbl><w:tblPr><w:tblW w:w=\"5000\" w:type=\"pct\"/>")
                            append("<w:tblBorders>")
                            for (edge in listOf("top", "left", "bottom", "right", "insideH", "insideV")) {
                                append("<w:$edge w:val=\"single\" w:sz=\"4\" w:color=\"C6D5D8\"/>")
                            }
                            append("</w:tblBorders></w:tblPr><w:tblGrid>")
                            repeat(columns) { append("<w:gridCol/>") }
                            append("</w:tblGrid>")
                            rows.forEachIndexed { index, row ->
                                val header = index == 0 && block.headers.isNotEmpty()
                                append("<w:tr>")
                                if (header) append("<w:trPr><w:tblHeader/></w:trPr>")
                                repeat(columns) { column ->
                                    append("<w:tc>")
                                    if (header) append("<w:tcPr><w:shd w:val=\"clear\" w:fill=\"E2F1EE\"/></w:tcPr>")
                                    append(wordParagraph(row.getOrNull(column).orEmpty(), bold = header))
                                    append("</w:tc>")
                                }
                                append("</w:tr>")
                            }
                            append("</w:tbl>")
                        }
                    }
                }
            }
        }
        part("word/document.xml", """
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>$paragraphs</w:body></w:document>
        """.trimIndent())
    }
    return FileProvider.getUriForFile(context, "${context.packageName}.share", file)
}

private fun wordParagraph(text: String, bold: Boolean = false, indent: Int = 0, style: String? = null): String {
    val content = plainText(text).replace(Regex("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]"), "")
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    val emphasis = if (bold) "<w:rPr><w:b/></w:rPr>" else ""
    val paragraphStyle = style?.let { "<w:pStyle w:val=\"$it\"/>" }.orEmpty()
    val offset = if (indent > 0) "<w:ind w:left=\"${indent.coerceAtMost(12) * 90}\"/>" else ""
    return "<w:p><w:pPr>$paragraphStyle$offset</w:pPr><w:r>$emphasis<w:t xml:space=\"preserve\">$content</w:t></w:r></w:p>"
}
