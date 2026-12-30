package io.github.d3x4.qrwallet.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
private data class EncryptedBackupEnvelope(
    val qrWalletEncrypted: Boolean = true,
    val v: Int = 1,
    val iterations: Int = BackupCrypto.DEFAULT_ITERATIONS,
    val salt: String,
    val iv: String,
    val data: String
)

/**
 * Pure JDK AES-256-GCM + PBKDF2-HMAC-SHA256 backup encryption.
 * Uses lowercase hex encoding so it runs identically on API 24+ and JVM unit tests.
 */
object BackupCrypto {
    const val DEFAULT_ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun isEncryptedEnvelope(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.startsWith("{") && trimmed.contains("\"qrWalletEncrypted\"")
    }

    fun encrypt(plainJson: String, password: String): String {
        require(password.isNotEmpty()) { "Password cannot be empty" }
        val rng = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(rng::nextBytes)
        val iv = ByteArray(IV_BYTES).also(rng::nextBytes)
        val key = deriveKey(password, salt, DEFAULT_ITERATIONS)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))

        val envelope = EncryptedBackupEnvelope(
            qrWalletEncrypted = true,
            v = 1,
            iterations = DEFAULT_ITERATIONS,
            salt = salt.toHex(),
            iv = iv.toHex(),
            data = ciphertext.toHex()
        )
        return json.encodeToString(EncryptedBackupEnvelope.serializer(), envelope)
    }

    fun decrypt(envelopeJson: String, password: String): Result<String> = runCatching {
        require(password.isNotEmpty()) { "Enter the backup password" }
        val env = json.decodeFromString(EncryptedBackupEnvelope.serializer(), envelopeJson.trim())
        require(env.qrWalletEncrypted && env.v == 1) { "Unsupported encrypted backup format" }
        require(env.iterations in 10_000..1_000_000) { "Invalid backup parameters" }

        val salt = env.salt.hexToBytes()
        val iv = env.iv.hexToBytes()
        val data = env.data.hexToBytes()
        require(salt.size == SALT_BYTES && iv.size == IV_BYTES && data.isNotEmpty()) {
            "Backup file is corrupted"
        }

        val key = deriveKey(password, salt, env.iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(data), Charsets.UTF_8)
    }.recoverCatching { err ->
        throw IllegalArgumentException(
            if (err is javax.crypto.AEADBadTagException) "Incorrect password or corrupted backup"
            else err.message ?: "Could not decrypt backup"
        )
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.toHex(): String = buildString(size * 2) {
        for (b in this@toHex) {
            val v = b.toInt() and 0xFF
            append(HEX[v ushr 4])
            append(HEX[v and 0x0F])
        }
    }

    private fun String.hexToBytes(): ByteArray {
        require(length % 2 == 0) { "Invalid hex encoding" }
        val out = ByteArray(length / 2)
        for (i in out.indices) {
            val hi = Character.digit(this[i * 2], 16)
            val lo = Character.digit(this[i * 2 + 1], 16)
            require(hi >= 0 && lo >= 0) { "Invalid hex character" }
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    private const val HEX = "0123456789abcdef"
}
