package com.senjya.android.core.ui

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import com.senjya.android.core.model.UiMessage

fun UiMessage.resolve(resources: Resources): String =
    when (this) {
        is UiMessage.Raw -> text
        is UiMessage.Resource ->
            if (args.isEmpty()) {
                resources.getString(resId)
            } else {
                resources.getString(resId, *args.toTypedArray())
            }
    }

@Composable
fun UiMessage.asString(): String = resolve(LocalResources.current)
