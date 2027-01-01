package com.senjya.android.core.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.ControllerInfo
import androidx.media3.session.SessionError
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.ListeningExecutorService
import com.google.common.util.concurrent.MoreExecutors
import com.senjya.android.core.api.DownloadRepository
import com.senjya.android.core.api.HomeRepository
import com.senjya.android.core.api.IoDispatcher
import com.senjya.android.core.api.MusicRepository
import com.senjya.android.core.api.PlaylistRepository
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MusicQueue
import com.senjya.android.core.model.MusicTrack
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Media ids for the Android Auto browse tree. Ids are opaque to the car;
 * the prefix before `/` identifies the node kind (see
 * `docs/android-auto-feasibility.md` for the full scheme).
 */
object AutoMediaIds {
    const val ROOT = "root"
    const val DOWNLOADS = "downloads"
    const val FAVORITES = "favorites"
    const val PLAYLISTS = "playlists"
    const val LIBRARY = "library"
    const val RECENT = "recent"
    const val ALBUMS = "albums"
    const val ARTISTS = "artists"
    const val SONGS = "songs"
    const val GENRES = "genres"
    const val TRACK_PREFIX = "track/"
    const val ALBUM_PREFIX = "album/"
    const val ARTIST_PREFIX = "artist/"
    const val GENRE_PREFIX = "genre/"
    const val PLAYLIST_PREFIX = "playlist/"
    const val PLAY_PREFIX = "play/"
    const val SHUFFLE_PREFIX = "shuffle/"
}

/**
 * Serves the browsable music library to Android Auto (and other media
 * browsers) over the shared [MusicPlayerController].
 *
 * The root is returned immediately with no I/O, as Android Auto requires:
 * service startup may happen before any Activity exists and while signed
 * out. Repository work happens in `onGetChildren`/`onGetItem`, and
 * failures surface as a [SessionError] the car can display instead of an
 * empty library. Artwork is embedded as bytes: the car process cannot
 * present the app's Bearer token (and is often off the home LAN), so
 * authenticated artwork URLs would silently fail there.
 */
@Singleton
@OptIn(UnstableApi::class)
class SenjyaLibrarySessionCallback
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val musicPlayer: MusicPlayerController,
        private val musicRepository: MusicRepository,
        private val homeRepository: HomeRepository,
        private val playlistRepository: PlaylistRepository,
        private val downloadRepository: DownloadRepository,
        private val artworkCache: AutoArtworkCache,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : MediaLibrarySession.Callback {
        internal var mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate
        private val executor: ListeningExecutorService =
            MoreExecutors.listeningDecorator(Executors.newCachedThreadPool())
        private val searchResults = LinkedHashMap<String, ImmutableList<MediaItem>>()
        private val actionIconCache = ConcurrentHashMap<Int, ByteArray>()

        /**
         * The playback service is exported for Android Auto and system media
         * controls. Reject controllers that are neither trusted by the system
         * nor the app itself so other apps on the device cannot browse the
         * library or change playback.
         */
        override fun onConnect(
            session: MediaSession,
            controller: ControllerInfo,
        ): MediaSession.ConnectionResult {
            val trusted = controller.isTrusted || controller.packageName == context.packageName
            return if (trusted) {
                super.onConnect(session, controller)
            } else {
                MediaSession.ConnectionResult.reject()
            }
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            controller: ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> = Futures.immediateFuture(LibraryResult.ofItem(rootItem(), params))

        override fun onGetChildren(
            session: MediaLibrarySession,
            controller: ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = supply { childrenResult(parentId, params) }

        override fun onGetItem(
            session: MediaLibrarySession,
            controller: ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> = supply { itemResult(mediaId) }

        override fun onSearch(
            session: MediaLibrarySession,
            controller: ControllerInfo,
            query: String,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> =
            supply {
                val items = searchItems(query)
                synchronized(searchResults) {
                    val key = searchKey(controller, query)
                    searchResults.remove(key)
                    searchResults[key] = ImmutableList.copyOf(items)
                    while (searchResults.size > MAX_SEARCH_RESULTS) {
                        val oldest = searchResults.keys.firstOrNull() ?: break
                        searchResults.remove(oldest)
                    }
                }
                LibraryResult.ofVoid(params)
            }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            controller: ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val results =
                synchronized(searchResults) {
                    searchResults[searchKey(controller, query)] ?: emptyList()
                }
            return Futures.immediateFuture(LibraryResult.ofItemList(results, params))
        }

        private fun searchKey(
            controller: ControllerInfo,
            query: String,
        ): String = "${controller.uid}:$query"

        @Deprecated("Use the Media3 three-argument onPlaybackResumption overload")
        override fun onPlaybackResumption(
            session: MediaSession,
            controller: ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = Futures.immediateFuture(resumptionItems())

        override fun onPlaybackResumption(
            session: MediaSession,
            controller: ControllerInfo,
            isForPlaybackResumption: Boolean,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = Futures.immediateFuture(resumptionItems())

        override fun onSetMediaItems(
            session: MediaSession,
            controller: ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = supply { setMediaItems(mediaItems, startIndex, startPositionMs) }

        override fun onAddMediaItems(
            session: MediaSession,
            controller: ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> = supply { addMediaItems(mediaItems) }

        /**
         * Resolves the requested items to playable tracks (expanding
         * album/playlist/node ids, preferring completed downloads),
         * queues them through the shared player controller so the queue
         * mirror stays consistent, and returns the same items for the
         * session to set on the player.
         */
        internal suspend fun setMediaItems(
            items: List<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): MediaSession.MediaItemsWithStartPosition {
            val isShuffleAction =
                items.size == 1 && items[0].mediaId.startsWith(AutoMediaIds.SHUFFLE_PREFIX)
            val resolved = resolvePlaybackTracks(items)
            if (resolved.isEmpty()) {
                return MediaSession.MediaItemsWithStartPosition(emptyList(), 0, 0L)
            }
            val tracks = if (isShuffleAction) resolved.shuffled() else resolved
            val clampedIndex =
                if (isShuffleAction) 0 else startIndex.coerceIn(0, tracks.lastIndex)
            // Warm the starting track's cover art before handing items to the
            // session so Android Auto's dashboard receives embedded JPEG bytes
            // immediately instead of an unauthenticated artwork URI.
            artworkCache.getOrFetch(tracks[clampedIndex].artworkUrl)
            withContext(mainDispatcher) {
                musicPlayer.playQueue(MusicQueue(tracks), clampedIndex)
            }
            return MediaSession.MediaItemsWithStartPosition(
                tracks.map { it.toPlayerMediaItem(artworkCache.getCached(it.artworkUrl)) },
                clampedIndex,
                startPositionMs.coerceAtLeast(0L),
            )
        }

        /**
         * Resolves and appends via the shared player controller, then
         * returns an empty list: returning the items would make the
         * session framework add them a second time.
         */
        internal suspend fun addMediaItems(items: List<MediaItem>): MutableList<MediaItem> {
            val tracks = resolvePlaybackTracks(items)
            if (tracks.isNotEmpty()) {
                withContext(mainDispatcher) {
                    musicPlayer.addToEnd(tracks)
                }
            }
            return mutableListOf()
        }

        internal suspend fun resolvePlaybackTracks(items: List<MediaItem>): List<MusicTrack> {
            val downloads = downloadRepository.getCompletedMusicTracks().associateBy { it.id }
            val resolved = mutableListOf<MusicTrack>()
            for (item in items) {
                resolved += resolveItemTracks(item.mediaId, downloads)
            }
            return resolved.distinctBy { it.id }
        }

        private suspend fun resolveItemTracks(
            mediaId: String,
            downloads: Map<String, MusicTrack>,
        ): List<MusicTrack> {
            val targetId =
                when {
                    mediaId.startsWith(AutoMediaIds.PLAY_PREFIX) ->
                        mediaId.removePrefix(AutoMediaIds.PLAY_PREFIX)
                    mediaId.startsWith(AutoMediaIds.SHUFFLE_PREFIX) ->
                        mediaId.removePrefix(AutoMediaIds.SHUFFLE_PREFIX)
                    else -> mediaId
                }
            return when {
                targetId.startsWith(AutoMediaIds.TRACK_PREFIX) ->
                    listOfNotNull(resolveTrackById(targetId.removePrefix(AutoMediaIds.TRACK_PREFIX), downloads))

                targetId.startsWith(AutoMediaIds.ALBUM_PREFIX) ->
                    albumTracks(targetId.removePrefix(AutoMediaIds.ALBUM_PREFIX), downloads)

                targetId.startsWith(AutoMediaIds.PLAYLIST_PREFIX) ->
                    playlistTracks(targetId.removePrefix(AutoMediaIds.PLAYLIST_PREFIX), downloads)

                targetId.startsWith(AutoMediaIds.ARTIST_PREFIX) ->
                    artistTracks(targetId.removePrefix(AutoMediaIds.ARTIST_PREFIX), downloads)

                targetId.startsWith(AutoMediaIds.GENRE_PREFIX) ->
                    genreTracks(targetId.removePrefix(AutoMediaIds.GENRE_PREFIX), downloads)

                targetId == AutoMediaIds.DOWNLOADS -> downloads.values.toList()
                targetId == AutoMediaIds.FAVORITES -> favoriteTracks(downloads)
                targetId == AutoMediaIds.PLAYLISTS -> allPlaylistTracks(downloads)
                targetId == AutoMediaIds.RECENT -> recentTracks(downloads)
                targetId == AutoMediaIds.SONGS ||
                    targetId == AutoMediaIds.LIBRARY ||
                    targetId == AutoMediaIds.ARTISTS ||
                    targetId == AutoMediaIds.GENRES -> songTracks(downloads)
                targetId == AutoMediaIds.ALBUMS -> allAlbumTracks(downloads)
                targetId == AutoMediaIds.ROOT -> emptyList()
                // Bare track ids (items previously set by playback resumption
                // use the raw track id as media id) resolve as tracks.
                else -> listOfNotNull(resolveTrackById(targetId, downloads))
            }
        }

        private suspend fun resolveTrackById(
            trackId: String,
            downloads: Map<String, MusicTrack>,
        ): MusicTrack? = downloads[trackId] ?: musicRepository.getTrack(trackId).getOrNull()

        private fun upgradeWithDownloads(
            tracks: List<MusicTrack>,
            downloads: Map<String, MusicTrack>,
        ): List<MusicTrack> = tracks.map { downloads[it.id] ?: it }

        private suspend fun albumTracks(
            albumId: String,
            downloads: Map<String, MusicTrack>,
        ): List<MusicTrack> {
            val album = musicRepository.getAlbum(albumId).getOrNull() ?: return emptyList()
            return upgradeWithDownloads(album.tracks, downloads)
        }

        private suspend fun playlistTracks(
            playlistId: String,
            downloads: Map<String, MusicTrack>,
        ): List<MusicTrack> {
            val playlist = playlistRepository.getPlaylist(playlistId).getOrNull() ?: return emptyList()
            return upgradeWithDownloads(playlist.tracks, downloads)
        }

        private suspend fun allPlaylistTracks(downloads: Map<String, MusicTrack>): List<MusicTrack> {
            val playlists = playlistRepository.getPlaylists().getOrNull().orEmpty()
            val resolved = mutableListOf<MusicTrack>()
            for (playlist in playlists) {
                resolved += playlistTracks(playlist.id, downloads)
                if (resolved.size >= MAX_LEVEL_ITEMS) break
            }
            return resolved.take(MAX_LEVEL_ITEMS)
        }

        private suspend fun favoriteTracks(downloads: Map<String, MusicTrack>): List<MusicTrack> {
            val shelves = homeRepository.getHomeShelves().getOrNull() ?: return emptyList()
            val resolved = mutableListOf<MusicTrack>()
            for (item in shelves.favorites) {
                when (item.type) {
                    MediaItemType.TRACK -> resolveTrackById(item.id, downloads)?.let { resolved += it }
                    MediaItemType.ALBUM -> resolved += albumTracks(item.id, downloads)
                    else -> Unit
                }
            }
            return resolved
        }

        private suspend fun recentTracks(downloads: Map<String, MusicTrack>): List<MusicTrack> {
            val mostPlayed = musicRepository.getMostPlayed(MAX_LEVEL_ITEMS).getOrNull()
            val recentAlbums = musicRepository.getRecentlyAddedAlbums(MAX_LEVEL_ITEMS).getOrNull().orEmpty()
            val resolved = mutableListOf<MusicTrack>()
            mostPlayed?.tracks?.let { resolved += upgradeWithDownloads(it, downloads) }
            if (resolved.size < MAX_LEVEL_ITEMS) {
                for (album in recentAlbums) {
                    resolved += albumTracks(album.id, downloads)
                    if (resolved.size >= MAX_LEVEL_ITEMS) break
                }
            }
            return resolved.take(MAX_LEVEL_ITEMS)
        }

        private suspend fun allAlbumTracks(downloads: Map<String, MusicTrack>): List<MusicTrack> {
            val albums =
                musicRepository
                    .getAlbums(limit = MAX_LEVEL_ITEMS)
                    .getOrNull()
                    ?.items
                    .orEmpty()
            val resolved = mutableListOf<MusicTrack>()
            for (album in albums) {
                resolved += albumTracks(album.id, downloads)
                if (resolved.size >= MAX_LEVEL_ITEMS) break
            }
            return resolved.take(MAX_LEVEL_ITEMS)
        }

        private suspend fun songTracks(downloads: Map<String, MusicTrack>): List<MusicTrack> {
            val tracks =
                musicRepository
                    .getTracks(limit = MAX_LEVEL_ITEMS)
                    .getOrNull()
                    ?.items
                    .orEmpty()
            return upgradeWithDownloads(tracks, downloads)
        }

        private suspend fun artistTracks(
            artistId: String,
            downloads: Map<String, MusicTrack>,
        ): List<MusicTrack> {
            val tracks =
                musicRepository
                    .getTracks(limit = MAX_LEVEL_ITEMS, artistId = artistId)
                    .getOrNull()
                    ?.items
                    .orEmpty()
            return upgradeWithDownloads(tracks, downloads)
        }

        private suspend fun genreTracks(
            genre: String,
            downloads: Map<String, MusicTrack>,
        ): List<MusicTrack> {
            val tracks =
                musicRepository
                    .getTracks(limit = MAX_LEVEL_ITEMS, genre = genre)
                    .getOrNull()
                    ?.items
                    .orEmpty()
            return upgradeWithDownloads(tracks, downloads)
        }

        internal fun resumptionItems(): MediaSession.MediaItemsWithStartPosition {
            val state = musicPlayer.state.value
            if (state.queue.isEmpty) {
                return MediaSession.MediaItemsWithStartPosition(emptyList(), 0, 0L)
            }
            return MediaSession.MediaItemsWithStartPosition(
                state.queue.items.map { it.toPlayerMediaItem(artworkCache.getCached(it.artworkUrl)) },
                state.currentIndex.coerceIn(0, state.queue.items.lastIndex),
                state.positionMs.coerceAtLeast(0L),
            )
        }

        // region Browse tree

        private suspend fun childrenResult(
            parentId: String,
            params: LibraryParams?,
        ): LibraryResult<ImmutableList<MediaItem>> {
            val items =
                try {
                    when {
                        parentId == AutoMediaIds.ROOT -> rootChildren()
                        parentId == AutoMediaIds.DOWNLOADS -> downloadsChildren()
                        parentId == AutoMediaIds.FAVORITES -> favoritesChildren()
                        parentId == AutoMediaIds.PLAYLISTS -> playlistsChildren()
                        parentId == AutoMediaIds.LIBRARY -> libraryChildren()
                        parentId == AutoMediaIds.RECENT -> recentChildren()
                        parentId == AutoMediaIds.ALBUMS -> albumsChildren()
                        parentId == AutoMediaIds.ARTISTS -> artistsChildren()
                        parentId == AutoMediaIds.SONGS -> songsChildren()
                        parentId == AutoMediaIds.GENRES -> genresChildren()
                        parentId.startsWith(AutoMediaIds.PLAYLIST_PREFIX) ->
                            playlistChildren(parentId.removePrefix(AutoMediaIds.PLAYLIST_PREFIX))

                        parentId.startsWith(AutoMediaIds.ALBUM_PREFIX) ->
                            albumChildren(parentId.removePrefix(AutoMediaIds.ALBUM_PREFIX))

                        parentId.startsWith(AutoMediaIds.ARTIST_PREFIX) ->
                            artistChildren(parentId.removePrefix(AutoMediaIds.ARTIST_PREFIX))

                        parentId.startsWith(AutoMediaIds.GENRE_PREFIX) ->
                            genreChildren(parentId.removePrefix(AutoMediaIds.GENRE_PREFIX))

                        else -> return LibraryResult.ofError(SessionError.ERROR_BAD_VALUE, params)
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    return unavailableError(params)
                }
            val resultItems =
                if (parentId == AutoMediaIds.ROOT) {
                    items
                } else {
                    withPlaybackActions(parentId, items)
                }
            return LibraryResult.ofItemList(resultItems, params)
        }

        private suspend fun itemResult(mediaId: String): LibraryResult<MediaItem> {
            return try {
                when {
                    mediaId == AutoMediaIds.ROOT -> LibraryResult.ofItem(rootItem(), null)
                    mediaId == AutoMediaIds.DOWNLOADS ->
                        LibraryResult.ofItem(
                            browsableItem(mediaId, context.getString(R.string.auto_tab_downloads)),
                            null,
                        )

                    mediaId == AutoMediaIds.FAVORITES ->
                        LibraryResult.ofItem(
                            browsableItem(mediaId, context.getString(R.string.auto_tab_favorites)),
                            null,
                        )

                    mediaId == AutoMediaIds.PLAYLISTS ->
                        LibraryResult.ofItem(
                            browsableItem(
                                mediaId,
                                context.getString(R.string.auto_tab_playlists),
                                MediaMetadata.MEDIA_TYPE_PLAYLIST,
                            ),
                            null,
                        )

                    mediaId == AutoMediaIds.LIBRARY ->
                        LibraryResult.ofItem(
                            browsableItem(mediaId, context.getString(R.string.auto_tab_library)),
                            null,
                        )

                    mediaId == AutoMediaIds.RECENT ->
                        LibraryResult.ofItem(
                            browsableItem(mediaId, context.getString(R.string.auto_tab_recent)),
                            null,
                        )

                    mediaId == AutoMediaIds.ALBUMS ->
                        LibraryResult.ofItem(
                            browsableItem(
                                mediaId,
                                context.getString(R.string.auto_tab_albums),
                                MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS,
                            ),
                            null,
                        )

                    mediaId == AutoMediaIds.ARTISTS ->
                        LibraryResult.ofItem(
                            browsableItem(
                                mediaId,
                                context.getString(R.string.auto_tab_artists),
                                MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS,
                            ),
                            null,
                        )

                    mediaId == AutoMediaIds.SONGS ->
                        LibraryResult.ofItem(
                            browsableItem(
                                mediaId,
                                context.getString(R.string.auto_tab_songs),
                                MediaMetadata.MEDIA_TYPE_MUSIC,
                            ),
                            null,
                        )

                    mediaId == AutoMediaIds.GENRES ->
                        LibraryResult.ofItem(
                            browsableItem(
                                mediaId,
                                context.getString(R.string.auto_tab_genres),
                                MediaMetadata.MEDIA_TYPE_FOLDER_GENRES,
                            ),
                            null,
                        )

                    mediaId.startsWith(AutoMediaIds.ARTIST_PREFIX) -> {
                        val artistId = mediaId.removePrefix(AutoMediaIds.ARTIST_PREFIX)
                        val artist =
                            musicRepository
                                .getArtists(limit = MAX_LEVEL_ITEMS)
                                .getOrNull()
                                ?.items
                                ?.firstOrNull { it.id == artistId }
                                ?: return unavailableError(null)
                        LibraryResult.ofItem(artistItem(artist.id, artist.name, artist.artworkUrl), null)
                    }

                    mediaId.startsWith(AutoMediaIds.GENRE_PREFIX) -> {
                        val genreName = mediaId.removePrefix(AutoMediaIds.GENRE_PREFIX)
                        LibraryResult.ofItem(genreItem(genreName), null)
                    }

                    mediaId.startsWith(AutoMediaIds.TRACK_PREFIX) -> {
                        val trackId = mediaId.removePrefix(AutoMediaIds.TRACK_PREFIX)
                        val track =
                            resolveTrack(trackId)
                                ?: return LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
                        LibraryResult.ofItem(trackItem(track), null)
                    }

                    mediaId.startsWith(AutoMediaIds.ALBUM_PREFIX) -> {
                        val albumId = mediaId.removePrefix(AutoMediaIds.ALBUM_PREFIX)
                        val album =
                            musicRepository.getAlbum(albumId).getOrNull()
                                ?: return unavailableError(null)
                        LibraryResult.ofItem(albumItem(album.id, album.title, album.artistName, album.artworkUrl), null)
                    }

                    mediaId.startsWith(AutoMediaIds.PLAY_PREFIX) ->
                        LibraryResult.ofItem(
                            actionItem(mediaId, R.string.auto_action_play_all, R.drawable.ic_auto_play),
                            null,
                        )

                    mediaId.startsWith(AutoMediaIds.SHUFFLE_PREFIX) ->
                        LibraryResult.ofItem(
                            actionItem(mediaId, R.string.auto_action_shuffle_all, R.drawable.ic_auto_shuffle),
                            null,
                        )

                    mediaId.startsWith(AutoMediaIds.PLAYLIST_PREFIX) -> {
                        val playlistId = mediaId.removePrefix(AutoMediaIds.PLAYLIST_PREFIX)
                        val playlist =
                            playlistRepository.getPlaylist(playlistId).getOrNull()
                                ?: return unavailableError(null)
                        LibraryResult.ofItem(playlistItem(playlist.id, playlist.name), null)
                    }

                    else -> LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                unavailableError(null)
            }
        }

        internal suspend fun downloadsChildren(): List<MediaItem> {
            val tracks = downloadRepository.getCompletedMusicTracks().take(MAX_LEVEL_ITEMS)
            return trackItems(tracks)
        }

        internal suspend fun favoritesChildren(): List<MediaItem> {
            val shelves =
                homeRepository.getHomeShelves().getOrNull()
                    ?: throw IllegalStateException("Home shelves unavailable")
            val music =
                shelves.favorites
                    .filter { it.type == MediaItemType.ALBUM || it.type == MediaItemType.TRACK }
                    .take(MAX_LEVEL_ITEMS)
            return coroutineScope {
                music
                    .map { item ->
                        async(ioDispatcher) {
                            if (item.type == MediaItemType.ALBUM) {
                                albumItem(item.id, item.title, item.subtitle, item.imageUrl)
                            } else {
                                trackItem(
                                    id = item.id,
                                    title = item.title,
                                    artistName = item.subtitle,
                                    albumTitle = null,
                                    artworkUrl = item.imageUrl,
                                )
                            }
                        }
                    }.awaitAll()
            }
        }

        internal suspend fun playlistsChildren(): List<MediaItem> {
            val playlists =
                playlistRepository.getPlaylists().getOrNull()
                    ?: throw IllegalStateException("Playlists unavailable")
            return playlists.take(MAX_LEVEL_ITEMS).map { playlistItem(it.id, it.name) }
        }

        internal suspend fun playlistChildren(playlistId: String): List<MediaItem> {
            val playlist =
                playlistRepository.getPlaylist(playlistId).getOrNull()
                    ?: throw IllegalStateException("Playlist unavailable")
            return trackItems(playlist.tracks.take(MAX_LEVEL_ITEMS))
        }

        internal suspend fun recentChildren(): List<MediaItem> =
            coroutineScope {
                val mostPlayedDeferred = async(ioDispatcher) { musicRepository.getMostPlayed(RECENT_LIMIT) }
                val recentAlbumsDeferred =
                    async(ioDispatcher) { musicRepository.getRecentlyAddedAlbums(RECENT_LIMIT) }
                val mostPlayed =
                    mostPlayedDeferred.await().getOrNull()
                        ?: throw IllegalStateException("Most played unavailable")
                val recentAlbums =
                    recentAlbumsDeferred.await().getOrNull()
                        ?: throw IllegalStateException("Recent albums unavailable")

                val trackPart = async(ioDispatcher) { trackItems(mostPlayed.tracks.take(RECENT_LIMIT)) }
                val albumPart =
                    recentAlbums.take(RECENT_LIMIT).map { album ->
                        async(ioDispatcher) {
                            albumItem(album.id, album.title, album.artistName, album.artworkUrl)
                        }
                    }
                trackPart.await() + albumPart.awaitAll()
            }

        internal suspend fun albumsChildren(): List<MediaItem> {
            val albums =
                musicRepository.getAlbums(limit = MAX_LEVEL_ITEMS).getOrNull()?.items
                    ?: throw IllegalStateException("Albums unavailable")
            return coroutineScope {
                albums
                    .take(MAX_LEVEL_ITEMS)
                    .map { album ->
                        async(ioDispatcher) {
                            albumItem(album.id, album.title, album.artistName, album.artworkUrl)
                        }
                    }.awaitAll()
            }
        }

        internal suspend fun artistsChildren(): List<MediaItem> {
            val artists =
                musicRepository.getArtists(limit = MAX_LEVEL_ITEMS).getOrNull()?.items
                    ?: throw IllegalStateException("Artists unavailable")
            return coroutineScope {
                artists
                    .take(MAX_LEVEL_ITEMS)
                    .map { artist ->
                        async(ioDispatcher) {
                            artistItem(artist.id, artist.name, artist.artworkUrl)
                        }
                    }.awaitAll()
            }
        }

        internal suspend fun artistChildren(artistId: String): List<MediaItem> {
            val albums =
                musicRepository.getAlbums(limit = MAX_LEVEL_ITEMS, artistId = artistId).getOrNull()?.items
                    ?: throw IllegalStateException("Artist albums unavailable")
            return coroutineScope {
                albums
                    .take(MAX_LEVEL_ITEMS)
                    .map { album ->
                        async(ioDispatcher) {
                            albumItem(album.id, album.title, album.artistName, album.artworkUrl)
                        }
                    }.awaitAll()
            }
        }

        internal suspend fun songsChildren(): List<MediaItem> {
            val tracks =
                musicRepository.getTracks(limit = MAX_LEVEL_ITEMS).getOrNull()?.items
                    ?: throw IllegalStateException("Songs unavailable")
            return trackItems(tracks.take(MAX_LEVEL_ITEMS))
        }

        internal suspend fun genresChildren(): List<MediaItem> {
            val genres =
                musicRepository.getGenres(limit = MAX_LEVEL_ITEMS).getOrNull()?.items
                    ?: throw IllegalStateException("Genres unavailable")
            return genres.take(MAX_LEVEL_ITEMS).map { genreItem(it.name) }
        }

        internal suspend fun genreChildren(genre: String): List<MediaItem> {
            val albums =
                musicRepository.getAlbums(limit = MAX_LEVEL_ITEMS, genre = genre).getOrNull()?.items
                    ?: throw IllegalStateException("Genre albums unavailable")
            return coroutineScope {
                albums
                    .take(MAX_LEVEL_ITEMS)
                    .map { album ->
                        async(ioDispatcher) {
                            albumItem(album.id, album.title, album.artistName, album.artworkUrl)
                        }
                    }.awaitAll()
            }
        }

        internal suspend fun albumChildren(albumId: String): List<MediaItem> {
            val album =
                musicRepository.getAlbum(albumId).getOrNull()
                    ?: throw IllegalStateException("Album unavailable")
            val artwork = artworkCache.getOrFetch(album.artworkUrl)
            return album.tracks.take(MAX_LEVEL_ITEMS).map { track ->
                trackItem(track, artworkOverride = artwork)
            }
        }

        internal suspend fun searchItems(query: String): List<MediaItem> {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return emptyList()
            val results =
                musicRepository.searchMusic(trimmed, SEARCH_LIMIT).getOrNull()
                    ?: throw IllegalStateException("Search unavailable")
            return coroutineScope {
                val tracksPart = async(ioDispatcher) { trackItems(results.tracks) }
                val albumsPart =
                    results.albums.map { album ->
                        async(ioDispatcher) {
                            albumItem(album.id, album.title, album.artistName, album.artworkUrl)
                        }
                    }
                tracksPart.await() + albumsPart.awaitAll()
            }
        }

        /**
         * Resolves a track for display/playback, preferring a completed
         * download (offline-first) over the streamed server track.
         */
        internal suspend fun resolveTrack(trackId: String): MusicTrack? {
            downloadRepository.getCompletedMusicTracks().firstOrNull { it.id == trackId }?.let { return it }
            return musicRepository.getTrack(trackId).getOrNull()
        }

        // endregion

        // region Item builders

        internal fun rootItem(): MediaItem = browsableItem(AutoMediaIds.ROOT, context.getString(R.string.auto_root_title))

        internal fun rootChildren(): List<MediaItem> =
            listOf(
                browsableItem(
                    AutoMediaIds.DOWNLOADS,
                    context.getString(R.string.auto_tab_downloads),
                ),
                browsableItem(
                    AutoMediaIds.FAVORITES,
                    context.getString(R.string.auto_tab_favorites),
                ),
                browsableItem(
                    AutoMediaIds.PLAYLISTS,
                    context.getString(R.string.auto_tab_playlists),
                    MediaMetadata.MEDIA_TYPE_PLAYLIST,
                ),
                browsableItem(
                    AutoMediaIds.LIBRARY,
                    context.getString(R.string.auto_tab_library),
                ),
            )

        internal fun libraryChildren(): List<MediaItem> =
            listOf(
                browsableItem(
                    AutoMediaIds.RECENT,
                    context.getString(R.string.auto_tab_recent),
                ),
                browsableItem(
                    AutoMediaIds.ALBUMS,
                    context.getString(R.string.auto_tab_albums),
                    MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS,
                ),
                browsableItem(
                    AutoMediaIds.ARTISTS,
                    context.getString(R.string.auto_tab_artists),
                    MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS,
                ),
                browsableItem(
                    AutoMediaIds.SONGS,
                    context.getString(R.string.auto_tab_songs),
                    MediaMetadata.MEDIA_TYPE_MUSIC,
                ),
                browsableItem(
                    AutoMediaIds.GENRES,
                    context.getString(R.string.auto_tab_genres),
                    MediaMetadata.MEDIA_TYPE_FOLDER_GENRES,
                ),
            )

        internal fun withPlaybackActions(
            parentId: String,
            items: List<MediaItem>,
        ): List<MediaItem> =
            if (items.isEmpty()) {
                emptyList()
            } else {
                listOf(
                    actionItem(
                        AutoMediaIds.PLAY_PREFIX + parentId,
                        R.string.auto_action_play_all,
                        R.drawable.ic_auto_play,
                    ),
                    actionItem(
                        AutoMediaIds.SHUFFLE_PREFIX + parentId,
                        R.string.auto_action_shuffle_all,
                        R.drawable.ic_auto_shuffle,
                    ),
                ) + items
            }

        internal fun actionItem(
            mediaId: String,
            @StringRes titleRes: Int,
            @DrawableRes iconRes: Int,
        ): MediaItem {
            val icon = actionIconBytes(iconRes)
            return MediaItem
                .Builder()
                .setMediaId(mediaId)
                .setMediaMetadata(
                    MediaMetadata
                        .Builder()
                        .setTitle(context.getString(titleRes))
                        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                        .setIsBrowsable(false)
                        .setIsPlayable(true)
                        .apply { icon?.let { setArtworkData(it, MediaMetadata.PICTURE_TYPE_OTHER) } }
                        .build(),
                ).build()
        }

        private fun actionIconBytes(
            @DrawableRes iconRes: Int,
        ): ByteArray? =
            actionIconCache[iconRes] ?: runCatching {
                val drawable = ContextCompat.getDrawable(context, iconRes) ?: return null
                val bitmap = createBitmap(ACTION_ICON_SIZE_PX, ACTION_ICON_SIZE_PX)
                val canvas = Canvas(bitmap)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                val out = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                bitmap.recycle()
                out.toByteArray().also { actionIconCache[iconRes] = it }
            }.getOrNull()

        internal fun browsableItem(
            mediaId: String,
            title: String,
            mediaType: Int = MediaMetadata.MEDIA_TYPE_MUSIC,
            playable: Boolean = false,
        ): MediaItem =
            MediaItem
                .Builder()
                .setMediaId(mediaId)
                .setMediaMetadata(
                    MediaMetadata
                        .Builder()
                        .setTitle(title)
                        .setMediaType(mediaType)
                        .setIsBrowsable(true)
                        .setIsPlayable(playable)
                        .build(),
                ).build()

        internal fun playlistItem(
            playlistId: String,
            name: String,
        ): MediaItem =
            browsableItem(
                AutoMediaIds.PLAYLIST_PREFIX + playlistId,
                name,
                MediaMetadata.MEDIA_TYPE_PLAYLIST,
                playable = true,
            )

        internal suspend fun albumItem(
            albumId: String,
            title: String,
            artistName: String?,
            artworkUrl: String?,
        ): MediaItem {
            val artwork = artworkCache.getOrFetch(artworkUrl)
            return MediaItem
                .Builder()
                .setMediaId(AutoMediaIds.ALBUM_PREFIX + albumId)
                .setMediaMetadata(
                    MediaMetadata
                        .Builder()
                        .setTitle(title)
                        .setArtist(artistName)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                        .setIsBrowsable(true)
                        .setIsPlayable(true)
                        .apply { artwork?.let { setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER) } }
                        .build(),
                ).build()
        }

        internal suspend fun artistItem(
            artistId: String,
            name: String,
            artworkUrl: String?,
        ): MediaItem {
            val artwork = artworkCache.getOrFetch(artworkUrl)
            return MediaItem
                .Builder()
                .setMediaId(AutoMediaIds.ARTIST_PREFIX + artistId)
                .setMediaMetadata(
                    MediaMetadata
                        .Builder()
                        .setTitle(name)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_ARTIST)
                        .setIsBrowsable(true)
                        .setIsPlayable(true)
                        .apply { artwork?.let { setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER) } }
                        .build(),
                ).build()
        }

        internal fun genreItem(name: String): MediaItem =
            browsableItem(
                AutoMediaIds.GENRE_PREFIX + name,
                name,
                MediaMetadata.MEDIA_TYPE_GENRE,
                playable = true,
            )

        internal suspend fun trackItems(tracks: List<MusicTrack>): List<MediaItem> =
            coroutineScope {
                tracks
                    .map { track -> async(ioDispatcher) { trackItem(track) } }
                    .awaitAll()
            }

        internal suspend fun trackItem(
            track: MusicTrack,
            artworkOverride: ByteArray? = null,
        ): MediaItem =
            trackItem(
                id = track.id,
                title = track.title,
                artistName = track.artistName,
                albumTitle = track.albumTitle,
                artworkUrl = track.artworkUrl,
                artworkOverride = artworkOverride,
            )

        internal suspend fun trackItem(
            id: String,
            title: String,
            artistName: String?,
            albumTitle: String?,
            artworkUrl: String?,
            artworkOverride: ByteArray? = null,
        ): MediaItem {
            val artwork = artworkOverride ?: artworkCache.getOrFetch(artworkUrl)
            return MediaItem
                .Builder()
                .setMediaId(AutoMediaIds.TRACK_PREFIX + id)
                .setMediaMetadata(
                    MediaMetadata
                        .Builder()
                        .setTitle(title)
                        .setArtist(artistName)
                        .setAlbumTitle(albumTitle)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                        .setIsBrowsable(false)
                        .setIsPlayable(true)
                        .apply { artwork?.let { setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER) } }
                        .build(),
                ).build()
        }

        // endregion

        @Suppress("UNCHECKED_CAST")
        private fun <V> unavailableError(params: LibraryParams?): LibraryResult<V> {
            val sessionError =
                SessionError(
                    SessionError.ERROR_IO,
                    context.getString(R.string.auto_error_unavailable),
                )
            return if (params == null) {
                LibraryResult.ofError<V>(sessionError) as LibraryResult<V>
            } else {
                LibraryResult.ofError<V>(sessionError, params) as LibraryResult<V>
            }
        }

        private fun <T> supply(block: suspend () -> T): ListenableFuture<T> = executor.submit(Callable { runBlocking { block() } })

        private companion object {
            /** Per-level item cap; Android Auto does not paginate browse levels. */
            const val MAX_LEVEL_ITEMS = 50
            const val RECENT_LIMIT = 20
            const val SEARCH_LIMIT = 20
            const val MAX_SEARCH_RESULTS = 16
            const val ACTION_ICON_SIZE_PX = 96
        }
    }
