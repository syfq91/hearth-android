package com.senjya.android.core.player

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.senjya.android.core.api.DownloadRepository
import com.senjya.android.core.api.HomeRepository
import com.senjya.android.core.api.InMemoryServerConfigStore
import com.senjya.android.core.api.InMemoryTokenStore
import com.senjya.android.core.api.MusicRepository
import com.senjya.android.core.api.PlaylistRepository
import com.senjya.android.core.api.SenjyaServiceFactory
import com.senjya.android.core.api.SessionExpiryBus
import com.senjya.android.core.model.DownloadedItem
import com.senjya.android.core.model.DownloadedSubtitle
import com.senjya.android.core.model.HomeShelves
import com.senjya.android.core.model.MediaDetail
import com.senjya.android.core.model.MediaItemSummary
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MusicAlbum
import com.senjya.android.core.model.MusicMostPlayed
import com.senjya.android.core.model.MusicPlaybackState
import com.senjya.android.core.model.MusicPlaylist
import com.senjya.android.core.model.MusicPlaylistDetail
import com.senjya.android.core.model.MusicQueue
import com.senjya.android.core.model.MusicSearch
import com.senjya.android.core.model.MusicTrack
import com.senjya.android.core.model.ParsedLyrics
import com.senjya.android.core.model.PendingProgressSync
import com.senjya.android.core.model.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import okhttp3.OkHttpClient
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SenjyaLibrarySessionCallbackTest {
    private fun track(
        id: String,
        title: String = id,
    ) = MusicTrack(
        id = id,
        title = title,
        artistName = "Artist",
        albumId = "album-1",
        albumTitle = "Album One",
        durationMs = 100_000L,
        streamUrl = "http://localhost/api/v1/stream/audio/$id",
    )

    private fun album(
        id: String,
        tracks: List<MusicTrack> = emptyList(),
    ) = MusicAlbum(id = id, title = "Album $id", artistName = "Artist", tracks = tracks)

    private fun callback(
        musicRepository: FakeMusicRepository = FakeMusicRepository(),
        homeRepository: FakeHomeRepository = FakeHomeRepository(Result.success(HomeShelves())),
        playlistRepository: FakePlaylistRepository = FakePlaylistRepository(),
        downloadRepository: FakeDownloadRepository = FakeDownloadRepository(),
        controller: FakeController = FakeController(),
    ): SenjyaLibrarySessionCallback {
        val context = RuntimeEnvironment.getApplication()
        val factory =
            SenjyaServiceFactory(
                InMemoryServerConfigStore(ServerConfig(baseUrl = "http://localhost", allowCleartext = true)),
                InMemoryTokenStore(),
                OkHttpClient(),
                SessionExpiryBus(),
            )
        return SenjyaLibrarySessionCallback(
            context,
            controller,
            musicRepository,
            homeRepository,
            playlistRepository,
            downloadRepository,
            AutoArtworkCache(factory, Dispatchers.Unconfined),
            Dispatchers.Unconfined,
        ).also { it.mainDispatcher = Dispatchers.Unconfined }
    }

    private val session: MediaLibraryService.MediaLibrarySession =
        Mockito.mock(MediaLibraryService.MediaLibrarySession::class.java)
    private val controllerInfo: MediaSession.ControllerInfo =
        Mockito.mock(MediaSession.ControllerInfo::class.java)

    @Test
    fun `root children are the four browsable tabs`() {
        val result = callback().onGetChildren(session, controllerInfo, AutoMediaIds.ROOT, 0, 0, null).get(5, TimeUnit.SECONDS)

        assertEquals(LibraryResult.RESULT_SUCCESS, result.resultCode)
        assertEquals(
            listOf(AutoMediaIds.DOWNLOADS, AutoMediaIds.FAVORITES, AutoMediaIds.PLAYLISTS, AutoMediaIds.LIBRARY),
            result.value!!.map { it.mediaId },
        )
        assertTrue(result.value!!.all { it.mediaMetadata.isBrowsable == true })
    }

    @Test
    fun `library children expose recent albums artists songs and genres`() {
        val result =
            callback()
                .onGetChildren(session, controllerInfo, AutoMediaIds.LIBRARY, 0, 0, null)
                .get(5, TimeUnit.SECONDS)

        assertEquals(LibraryResult.RESULT_SUCCESS, result.resultCode)
        assertEquals(
            listOf(
                "play/${AutoMediaIds.LIBRARY}",
                "shuffle/${AutoMediaIds.LIBRARY}",
                AutoMediaIds.RECENT,
                AutoMediaIds.ALBUMS,
                AutoMediaIds.ARTISTS,
                AutoMediaIds.SONGS,
                AutoMediaIds.GENRES,
            ),
            result.value!!.map { it.mediaId },
        )
        assertTrue(result.value!!.drop(2).all { it.mediaMetadata.isBrowsable == true })
    }

    @Test
    fun `albums artists songs and genres browse correctly`() {
        val artist =
            com.senjya.android.core.model.MusicArtist(
                id = "art-1",
                name = "Artist One",
                albumCount = 1,
                trackCount = 2,
            )
        val genre =
            com.senjya.android.core.model.MusicGenre(
                name = "Rock",
                albumCount = 1,
                trackCount = 2,
            )
        val alb = album("alb-1", listOf(track("t-1")))
        val music =
            FakeMusicRepository(
                albums = mapOf("alb-1" to alb),
                pagedAlbums = listOf(alb),
                pagedArtists = listOf(artist),
                pagedTracks = listOf(track("t-1")),
                pagedGenres = listOf(genre),
            )
        val cb = callback(musicRepository = music)

        val albumsResult =
            cb.onGetChildren(session, controllerInfo, AutoMediaIds.ALBUMS, 0, 0, null).get(5, TimeUnit.SECONDS)
        assertEquals(
            listOf("play/${AutoMediaIds.ALBUMS}", "shuffle/${AutoMediaIds.ALBUMS}", "album/alb-1"),
            albumsResult.value!!.map { it.mediaId },
        )

        val artistsResult =
            cb.onGetChildren(session, controllerInfo, AutoMediaIds.ARTISTS, 0, 0, null).get(5, TimeUnit.SECONDS)
        assertEquals(
            listOf("play/${AutoMediaIds.ARTISTS}", "shuffle/${AutoMediaIds.ARTISTS}", "artist/art-1"),
            artistsResult.value!!.map { it.mediaId },
        )

        val artistAlbumsResult =
            cb.onGetChildren(session, controllerInfo, "artist/art-1", 0, 0, null).get(5, TimeUnit.SECONDS)
        assertEquals(
            listOf("play/artist/art-1", "shuffle/artist/art-1", "album/alb-1"),
            artistAlbumsResult.value!!.map { it.mediaId },
        )

        val songsResult =
            cb.onGetChildren(session, controllerInfo, AutoMediaIds.SONGS, 0, 0, null).get(5, TimeUnit.SECONDS)
        assertEquals(
            listOf("play/${AutoMediaIds.SONGS}", "shuffle/${AutoMediaIds.SONGS}", "track/t-1"),
            songsResult.value!!.map { it.mediaId },
        )

        val genresResult =
            cb.onGetChildren(session, controllerInfo, AutoMediaIds.GENRES, 0, 0, null).get(5, TimeUnit.SECONDS)
        assertEquals(
            listOf("play/${AutoMediaIds.GENRES}", "shuffle/${AutoMediaIds.GENRES}", "genre/Rock"),
            genresResult.value!!.map { it.mediaId },
        )

        val genreAlbumsResult =
            cb.onGetChildren(session, controllerInfo, "genre/Rock", 0, 0, null).get(5, TimeUnit.SECONDS)
        assertEquals(
            listOf("play/genre/Rock", "shuffle/genre/Rock", "album/alb-1"),
            genreAlbumsResult.value!!.map { it.mediaId },
        )
    }

    @Test
    fun `root is returned even when repositories fail`() {
        val failing = FakeMusicRepository(albumFailure = true)
        val result = callback(musicRepository = failing).onGetLibraryRoot(session, controllerInfo, null).get(5, TimeUnit.SECONDS)

        assertEquals(LibraryResult.RESULT_SUCCESS, result.resultCode)
        assertEquals(AutoMediaIds.ROOT, result.value!!.mediaId)
    }

    @Test
    fun `downloads children list completed music tracks`() {
        val downloads = FakeDownloadRepository(tracks = listOf(track("d-1"), track("d-2")))
        val result =
            callback(downloadRepository = downloads)
                .onGetChildren(session, controllerInfo, AutoMediaIds.DOWNLOADS, 0, 0, null)
                .get(5, TimeUnit.SECONDS)

        assertEquals(LibraryResult.RESULT_SUCCESS, result.resultCode)
        assertEquals(
            listOf("play/${AutoMediaIds.DOWNLOADS}", "shuffle/${AutoMediaIds.DOWNLOADS}", "track/d-1", "track/d-2"),
            result.value!!.map { it.mediaId },
        )
        assertFalse(result.value!!.any { it.mediaMetadata.isBrowsable == true })
    }

    @Test
    fun `favorites children keep only albums and tracks`() {
        val shelves =
            HomeShelves(
                favorites =
                    listOf(
                        MediaItemSummary(id = "alb-1", title = "Fav Album", type = MediaItemType.ALBUM),
                        MediaItemSummary(id = "tr-1", title = "Fav Track", type = MediaItemType.TRACK),
                        MediaItemSummary(id = "mov-1", title = "A Movie", type = MediaItemType.MOVIE),
                        MediaItemSummary(id = "book-1", title = "A Book", type = MediaItemType.BOOK),
                    ),
            )
        val result =
            callback(homeRepository = FakeHomeRepository(Result.success(shelves)))
                .onGetChildren(session, controllerInfo, AutoMediaIds.FAVORITES, 0, 0, null)
                .get(5, TimeUnit.SECONDS)

        assertEquals(
            listOf("play/${AutoMediaIds.FAVORITES}", "shuffle/${AutoMediaIds.FAVORITES}", "album/alb-1", "track/tr-1"),
            result.value!!.map { it.mediaId },
        )
    }

    @Test
    fun `playlists and playlist children map in order`() {
        val playlists =
            FakePlaylistRepository(
                playlists = listOf(MusicPlaylist(id = "pl-1", name = "Road trip", itemCount = 2)),
                details =
                    mapOf(
                        "pl-1" to
                            MusicPlaylistDetail(
                                id = "pl-1",
                                name = "Road trip",
                                tracks = listOf(track("t-1"), track("t-2")),
                            ),
                    ),
            )
        val cb = callback(playlistRepository = playlists)

        val listResult = cb.onGetChildren(session, controllerInfo, AutoMediaIds.PLAYLISTS, 0, 0, null).get(5, TimeUnit.SECONDS)
        assertEquals(
            listOf("play/${AutoMediaIds.PLAYLISTS}", "shuffle/${AutoMediaIds.PLAYLISTS}", "playlist/pl-1"),
            listResult.value!!.map { it.mediaId },
        )
        assertEquals(MediaMetadata.MEDIA_TYPE_PLAYLIST, listResult.value!![2].mediaMetadata.mediaType)

        val detailResult =
            cb.onGetChildren(session, controllerInfo, "playlist/pl-1", 0, 0, null).get(5, TimeUnit.SECONDS)
        assertEquals(
            listOf("play/playlist/pl-1", "shuffle/playlist/pl-1", "track/t-1", "track/t-2"),
            detailResult.value!!.map { it.mediaId },
        )
    }

    @Test
    fun `recent children are most-played tracks then recent albums`() {
        val music =
            FakeMusicRepository(
                mostPlayed = MusicMostPlayed(tracks = listOf(track("hot-1"))),
                recentAlbums = listOf(album("new-1")),
            )
        val result =
            callback(musicRepository = music)
                .onGetChildren(session, controllerInfo, AutoMediaIds.RECENT, 0, 0, null)
                .get(5, TimeUnit.SECONDS)

        assertEquals(
            listOf("play/${AutoMediaIds.RECENT}", "shuffle/${AutoMediaIds.RECENT}", "track/hot-1", "album/new-1"),
            result.value!!.map { it.mediaId },
        )
    }

    @Test
    fun `album children list its tracks`() {
        val music = FakeMusicRepository(albums = mapOf("album-1" to album("album-1", listOf(track("a"), track("b")))))
        val result =
            callback(musicRepository = music)
                .onGetChildren(session, controllerInfo, "album/album-1", 0, 0, null)
                .get(5, TimeUnit.SECONDS)

        assertEquals(
            listOf("play/album/album-1", "shuffle/album/album-1", "track/a", "track/b"),
            result.value!!.map { it.mediaId },
        )
    }

    @Test
    fun `unavailable album surfaces an error result with a message`() {
        val result =
            callback(musicRepository = FakeMusicRepository(albumFailure = true))
                .onGetChildren(session, controllerInfo, "album/album-1", 0, 0, null)
                .get(5, TimeUnit.SECONDS)

        assertFalse(result.resultCode == LibraryResult.RESULT_SUCCESS)
        assertTrue(!result.sessionError!!.message.isNullOrBlank())
    }

    @Test
    fun `search stores results for onGetSearchResult`() {
        val music =
            FakeMusicRepository(
                searchResult =
                    MusicSearch(
                        albums = listOf(album("album-9")),
                        tracks = listOf(track("track-9")),
                    ),
            )
        val cb = callback(musicRepository = music)

        cb.onSearch(session, controllerInfo, "query", null).get(5, TimeUnit.SECONDS)
        val result = cb.onGetSearchResult(session, controllerInfo, "query", 0, 0, null).get(5, TimeUnit.SECONDS)

        assertEquals(LibraryResult.RESULT_SUCCESS, result.resultCode)
        assertEquals(listOf("track/track-9", "album/album-9"), result.value!!.map { it.mediaId })
    }

    @Test
    fun `getItem for a track prefers the completed download`() {
        val music = FakeMusicRepository(tracks = mapOf("t-1" to track("t-1", title = "Streamed")))
        val downloads =
            FakeDownloadRepository(
                tracks = listOf(track("t-1", title = "Downloaded").copy(streamUrl = "file:///music/t-1.flac")),
            )
        val result =
            callback(musicRepository = music, downloadRepository = downloads)
                .onGetItem(session, controllerInfo, "track/t-1")
                .get(5, TimeUnit.SECONDS)

        assertEquals(LibraryResult.RESULT_SUCCESS, result.resultCode)
        assertEquals("Downloaded", result.value!!.mediaMetadata.title)
    }

    @Test
    fun `missing artwork file does not break track items`() {
        val withArtwork = track("w-1").copy(artworkUrl = "file:///nonexistent/artwork.jpg")
        val downloads = FakeDownloadRepository(tracks = listOf(withArtwork))
        val result =
            callback(downloadRepository = downloads)
                .onGetChildren(session, controllerInfo, AutoMediaIds.DOWNLOADS, 0, 0, null)
                .get(5, TimeUnit.SECONDS)

        assertEquals(LibraryResult.RESULT_SUCCESS, result.resultCode)
        assertNull(
            result.value!!
                .first { it.mediaId == "track/w-1" }
                .mediaMetadata.artworkData,
        )
    }

    @Test
    fun `toPlayerMediaItem embeds artworkData and omits unauthenticated artworkUri`() {
        val sample = byteArrayOf(1, 2, 3, 4)
        val streamingTrack = track("s-1").copy(artworkUrl = "http://192.168.1.10:8009/api/v1/images/cover-1")
        val downloadedTrack = track("d-1").copy(artworkUrl = "file:///storage/emulated/0/cover-1.jpg")

        val withBytes = streamingTrack.toPlayerMediaItem(artworkData = sample)
        assertArrayEquals(sample, withBytes.mediaMetadata.artworkData)
        assertNull(withBytes.mediaMetadata.artworkUri)

        val streamingWithoutBytes = streamingTrack.toPlayerMediaItem(artworkData = null)
        assertNull(streamingWithoutBytes.mediaMetadata.artworkData)
        assertNull(streamingWithoutBytes.mediaMetadata.artworkUri)

        val downloadedWithoutBytes = downloadedTrack.toPlayerMediaItem(artworkData = null)
        assertNull(downloadedWithoutBytes.mediaMetadata.artworkData)
        assertNotNull(downloadedWithoutBytes.mediaMetadata.artworkUri)
        assertEquals(downloadedTrack.artworkUrl, downloadedWithoutBytes.mediaMetadata.artworkUri.toString())
    }

    @Test
    fun `setMediaItems warms artworkData for the starting track`() {
        val tempFile = java.io.File.createTempFile("senjya-art-", ".jpg")
        try {
            val bitmap =
                android.graphics.Bitmap.createBitmap(
                    2,
                    2,
                    android.graphics.Bitmap.Config.ARGB_8888,
                )
            tempFile.outputStream().use { out ->
                bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, out)
            }
            bitmap.recycle()
            val artUrl = tempFile.toURI().toString()
            val controller = FakeController()
            val music =
                FakeMusicRepository(
                    albums =
                        mapOf(
                            "album-1" to
                                album(
                                    "album-1",
                                    listOf(
                                        track("a").copy(artworkUrl = artUrl),
                                        track("b").copy(artworkUrl = artUrl),
                                    ),
                                ),
                        ),
                )
            val cb = callback(musicRepository = music, controller = controller)
            val item = MediaItem.Builder().setMediaId("album/album-1").build()

            val result =
                cb.onSetMediaItems(session, controllerInfo, mutableListOf(item), 0, 0L).get(5, TimeUnit.SECONDS)

            val firstMetadata = result.mediaItems[0].mediaMetadata
            assertNotNull(firstMetadata.artworkData)
            assertNull(firstMetadata.artworkUri)
            // Tracks sharing the same album artwork URL reuse the cached bytes.
            assertArrayEquals(firstMetadata.artworkData, result.mediaItems[1].mediaMetadata.artworkData)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `playback resumption mirrors the current queue`() {
        val controller = FakeController()
        val cb = callback(controller = controller)

        val empty = cb.onPlaybackResumption(session, controllerInfo).get(5, TimeUnit.SECONDS)
        assertTrue(empty.mediaItems.isEmpty())

        controller.mutableState.value =
            MusicPlaybackState(
                queue = MusicQueue(listOf(track("a"), track("b"))),
                currentIndex = 1,
                positionMs = 42_000L,
            )
        val resumed = cb.onPlaybackResumption(session, controllerInfo).get(5, TimeUnit.SECONDS)
        assertEquals(listOf("a", "b"), resumed.mediaItems.map { it.mediaId })
        assertEquals(1, resumed.startIndex)
        assertEquals(42_000L, resumed.startPositionMs)
    }

    @Test
    fun `setMediaItems expands an album into the shared queue`() {
        val controller = FakeController()
        val music = FakeMusicRepository(albums = mapOf("album-1" to album("album-1", listOf(track("a"), track("b")))))
        val cb = callback(musicRepository = music, controller = controller)
        val item = MediaItem.Builder().setMediaId("album/album-1").build()

        val result = cb.onSetMediaItems(session, controllerInfo, mutableListOf(item), 0, 0L).get(5, TimeUnit.SECONDS)

        assertEquals(listOf("a", "b"), controller.lastQueue?.items?.map { it.id })
        assertEquals(0, controller.lastStartIndex)
        assertEquals(listOf("a", "b"), result.mediaItems.map { it.mediaId })
        assertEquals(0, result.startIndex)
    }

    @Test
    fun `setMediaItems prefers a completed download for a track`() {
        val controller = FakeController()
        val music = FakeMusicRepository(tracks = mapOf("t-1" to track("t-1", title = "Streamed")))
        val downloads =
            FakeDownloadRepository(
                tracks = listOf(track("t-1", title = "Downloaded").copy(streamUrl = "file:///music/t-1.flac")),
            )
        val cb = callback(musicRepository = music, downloadRepository = downloads, controller = controller)
        val item = MediaItem.Builder().setMediaId("track/t-1").build()

        cb.onSetMediaItems(session, controllerInfo, mutableListOf(item), 0, 0L).get(5, TimeUnit.SECONDS)

        val queued = controller.lastQueue!!.items.single()
        assertEquals("Downloaded", queued.title)
        assertTrue(queued.streamUrl.startsWith("file:"))
    }

    @Test
    fun `setMediaItems clamps an out-of-range start index`() {
        val controller = FakeController()
        val music = FakeMusicRepository(albums = mapOf("album-1" to album("album-1", listOf(track("a"), track("b")))))
        val cb = callback(musicRepository = music, controller = controller)
        val item = MediaItem.Builder().setMediaId("album/album-1").build()

        val result = cb.onSetMediaItems(session, controllerInfo, mutableListOf(item), 99, 0L).get(5, TimeUnit.SECONDS)

        assertEquals(1, result.startIndex)
        assertEquals(1, controller.lastStartIndex)
    }

    @Test
    fun `setMediaItems with an unknown id queues nothing`() {
        val controller = FakeController()
        val cb = callback(controller = controller)
        val item = MediaItem.Builder().setMediaId("track/missing").build()

        val result = cb.onSetMediaItems(session, controllerInfo, mutableListOf(item), 0, 0L).get(5, TimeUnit.SECONDS)

        assertNull(controller.lastQueue)
        assertTrue(result.mediaItems.isEmpty())
    }

    @Test
    fun `setMediaItems resolves a bare track id from resumption items`() {
        val controller = FakeController()
        val music = FakeMusicRepository(tracks = mapOf("t-1" to track("t-1")))
        val cb = callback(musicRepository = music, controller = controller)
        val item = MediaItem.Builder().setMediaId("t-1").build()

        cb.onSetMediaItems(session, controllerInfo, mutableListOf(item), 0, 0L).get(5, TimeUnit.SECONDS)

        assertEquals(listOf("t-1"), controller.lastQueue?.items?.map { it.id })
    }

    @Test
    fun `addMediaItems appends through the controller and returns empty`() {
        val controller = FakeController()
        val music = FakeMusicRepository(tracks = mapOf("t-1" to track("t-1")))
        val cb = callback(musicRepository = music, controller = controller)
        val item = MediaItem.Builder().setMediaId("track/t-1").build()

        val returned = cb.onAddMediaItems(session, controllerInfo, mutableListOf(item)).get(5, TimeUnit.SECONDS)

        assertEquals(listOf("t-1"), controller.addedTracks.map { it.id })
        assertTrue(returned.isEmpty())
    }

    @Test
    fun `empty list omits play and shuffle action items`() {
        val result =
            callback(downloadRepository = FakeDownloadRepository(tracks = emptyList()))
                .onGetChildren(session, controllerInfo, AutoMediaIds.DOWNLOADS, 0, 0, null)
                .get(5, TimeUnit.SECONDS)

        assertEquals(LibraryResult.RESULT_SUCCESS, result.resultCode)
        assertTrue(result.value!!.isEmpty())
    }

    @Test
    fun `play and shuffle actions resolve tracks across screens`() {
        val controller = FakeController()
        val alb = album("album-1", listOf(track("a"), track("b"), track("c")))
        val music =
            FakeMusicRepository(
                albums = mapOf("album-1" to alb),
                pagedAlbums = listOf(alb),
                pagedTracks = listOf(track("s1"), track("s2")),
            )
        val cb = callback(musicRepository = music, controller = controller)

        val playAlbum =
            cb
                .onSetMediaItems(
                    session,
                    controllerInfo,
                    mutableListOf(MediaItem.Builder().setMediaId("play/album/album-1").build()),
                    0,
                    0L,
                ).get(5, TimeUnit.SECONDS)
        assertEquals(listOf("a", "b", "c"), playAlbum.mediaItems.map { it.mediaId })
        assertEquals(0, playAlbum.startIndex)

        val shuffleAlbum =
            cb
                .onSetMediaItems(
                    session,
                    controllerInfo,
                    mutableListOf(MediaItem.Builder().setMediaId("shuffle/album/album-1").build()),
                    2,
                    0L,
                ).get(5, TimeUnit.SECONDS)
        assertEquals(setOf("a", "b", "c"), shuffleAlbum.mediaItems.map { it.mediaId }.toSet())
        assertEquals(0, shuffleAlbum.startIndex)

        val playLibrary =
            cb
                .onSetMediaItems(
                    session,
                    controllerInfo,
                    mutableListOf(MediaItem.Builder().setMediaId("play/${AutoMediaIds.LIBRARY}").build()),
                    0,
                    0L,
                ).get(5, TimeUnit.SECONDS)
        assertEquals(listOf("s1", "s2"), playLibrary.mediaItems.map { it.mediaId })

        val playAlbums =
            cb
                .onSetMediaItems(
                    session,
                    controllerInfo,
                    mutableListOf(MediaItem.Builder().setMediaId("play/${AutoMediaIds.ALBUMS}").build()),
                    0,
                    0L,
                ).get(5, TimeUnit.SECONDS)
        assertEquals(listOf("a", "b", "c"), playAlbums.mediaItems.map { it.mediaId })

        val playItem = cb.onGetItem(session, controllerInfo, "play/${AutoMediaIds.SONGS}").get(5, TimeUnit.SECONDS)
        assertEquals(LibraryResult.RESULT_SUCCESS, playItem.resultCode)
        assertEquals("Play all", playItem.value!!.mediaMetadata.title)
        assertEquals(true, playItem.value!!.mediaMetadata.isPlayable)
        assertEquals(false, playItem.value!!.mediaMetadata.isBrowsable)
    }

    @Test
    fun `setMediaItems dispatches playQueue on mainDispatcher`() {
        val threadNames = mutableListOf<String>()
        val controller =
            object : FakeController() {
                override fun playQueue(
                    queue: MusicQueue,
                    startIndex: Int,
                    autoplay: Boolean,
                ) {
                    threadNames += Thread.currentThread().name
                    super.playQueue(queue, startIndex, autoplay)
                }
            }
        val music = FakeMusicRepository(tracks = mapOf("t-1" to track("t-1")))
        val executor = Executors.newSingleThreadExecutor { r -> Thread(r, "test-main") }
        try {
            val cb =
                callback(musicRepository = music, controller = controller)
                    .apply {
                        mainDispatcher = executor.asCoroutineDispatcher()
                    }
            val item = MediaItem.Builder().setMediaId("track/t-1").build()
            cb.onSetMediaItems(session, controllerInfo, mutableListOf(item), 0, 0L).get(5, TimeUnit.SECONDS)
            assertTrue(threadNames.single().startsWith("test-main"))
        } finally {
            executor.shutdownNow()
        }
    }

    private class FakeMusicRepository(
        var albums: Map<String, MusicAlbum> = emptyMap(),
        var tracks: Map<String, MusicTrack> = emptyMap(),
        var albumFailure: Boolean = false,
        var recentAlbums: List<MusicAlbum> = emptyList(),
        var mostPlayed: MusicMostPlayed = MusicMostPlayed(),
        var searchResult: MusicSearch = MusicSearch(),
        var pagedAlbums: List<MusicAlbum> = emptyList(),
        var pagedArtists: List<com.senjya.android.core.model.MusicArtist> = emptyList(),
        var pagedTracks: List<MusicTrack> = emptyList(),
        var pagedGenres: List<com.senjya.android.core.model.MusicGenre> = emptyList(),
    ) : MusicRepository {
        override suspend fun getAlbum(albumId: String): Result<MusicAlbum> =
            if (albumFailure) {
                Result.failure(IllegalStateException("boom"))
            } else {
                albums[albumId]?.let { Result.success(it) } ?: Result.failure(IllegalStateException("missing"))
            }

        override suspend fun getTrack(trackId: String): Result<MusicTrack> =
            tracks[trackId]?.let { Result.success(it) } ?: Result.failure(IllegalStateException("missing"))

        override suspend fun getRecentlyAddedAlbums(limit: Int): Result<List<MusicAlbum>> = Result.success(recentAlbums)

        override suspend fun getMostPlayed(limit: Int): Result<MusicMostPlayed> = Result.success(mostPlayed)

        override suspend fun searchMusic(
            query: String,
            limit: Int,
        ): Result<MusicSearch> = Result.success(searchResult)

        override suspend fun getLyrics(trackId: String): Result<ParsedLyrics?> = Result.success(null)

        override suspend fun getAlbums(
            limit: Int,
            offset: Int,
            artistId: String?,
            genre: String?,
        ): Result<com.senjya.android.core.model.MusicPaged<MusicAlbum>> =
            Result.success(
                com.senjya.android.core.model.MusicPaged(
                    items = pagedAlbums.drop(offset).take(limit),
                    totalCount = pagedAlbums.size,
                ),
            )

        override suspend fun getArtists(
            limit: Int,
            offset: Int,
        ): Result<com.senjya.android.core.model.MusicPaged<com.senjya.android.core.model.MusicArtist>> =
            Result.success(
                com.senjya.android.core.model.MusicPaged(
                    items = pagedArtists.drop(offset).take(limit),
                    totalCount = pagedArtists.size,
                ),
            )

        override suspend fun getTracks(
            limit: Int,
            offset: Int,
            artistId: String?,
            genre: String?,
        ): Result<com.senjya.android.core.model.MusicPaged<MusicTrack>> =
            Result.success(
                com.senjya.android.core.model.MusicPaged(
                    items = pagedTracks.drop(offset).take(limit),
                    totalCount = pagedTracks.size,
                ),
            )

        override suspend fun getGenres(
            limit: Int,
            offset: Int,
        ): Result<com.senjya.android.core.model.MusicPaged<com.senjya.android.core.model.MusicGenre>> =
            Result.success(
                com.senjya.android.core.model.MusicPaged(
                    items = pagedGenres.drop(offset).take(limit),
                    totalCount = pagedGenres.size,
                ),
            )
    }

    private class FakeHomeRepository(
        private val shelves: Result<HomeShelves>,
    ) : HomeRepository {
        override suspend fun getHomeShelves(limit: Int): Result<HomeShelves> = shelves
    }

    private class FakePlaylistRepository(
        private val playlists: List<MusicPlaylist> = emptyList(),
        private val details: Map<String, MusicPlaylistDetail> = emptyMap(),
    ) : PlaylistRepository {
        override suspend fun getPlaylists(): Result<List<MusicPlaylist>> = Result.success(playlists)

        override suspend fun getPlaylist(playlistId: String): Result<MusicPlaylistDetail> =
            details[playlistId]?.let { Result.success(it) } ?: Result.failure(IllegalStateException("missing"))
    }

    private class FakeDownloadRepository(
        private val tracks: List<MusicTrack> = emptyList(),
    ) : DownloadRepository {
        override suspend fun getCompletedMusicTracks(): List<MusicTrack> = tracks

        override fun observeAllDownloads(): Flow<List<DownloadedItem>> = emptyFlow()

        override fun observeDownload(itemId: String): Flow<DownloadedItem?> = emptyFlow()

        override fun observeByParentId(parentId: String): Flow<List<DownloadedItem>> = emptyFlow()

        override suspend fun getDownload(itemId: String): DownloadedItem? = null

        override suspend fun getCompletedDownload(itemId: String): DownloadedItem? = null

        override suspend fun enqueueVideoDownload(
            itemId: String,
            title: String,
            subtitle: String?,
            seriesTitle: String?,
            seasonNumber: Int?,
            episodeNumber: Int?,
            parentId: String?,
            artworkUrl: String?,
            libraryId: String?,
            libraryName: String?,
            isSmartDownload: Boolean,
        ): Result<Unit> = Result.success(Unit)

        override suspend fun enqueueMusicTrackDownload(
            track: MusicTrack,
            albumTitle: String?,
            artworkUrl: String?,
            libraryId: String?,
            libraryName: String?,
        ): Result<Unit> = Result.success(Unit)

        override suspend fun enqueueAlbumDownload(album: MediaDetail.Album): Result<Unit> = Result.success(Unit)

        override suspend fun enqueueBookDownload(
            book: MediaDetail.Book,
            format: String,
        ): Result<Unit> = Result.success(Unit)

        override suspend fun retryDownload(itemId: String) = Unit

        override suspend fun cancelOrDeleteDownload(itemId: String) = Unit

        override suspend fun clearAllDownloads() = Unit

        override suspend fun totalBytesUsed(): Long = 0L

        override suspend fun markDownloading(
            itemId: String,
            bytesDownloaded: Long,
            totalBytes: Long,
        ) = Unit

        override suspend fun markCompleted(
            itemId: String,
            localArtworkPath: String?,
            subtitles: List<DownloadedSubtitle>,
            totalBytes: Long,
        ) = Unit

        override suspend fun markFailed(
            itemId: String,
            errorMessage: String,
            bytesDownloaded: Long,
            totalBytes: Long,
        ) = Unit

        override suspend fun queueOfflineProgress(sync: PendingProgressSync) = Unit

        override suspend fun flushPendingProgress(): Result<Int> = Result.success(0)

        override fun authenticatedOkHttpClient(): OkHttpClient = OkHttpClient()
    }

    private open class FakeController : MusicPlayerController {
        val mutableState = MutableStateFlow(MusicPlaybackState())
        override val state: StateFlow<MusicPlaybackState> = mutableState

        var lastQueue: MusicQueue? = null
        var lastStartIndex: Int = -1
        var addedTracks: List<MusicTrack> = emptyList()

        override fun playQueue(
            queue: MusicQueue,
            startIndex: Int,
            autoplay: Boolean,
        ) {
            lastQueue = queue
            lastStartIndex = startIndex
            mutableState.value = mutableState.value.copy(queue = queue, currentIndex = startIndex)
        }

        override fun togglePlayPause() = Unit

        override fun next() = Unit

        override fun previous() = Unit

        override fun seekTo(positionMs: Long) = Unit

        override fun addNext(track: MusicTrack) = Unit

        override fun addToEnd(tracks: List<MusicTrack>) {
            addedTracks = tracks
        }

        override fun removeAt(index: Int) = Unit

        override fun move(
            from: Int,
            to: Int,
        ) = Unit

        override fun toggleShuffle() = Unit

        override fun cycleRepeatMode() = Unit

        override fun sessionPlayer(): androidx.media3.common.Player = throw UnsupportedOperationException()

        override fun release() = Unit
    }
}
