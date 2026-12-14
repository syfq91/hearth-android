package com.hearth.android.core.api

import com.hearth.android.core.model.ServerConfig
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MusicBrowseRepositoryTest {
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

    private fun repository(): HearthMusicRepository {
        val baseUrl = server.url("/").toString().trimEnd('/')
        val store =
            InMemoryServerConfigStore(
                ServerConfig(baseUrl = baseUrl, allowCleartext = true),
            )
        val factory =
            HearthServiceFactory(store, InMemoryTokenStore(), OkHttpClient(), SessionExpiryBus())
        return HearthMusicRepository(factory)
    }

    private fun jsonResponse(body: String): MockResponse =
        MockResponse()
            .setResponseCode(200)
            .setHeader("Content-Type", "application/json")
            .setBody(body)

    private fun albumJson(
        id: String,
        title: String,
    ): String =
        """
        {
          "id": "$id",
          "title": "$title",
          "artist_name": "The Artist",
          "poster": {
            "id": "img-$id",
            "url": "/api/v1/images/img-$id",
            "kind": "poster",
            "width": 500,
            "height": 500
          }
        }
        """.trimIndent()

    private fun trackJson(
        id: String,
        title: String,
    ): String =
        """
        {
          "id": "$id",
          "title": "$title",
          "stream_url": "/api/v1/stream/audio/$id",
          "album_id": "album-1",
          "album_title": "Album One",
          "artist_name": "The Artist",
          "duration_seconds": 200
        }
        """.trimIndent()

    @Test
    fun `recently added albums map to summaries with resolved artwork`() =
        runTest {
            server.enqueue(
                jsonResponse("[${albumJson("album-1", "Album One")}, ${albumJson("album-2", "Album Two")}]"),
            )

            val albums = repository().getRecentlyAddedAlbums(limit = 2).getOrThrow()

            assertEquals(listOf("album-1", "album-2"), albums.map { it.id })
            assertEquals("Album One", albums[0].title)
            assertEquals("The Artist", albums[0].artistName)
            assertTrue(albums[0].artworkUrl!!.contains("/api/v1/images/img-album-1"))
            assertTrue(albums[0].tracks.isEmpty())
        }

    @Test
    fun `most played maps albums and tracks with resolved stream urls`() =
        runTest {
            server.enqueue(
                jsonResponse(
                    """
                    {
                      "albums": [${albumJson("album-1", "Album One")}],
                      "tracks": [${trackJson("track-1", "Song One")}]
                    }
                    """.trimIndent(),
                ),
            )

            val result = repository().getMostPlayed().getOrThrow()

            assertEquals(listOf("album-1"), result.albums.map { it.id })
            assertEquals(listOf("track-1"), result.tracks.map { it.id })
            assertTrue(result.tracks[0].streamUrl.contains("/api/v1/stream/audio/track-1"))
            assertEquals(200_000L, result.tracks[0].durationMs)
        }

    @Test
    fun `music search maps albums and tracks`() =
        runTest {
            server.enqueue(
                jsonResponse(
                    """
                    {
                      "albums": [${albumJson("album-9", "Found Album")}],
                      "artists": [],
                      "tracks": [${trackJson("track-9", "Found Song")}]
                    }
                    """.trimIndent(),
                ),
            )

            val result = repository().searchMusic("found").getOrThrow()

            assertEquals(listOf("album-9"), result.albums.map { it.id })
            assertEquals(listOf("track-9"), result.tracks.map { it.id })
        }

    @Test
    fun `blank search query short-circuits without a server call`() =
        runTest {
            val result = repository().searchMusic("   ").getOrThrow()

            assertTrue(result.albums.isEmpty())
            assertTrue(result.tracks.isEmpty())
            assertEquals(0, server.requestCount)
        }
}
