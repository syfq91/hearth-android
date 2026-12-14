package com.hearth.android.core.player

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.session.MediaLibraryService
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
    lateinit var libraryCallback: HearthLibrarySessionCallback

    /** Anchors the progress reporter singleton for this process's lifetime. */
    @Inject
    lateinit var progressReporter: MusicProgressReporter

    private var mediaLibrarySession: MediaLibrarySession? = null

    override fun onCreate() {
        super.onCreate()
        val sessionBuilder =
            MediaLibrarySession
                .Builder(this, musicPlayer.sessionPlayer(), libraryCallback)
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
