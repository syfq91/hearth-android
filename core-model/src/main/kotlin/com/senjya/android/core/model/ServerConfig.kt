package com.senjya.android.core.model

/**
 * Persisted connection configuration for a Senjya server.
 */
data class ServerConfig(
    val baseUrl: String,
    val allowCleartext: Boolean,
    val localBaseUrl: String? = null,
    val serverVersion: String? = null,
    val apiVersion: String? = null,
    val serverBuild: String? = null,
    val serverCommit: String? = null,
)

/**
 * Information returned when probing a Senjya server's health and version endpoints.
 */
data class ServerInfo(
    val baseUrl: String,
    val version: String,
    val apiVersion: String,
    /** Non-null when the server looks older/incompatible than tested; connection still succeeds. */
    val warning: String? = null,
    val build: String? = null,
    val commit: String? = null,
)

/**
 * Outcome of validating and probing a Senjya server address.
 */
sealed interface ServerConnectionResult {
    data class Success(
        val info: ServerInfo,
    ) : ServerConnectionResult

    data class InvalidUrl(
        val reason: UrlValidationError,
    ) : ServerConnectionResult

    data class InvalidLocalUrl(
        val reason: UrlValidationError,
    ) : ServerConnectionResult

    data object CleartextNotAllowed : ServerConnectionResult

    data class Unreachable(
        val message: String,
    ) : ServerConnectionResult

    data class ServerError(
        val statusCode: Int,
        val message: String,
    ) : ServerConnectionResult
}

enum class UrlValidationError {
    EMPTY,
    UNSUPPORTED_SCHEME,
    INVALID_FORMAT,
    MISSING_HOST,
}
