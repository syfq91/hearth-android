package com.senjya.android.core.api

import com.senjya.android.core.model.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SenjyaPlaylistRepositoryTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun repository(): SenjyaPlaylistRepository {
        val baseUrl = server.url("/").toString().trimEnd('/')
        val store =
            InMemoryServerConfigStore(
                ServerConfig(baseUrl = baseUrl, allowCleartext = true),
            )
        val factory =
            SenjyaServiceFactory(store, InMemoryTokenStore(), OkHttpClient(), SessionExpiryBus())
        return SenjyaPlaylistRepository(factory, ioDispatcher = Dispatchers.IO)
    }

    private fun jsonResponse(body: String): MockResponse =
        MockResponse()
            .setResponseCode(200)
            .setHeader("Content-Type", "application/json")
            .setBody(body)

    @Test
    fun `playlists list maps summaries`() =
        runTest {
            server.enqueue(
                jsonResponse(
                    """
                    [
                      {
                        "id": "pl-1",
                        "name": "Road trip",
                        "created_at": "2026-01-01T00:00:00Z",
                        "updated_at": "2026-01-01T00:00:00Z",
                        "item_count": 3
                      }
                    ]
                    """.trimIndent(),
                ),
            )

            val playlists = repository().getPlaylists().getOrThrow()

            assertEquals(listOf("pl-1"), playlists.map { it.id })
            assertEquals("Road trip", playlists[0].name)
            assertEquals(3, playlists[0].itemCount)
        }

    @Test
    fun `playlist detail orders tracks and drops non-music items`() =
        runTest {
            server.enqueue(
                jsonResponse(
                    """
                    {
                      "id": "pl-1",
                      "name": "Road trip",
                      "created_at": "2026-01-01T00:00:00Z",
                      "updated_at": "2026-01-01T00:00:00Z",
                      "items": [
                        {
                          "id": "i-1",
                          "position": 1,
                          "added_at": "2026-01-01T00:00:00Z",
                          "track": {
                            "id": "t-1",
                            "title": "Second",
                            "stream_url": "/api/v1/stream/audio/t-1",
                            "duration_seconds": 180
                          }
                        },
                        {
                          "id": "i-2",
                          "position": 0,
                          "added_at": "2026-01-01T00:00:00Z",
                          "track": {
                            "id": "t-0",
                            "title": "First",
                            "stream_url": "/api/v1/stream/audio/t-0",
                            "duration_seconds": 170,
                            "poster": {
                              "id": "img-t0",
                              "url": "/api/v1/images/img-t0",
                              "kind": "poster",
                              "width": 500,
                              "height": 500
                            }
                          }
                        },
                        {
                          "id": "i-3",
                          "position": 2,
                          "added_at": "2026-01-01T00:00:00Z",
                          "item": {
                            "id": "movie-1",
                            "title": "A Movie",
                            "type": "movie",
                            "added_at": "2026-01-01T00:00:00Z",
                            "match_state": "matched",
                            "sort_title": "A Movie",
                            "watch_state": {}
                          }
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
            )

            val detail = repository().getPlaylist("pl-1").getOrThrow()

            assertEquals(listOf("t-0", "t-1"), detail.tracks.map { it.id })
            assertTrue(detail.tracks[0].streamUrl.contains("/api/v1/stream/audio/t-0"))
            assertTrue(detail.tracks[0].artworkUrl!!.contains("/api/v1/images/img-t0"))
            assertNull(detail.tracks[1].artworkUrl)
            assertEquals(170_000L, detail.tracks[0].durationMs)
        }
}
