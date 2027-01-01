package com.senjya.android.core.api

import com.senjya.android.core.api.generated.models.AlbumSummary
import com.senjya.android.core.api.generated.models.ImageResponse
import com.senjya.android.core.api.generated.models.ItemSummary
import com.senjya.android.core.api.generated.models.NextUpEpisode
import com.senjya.android.core.api.generated.models.WatchStateResponse
import com.senjya.android.core.model.LoginResult
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class SenjyaHomeRepositoryTest {
    @Test
    fun `live server returns home shelves`() =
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
            val repo = SenjyaHomeRepository(factory, NoOpCatalogCache, ioDispatcher = Dispatchers.IO)
            val result = repo.getHomeShelves(limit = 10)
            assertTrue("Expected success, got $result", result.isSuccess)

            authRepo.logout()
        }

    @Test
    fun `episode item summary maps show title and SxxExx subtitle`() {
        val item =
            ItemSummary(
                id = "ep-1",
                title = "Episode Name",
                sortTitle = "Episode Name",
                addedAt = "2026-01-01T00:00:00Z",
                matchState = "matched",
                watchState = WatchStateResponse(),
                type = "episode",
                year = 2024,
                seriesTitle = "Frieren",
                seasonNumber = 1,
                episodeNumber = 11,
            )

        val summary = item.toMediaItemSummary("http://localhost:8000")

        assertEquals(MediaItemType.EPISODE, summary.type)
        assertEquals("Frieren", summary.title)
        assertEquals("S01E11", summary.subtitle)
    }

    @Test
    fun `movie item summary maps title and year subtitle`() {
        val item =
            ItemSummary(
                id = "mov-1",
                title = "Spirited Away",
                sortTitle = "Spirited Away",
                addedAt = "2026-01-01T00:00:00Z",
                matchState = "matched",
                watchState = WatchStateResponse(),
                type = "movie",
                year = 2001,
            )

        val summary = item.toMediaItemSummary("http://localhost:8000")

        assertEquals(MediaItemType.MOVIE, summary.type)
        assertEquals("Spirited Away", summary.title)
        assertEquals("2001", summary.subtitle)
    }

    @Test
    fun `item summary maps library id for favorites grouping`() {
        val item =
            ItemSummary(
                id = "mov-2",
                title = "Spirited Away",
                sortTitle = "Spirited Away",
                addedAt = "2026-01-01T00:00:00Z",
                matchState = "matched",
                watchState = WatchStateResponse(favorite = true),
                type = "movie",
                libraryId = "lib-movies",
                libraryName = "Movies",
            )

        val summary = item.toMediaItemSummary("http://localhost:8000")

        assertEquals("lib-movies", summary.libraryId)
        assertEquals("Movies", summary.libraryName)
        assertTrue(summary.isFavorite)
    }

    @Test
    fun `track item summary maps type and album id`() {
        val item =
            ItemSummary(
                id = "track-1",
                title = "Song One",
                sortTitle = "Song One",
                addedAt = "2026-01-01T00:00:00Z",
                matchState = "matched",
                watchState = WatchStateResponse(),
                type = "track",
                albumId = "album-1",
                albumArtist = "The Artist",
            )

        val summary = item.toMediaItemSummary("http://localhost:8000")

        assertEquals(MediaItemType.TRACK, summary.type)
        assertEquals("album-1", summary.albumId)
        assertEquals("The Artist", summary.subtitle)
    }

    @Test
    fun `album summary maps type artist subtitle and poster`() {
        val album =
            AlbumSummary(
                id = "album-1",
                title = "Album One",
                artistName = "The Artist",
                year = 2024,
                poster =
                    ImageResponse(
                        id = "img-1",
                        kind = "poster",
                        url = "/api/v1/images/img-1",
                        width = 300,
                        height = 300,
                    ),
                watchState = WatchStateResponse(favorite = true),
            )

        val summary = album.toMediaItemSummary("http://localhost:8000")

        assertEquals(MediaItemType.ALBUM, summary.type)
        assertEquals("The Artist", summary.subtitle)
        assertEquals(2024, summary.year)
        assertTrue(summary.isFavorite)
        assertEquals("http://localhost:8000/api/v1/images/img-1?width=400", summary.imageUrl)
    }

    @Test
    fun `episode item summary prefers series poster when requested`() {
        val item =
            ItemSummary(
                id = "ep-2",
                title = "Episode Two",
                sortTitle = "Episode Two",
                addedAt = "2026-01-01T00:00:00Z",
                matchState = "matched",
                watchState = WatchStateResponse(),
                type = "episode",
                poster = ImageResponse(id = "ep-img", kind = "poster", url = "/api/v1/images/ep-img", width = 1280, height = 720),
                seriesPoster = ImageResponse(id = "sr-img", kind = "poster", url = "/api/v1/images/sr-img", width = 600, height = 900),
            )

        assertEquals(
            "http://localhost:8000/api/v1/images/sr-img?width=400",
            item.toMediaItemSummary("http://localhost:8000", preferSeriesPoster = true).imageUrl,
        )
        assertEquals(
            "http://localhost:8000/api/v1/images/ep-img?width=400",
            item.toMediaItemSummary("http://localhost:8000").imageUrl,
        )
    }

    @Test
    fun `next up episode maps series title code and series poster`() {
        val nextUp =
            NextUpEpisode(
                id = "ep-next",
                seriesId = "sr-1",
                seriesTitle = "Frieren",
                title = "Episode Five",
                watchState = WatchStateResponse(),
                seasonNumber = 1,
                episodeNumber = 5,
                seriesPoster = ImageResponse(id = "sr-img", kind = "poster", url = "/api/v1/images/sr-img", width = 600, height = 900),
                still = ImageResponse(id = "ep-still", kind = "still", url = "/api/v1/images/ep-still", width = 1280, height = 720),
            )

        val summary = nextUp.toMediaItemSummary("http://localhost:8000")

        assertEquals(MediaItemType.EPISODE, summary.type)
        assertEquals("Frieren", summary.title)
        assertEquals("S01E05", summary.subtitle)
        assertEquals("http://localhost:8000/api/v1/images/sr-img?width=400", summary.imageUrl)
    }
}
