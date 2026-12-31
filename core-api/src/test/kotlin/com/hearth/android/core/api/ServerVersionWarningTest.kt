package com.hearth.android.core.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerVersionWarningTest {
    @Test
    fun `supported versions produce no warning`() {
        assertNull(ServerVersionWarning.evaluate("1.1.0", "v1"))
        assertNull(ServerVersionWarning.evaluate("1.2.3", "v1"))
        assertNull(ServerVersionWarning.evaluate("2.0.0", "V1"))
        assertNull(ServerVersionWarning.evaluate(null, null))
        assertNull(ServerVersionWarning.evaluate("", ""))
        assertNull(ServerVersionWarning.evaluate("not-a-version", "v1"))
    }

    @Test
    fun `older server versions warn`() {
        val warning = ServerVersionWarning.evaluate("1.0.0", "v1")
        assertNotNull(warning)
        assertTrue(warning!!.contains("1.0.0"))
        assertNotNull(ServerVersionWarning.evaluate("0.9.5", "v1"))
        assertNotNull(ServerVersionWarning.evaluate("0.1.0", "v1"))
    }

    @Test
    fun `unsupported api version warns`() {
        val warning = ServerVersionWarning.evaluate("1.1.0", "v2")
        assertNotNull(warning)
        assertTrue(warning!!.contains("v2"))
    }

    @Test
    fun `parseVersion handles prefixes and suffixes`() {
        assertEquals(listOf(1, 0, 0), ServerVersionWarning.parseVersion("v1.0.0"))
        assertEquals(listOf(1, 2), ServerVersionWarning.parseVersion("1.2"))
        assertEquals(listOf(1, 0, 0), ServerVersionWarning.parseVersion("1.0.0-rc1"))
        assertNull(ServerVersionWarning.parseVersion(null))
        assertNull(ServerVersionWarning.parseVersion("abc"))
    }
}
