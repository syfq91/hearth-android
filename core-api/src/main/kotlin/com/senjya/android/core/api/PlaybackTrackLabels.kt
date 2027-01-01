package com.senjya.android.core.api

import com.senjya.android.core.model.AudioTrackOption
import com.senjya.android.core.model.SubtitleTrackOption
import com.senjya.android.core.model.UiMessage

fun AudioTrackOption.displayLabel(): UiMessage {
    val parts =
        listOfNotNull(
            title?.takeIf { it.isNotBlank() } ?: language?.takeIf { it.isNotBlank() }?.uppercase(),
            codec.takeIf { it.isNotBlank() }?.uppercase(),
            channels?.takeIf { it > 0 }?.let { "${it}ch" },
        )
    return if (parts.isEmpty()) {
        UiMessage.Resource(R.string.playback_track_fallback_format, listOf(index + 1))
    } else {
        UiMessage.Raw(parts.joinToString(" • "))
    }
}

fun SubtitleTrackOption.displayLabel(): UiMessage {
    val parts =
        listOfNotNull(
            label.takeIf { it.isNotBlank() },
            format.takeIf { it.isNotBlank() }?.uppercase(),
        )
    return if (parts.isEmpty()) {
        UiMessage.Resource(R.string.playback_subtitle_fallback)
    } else {
        UiMessage.Raw(parts.joinToString(" • "))
    }
}
