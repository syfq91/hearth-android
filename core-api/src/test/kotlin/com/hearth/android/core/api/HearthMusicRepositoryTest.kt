package com.hearth.android.core.api

import com.hearth.android.core.model.LoginResult
import com.hearth.android.core.model.ServerConfig
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class HearthMusicRepositoryTest {
    @Test
    fun `live server resolves an album with playable tracks`() =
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
            val musicApi =
                factory.createAuthenticatedService(
                    com.hearth.android.core.api.generated.apis.MusicApi::class.java,
                )!!
            // sort/order are omitted: the generated enum serializer sends uppercase values that the
            // server rejects with 422. The server applies its own defaults when they are absent.
            val albums = musicApi.listAlbumsApiV1AlbumsGet(sort = null, order = null, limit = 1)
            assertTrue(albums.isSuccessful)
            val albumId =
                albums
                    .body()
                    ?.items
                    ?.firstOrNull()
                    ?.id

            if (albumId != null) {
                val album = HearthMusicRepository(factory).getAlbum(albumId).getOrThrow()
                assertTrue(album.id == albumId)
                assertTrue(album.tracks.isNotEmpty())
                val firstTrack = album.tracks.first()
                assertTrue(firstTrack.streamUrl.startsWith(url.trimEnd('/')))
                assertTrue(firstTrack.streamUrl.contains("/api/v1/stream/audio/"))

                val byTrack = HearthMusicRepository(factory).getTrack(firstTrack.id).getOrThrow()
                assertTrue(byTrack.id == firstTrack.id)
                assertTrue(byTrack.streamUrl.contains("/api/v1/stream/audio/"))

                // Tracks are addressable as items, so progress reporting works and drives the
                // server-side ListenBrainz scrobble when the user has configured a token.
                val progress =
                    HearthPlaybackRepository(factory).reportProgress(
                        itemId = firstTrack.id,
                        positionMs = 1_000L,
                        durationMs = firstTrack.durationMs.takeIf { it > 0L },
                        state = com.hearth.android.core.model.PlaybackProgressState.PLAYING,
                    )
                assertTrue(progress.isSuccess)

                val usersApi =
                    factory.createAuthenticatedService(
                        com.hearth.android.core.api.generated.apis.UsersApi::class.java,
                    )!!
                assertTrue(usersApi.getMyListenbrainzApiV1UsersMeListenbrainzGet().isSuccessful)
            }

            authRepo.logout()
        }
}
