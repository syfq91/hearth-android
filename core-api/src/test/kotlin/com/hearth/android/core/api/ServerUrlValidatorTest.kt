package com.hearth.android.core.api

import com.hearth.android.core.model.UrlValidationError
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
    fun `bare host defaults to https and strips trailing slash`() {
        val result = ServerUrlValidator.validate("hearth.example.com/")
        assertTrue(result is ServerUrlValidator.ValidationResult.Valid)
        val valid = result as ServerUrlValidator.ValidationResult.Valid
        assertEquals("https://hearth.example.com", valid.normalizedUrl)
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
    }
}
