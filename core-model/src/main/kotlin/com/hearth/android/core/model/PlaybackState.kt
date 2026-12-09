package com.hearth.android.core.model

data class PlaybackState(
    val itemId: String? = null,
    val title: String = "",
    val mode: PlaybackMode? = null,
    val sessionId: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val hasEnded: Boolean = false,
    val errorMessage: String? = null,
    val isDecoderError: Boolean = false,
)
