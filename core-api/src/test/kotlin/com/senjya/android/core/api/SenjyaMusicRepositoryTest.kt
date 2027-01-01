package com.senjya.android.core.api

import com.senjya.android.core.model.LoginResult
import com.senjya.android.core.model.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class SenjyaMusicRepositoryTest {
    @Test
    fun `live server resolves an album with playable tracks`() =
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
            val musicApi =
                factory.createAuthenticatedService(
                    com.senjya.android.core.api.generated.apis.MusicApi::class.java,
                )!!
            val albums = musicApi.listAlbumsApiV1AlbumsGet(sort = null, order = null, limit = 1)
            assertTrue(albums.isSuccessful)
            val albumId =
                albums
                    .body()
                    ?.items
                    ?.firstOrNull()
                    ?.id

            if (albumId != null) {
                val album = SenjyaMusicRepository(factory, ioDispatcher = Dispatchers.IO).getAlbum(albumId).getOrThrow()
                assertTrue(album.id == albumId)
                assertTrue(album.tracks.isNotEmpty())
                val firstTrack = album.tracks.first()
                assertTrue(firstTrack.streamUrl.startsWith(url.trimEnd('/')))
                assertTrue(firstTrack.streamUrl.contains("/api/v1/stream/audio/"))

                val byTrack = SenjyaMusicRepository(factory, ioDispatcher = Dispatchers.IO).getTrack(firstTrack.id).getOrThrow()
                assertTrue(byTrack.id == firstTrack.id)
                assertTrue(byTrack.streamUrl.contains("/api/v1/stream/audio/"))

                // Tracks are addressable as items, so progress reporting works and drives the
                // server-side ListenBrainz scrobble when the user has configured a token.
                val progress =
                    SenjyaPlaybackRepository(
                        factory,
                        InMemoryDeviceIdentityStore(),
                        DevicePlaybackCapabilitiesProvider.withoutContext(),
                        ioDispatcher = Dispatchers.IO,
                    ).reportProgress(
                        itemId = firstTrack.id,
                        positionMs = 1_000L,
                        durationMs = firstTrack.durationMs.takeIf { it > 0L },
                        state = com.senjya.android.core.model.PlaybackProgressState.PLAYING,
                    )
                assertTrue(progress.isSuccess)

                val usersApi =
                    factory.createAuthenticatedService(
                        com.senjya.android.core.api.generated.apis.UsersApi::class.java,
                    )!!
                assertTrue(usersApi.getMyListenbrainzApiV1UsersMeListenbrainzGet().isSuccessful)
            }

            authRepo.logout()
        }
}
