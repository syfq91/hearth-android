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
        )
    }
}
