package com.anish18.classflow.core.auth

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts and decrypts the user's Gemini API key using Android Keystore AES-256-GCM.
 * Never logs plaintext or ciphertext material.
 */
object GeminiKeyCrypto {
    private const val TAG = "GeminiKeyCrypto"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "classflow_gemini_key_aes"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PREFIX = "v1:"
    private const val TAG_BITS = 128

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun encryptWithError(plaintext: String): Result<String> = runCatching {
        val key = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        "$PREFIX$ivB64:$ctB64"
    }.onFailure { err ->
        Log.w(TAG, "Failed to encrypt API key (${err.javaClass.simpleName})")
    }

    fun decryptWithError(encoded: String): Result<String> {
        if (!encoded.startsWith(PREFIX)) {
            return Result.failure(IllegalArgumentException("Unsupported encrypted key format"))
        }
        val parts = encoded.removePrefix(PREFIX).split(":", limit = 2)
        if (parts.size != 2) {
            return Result.failure(IllegalArgumentException("Malformed encrypted key payload"))
        }
        return runCatching {
            val key = getOrCreateKey()
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ct = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        }.onFailure { err ->
            Log.w(TAG, "Failed to decrypt API key (${err.javaClass.simpleName})")
        }
    }

    fun encrypt(plaintext: String): String? = encryptWithError(plaintext).getOrNull()

    fun decrypt(encoded: String): String? = decryptWithError(encoded).getOrNull()
}
