package com.hearth.android.core.api

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.FileNotFoundException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

class HearthNetworkErrorMapperTest {
    @Test
    fun `maps unreachable, auth, missing file, and busy errors clearly`() {
        assertEquals(
            HearthNetworkErrorMapper.MSG_SERVER_UNREACHABLE,
            HearthNetworkErrorMapper.toUserMessage(UnknownHostException("hearth.local")),
        )
        assertEquals(
            HearthNetworkErrorMapper.MSG_SERVER_UNREACHABLE,
            HearthNetworkErrorMapper.toUserMessage(ConnectException("Connection refused")),
        )
        assertEquals(
            HearthNetworkErrorMapper.MSG_SERVER_UNREACHABLE,
            HearthNetworkErrorMapper.toUserMessage(SocketTimeoutException("timeout")),
        )
        assertEquals(
            HearthNetworkErrorMapper.MSG_TLS_ERROR,
            HearthNetworkErrorMapper.toUserMessage(SSLException("handshake failed")),
        )
        assertEquals(
            HearthNetworkErrorMapper.MSG_NOT_FOUND,
            HearthNetworkErrorMapper.toUserMessage(FileNotFoundException("missing.epub")),
        )
        assertEquals(
            HearthNetworkErrorMapper.MSG_SESSION_EXPIRED,
            HearthNetworkErrorMapper.messageForHttpCode(401),
        )
        assertEquals(
            HearthNetworkErrorMapper.MSG_NOT_FOUND,
            HearthNetworkErrorMapper.messageForHttpCode(404),
        )
        assertEquals(
            HearthNetworkErrorMapper.MSG_SERVER_BUSY,
            HearthNetworkErrorMapper.messageForHttpCode(503),
        )
        assertEquals(
            HearthNetworkErrorMapper.MSG_CLEARTEXT_BLOCKED,
            HearthNetworkErrorMapper.toUserMessage(IOException("Cleartext HTTP traffic not permitted")),
        )
    }
}
