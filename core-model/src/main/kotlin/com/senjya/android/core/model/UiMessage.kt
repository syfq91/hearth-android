package com.senjya.android.core.model

/**
 * A user-visible message that is either backed by an Android string resource
 * or already-rendered dynamic text from the server or an external component.
 */
sealed interface UiMessage {
    data class Resource(
        val resId: Int,
        val args: List<Any> = emptyList(),
    ) : UiMessage

    data class Raw(
        val text: String,
    ) : UiMessage
}
