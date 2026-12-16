package com.anish18.classflow.core.sync

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Cross-platform AES-256-GCM authenticated encryption + PBKDF2-HMAC-SHA256 KDF.
 * Wire layout (identical on Android & iOS):
 *   [4B "CFS1"] [16B salt] [12B IV/nonce] [ciphertext + 16B GCM tag]
 */
object LanSyncCrypto {
    private val MAGIC = byteArrayOf('C'.code.toByte(), 'F'.code.toByte(), 'S'.code.toByte(), '1'.code.toByte())
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val GCM_TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_BITS = 256
    const val MAX_FRAME_BYTES = 16 * 1024 * 1024

    fun generateSyncCode(): String {
        val num = SecureRandom().nextInt(900_000) + 100_000
        return num.toString()
    }

    fun deriveKey(syncCode: String, salt: ByteArray): SecretKeySpec {
        val chars = syncCode.trim().toCharArray()
        val spec = PBEKeySpec(chars, salt, PBKDF2_ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val raw = factory.generateSecret(spec).encoded
        return SecretKeySpec(raw, "AES")
    }

    fun encryptPacket(plaintext: ByteArray, syncCode: String): ByteArray {
        val cleanCode = syncCode.trim()
        require(cleanCode.isNotEmpty()) { "Sync code must not be empty" }

        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also(rng::nextBytes)
        val iv = ByteArray(IV_LEN).also(rng::nextBytes)
        val key = deriveKey(cleanCode, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(MAGIC)
        val cipherAndTag = cipher.doFinal(plaintext)

        return ByteBuffer.allocate(MAGIC.size + SALT_LEN + IV_LEN + cipherAndTag.size)
            .put(MAGIC)
            .put(salt)
            .put(iv)
            .put(cipherAndTag)
            .array()
    }

    fun decryptPacket(packet: ByteArray, syncCode: String): ByteArray {
        val cleanCode = syncCode.trim()
        require(cleanCode.isNotEmpty()) { "Sync code must not be empty" }
        val minSize = MAGIC.size + SALT_LEN + IV_LEN + 16
        require(packet.size >= minSize) { "Packet too small" }
        for (i in MAGIC.indices) {
            require(packet[i] == MAGIC[i]) { "Unsupported ClassFlow Sync header" }
        }

        val saltStart = MAGIC.size
        val ivStart = saltStart + SALT_LEN
        val cipherStart = ivStart + IV_LEN

        val salt = packet.copyOfRange(saltStart, ivStart)
        val iv = packet.copyOfRange(ivStart, cipherStart)
        val cipherAndTag = packet.copyOfRange(cipherStart, packet.size)

        val key = deriveKey(cleanCode, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(MAGIC)
        return cipher.doFinal(cipherAndTag)
    }

    fun buildPairingUri(host: String, port: Int, syncCode: String): String =
        "classflow://sync?host=$host&port=$port&code=$syncCode"

    data class PairingEndpoint(val host: String, val port: Int, val code: String)

    fun parsePairingUri(raw: String): PairingEndpoint? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("classflow://sync", ignoreCase = true)) return null
        val query = trimmed.substringAfter("?", "")
        if (query.isEmpty()) return null
        val params = query.split("&").mapNotNull { part ->
            val idx = part.indexOf('=')
            if (idx <= 0) null else part.substring(0, idx) to java.net.URLDecoder.decode(part.substring(idx + 1), "UTF-8")
        }.toMap()
        val host = params["host"]?.takeIf { it.isNotBlank() } ?: return null
        val port = params["port"]?.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
        val code = params["code"]?.takeIf { it.isNotBlank() } ?: return null
        return PairingEndpoint(host, port, code)
    }
}
