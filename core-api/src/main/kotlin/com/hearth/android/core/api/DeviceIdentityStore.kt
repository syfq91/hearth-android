package com.hearth.android.core.api

import android.content.Context
import android.os.Build
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Stable per-install identity reported to the server with playback progress
 * (`ProgressRequest.client_name/device_id/device_name`), so admin session
 * views can tell devices apart instead of falling back to User-Agent parsing.
 */
data class DeviceIdentity(
    val clientName: String,
    val deviceId: String,
    val deviceName: String,
)

interface DeviceIdentityStore {
    fun get(): DeviceIdentity
}

class InMemoryDeviceIdentityStore(
    initial: DeviceIdentity = defaultDeviceIdentity(),
) : DeviceIdentityStore {
    @Volatile
    private var identity: DeviceIdentity = initial

    override fun get(): DeviceIdentity = identity
}

@Singleton
class SharedPrefsDeviceIdentityStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : DeviceIdentityStore {
        private val prefs by lazy {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }

        override fun get(): DeviceIdentity {
            val existing = prefs.getString(KEY_DEVICE_ID, null)?.takeIf { it.isNotBlank() }
            if (existing != null) {
                return defaultDeviceIdentity(deviceId = existing)
            }
            val generated = UUID.randomUUID().toString()
            prefs.edit { putString(KEY_DEVICE_ID, generated) }
            return defaultDeviceIdentity(deviceId = generated)
        }

        private companion object {
            const val PREFS_NAME = "hearth_device_identity"
            const val KEY_DEVICE_ID = "device_id"
        }
    }

internal fun defaultDeviceIdentity(deviceId: String = UUID.randomUUID().toString()): DeviceIdentity =
    DeviceIdentity(
        clientName = CLIENT_NAME,
        deviceId = deviceId.take(MAX_FIELD_LENGTH),
        deviceName = defaultDeviceName().take(MAX_FIELD_LENGTH),
    )

internal fun defaultDeviceName(): String {
    val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
    val model = Build.MODEL?.trim().orEmpty()
    val combined =
        listOf(manufacturer, model)
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(" ")
    return combined.ifBlank { "Android device" }
}

private const val CLIENT_NAME = "Hearth Android"
private const val MAX_FIELD_LENGTH = 128
