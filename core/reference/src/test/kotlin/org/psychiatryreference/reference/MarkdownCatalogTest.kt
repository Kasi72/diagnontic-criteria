package org.psychiatryreference.reference

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MarkdownCatalogTest {
    @Test fun joinsSplitTitleAndSearchesMentionedCode() {
        val catalog = MarkdownCatalog.parse(
            """
            # Example chapter
            ## Intellectual Developmental Disorder (Intellectual

            ## Disability)
            ### Diagnostic Criteria
            Coding note: F70 appears in this section.
            """.trimIndent()
        )
        val entry = catalog.search("Intellectual Developmental Disorder", SearchScope.All).single()
        assertEquals("Intellectual Developmental Disorder (Intellectual Disability)", entry.title)
        assertEquals("md:example chapter/disability):1", entry.id)
        assertEquals(entry, catalog.search("F70", SearchScope.Codes).single())
        assertEquals("", entry.code)
    }

    @Test fun indexesCriteriaOnlyAndPreservesListMarkers() {
        val catalog = MarkdownCatalog.parse(
            """
            # Example chapter
            ## Sample disorder
            ### Diagnostic Criteria F80.82
            1. Example parent
               1. Example nested item
            #### Exclusion
            Example qualifier
            ### Diagnostic Features
            Excluded from the criteria reader.
            ## Another disorder
            ### Diagnostic Criteria
            Another sample.
            """.trimIndent()
        )
        val entry = catalog.search("F80.82", SearchScope.Codes).single()
        assertEquals("Sample disorder", entry.title)
        assertEquals("Example chapter", entry.chapter)
        assertEquals(3, entry.sourceLine)
        assertEquals(
            "1. Example parent\n   1. Example nested item\n#### Exclusion\nExample qualifier",
            entry.sourceText
        )
        assertEquals(2, catalog.entries.size)
    }

    @Test fun rejectsEmptyAndFencedHeadings() {
        assertFailsWith<IllegalArgumentException> {
            MarkdownCatalog.parse("~~~\n## Fake\n### Diagnostic Criteria\nFake\n~~~")
        }
        assertFailsWith<IllegalArgumentException> {
            MarkdownCatalog.parse("## Sample\n### Diagnostic Criteria")
        }
    }
}
