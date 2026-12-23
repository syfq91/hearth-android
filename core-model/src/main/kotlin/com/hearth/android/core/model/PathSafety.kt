package com.hearth.android.core.model

/**
 * Makes a server-supplied id or extension safe to use as a single path
 * segment: path separators and control characters are replaced and "." / ".."
 * can no longer escape the parent directory.
 */
fun sanitizePathSegment(raw: String): String {
    val cleaned =
        buildString(raw.length) {
            raw.forEach { ch ->
                append(if (ch == '/' || ch == '\\' || ch == '\u0000' || ch.isISOControl()) '_' else ch)
            }
        }
    return when {
        cleaned.isEmpty() -> "_"
        cleaned == "." || cleaned == ".." -> "_$cleaned"
        else -> cleaned
    }
}
