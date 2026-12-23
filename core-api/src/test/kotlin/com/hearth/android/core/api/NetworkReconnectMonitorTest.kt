package com.hearth.android.core.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkReconnectMonitorTest {
    @Test
    fun `initial network callback does not evict or invalidate`() {
        var evictions = 0
        var invalidations = 0
        var refreshes = 0
        val handler =
            ReconnectStateHandler(
                evictConnections = { evictions += 1 },
                invalidateEndpoint = { invalidations += 1 },
                refreshEndpointInBackground = { refreshes += 1 },
            )

        handler.onNetworkChanged("100:W")

        assertEquals(0, evictions)
        assertEquals(0, invalidations)
        assertEquals(0, refreshes)
    }

    @Test
    fun `switching network evicts sockets, invalidates endpoint, and refreshes in background`() {
        var evictions = 0
        var invalidations = 0
        var refreshes = 0
        val handler =
            ReconnectStateHandler(
                evictConnections = { evictions += 1 },
                invalidateEndpoint = { invalidations += 1 },
                refreshEndpointInBackground = { refreshes += 1 },
            )

        handler.onNetworkChanged("100:W")
        handler.onNetworkChanged("101:C")

        assertEquals(1, evictions)
        assertEquals(1, invalidations)
        assertEquals(1, refreshes)
    }

    @Test
    fun `losing network evicts and invalidates without refreshing`() {
        var evictions = 0
        var invalidations = 0
        var refreshes = 0
        val handler =
            ReconnectStateHandler(
                evictConnections = { evictions += 1 },
                invalidateEndpoint = { invalidations += 1 },
                refreshEndpointInBackground = { refreshes += 1 },
            )

        handler.onNetworkChanged("100:W")
        handler.onNetworkChanged(null)

        assertEquals(1, evictions)
        assertEquals(1, invalidations)
        assertEquals(0, refreshes)
    }

    @Test
    fun `resume after idle threshold evicts sockets and refreshes endpoint`() {
        var now = 0L
        var evictions = 0
        var refreshes = 0
        val handler =
            ReconnectStateHandler(
                evictConnections = { evictions += 1 },
                invalidateEndpoint = {},
                refreshEndpointInBackground = { refreshes += 1 },
                clock = { now },
                resumeIdleThresholdMs = 30_000L,
            )

        handler.onBackgrounded()
        now = 10_000L
        assertFalse(handler.onForegroundResume())
        assertEquals(0, evictions)
        assertEquals(0, refreshes)

        handler.onBackgrounded()
        now = 45_000L
        assertTrue(handler.onForegroundResume())
        assertEquals(1, evictions)
        assertEquals(1, refreshes)
    }
}
