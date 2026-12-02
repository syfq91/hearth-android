package com.hearth.android.core.player

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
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

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val sessionBuilder = MediaSession.Builder(this, musicPlayer.sessionPlayer())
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
