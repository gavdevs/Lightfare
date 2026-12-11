package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchChromeTest {
    @Test
    fun aTypedQueryLeavesNoBarcodeRow() {
        assertFalse(
            SearchChrome.BARCODE in
                SearchChrome.rows("oats", copyAvailable = false, scannerAvailable = true),
        )
        assertFalse(
            SearchChrome.BARCODE in
                SearchChrome.rows("oats", copyAvailable = true, scannerAvailable = true),
        )
    }

    @Test
    fun anEmptyQueryOffersTheBarcodeLast() {
        assertEquals(
            listOf(SearchChrome.COPY_YESTERDAY, SearchChrome.BARCODE),
            SearchChrome.rows("", copyAvailable = true, scannerAvailable = true),
        )
        assertEquals(
            listOf(SearchChrome.BARCODE),
            SearchChrome.rows("", copyAvailable = false, scannerAvailable = true),
        )
    }

    @Test
    fun theCopyRowPrecedesTheBarcodeRow() {
        val rows = SearchChrome.rows("", copyAvailable = true, scannerAvailable = true)
        assertTrue(rows.indexOf(SearchChrome.COPY_YESTERDAY) < rows.indexOf(SearchChrome.BARCODE))
    }

    @Test
    fun aTypedQueryWithoutCopyLeavesTheFieldAlone() {
        assertEquals(
            emptyList(),
            SearchChrome.rows("oats", copyAvailable = false, scannerAvailable = true),
        )
    }

    @Test
    fun aBlankQueryCountsAsEmpty() {
        assertEquals(
            listOf(SearchChrome.BARCODE),
            SearchChrome.rows("   ", copyAvailable = false, scannerAvailable = true),
        )
    }

    @Test
    fun aScannerThatCannotBeReachedNeverAddsTheRow() {
        assertEquals(
            emptyList(),
            SearchChrome.rows("", copyAvailable = false, scannerAvailable = false),
        )
    }
}
