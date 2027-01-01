package com.senjya.android.core.api

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves string resources for ViewModels and other non-Compose code.
 */
interface UiStrings {
    fun get(
        @StringRes resId: Int,
        vararg args: Any,
    ): String

    fun getQuantity(
        @PluralsRes resId: Int,
        quantity: Int,
        vararg args: Any,
    ): String
}

@Singleton
class AndroidUiStrings
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : UiStrings {
        override fun get(
            @StringRes resId: Int,
            vararg args: Any,
        ): String = if (args.isEmpty()) context.getString(resId) else context.getString(resId, *args)

        override fun getQuantity(
            @PluralsRes resId: Int,
            quantity: Int,
            vararg args: Any,
        ): String =
            if (args.isEmpty()) {
                context.resources.getQuantityString(resId, quantity)
            } else {
                context.resources.getQuantityString(resId, quantity, *args)
            }
    }
