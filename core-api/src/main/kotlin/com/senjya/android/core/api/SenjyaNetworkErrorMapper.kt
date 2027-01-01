package com.senjya.android.core.api

import java.io.FileNotFoundException
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Maps network, TLS, auth, and HTTP errors into clear, user-facing messages.
 */
object SenjyaNetworkErrorMapper {
    const val MSG_SERVER_UNREACHABLE =
        "Server unreachable. Check your network connection and server address."
    const val MSG_SESSION_EXPIRED = "Session expired. Please sign in again."
    const val MSG_NOT_FOUND = "The requested item or file could not be found on the server."
    const val MSG_SERVER_BUSY = "Server is temporarily busy. Please try again in a moment."
    const val MSG_CLEARTEXT_BLOCKED = "Cleartext HTTP is disabled for this server."
    const val MSG_TLS_ERROR = "Secure connection failed. Check the server's HTTPS certificate."

    fun httpFailure(
        code: Int,
        fallbackDetail: String? = null,
    ): IOException = IOException(messageForHttpCode(code, fallbackDetail))

    fun <T> httpResult(
        code: Int,
        fallbackDetail: String? = null,
    ): Result<T> = Result.failure(httpFailure(code, fallbackDetail))

    fun <T> failure(error: Throwable): Result<T> = Result.failure(IOException(toUserMessage(error), error))

    fun messageForHttpCode(
        code: Int,
        fallbackDetail: String? = null,
    ): String =
        when (code) {
            401 -> MSG_SESSION_EXPIRED
            404 -> MSG_NOT_FOUND
            503 -> MSG_SERVER_BUSY
            else -> fallbackDetail?.takeIf { it.isNotBlank() } ?: "Server returned HTTP $code"
        }

    fun toUserMessage(error: Throwable): String {
        val msg = error.message.orEmpty()
        return when {
            error is UnknownHostException ||
                error is ConnectException ||
                error is SocketTimeoutException ||
                error is NoRouteToHostException -> MSG_SERVER_UNREACHABLE
            error is SSLException -> MSG_TLS_ERROR
            error is FileNotFoundException -> MSG_NOT_FOUND
            msg.contains("Cleartext", ignoreCase = true) -> MSG_CLEARTEXT_BLOCKED
            msg.contains("HTTP 401") -> MSG_SESSION_EXPIRED
            msg.contains("HTTP 404") -> MSG_NOT_FOUND
            msg.contains("HTTP 503") -> MSG_SERVER_BUSY
            msg.isNotBlank() -> msg
            else -> MSG_SERVER_UNREACHABLE
        }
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
