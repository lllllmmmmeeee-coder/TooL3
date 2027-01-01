package com.example.data.archive

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.CRC32
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random

/**
 * Cryptographic and binary transformation module using standard JCA primitives
 * with user-supplied passphrases and zero hardcoded secrets.
 */
object CipherModule {
    private const val SALT_SIZE = 16
    private const val IV_SIZE = 16
    private const val KEY_LENGTH_BITS = 256
    private const val PBKDF2_ITERATIONS = 10_000
    private val secureRandom = SecureRandom()

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }

    /**
     * Encrypts [plain] using AES-256-CBC with a random 16-byte salt and 16-byte IV.
     * Output layout: [salt:16][iv:16][ciphertext:*]
     */
    fun aesEncrypt(plain: ByteArray, password: String): ByteArray {
        require(password.isNotEmpty()) { "Passphrase must not be empty" }
        val salt = ByteArray(SALT_SIZE).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_SIZE).also { secureRandom.nextBytes(it) }
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, key, IvParameterSpec(iv))
        val encrypted = cipher.doFinal(plain)
        return salt + iv + encrypted
    }

    /**
     * Decrypts a payload produced by [aesEncrypt].
     */
    fun aesDecrypt(payload: ByteArray, password: String): ByteArray {
        require(password.isNotEmpty()) { "Passphrase required to decrypt AES-CBC data" }
        require(payload.size > SALT_SIZE + IV_SIZE) { "Encrypted payload is truncated or invalid" }
        val salt = payload.copyOfRange(0, SALT_SIZE)
        val iv = payload.copyOfRange(SALT_SIZE, SALT_SIZE + IV_SIZE)
        val ciphertext = payload.copyOfRange(SALT_SIZE + IV_SIZE, payload.size)
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, key, IvParameterSpec(iv))
        return cipher.doFinal(ciphertext)
    }

    /**
     * Reversible repeating-key byte XOR transform.
     */
    fun xorTransform(data: ByteArray, key: ByteArray): ByteArray {
        if (key.isEmpty()) return data.copyOf()
        val out = ByteArray(data.size)
        for (i in data.indices) {
            out[i] = (data[i].toInt() xor key[i % key.size].toInt()).toByte()
        }
        return out
    }

    /**
     * Deterministic reversible block permutation using a seeded Fisher-Yates shuffle.
     * Trailing partial bytes smaller than [blockSize] remain in place.
     */
    fun permuteBlocks(
        data: ByteArray,
        blockSize: Int = 64,
        seed: Long = 0x5A3C91L,
        inverse: Boolean = false
    ): ByteArray {
        if (blockSize <= 0 || data.size < blockSize * 2) return data.copyOf()
        val blockCount = data.size / blockSize
        val perm = IntArray(blockCount) { it }
        val rng = Random(seed)
        for (i in blockCount - 1 downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = perm[i]
            perm[i] = perm[j]
            perm[j] = tmp
        }

        val out = data.copyOf()
        for (dst in 0 until blockCount) {
            val src = if (!inverse) perm[dst] else {
                // Handled directly below for inverse
                dst
            }
            if (!inverse) {
                System.arraycopy(data, src * blockSize, out, dst * blockSize, blockSize)
            } else {
                val targetSlot = perm[dst]
                System.arraycopy(data, dst * blockSize, out, targetSlot * blockSize, blockSize)
            }
        }
        return out
    }

    fun crc32(data: ByteArray): Long {
        val crc = CRC32()
        crc.update(data)
        return crc.value
    }

    fun sha256Hex(data: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(data)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun sha256Short(data: ByteArray): String = sha256Hex(data).take(12).uppercase()
}
