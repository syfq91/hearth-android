package com.hearth.android.feature.reader

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalLinkTest {
    @Test
    fun `only http and https external links open in browser`() {
        assertTrue(isOpenableExternalUrl("https://example.com/page"))
        assertTrue(isOpenableExternalUrl("http://example.com"))
        assertTrue(isOpenableExternalUrl("HTTPS://example.com"))
        assertFalse(isOpenableExternalUrl("intent://example.com#Intent;scheme=https;end"))
        assertFalse(isOpenableExternalUrl("file:///sdcard/book/epub"))
        assertFalse(isOpenableExternalUrl("javascript:alert(1)"))
        assertFalse(isOpenableExternalUrl("example.com/no-scheme"))
        assertFalse(isOpenableExternalUrl(""))
    }
}
