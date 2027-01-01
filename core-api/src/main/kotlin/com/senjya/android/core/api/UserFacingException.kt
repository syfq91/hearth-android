package com.senjya.android.core.api

import androidx.annotation.StringRes
import com.senjya.android.core.model.UiMessage
import java.io.IOException

/**
 * Carries a string-resource-backed user-facing error message without
 * embedding English text in a repository exception.
 */
class UserFacingException(
    @StringRes val messageRes: Int,
    val messageArgs: List<Any> = emptyList(),
    cause: Throwable? = null,
) : IOException(cause?.localizedMessage, cause) {
    val uiMessage: UiMessage get() = UiMessage.Resource(messageRes, messageArgs)
}

fun UiMessage.resolve(uiStrings: UiStrings): String =
    when (this) {
        is UiMessage.Raw -> text
        is UiMessage.Resource -> uiStrings.get(resId, *args.toTypedArray())
    }

fun Throwable.toUiMessage(fallback: UiMessage): UiMessage =
    when (val mapped = toUserFacingException()) {
        is UserFacingException -> mapped.uiMessage
        else -> mapped.localizedMessage?.takeIf { it.isNotBlank() }?.let(UiMessage::Raw) ?: fallback
    }

fun Throwable.toUiMessage(fallbackRes: Int = R.string.error_unknown): UiMessage = toUiMessage(UiMessage.Resource(fallbackRes))

fun UiMessage.toThrowable(): Throwable =
    when (this) {
        is UiMessage.Raw -> IOException(text)
        is UiMessage.Resource -> UserFacingException(resId, args)
    }
