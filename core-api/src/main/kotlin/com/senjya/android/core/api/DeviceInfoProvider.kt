package com.senjya.android.core.api

import android.os.Build

/**
 * Supplies the user-visible device name reported to the server.
 */
interface DeviceInfoProvider {
    fun deviceName(): String
}

object AndroidDeviceInfoProvider : DeviceInfoProvider {
    override fun deviceName(): String {
        val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        val combined =
            listOf(manufacturer, model)
                .filter { it.isNotEmpty() }
                .distinct()
                .joinToString(" ")
        return combined.ifBlank { "Android device" }
    }
}
