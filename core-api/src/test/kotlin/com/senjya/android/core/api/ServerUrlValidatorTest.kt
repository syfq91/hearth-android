package com.senjya.android.core.api

import com.senjya.android.core.model.UrlValidationError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerUrlValidatorTest {
    @Test
    fun `blank input returns EMPTY`() {
        val result = ServerUrlValidator.validate("   ")
        assertEquals(ServerUrlValidator.ValidationResult.Invalid(UrlValidationError.EMPTY), result)
    }

    @Test
    fun `unsupported scheme returns UNSUPPORTED_SCHEME`() {
        val result = ServerUrlValidator.validate("ftp://192.168.0.100:8009")
        assertEquals(
            ServerUrlValidator.ValidationResult.Invalid(UrlValidationError.UNSUPPORTED_SCHEME),
            result,
        )
    }

    @Test
    fun `malformed input returns INVALID_FORMAT`() {
        val result = ServerUrlValidator.validate("not a valid url :::")
        assertEquals(
            ServerUrlValidator.ValidationResult.Invalid(UrlValidationError.INVALID_FORMAT),
            result,
        )
    }

    @Test
    fun `colon-prefixed input returns INVALID_FORMAT`() {
        val result = ServerUrlValidator.validate(":8009")
        assertEquals(
            ServerUrlValidator.ValidationResult.Invalid(UrlValidationError.INVALID_FORMAT),
            result,
        )
    }

    @Test
    fun `bare host defaults to https and strips trailing slash`() {
        val result = ServerUrlValidator.validate("senjya.example.com/")
        assertTrue(result is ServerUrlValidator.ValidationResult.Valid)
        val valid = result as ServerUrlValidator.ValidationResult.Valid
        assertEquals("https://senjya.example.com", valid.normalizedUrl)
        assertFalse(valid.isCleartext)
        assertFalse(valid.hasExplicitScheme)
    }

    @Test
    fun `explicit http marks isCleartext true and preserves port`() {
        val result = ServerUrlValidator.validate("http://192.168.0.100:8009/")
        assertTrue(result is ServerUrlValidator.ValidationResult.Valid)
        val valid = result as ServerUrlValidator.ValidationResult.Valid
        assertEquals("http://192.168.0.100:8009", valid.normalizedUrl)
        assertTrue(valid.isCleartext)
        assertTrue(valid.hasExplicitScheme)
        assertTrue(valid.isLocalIp)
    }

    @Test
    fun `isLocalIpAddress matches private loopback and link-local literals only`() {
        listOf(
            "10.0.0.1",
            "172.16.0.1",
            "172.31.255.254",
            "192.168.1.50",
            "127.0.0.1",
            "169.254.1.1",
            "::1",
            "[::1]",
            "fc00::1",
            "fd12:3456::1",
            "fe80::1",
            "fe80::1%eth0",
        ).forEach { assertTrue("expected local: $it", ServerUrlValidator.isLocalIpAddress(it)) }

        listOf(
            "8.8.8.8",
            "172.15.255.255",
            "172.32.0.1",
            "192.169.0.1",
            "1.1.1.1",
            "2001:db8::1",
            "senjya.example.com",
            "192.168.1.1.example.com",
            "not.an.ip.address",
        ).forEach { assertFalse("expected non-local: $it", ServerUrlValidator.isLocalIpAddress(it)) }
    }
}
