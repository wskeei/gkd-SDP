package io.github.wskeei.swipegap.util

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DiagnosticArchiveInputsTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun skipsEmptyFoldersAndPreservesOrder() {
        val first = temp.newFolder("first")
        val empty = temp.newFolder("empty")
        val last = temp.newFolder("last")
        first.resolve("log.txt").writeText("test")
        last.resolve("nested").mkdir()

        assertEquals(listOf(first, last), nonEmptyDiagnosticFolders(listOf(first, empty, last)))
    }

    @Test
    fun doesNotTreatListingFailureAsEmpty() {
        val notListable = temp.root.resolve("not-listable")
        assertEquals(listOf(notListable), nonEmptyDiagnosticFolders(listOf(notListable)))
    }
}
