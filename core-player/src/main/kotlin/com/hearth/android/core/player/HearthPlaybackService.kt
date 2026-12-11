package com.hearth.android.core.player

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.hearth.android.core.api.HearthServiceFactory
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Foreground playback service hosting a [MediaSession] over the shared music player.
 *
 * Media3 supplies the notification, lock-screen, Bluetooth and headset controls, and runs the
 * service in the foreground while playback is active. The player is owned by [HearthMusicPlayer]
 * so controller commands issued from the UI and from the session act on the same queue.
 */
@AndroidEntryPoint
class HearthPlaybackService : MediaSessionService() {
    @Inject
    lateinit var musicPlayer: HearthMusicPlayer

    @Inject
    lateinit var serviceFactory: HearthServiceFactory

    private var mediaSession: MediaSession? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val sessionBuilder = MediaSession.Builder(this, musicPlayer.sessionPlayer())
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
        mediaSession = sessionBuilder.build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        // The player is owned by the application-scoped HearthMusicPlayer, so only the session
        // is torn down here. Releasing the player would break the UI controller's reference.
        mediaSession?.release()
        mediaSession = null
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
