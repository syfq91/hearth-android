package com.hearth.android.core.api

import com.hearth.android.core.model.UrlValidationError
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Validates and normalizes user-entered Hearth server URLs.
 */
object ServerUrlValidator {
    sealed interface ValidationResult {
        data class Valid(
            val normalizedUrl: String,
            val isCleartext: Boolean,
            val hasExplicitScheme: Boolean = true,
            val isLocalIp: Boolean = false,
        ) : ValidationResult

        data class Invalid(
            val error: UrlValidationError,
        ) : ValidationResult
    }

    fun validate(rawInput: String): ValidationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return ValidationResult.Invalid(UrlValidationError.EMPTY)
        }

        val schemeSeparator = trimmed.indexOf("://")
        val candidate =
            if (schemeSeparator >= 0) {
                val scheme = trimmed.substring(0, schemeSeparator).lowercase()
                if (scheme != "http" && scheme != "https") {
                    return ValidationResult.Invalid(UrlValidationError.UNSUPPORTED_SCHEME)
                }
                scheme + trimmed.substring(schemeSeparator)
            } else {
                if (trimmed.contains("://") || trimmed.startsWith(":")) {
                    return ValidationResult.Invalid(UrlValidationError.INVALID_FORMAT)
                }
                "https://$trimmed"
            }

        val parsed =
            candidate.toHttpUrlOrNull()
                ?: return ValidationResult.Invalid(UrlValidationError.INVALID_FORMAT)

        if (parsed.host.isBlank()) {
            return ValidationResult.Invalid(UrlValidationError.MISSING_HOST)
        }

        val normalized =
            parsed
                .newBuilder()
                .query(null)
                .fragment(null)
                .build()
                .toString()
                .trimEnd('/')

        return ValidationResult.Valid(
            normalizedUrl = normalized,
            isCleartext = !parsed.isHttps,
            hasExplicitScheme = schemeSeparator >= 0,
            isLocalIp = isLocalIpAddress(parsed.host),
        )
    }

    fun isLocalIpAddress(host: String): Boolean {
        val cleaned =
            host
                .trim()
                .removePrefix("[")
                .removeSuffix("]")
                .substringBefore('%')
        parseIpv4(cleaned)?.let { (a, b, _, _) ->
            return a == 10 ||
                (a == 172 && b in 16..31) ||
                (a == 192 && b == 168) ||
                a == 127 ||
                (a == 169 && b == 254)
        }
        parseIpv6(cleaned)?.let { groups ->
            val isLoopback = (0..6).all { groups[it] == 0 } && groups[7] == 1
            val isUniqueLocal = (groups[0] and 0xfe00) == 0xfc00
            val isLinkLocal = (groups[0] and 0xffc0) == 0xfe80
            return isLoopback || isUniqueLocal || isLinkLocal
        }
        return false
    }

    private fun parseIpv4(host: String): IntArray? {
        val parts = host.split('.')
        if (parts.size != 4) return null
        val octets = IntArray(4)
        for (i in 0..3) {
            val part = parts[i]
            if (part.isEmpty() || part.length > 3 || !part.all { it in '0'..'9' }) return null
            val value = part.toInt()
            if (value !in 0..255) return null
            octets[i] = value
        }
        return octets
    }

    private fun parseIpv6(host: String): IntArray? {
        if (!host.contains(':') || host.contains('.')) return null
        val halves = host.split("::", limit = 3)
        if (halves.size > 2) return null
        val left = if (halves[0].isEmpty()) emptyList() else halves[0].split(':')
        val right = if (halves.size == 2 && halves[1].isNotEmpty()) halves[1].split(':') else emptyList()
        if (halves.size == 1 && left.size != 8) return null
        if (halves.size == 2 && left.size + right.size >= 8) return null
        val groups = IntArray(8)
        for (i in left.indices) {
            groups[i] = parseHextet(left[i]) ?: return null
        }
        val rightStart = 8 - right.size
        for (i in right.indices) {
            groups[rightStart + i] = parseHextet(right[i]) ?: return null
        }
        return groups
    }

    private fun parseHextet(part: String): Int? {
        if (part.isEmpty() || part.length > 4) return null
        return part.toIntOrNull(16)?.takeIf { it in 0..0xffff }
    }
}
