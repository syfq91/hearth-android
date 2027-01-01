package com.senjya.android.core.api

import java.io.FileNotFoundException
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Maps network, TLS, auth, and HTTP errors into resource-backed user messages.
 */
object SenjyaNetworkErrorMapper {
    fun httpFailure(
        code: Int,
        fallbackRes: Int? = null,
        vararg fallbackArgs: Any,
    ): IOException {
        val specific = specificResourceForHttpCode(code)
        return if (specific != null) {
            UserFacingException(specific)
        } else {
            val res = fallbackRes ?: R.string.error_http_format
            val args = if (fallbackRes != null) fallbackArgs.toList() else listOf(code)
            UserFacingException(res, args)
        }
    }

    fun <T> httpResult(
        code: Int,
        fallbackRes: Int? = null,
        vararg fallbackArgs: Any,
    ): Result<T> = Result.failure(httpFailure(code, fallbackRes, *fallbackArgs))

    fun <T> failure(error: Throwable): Result<T> = Result.failure(error.toUserFacingException())

    fun httpFailure(
        code: Int,
        cause: Throwable,
    ): IOException = httpFailure(code).apply { initCause(cause) }

    fun toUiMessage(error: Throwable): com.senjya.android.core.model.UiMessage = error.toUiMessage()

    fun toUserMessage(
        error: Throwable,
        uiStrings: UiStrings,
        fallbackRes: Int = R.string.error_unknown,
    ): String = error.toUiMessage(fallbackRes).resolve(uiStrings)

    private fun specificResourceForHttpCode(code: Int): Int? =
        when (code) {
            401 -> R.string.error_session_expired
            404 -> R.string.error_not_found
            503 -> R.string.error_server_busy
            else -> null
        }
}

fun Throwable.toUserFacingException(): Throwable {
    if (this is UserFacingException) return this
    val msg = message.orEmpty()
    return when {
        this is UnknownHostException ||
            this is ConnectException ||
            this is SocketTimeoutException ||
            this is NoRouteToHostException -> UserFacingException(R.string.error_server_unreachable, cause = this)
        this is SSLException -> UserFacingException(R.string.error_tls, cause = this)
        this is FileNotFoundException -> UserFacingException(R.string.error_not_found, cause = this)
        msg.contains("Cleartext", ignoreCase = true) ->
            UserFacingException(R.string.error_cleartext_blocked, cause = this)
        msg.contains("HTTP 401") -> UserFacingException(R.string.error_session_expired, cause = this)
        msg.contains("HTTP 404") -> UserFacingException(R.string.error_not_found, cause = this)
        msg.contains("HTTP 503") -> UserFacingException(R.string.error_server_busy, cause = this)
        else -> this
    }
}

/**
 * Returns true when a failed background operation is likely to succeed on retry
 * because it failed at the network layer. Local file and parsing errors are
 * treated as permanent.
 */
fun Throwable.isRetryableNetworkError(): Boolean =
    when (this) {
        is FileNotFoundException -> false
        is UnknownHostException,
        is ConnectException,
        is SocketTimeoutException,
        is NoRouteToHostException,
        is SSLException,
        is IOException,
        -> true
        else -> false
    }
