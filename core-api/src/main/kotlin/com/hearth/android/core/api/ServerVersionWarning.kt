package com.hearth.android.core.api

/**
 * Warn-only server compatibility check (see `docs/decisions.md`: minimum
 * supported server is 1.0.0). The app still connects to older or unknown
 * servers; this only surfaces a warning so feature gaps are explainable.
 * Note the server reports `1.0.0` for unreleased builds too, so this cannot
 * distinguish pre-release servers from the 1.0.0 release.
 */
object ServerVersionWarning {
    private val MINIMUM = listOf(1, 0, 0)

    fun evaluate(
        version: String?,
        apiVersion: String?,
    ): String? {
        val api = apiVersion?.trim().orEmpty()
        if (api.isNotEmpty() && !api.equals(SUPPORTED_API_VERSION, ignoreCase = true)) {
            return "Unsupported server API version '$api' (this app speaks $SUPPORTED_API_VERSION). " +
                "Some features may not work."
        }
        val parsed = parseVersion(version) ?: return null
        return if (isBelowMinimum(parsed)) {
            "This app is tested with Hearth server $MINIMUM_VERSION or newer " +
                "(found ${version?.trim()}). Some features may not work."
        } else {
            null
        }
    }

    internal fun parseVersion(version: String?): List<Int>? {
        val cleaned = version?.trim()?.removePrefix("v")?.removePrefix("V") ?: return null
        if (cleaned.isEmpty()) return null
        val parts = cleaned.split('.')
        val numbers = mutableListOf<Int>()
        for (part in parts) {
            val digits = part.takeWhile { it.isDigit() }
            if (digits.isEmpty()) return numbers.ifEmpty { null }
            numbers += digits.toInt()
        }
        return numbers.ifEmpty { null }
    }

    private fun isBelowMinimum(parsed: List<Int>): Boolean {
        for (index in MINIMUM.indices) {
            val actual = parsed.getOrElse(index) { 0 }
            val minimum = MINIMUM[index]
            if (actual != minimum) return actual < minimum
        }
        return false
    }

    private const val SUPPORTED_API_VERSION = "v1"
    private const val MINIMUM_VERSION = "1.0.0"
}
