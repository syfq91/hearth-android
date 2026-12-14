package com.hearth.android.core.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession.ControllerInfo
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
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
    const val RECENT = "recent"
    const val TRACK_PREFIX = "track/"
    const val ALBUM_PREFIX = "album/"
    const val PLAYLIST_PREFIX = "playlist/"
}

/**
 * Serves the browsable music library to Android Auto (and other media
 * browsers) over the shared [HearthMusicPlayer].
 *
 * The root is returned immediately with no I/O, as Android Auto requires:
 * service startup may happen before any Activity exists and while signed
 * out. Slow repository work happens in `onGetChildren`/`onGetItem`.
 */
@Singleton
class HearthLibrarySessionCallback
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            controller: ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> =
            Futures.immediateFuture(
                LibraryResult.ofItem(rootItem(), params),
            )

        override fun onGetChildren(
            session: MediaLibrarySession,
            controller: ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
            Futures.immediateFuture(
                LibraryResult.ofItemList(
                    if (parentId == AutoMediaIds.ROOT) rootChildren() else emptyList(),
                    params,
                ),
            )

        override fun onGetItem(
            session: MediaLibrarySession,
            controller: ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val item =
                when (mediaId) {
                    AutoMediaIds.ROOT -> rootItem()
                    AutoMediaIds.DOWNLOADS ->
                        browsableItem(
                            AutoMediaIds.DOWNLOADS,
                            context.getString(R.string.auto_tab_downloads),
                        )

                    AutoMediaIds.FAVORITES ->
                        browsableItem(
                            AutoMediaIds.FAVORITES,
                            context.getString(R.string.auto_tab_favorites),
                        )

                    AutoMediaIds.PLAYLISTS ->
                        browsableItem(
                            AutoMediaIds.PLAYLISTS,
                            context.getString(R.string.auto_tab_playlists),
                            MediaMetadata.MEDIA_TYPE_PLAYLIST,
                        )

                    AutoMediaIds.RECENT ->
                        browsableItem(
                            AutoMediaIds.RECENT,
                            context.getString(R.string.auto_tab_recent),
                        )

                    else -> return Futures.immediateFuture(
                        LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE),
                    )
                }
            return Futures.immediateFuture(LibraryResult.ofItem(item, null))
        }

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
                    AutoMediaIds.RECENT,
                    context.getString(R.string.auto_tab_recent),
                ),
            )

        internal fun browsableItem(
            mediaId: String,
            title: String,
            mediaType: Int = MediaMetadata.MEDIA_TYPE_MUSIC,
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
                        .build(),
                ).build()
    }
