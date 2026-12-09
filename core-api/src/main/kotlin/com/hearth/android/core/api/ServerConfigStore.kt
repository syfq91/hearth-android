package com.hearth.android.core.api

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.hearth.android.core.model.ServerConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persistent storage for the active Hearth server configuration.
 */
interface ServerConfigStore {
    val serverConfig: StateFlow<ServerConfig?>

    fun get(): ServerConfig?

    fun save(config: ServerConfig)

    fun clear()
}

class InMemoryServerConfigStore(
    initial: ServerConfig? = null,
) : ServerConfigStore {
    private val state = MutableStateFlow(initial)
    override val serverConfig: StateFlow<ServerConfig?> = state.asStateFlow()

    override fun get(): ServerConfig? = state.value

    override fun save(config: ServerConfig) {
        state.value = config
    }

    override fun clear() {
        state.value = null
    }
}

@Singleton
class EncryptedServerConfigStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : ServerConfigStore {
        private val prefs: SharedPreferences by lazy {
            val masterKey =
                MasterKey
                    .Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
            EncryptedSharedPreferences.create(
                context,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }

        private val state = MutableStateFlow<ServerConfig?>(null)
        override val serverConfig: StateFlow<ServerConfig?> = state.asStateFlow()

        init {
            state.value = readFromPrefs()
        }

        override fun get(): ServerConfig? = state.value

        override fun save(config: ServerConfig) {
            prefs
                .edit()
                .putString(KEY_BASE_URL, config.baseUrl)
                .putBoolean(KEY_ALLOW_CLEARTEXT, config.allowCleartext)
                .putString(KEY_SERVER_VERSION, config.serverVersion)
                .putString(KEY_API_VERSION, config.apiVersion)
                .apply()
            state.value = config
        }

        override fun clear() {
            prefs.edit().clear().apply()
            state.value = null
        }

        private fun readFromPrefs(): ServerConfig? {
            val baseUrl = prefs.getString(KEY_BASE_URL, null) ?: return null
            val allowCleartext = prefs.getBoolean(KEY_ALLOW_CLEARTEXT, false)
            val version = prefs.getString(KEY_SERVER_VERSION, null)
            return ServerConfig(
                baseUrl = baseUrl,
                allowCleartext = allowCleartext,
                serverVersion = version,
                apiVersion = prefs.getString(KEY_API_VERSION, null),
            )
        }

        private companion object {
            const val PREFS_NAME = "hearth_server_config"
            const val KEY_BASE_URL = "base_url"
            const val KEY_ALLOW_CLEARTEXT = "allow_cleartext"
            const val KEY_SERVER_VERSION = "server_version"
            const val KEY_API_VERSION = "api_version"
        }
    }
