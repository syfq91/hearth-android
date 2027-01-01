package com.senjya.android.core.player

/**
 * Releases finished video playback, records completion on the provided shelf,
 * and refreshes the caller's home state.
 */
fun finishVideoPlayback(
    hasEnded: Boolean,
    playbackCompleted: Boolean,
    playbackItemId: String?,
    fallbackItemId: String?,
    onFinished: (String) -> Unit,
    releasePlayer: () -> Unit,
    onRefreshHome: () -> Unit,
) {
    if (hasEnded || playbackCompleted) {
        val finishedId = playbackItemId?.takeIf { it.isNotBlank() } ?: fallbackItemId
        if (finishedId != null) {
            onFinished(finishedId)
        }
    }
    releasePlayer()
    onRefreshHome()
}
