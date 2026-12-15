package org.psychiatryreference.reference

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReferenceTest {
    @Test fun exactAliasRanksFirst() {
        assertEquals("ocd", demoCatalog.search(" OCD ", SearchScope.All).first().id)
        assertEquals("bipolar-ii", demoCatalog.search("bipolar 2", SearchScope.All).first().id)
    }

    @Test fun ambiguousAliasKeepsBothEntries() {
        assertEquals(listOf("mdd", "pdd"), demoCatalog.search("depression", SearchScope.All).map { it.id })
    }

    @Test fun codeScopeAndBlankQuery() {
        assertEquals("ptsd", demoCatalog.search("demo-07", SearchScope.Codes).single().id)
        assertTrue(demoCatalog.search("PTSD", SearchScope.Codes).isEmpty())
        assertTrue(demoCatalog.search(" ", SearchScope.All).isEmpty())
    }
}
