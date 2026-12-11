package com.hearth.android.core.api

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.hearth.android.core.model.AuthTokens
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Encrypted storage for Hearth access and refresh tokens.
 */
interface TokenStore {
    fun getTokens(): AuthTokens?

    fun saveTokens(tokens: AuthTokens)

    fun clear()
}

class InMemoryTokenStore(
    initial: AuthTokens? = null,
) : TokenStore {
    @Volatile
    private var tokens: AuthTokens? = initial

    override fun getTokens(): AuthTokens? = tokens

    override fun saveTokens(tokens: AuthTokens) {
        this.tokens = tokens
    }

    override fun clear() {
        this.tokens = null
    }
}

@Singleton
class EncryptedTokenStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : TokenStore {
        // Session-only tokens (persistent = false) live here and never reach
        // disk, so they do not survive process death.
        @Volatile
        private var memoryTokens: AuthTokens? = null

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

        override fun getTokens(): AuthTokens? {
            memoryTokens?.let { return it }
            val accessToken = prefs.getString(KEY_ACCESS_TOKEN, null) ?: return null
            val refreshToken = prefs.getString(KEY_REFRESH_TOKEN, null) ?: return null
            val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
            return AuthTokens(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAtEpochMs = expiresAt,
            )
        }

        override fun saveTokens(tokens: AuthTokens) {
            memoryTokens = tokens
            if (tokens.persistent) {
                prefs
                    .edit()
                    .putString(KEY_ACCESS_TOKEN, tokens.accessToken)
                    .putString(KEY_REFRESH_TOKEN, tokens.refreshToken)
                    .putLong(KEY_EXPIRES_AT, tokens.expiresAtEpochMs)
                    .apply()
            } else {
                // Drop any previously persisted tokens so a session-only
                // sign-in cannot resurrect an older remembered session.
                prefs.edit().clear().apply()
            }
        }

        override fun clear() {
            memoryTokens = null
            prefs.edit().clear().apply()
        }

        private companion object {
            const val PREFS_NAME = "hearth_auth_tokens"
            const val KEY_ACCESS_TOKEN = "access_token"
            const val KEY_REFRESH_TOKEN = "refresh_token"
            const val KEY_EXPIRES_AT = "expires_at_epoch_ms"
        }
    }
