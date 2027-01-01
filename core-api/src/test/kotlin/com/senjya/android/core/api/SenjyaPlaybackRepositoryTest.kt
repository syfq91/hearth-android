package com.senjya.android.core.api

import com.senjya.android.core.model.AutoPlayNextMode
import com.senjya.android.core.model.LibraryType
import com.senjya.android.core.model.LoginResult
import com.senjya.android.core.model.PlaybackMode
import com.senjya.android.core.model.PlaybackNegotiationResult
import com.senjya.android.core.model.PlaybackProgressState
import com.senjya.android.core.model.PlaybackQuality
import com.senjya.android.core.model.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class SenjyaPlaybackRepositoryTest {
    @Test
    fun `live server negotiates direct play and transcoded HLS streams`() =
        runTest {
            val url = System.getProperty("senjya.test.url")?.takeIf { it.isNotBlank() }
            val user = System.getProperty("senjya.test.user")?.takeIf { it.isNotBlank() }
            val password = System.getProperty("senjya.test.password")?.takeIf { it.isNotBlank() }
            assumeTrue(
                "Set -Dsenjya.test.url, -Dsenjya.test.user, -Dsenjya.test.password",
                url != null && user != null && password != null,
            )
            if (url == null || user == null || password == null) return@runTest

            val serverStore =
                InMemoryServerConfigStore(
                    ServerConfig(
                        baseUrl = url.trimEnd('/'),
                        allowCleartext = url.startsWith("http://", ignoreCase = true),
                    ),
                )
            val tokenStore = InMemoryTokenStore()
            val client = OkHttpClient()
            val authRepo =
                SenjyaAuthRepository(serverStore, tokenStore, client, catalogCache = NoOpCatalogCache, ioDispatcher = Dispatchers.IO)
            assertTrue(authRepo.login(user, password) is LoginResult.Success)

            val factory = SenjyaServiceFactory(serverStore, tokenStore, client, SessionExpiryBus())
            val libraries = SenjyaLibraryRepository(factory, NoOpCatalogCache, ioDispatcher = Dispatchers.IO).getLibraries().getOrThrow()
            val movieLib = libraries.firstOrNull { it.type == LibraryType.MOVIE }
            if (movieLib != null) {
                val item =
                    SenjyaLibraryItemsRepository(factory, NoOpCatalogCache, ioDispatcher = Dispatchers.IO)
                        .getItemsPage(movieLib, limit = 1)
                        .getOrThrow()
                        .items
                        .firstOrNull()
                if (item != null) {
                    val playbackRepo =
                        SenjyaPlaybackRepository(
                            factory,
                            InMemoryDeviceIdentityStore(),
                            DevicePlaybackCapabilitiesProvider.withoutContext(),
                            ioDispatcher = Dispatchers.IO,
                        )

                    // 1. Default negotiation (direct play for compatible file)
                    val defaultResult = playbackRepo.negotiatePlayback(item.id)
                    assertTrue("Expected Success, got $defaultResult", defaultResult is PlaybackNegotiationResult.Success)

                    // 2. Constrained quality/bitrate negotiation -> forces transcode HLS
                    val transcodeResult =
                        playbackRepo.negotiatePlayback(
                            itemId = item.id,
                            quality = PlaybackQuality.SD,
                            maxBitrateOverride = 400_000,
                        )
                    assertTrue("Expected Success, got $transcodeResult", transcodeResult is PlaybackNegotiationResult.Success)
                    val session = (transcodeResult as PlaybackNegotiationResult.Success).session
                    assertTrue("Expected non-direct mode, got ${session.mode}", session.mode != PlaybackMode.DIRECT_PLAY)
                    assertNotNull("Expected HLS sessionId", session.sessionId)
                    session.sessionId?.let { sid ->
                        playbackRepo.seekHlsSession(sid, 10.0)
                        playbackRepo.stopHlsSession(sid)
                    }

                    // 3. Report progress and verify saved resume position
                    val originalPos = playbackRepo.getSavedPositionMs(item.id)
                    val reportRes =
                        playbackRepo.reportProgress(
                            itemId = item.id,
                            positionMs = 45_000L,
                            durationMs = 6_000_000L,
                            state = PlaybackProgressState.PAUSED,
                        )
                    assertTrue("Expected reportProgress success", reportRes.isSuccess)
                    assertEquals(45_000L, playbackRepo.getSavedPositionMs(item.id))

                    // Restore original position so test data stays clean
                    playbackRepo.reportProgress(
                        itemId = item.id,
                        positionMs = originalPos,
                        durationMs = 6_000_000L,
                        state = PlaybackProgressState.STOPPED,
                    )
                }
            }

            authRepo.logout()
        }

    @Test
    fun `mapChapters parses valid chapters, sorts them, and detects credits`() {
        val mapped =
            mapChapters(
                listOf(
                    mapOf("start_seconds" to 120.5, "title" to "End Credits"),
                    mapOf("start_seconds" to 0.0, "end_seconds" to 60.0, "title" to "Opening"),
                    mapOf("start_seconds" to 60.0, "end_seconds" to 120.5, "title" to "Main", "type" to "chapter"),
                    mapOf("start_seconds" to -5.0, "title" to "Invalid negative"),
                    mapOf("title" to "Missing start"),
                ),
            )

        assertEquals(3, mapped.size)
        assertEquals(0L, mapped[0].startMs)
        assertEquals(60_000L, mapped[0].endMs)
        assertEquals("Opening", mapped[0].title)
        assertFalse(mapped[0].isCredits)

        assertEquals(60_000L, mapped[1].startMs)
        assertEquals(120_500L, mapped[1].endMs)
        assertEquals("chapter", mapped[1].type)
        assertFalse(mapped[1].isCredits)

        assertEquals(120_500L, mapped[2].startMs)
        assertNull(mapped[2].endMs)
        assertEquals("End Credits", mapped[2].title)
        assertTrue(mapped[2].isCredits)
    }

    @Test
    fun `mapChapters treats type credits as credits even without credits title`() {
        val mapped =
            mapChapters(
                listOf(
                    mapOf("start_seconds" to 500, "end_seconds" to 600, "title" to "Epilogue", "type" to "credits"),
                ),
            )
        assertEquals(1, mapped.size)
        assertTrue(mapped.single().isCredits)
    }

    @Test
    fun `mapAutoPlayNextMode maps yes, no, and defaults to prompt`() {
        assertEquals(AutoPlayNextMode.YES, mapAutoPlayNextMode("yes"))
        assertEquals(AutoPlayNextMode.YES, mapAutoPlayNextMode(" YES "))
        assertEquals(AutoPlayNextMode.NO, mapAutoPlayNextMode("no"))
        assertEquals(AutoPlayNextMode.PROMPT, mapAutoPlayNextMode("prompt"))
        assertEquals(AutoPlayNextMode.PROMPT, mapAutoPlayNextMode(null))
        assertEquals(AutoPlayNextMode.PROMPT, mapAutoPlayNextMode("unknown"))
    }
}
