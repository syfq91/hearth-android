package com.senjya.android.core.api

import android.content.Context
import com.senjya.android.core.model.ServerConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persistent storage for the active Senjya server configuration.
 */
interface ServerConfigStore {
    val serverConfig: StateFlow<ServerConfig?>

    fun get(): ServerConfig?

    fun save(config: ServerConfig)

    fun clear()
}

@Singleton
class EncryptedServerConfigStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : ServerConfigStore {
        private val prefs: KeystoreEncryptedPrefs by lazy {
            KeystoreEncryptedPrefs.create(context, PREFS_NAME)
        }

        private val state = MutableStateFlow<ServerConfig?>(null)
        override val serverConfig: StateFlow<ServerConfig?> = state.asStateFlow()

        init {
            state.value = readFromPrefs()
        }

        override fun get(): ServerConfig? = state.value

        override fun save(config: ServerConfig) {
            prefs.putStrings(
                mapOf(
                    KEY_BASE_URL to config.baseUrl,
                    KEY_LOCAL_BASE_URL to config.localBaseUrl.orEmpty(),
                    KEY_ALLOW_CLEARTEXT to config.allowCleartext.toString(),
                    KEY_SERVER_VERSION to config.serverVersion,
                    KEY_API_VERSION to config.apiVersion,
                    KEY_SERVER_BUILD to config.serverBuild,
                    KEY_SERVER_COMMIT to config.serverCommit,
                ),
            )
            state.value = config
        }

        override fun clear() {
            prefs.clear()
            state.value = null
        }

        private fun readFromPrefs(): ServerConfig? {
            val baseUrl = prefs.getString(KEY_BASE_URL) ?: return null
            val allowCleartext = prefs.getString(KEY_ALLOW_CLEARTEXT)?.toBooleanStrictOrNull() ?: false
            val version = prefs.getString(KEY_SERVER_VERSION)
            return ServerConfig(
                baseUrl = baseUrl,
                allowCleartext = allowCleartext,
                localBaseUrl = prefs.getString(KEY_LOCAL_BASE_URL)?.takeIf { it.isNotBlank() },
                serverVersion = version,
                apiVersion = prefs.getString(KEY_API_VERSION),
                serverBuild = prefs.getString(KEY_SERVER_BUILD)?.takeIf { it.isNotBlank() },
                serverCommit = prefs.getString(KEY_SERVER_COMMIT)?.takeIf { it.isNotBlank() },
            )
        }

        private companion object {
            const val PREFS_NAME = "senjya_server_config_v2"
            const val KEY_BASE_URL = "base_url"
            const val KEY_LOCAL_BASE_URL = "local_base_url"
            const val KEY_ALLOW_CLEARTEXT = "allow_cleartext"
            const val KEY_SERVER_VERSION = "server_version"
            const val KEY_API_VERSION = "api_version"
            const val KEY_SERVER_BUILD = "server_build"
            const val KEY_SERVER_COMMIT = "server_commit"
        }
    }
