package com.hearth.android.feature.reader

import com.hearth.android.core.model.BookReadingProgress
import org.json.JSONObject
import org.readium.r2.shared.publication.Locator

/**
 * Maps between Readium [Locator]s and Hearth's `BookProgress` (`locator` + `percentage`) format.
 */
object ReadingLocatorMapper {
    /**
     * Resolves an initial Readium [Locator] from Hearth's [BookReadingProgress].
     *
     * 1. If [progress.locator] is a Readium JSON locator, parses it directly.
     * 2. Otherwise (e.g. web UI `epubcfi(...)` or `page:N`), falls back to the nearest
     *    position in [positions] matching [progress.percentage].
     */
    fun resolveInitialLocator(
        progress: BookReadingProgress?,
        positions: List<Locator>,
    ): Locator? {
        if (progress == null) return null
        val raw = progress.locator.trim()
        if (raw.startsWith("{")) {
            val parsed = runCatching { Locator.fromJSON(JSONObject(raw)) }.getOrNull()
            if (parsed != null) return parsed
        }
        return findNearestPositionByPercentage(progress.percentage, positions)
    }

    fun findNearestPositionByPercentage(
        percentage: Double,
        positions: List<Locator>,
    ): Locator? {
        if (positions.isEmpty()) return null
        val targetProgression = (percentage / 100.0).coerceIn(0.0, 1.0)
        if (targetProgression <= 0.0) return positions.firstOrNull()
        return positions.minByOrNull { locator ->
            val prog = locator.locations.totalProgression ?: 0.0
            kotlin.math.abs(prog - targetProgression)
        }
    }

    /**
     * Extracts a 1-based page number from Hearth's `page:N` or `{"page": N}` locator strings,
     * or falls back to estimating from [percentage] and [totalPages].
     */
    fun resolvePageNumber(
        progress: BookReadingProgress?,
        totalPages: Int,
    ): Int {
        if (progress == null || totalPages <= 0) return 1
        val raw = progress.locator.trim()
        if (raw.startsWith("page:", ignoreCase = true)) {
            val parsed = raw.substringAfter(":").trim().toIntOrNull()
            if (parsed != null) return parsed.coerceIn(1, totalPages)
        }
        if (raw.startsWith("{")) {
            val page = runCatching { JSONObject(raw).optInt("page", -1) }.getOrDefault(-1)
            if (page > 0) return page.coerceIn(1, totalPages)
        }
        val estimated = kotlin.math.round((progress.percentage / 100.0) * totalPages).toInt()
        return estimated.coerceIn(1, totalPages)
    }

    fun formatPageLocator(pageNumber: Int): String = "page:${pageNumber.coerceAtLeast(1)}"
}
