package com.senjya.android.core.api

import org.junit.Assert.assertEquals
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
            SenjyaNetworkErrorMapper.MSG_SERVER_UNREACHABLE,
            SenjyaNetworkErrorMapper.toUserMessage(UnknownHostException("senjya.local")),
        )
        assertEquals(
            SenjyaNetworkErrorMapper.MSG_SERVER_UNREACHABLE,
            SenjyaNetworkErrorMapper.toUserMessage(ConnectException("Connection refused")),
        )
        assertEquals(
            SenjyaNetworkErrorMapper.MSG_SERVER_UNREACHABLE,
            SenjyaNetworkErrorMapper.toUserMessage(SocketTimeoutException("timeout")),
        )
        assertEquals(
            SenjyaNetworkErrorMapper.MSG_TLS_ERROR,
            SenjyaNetworkErrorMapper.toUserMessage(SSLException("handshake failed")),
        )
        assertEquals(
            SenjyaNetworkErrorMapper.MSG_NOT_FOUND,
            SenjyaNetworkErrorMapper.toUserMessage(FileNotFoundException("missing.epub")),
        )
        assertEquals(
            SenjyaNetworkErrorMapper.MSG_SESSION_EXPIRED,
            SenjyaNetworkErrorMapper.messageForHttpCode(401),
        )
        assertEquals(
            SenjyaNetworkErrorMapper.MSG_NOT_FOUND,
            SenjyaNetworkErrorMapper.messageForHttpCode(404),
        )
        assertEquals(
            SenjyaNetworkErrorMapper.MSG_SERVER_BUSY,
            SenjyaNetworkErrorMapper.messageForHttpCode(503),
        )
        assertEquals(
            SenjyaNetworkErrorMapper.MSG_CLEARTEXT_BLOCKED,
            SenjyaNetworkErrorMapper.toUserMessage(IOException("Cleartext HTTP traffic not permitted")),
        )
    }

    @Test
    fun `classifies network failures as retryable and local errors as permanent`() {
        assertEquals(true, UnknownHostException("senjya.local").isRetryableNetworkError())
        assertEquals(true, SocketTimeoutException("timeout").isRetryableNetworkError())
        assertEquals(true, IOException("HTTP 503").isRetryableNetworkError())
        assertEquals(false, FileNotFoundException("missing.epub").isRetryableNetworkError())
        assertEquals(false, IllegalArgumentException("bad input").isRetryableNetworkError())
    }
}
