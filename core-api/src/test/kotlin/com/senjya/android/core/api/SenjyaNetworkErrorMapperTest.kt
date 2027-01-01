package com.senjya.android.core.api

import com.senjya.android.core.model.UiMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.FileNotFoundException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

class SenjyaNetworkErrorMapperTest {
    @Test
    fun `maps unreachable, auth, missing file, and busy errors clearly`() {
        assertEquals(
            "Server unreachable. Check your network connection and server address.",
            SenjyaNetworkErrorMapper.toUserMessage(UnknownHostException("senjya.local"), TestUiStrings),
        )
        assertEquals(
            "Server unreachable. Check your network connection and server address.",
            SenjyaNetworkErrorMapper.toUserMessage(ConnectException("Connection refused"), TestUiStrings),
        )
        assertEquals(
            "Server unreachable. Check your network connection and server address.",
            SenjyaNetworkErrorMapper.toUserMessage(SocketTimeoutException("timeout"), TestUiStrings),
        )
        assertEquals(
            "Secure connection failed. Check the server's HTTPS certificate.",
            SenjyaNetworkErrorMapper.toUserMessage(SSLException("handshake failed"), TestUiStrings),
        )
        assertEquals(
            "The requested item or file could not be found on the server.",
            SenjyaNetworkErrorMapper.toUserMessage(FileNotFoundException("missing.epub"), TestUiStrings),
        )
        assertEquals(
            "Server returned HTTP 500",
            SenjyaNetworkErrorMapper.toUserMessage(SenjyaNetworkErrorMapper.httpFailure(500), TestUiStrings),
        )
        assertEquals(
            "Server returned HTTP 500",
            SenjyaNetworkErrorMapper.toUserMessage(
                SenjyaNetworkErrorMapper.httpFailure(500, R.string.error_http_format, 500),
                TestUiStrings,
            ),
        )
        assertEquals(
            "Session expired. Please sign in again.",
            SenjyaNetworkErrorMapper.toUserMessage(
                SenjyaNetworkErrorMapper.httpFailure(401),
                TestUiStrings,
            ),
        )
        assertEquals(
            "The requested item or file could not be found on the server.",
            SenjyaNetworkErrorMapper.toUserMessage(
                SenjyaNetworkErrorMapper.httpFailure(404),
                TestUiStrings,
            ),
        )
        assertEquals(
            "Server is temporarily busy. Please try again in a moment.",
            SenjyaNetworkErrorMapper.toUserMessage(
                SenjyaNetworkErrorMapper.httpFailure(503),
                TestUiStrings,
            ),
        )
        assertEquals(
            "Cleartext HTTP is disabled for this server.",
            SenjyaNetworkErrorMapper.toUserMessage(
                IOException("Cleartext HTTP traffic not permitted"),
                TestUiStrings,
            ),
        )
        assertTrue(SenjyaNetworkErrorMapper.httpFailure(404) is UserFacingException)
    }

    @Test
    fun `classifies network failures as retryable and local errors as permanent`() {
        assertEquals(true, UnknownHostException("senjya.local").isRetryableNetworkError())
        assertEquals(true, SocketTimeoutException("timeout").isRetryableNetworkError())
        assertEquals(true, IOException("HTTP 503").isRetryableNetworkError())
        assertEquals(false, FileNotFoundException("missing.epub").isRetryableNetworkError())
        assertEquals(false, IllegalArgumentException("bad input").isRetryableNetworkError())
    }

    @Test
    fun `converts unknown errors to raw messages and missing messages to fallback`() {
        assertEquals(UiMessage.Raw("boom"), IllegalStateException("boom").toUiMessage())
        assertEquals(UiMessage.Resource(R.string.error_unknown), IllegalStateException().toUiMessage())
    }
}
