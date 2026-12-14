package com.hearth.android.core.player

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.session.MediaLibraryService
import com.hearth.android.core.api.HearthServiceFactory
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Foreground playback service hosting a [MediaLibraryService.MediaLibrarySession]
 * over the shared music player.
 *
 * Media3 supplies the notification, lock-screen, Bluetooth and headset controls
 * (`MediaLibrarySession` extends `MediaSession`), and the library callbacks in
 * [HearthLibrarySessionCallback] additionally serve the browsable library to
 * Android Auto. The player is owned by [HearthMusicPlayer] so controller
 * commands issued from the UI and from the session act on the same queue.
 */
@AndroidEntryPoint
class HearthPlaybackService : MediaLibraryService() {
    @Inject
    lateinit var musicPlayer: HearthMusicPlayer

    @Inject
    lateinit var serviceFactory: HearthServiceFactory

    @Inject
    lateinit var libraryCallback: HearthLibrarySessionCallback

    /** Anchors the progress reporter singleton for this process's lifetime. */
    @Inject
    lateinit var progressReporter: MusicProgressReporter

    private var mediaLibrarySession: MediaLibrarySession? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val sessionBuilder =
            MediaLibrarySession
                .Builder(this, musicPlayer.sessionPlayer(), libraryCallback)
        // The default bitmap loader fetches artwork with no Authorization header and no
        // cleartext policy, so /api/v1/images/* returns 401 and the notification and
        // lock screen show no cover art. Route http(s) artwork through the authenticated
        // OkHttp client (same factory as playback); DefaultDataSource still serves
        // local file:// artwork for downloaded tracks.
        val bitmapLoader =
            DataSourceBitmapLoader
                .Builder(this)
                .setDataSourceFactory(
                    DefaultDataSource.Factory(
                        this,
                        OkHttpDataSource.Factory(serviceFactory.createAuthenticatedOkHttpClient()),
                    ),
                ).build()
        sessionBuilder.setBitmapLoader(bitmapLoader)
        pendingIntentForMainActivity()?.let { sessionBuilder.setSessionActivity(it) }
        mediaLibrarySession = sessionBuilder.build()
    }

    override fun onGetSession(controllerInfo: androidx.media3.session.MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaLibrarySession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaLibrarySession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        // The player is owned by the application-scoped HearthMusicPlayer, so only the session
        // is torn down here. Releasing the player would break the UI controller's reference.
        mediaLibrarySession?.release()
        mediaLibrarySession = null
        super.onDestroy()
    }

    private fun pendingIntentForMainActivity(): PendingIntent? {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return null
        return PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
