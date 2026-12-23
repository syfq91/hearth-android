package com.hearth.android.core.api

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.Base64
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class KeystoreEncryptedPrefsTest {
    private fun generateKey(): SecretKey =
        KeyGenerator
            .getInstance("AES")
            .apply { init(256) }
            .generateKey()

    private fun createInMemoryPrefs(): SharedPreferences {
        val data = mutableMapOf<String, Any?>()
        val editor =
            Proxy.newProxyInstance(
                SharedPreferences.Editor::class.java.classLoader,
                arrayOf(SharedPreferences.Editor::class.java),
            ) { proxy, method, args ->
                when (method.name) {
                    "putString" -> {
                        data[args[0] as String] = args[1]
                        proxy
                    }
                    "remove" -> {
                        data.remove(args[0] as String)
                        proxy
                    }
                    "clear" -> {
                        data.clear()
                        proxy
                    }
                    "apply", "commit" -> true
                    else -> proxy
                }
            } as SharedPreferences.Editor
        return Proxy.newProxyInstance(
            SharedPreferences::class.java.classLoader,
            arrayOf(SharedPreferences::class.java),
        ) { _, method, args ->
            when (method.name) {
                "getString" -> data[args[0] as String] as? String ?: args[1] as? String
                "edit" -> editor
                else -> null
            }
        } as SharedPreferences
    }

    private fun createHelper(key: SecretKey): KeystoreEncryptedPrefs =
        KeystoreEncryptedPrefs(
            prefs = createInMemoryPrefs(),
            keyProvider = { key },
            encodeBase64 = { Base64.getEncoder().encodeToString(it) },
            decodeBase64 = { Base64.getDecoder().decode(it) },
        )

    @Test
    fun `encrypt and decrypt round-trips utf8 text`() {
        val helper = createHelper(generateKey())
        val secret = "eyJhbGciOiJIUzI1NiJ9.token-payload.signature"

        val encrypted = helper.encrypt(secret)
        val decrypted = helper.decrypt(encrypted)

        assertNotEquals(secret, encrypted)
        assertEquals(secret, decrypted)
    }

    @Test
    fun `putStrings getString and clear round-trip encrypted values`() {
        val helper = createHelper(generateKey())

        helper.putStrings(mapOf("token" to "abc123", "other" to "xyz"))
        assertEquals("abc123", helper.getString("token"))
        assertEquals("xyz", helper.getString("other"))

        helper.putStrings(mapOf("token" to null))
        assertNull(helper.getString("token"))
        assertEquals("xyz", helper.getString("other"))

        helper.clear()
        assertNull(helper.getString("other"))
    }

    @Test
    fun `encrypt produces distinct ciphertext per call due to random iv`() {
        val helper = createHelper(generateKey())

        val first = helper.encrypt("same-value")
        val second = helper.encrypt("same-value")

        assertNotEquals(first, second)
        assertEquals("same-value", helper.decrypt(first))
        assertEquals("same-value", helper.decrypt(second))
    }

    @Test
    fun `decrypt returns null for wrong key`() {
        val firstHelper = createHelper(generateKey())
        val secondHelper = createHelper(generateKey())

        val encrypted = firstHelper.encrypt("sensitive-token")

        assertNull(secondHelper.decrypt(encrypted))
    }

    @Test
    fun `decrypt returns null for malformed or truncated payload`() {
        val helper = createHelper(generateKey())

        assertNull(helper.decrypt("not-valid-base64!!!"))
        assertNull(helper.decrypt(Base64.getEncoder().encodeToString(byteArrayOf())))
        assertNull(helper.decrypt(Base64.getEncoder().encodeToString(byteArrayOf(12, 1, 2))))
    }

    @Test
    fun `keyProvider is invoked only once across multiple encrypt and decrypt calls`() {
        val key = generateKey()
        var loads = 0
        val helper =
            KeystoreEncryptedPrefs(
                prefs = createInMemoryPrefs(),
                keyProvider = {
                    loads += 1
                    key
                },
                encodeBase64 = { Base64.getEncoder().encodeToString(it) },
                decodeBase64 = { Base64.getDecoder().decode(it) },
            )

        helper.putStrings(mapOf("a" to "1", "b" to "2"))
        assertEquals("1", helper.getString("a"))
        assertEquals("2", helper.getString("b"))
        assertEquals(1, loads)
    }
}
