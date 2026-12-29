package com.example.omniagent.data.backup

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM envelope encryptor for at-rest
 * disaster recovery `.tar.gz.enc` bundles.
 *
 * Binary envelope format:
 *   [8 bytes]  Magic header: "AAHRENC1"
 *   [1 byte]   IV length (12)
 *   [12 bytes] Random GCM nonce / IV
 *   [N bytes]  AES-256-GCM ciphertext + 128-bit authentication tag
 */
class KeystoreCipherManager(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
    private val secretKeyOverride: SecretKey? = null
) {

    fun isEncryptedEnvelope(data: ByteArray): Boolean {
        if (data.size < MAGIC_BYTES.size + 1 + GCM_IV_LENGTH + 16) return false
        for (i in MAGIC_BYTES.indices) {
            if (data[i] != MAGIC_BYTES[i]) return false
        }
        return true
    }

    fun encrypt(plainBytes: ByteArray): ByteArray {
        val secretKey = getOrCreateSecretKey()
        val iv = ByteArray(GCM_IV_LENGTH)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        if (secretKeyOverride != null) {
            SecureRandom().nextBytes(iv)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        } else {
            // Let Android Keystore generate a randomized IV when possible
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val generatedIv = cipher.iv
            if (generatedIv != null && generatedIv.size == GCM_IV_LENGTH) {
                System.arraycopy(generatedIv, 0, iv, 0, GCM_IV_LENGTH)
            } else {
                SecureRandom().nextBytes(iv)
                cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            }
        }
        val cipherBytes = cipher.doFinal(plainBytes)

        return ByteBuffer.allocate(MAGIC_BYTES.size + 1 + iv.size + cipherBytes.size)
            .put(MAGIC_BYTES)
            .put(iv.size.toByte())
            .put(iv)
            .put(cipherBytes)
            .array()
    }

    fun decrypt(envelopeBytes: ByteArray): ByteArray {
        if (!isEncryptedEnvelope(envelopeBytes)) {
            throw IllegalArgumentException("Payload is not a valid AAHRENC1 AES-GCM encrypted archive.")
        }
        val buf = ByteBuffer.wrap(envelopeBytes)
        val header = ByteArray(MAGIC_BYTES.size)
        buf.get(header)
        val ivLen = buf.get().toInt() and 0xFF
        if (ivLen != GCM_IV_LENGTH || buf.remaining() <= ivLen + 16) {
            throw SecurityException("Malformed AES-GCM envelope header.")
        }
        val iv = ByteArray(ivLen)
        buf.get(iv)
        val cipherBytes = ByteArray(buf.remaining())
        buf.get(cipherBytes)

        val secretKey = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        return try {
            cipher.doFinal(cipherBytes)
        } catch (e: AEADBadTagException) {
            throw SecurityException("AES-GCM authentication failed: archive tampered or wrong Keystore key.", e)
        }
    }

    fun encryptStringToBase64(plainText: String): String {
        if (plainText.isBlank()) return ""
        val envelope = encrypt(plainText.toByteArray(StandardCharsets.UTF_8))
        return android.util.Base64.encodeToString(envelope, android.util.Base64.NO_WRAP)
    }

    fun decryptBase64ToString(base64Envelope: String): String {
        if (base64Envelope.isBlank()) return ""
        val envelope = android.util.Base64.decode(base64Envelope, android.util.Base64.NO_WRAP)
        return String(decrypt(envelope), StandardCharsets.UTF_8)
    }

    private fun getOrCreateSecretKey(): SecretKey {
        secretKeyOverride?.let { return it }
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val DEFAULT_KEY_ALIAS = "runixlabs_hive_dr_aes256_gcm_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH = 12
        const val GCM_TAG_BITS = 128
        val MAGIC_BYTES: ByteArray = "AAHRENC1".toByteArray(StandardCharsets.US_ASCII)

        fun generateEphemeralTestKey(): SecretKey {
            val kg = KeyGenerator.getInstance("AES")
            kg.init(256, SecureRandom())
            return kg.generateKey()
        }
    }
}
