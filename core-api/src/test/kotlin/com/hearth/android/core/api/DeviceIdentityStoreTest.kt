package com.hearth.android.core.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceIdentityStoreTest {
    @Test
    fun `in-memory store returns a stable identity`() {
        val store = InMemoryDeviceIdentityStore()
        val first = store.get()
        assertEquals(first, store.get())
        assertEquals("Hearth Android", first.clientName)
        assertTrue(first.deviceId.isNotBlank())
        assertTrue(first.deviceName.isNotBlank())
        assertTrue(first.deviceId.length <= 128)
        assertTrue(first.deviceName.length <= 128)
    }

    @Test
    fun `explicit identity is returned unchanged`() {
        val identity = DeviceIdentity(clientName = "Hearth Android", deviceId = "fixed-id", deviceName = "Pixel")
        val store = InMemoryDeviceIdentityStore(identity)
        assertEquals(identity, store.get())
    }
}
