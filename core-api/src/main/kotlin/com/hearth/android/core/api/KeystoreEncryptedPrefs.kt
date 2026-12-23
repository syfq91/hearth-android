package com.hearth.android.core.api

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Small AES-256-GCM wrapper over standard [SharedPreferences] backed by an
 * Android Keystore key, replacing deprecated `androidx.security:security-crypto`.
 */
internal class KeystoreEncryptedPrefs(
    private val prefs: SharedPreferences,
    private val keyProvider: () -> SecretKey,
    private val encodeBase64: (ByteArray) -> String = { Base64.encodeToString(it, Base64.NO_WRAP) },
    private val decodeBase64: (String) -> ByteArray = { Base64.decode(it, Base64.NO_WRAP) },
) {
    private val keyLock = Any()

    @Volatile
    private var cachedKey: SecretKey? = null

    private fun secretKey(): SecretKey {
        cachedKey?.let { return it }
        synchronized(keyLock) {
            cachedKey?.let { return it }
            return keyProvider().also { cachedKey = it }
        }
    }

    fun getString(key: String): String? {
        val encoded = prefs.getString(key, null) ?: return null
        return decrypt(encoded)
    }

    fun putStrings(entries: Map<String, String?>) {
        prefs.edit {
            for ((key, value) in entries) {
                if (value == null) {
                    remove(key)
                } else {
                    putString(key, encrypt(value))
                }
            }
        }
    }

    fun clear() {
        prefs.edit { clear() }
    }

    internal fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val payload = ByteArray(1 + iv.size + ciphertext.size)
        payload[0] = iv.size.toByte()
        System.arraycopy(iv, 0, payload, 1, iv.size)
        System.arraycopy(ciphertext, 0, payload, 1 + iv.size, ciphertext.size)
        return encodeBase64(payload)
    }

    internal fun decrypt(encoded: String): String? =
        try {
            val payload = decodeBase64(encoded)
            if (payload.size < 2) {
                null
            } else {
                val ivLength = payload[0].toInt() and 0xFF
                if (ivLength <= 0 || payload.size <= 1 + ivLength) {
                    null
                } else {
                    val iv = payload.copyOfRange(1, 1 + ivLength)
                    val ciphertext = payload.copyOfRange(1 + ivLength, payload.size)
                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                    String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
                }
            }
        } catch (_: Exception) {
            null
        }

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val DEFAULT_KEY_ALIAS = "hearth_prefs_master_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_SIZE_BITS = 256
        private const val GCM_TAG_LENGTH_BITS = 128

        fun create(
            context: Context,
            prefsName: String,
            keyAlias: String = DEFAULT_KEY_ALIAS,
        ): KeystoreEncryptedPrefs {
            val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
            return KeystoreEncryptedPrefs(
                prefs = prefs,
                keyProvider = { getOrCreateKey(keyAlias) },
            )
        }

        private fun getOrCreateKey(alias: String): SecretKey {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val existing = keyStore.getKey(alias, null) as? SecretKey
            if (existing != null) return existing

            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec =
                KeyGenParameterSpec
                    .Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(KEY_SIZE_BITS)
                    .build()
            generator.init(spec)
            return generator.generateKey()
        }
    }
}
