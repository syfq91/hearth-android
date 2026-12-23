package com.hearth.android.core.api

import android.content.Context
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

        private val prefs: KeystoreEncryptedPrefs by lazy {
            KeystoreEncryptedPrefs.create(context, PREFS_NAME)
        }

        override fun getTokens(): AuthTokens? {
            memoryTokens?.let { return it }
            val accessToken = prefs.getString(KEY_ACCESS_TOKEN) ?: return null
            val refreshToken = prefs.getString(KEY_REFRESH_TOKEN) ?: return null
            val expiresAt = prefs.getString(KEY_EXPIRES_AT)?.toLongOrNull() ?: 0L
            // Cache the decrypted tokens so each authenticated request does not
            // pay three Keystore AES-GCM decryptions.
            return AuthTokens(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAtEpochMs = expiresAt,
            ).also { memoryTokens = it }
        }

        override fun saveTokens(tokens: AuthTokens) {
            memoryTokens = tokens
            if (tokens.persistent) {
                prefs.putStrings(
                    mapOf(
                        KEY_ACCESS_TOKEN to tokens.accessToken,
                        KEY_REFRESH_TOKEN to tokens.refreshToken,
                        KEY_EXPIRES_AT to tokens.expiresAtEpochMs.toString(),
                    ),
                )
            } else {
                // Drop any previously persisted tokens so a session-only
                // sign-in cannot resurrect an older remembered session.
                prefs.clear()
            }
        }

        override fun clear() {
            memoryTokens = null
            prefs.clear()
        }

        private companion object {
            const val PREFS_NAME = "hearth_auth_tokens_v2"
            const val KEY_ACCESS_TOKEN = "access_token"
            const val KEY_REFRESH_TOKEN = "refresh_token"
            const val KEY_EXPIRES_AT = "expires_at_epoch_ms"
        }
    }
