package com.hearth.android.core.api

import com.hearth.android.core.model.LibraryType
import com.hearth.android.core.model.LoginResult
import com.hearth.android.core.model.PlaybackMode
import com.hearth.android.core.model.PlaybackNegotiationResult
import com.hearth.android.core.model.PlaybackProgressState
import com.hearth.android.core.model.PlaybackQuality
import com.hearth.android.core.model.ServerConfig
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class HearthPlaybackRepositoryTest {
    @Test
    fun `live server negotiates direct play and transcoded HLS streams`() =
        runTest {
            val url = System.getProperty("hearth.test.url")?.takeIf { it.isNotBlank() }
            val user = System.getProperty("hearth.test.user")?.takeIf { it.isNotBlank() }
            val password = System.getProperty("hearth.test.password")?.takeIf { it.isNotBlank() }
            assumeTrue(
                "Set -Dhearth.test.url, -Dhearth.test.user, -Dhearth.test.password",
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
            val authRepo = HearthAuthRepository(serverStore, tokenStore, client)
            assertTrue(authRepo.login(user, password) is LoginResult.Success)

            val factory = HearthServiceFactory(serverStore, tokenStore, client, SessionExpiryBus())
            val libraries = HearthLibraryRepository(factory).getLibraries().getOrThrow()
            val movieLib = libraries.firstOrNull { it.type == LibraryType.MOVIE }
            if (movieLib != null) {
                val item = HearthLibraryItemsRepository(factory).getItemsPage(movieLib, limit = 1).getOrThrow().items.firstOrNull()
                if (item != null) {
                    val playbackRepo = HearthPlaybackRepository(factory)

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
}
