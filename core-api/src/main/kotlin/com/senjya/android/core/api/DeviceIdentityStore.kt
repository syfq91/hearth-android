package com.senjya.android.core.api

import android.content.Context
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

@Singleton
class SharedPrefsDeviceIdentityStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
        private val deviceInfoProvider: DeviceInfoProvider,
    ) : DeviceIdentityStore {
        private val prefs by lazy {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }

        override fun get(): DeviceIdentity {
            val existing = prefs.getString(KEY_DEVICE_ID, null)?.takeIf { it.isNotBlank() }
            if (existing != null) {
                return identityFor(existing)
            }
            val generated = UUID.randomUUID().toString()
            prefs.edit { putString(KEY_DEVICE_ID, generated) }
            return identityFor(generated)
        }

        private fun identityFor(deviceId: String): DeviceIdentity =
            DeviceIdentity(
                clientName = CLIENT_NAME,
                deviceId = deviceId.take(MAX_FIELD_LENGTH),
                deviceName = deviceInfoProvider.deviceName().take(MAX_FIELD_LENGTH),
            )

        private companion object {
            const val PREFS_NAME = "senjya_device_identity"
            const val KEY_DEVICE_ID = "device_id"
        }
    }

private const val CLIENT_NAME = "Senjya Android"
private const val MAX_FIELD_LENGTH = 128
