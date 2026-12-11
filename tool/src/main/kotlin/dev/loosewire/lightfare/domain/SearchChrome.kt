package dev.loosewire.lightfare.domain

/**
 * The rows that sit between the search field and its results. The barcode leaves the field's row
 * so results get the width; it survives only on an empty query, where there is nothing to search
 * over yet. A copy row is a message about the previous day, so it may stay under a typed query.
 */
enum class SearchChrome {
    COPY_YESTERDAY,
    BARCODE;

    companion object {
        fun rows(
            query: String,
            copyAvailable: Boolean,
            scannerAvailable: Boolean,
        ): List<SearchChrome> = buildList {
            if (copyAvailable) add(COPY_YESTERDAY)
            // Spaces are not a query: the field is still empty for the person using it.
            if (scannerAvailable && query.isBlank()) add(BARCODE)
        }
    }
}
