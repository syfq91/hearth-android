package com.senjya.android

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver

@Stable
internal class MobileNavigationState(
    selectedLibraryId: String? = null,
    selectedItemId: String? = null,
    selectedItemType: String? = null,
    showDownloads: Boolean = false,
    playingItemId: String? = null,
    showNowPlaying: Boolean = false,
    readingBookId: String? = null,
) {
    val selectedLibraryIdState = mutableStateOf(selectedLibraryId)
    val selectedItemIdState = mutableStateOf(selectedItemId)
    val selectedItemTypeState = mutableStateOf(selectedItemType)
    val showDownloadsState = mutableStateOf(showDownloads)
    val playingItemIdState = mutableStateOf(playingItemId)
    val showNowPlayingState = mutableStateOf(showNowPlaying)
    val readingBookIdState = mutableStateOf(readingBookId)

    companion object {
        val Saver =
            listSaver<MobileNavigationState, Any?>(
                save = {
                    listOf(
                        it.selectedLibraryIdState.value,
                        it.selectedItemIdState.value,
                        it.selectedItemTypeState.value,
                        it.showDownloadsState.value,
                        it.playingItemIdState.value,
                        it.showNowPlayingState.value,
                        it.readingBookIdState.value,
                    )
                },
                restore = {
                    MobileNavigationState(
                        selectedLibraryId = it[0] as String?,
                        selectedItemId = it[1] as String?,
                        selectedItemType = it[2] as String?,
                        showDownloads = it[3] as Boolean,
                        playingItemId = it[4] as String?,
                        showNowPlaying = it[5] as Boolean,
                        readingBookId = it[6] as String?,
                    )
                },
            )
    }
}
