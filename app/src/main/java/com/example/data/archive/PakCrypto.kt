package com.example.data.archive

import java.math.BigInteger
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

object PakCrypto {
    private val ZUC_KEY = hex("01010101010101010101010101010101")
    private val ZUC_IV  = hex("FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF")

    val RSA_MOD_1 = hex("CBE8B9F2504050EF9831B719E9A6249A6D238505ADE909BDE78C180DED6072A0C3347B8AF4780E1F212D952D82D4BF7F233C1ECA499E1F9D9A85B4FAD759F54BABC1666C5DE411EA9E4B2374425DD6C6F54333BBC8F2610FE6063E4D0D6C21A671A8F7C3740555E5DC06D4E1691C456DB4116C0C012BF7B206E8311AAAEC689952BF804EF638F09D5822B4117B114208F14DEB459E80CB770E5B0D7978E21F5E6CED4999D3583108221A7AB28B960277ADB5690A332784019D9C195BE4EA9EA0A09459010F236465DE0D59C3EF7324E954E1118D93EE19F299760C2CDB963CE87973EA5ECC9BBE81C27D4C7C8572AC07E9BCEAC9BD72AB7A56A3C0AD736ABCE4")
    val RSA_MOD_2 = hex("7F58E8A39A4DA4E87357DDD650EAA16D3B5CE95B213D1030A662566444796A78A84AE9AC3DBFFDE7F41094896696835DAF13B89E6EC2B84963B1B1BAF7151DA245C3FBFAE2A6AE18B2684D03F9229DE2C91440F2A3A3BCDE1E5680C16722A88039C73560D5D43F4B6562C2EEA5B1D926D86B51108A2643C70FB74D6442CE3A08339B8FD8F660AE88129B7AB8C46F2FA58124485CCCB1E987B05A6DA65A01858ED3F89905449AE42BB07290FCB9994BF22E26610BCABB9804783A3B9587917F3D97316EDDA15C5E13F79066407B55A93B291B68A4AC42A98D6E35FED84B14A792D154E62028DDAD20FC301951E5924BE9AD62FB719DD94CC30CAB871BEC4377A8")

    const val SIMPLE1_KEY: Int = 121
    private val SIMPLE2_KEY = hex("E55B4ED1")
    private val SM4_SECRET_2 = "Q0hVTKey\$as*1ZFlQCiA"
    private val SM4_SECRET_4 = "eb691efea914241317a8"
    private val SM4_SECRET_NEW = arrayOf(
        "xG2qW5lP7lV2iN5fN5pG","xT1cJ6dL5wC0kK1rB4dK","qC4jS5bZ6fL5xE6nD4zA",
        "gD4jQ2aL3bS3lC3xT0iW","xU1yQ8wE9zY3gZ3bT5aE","uQ3cO2dX7xY4xU7gH7iS",
        "gW1fR0jK6wQ4oN0oK1kZ","aJ4pV7iZ7pU4wP2aC2cZ","cX6jT3cM2oT3vK0kJ1qN",
        "iT2vS0cS6yT6cZ1sE1lO","hM1pH9iY8wM9hT4lN5uJ","kG6bC8jK0fL0dE4sH4mL",
        "dB6lB3vE0eZ8wM8rI0aC","tP7sP7nI9rA2vQ4cV5yQ","aT0cL1yN4pT3sZ7eM2vY",
        "uV6fU8fC9zN3mP5dH8mN","rT6aQ6oZ1yM0gO5tO1aN","jU5bH7lQ0fM9hK2kI0oF",
        "iQ0eM0mJ7uT0kV6kL5zY","rG0lR2rZ5vM6mW5lM1rR","wD2rP3lP9xF4mE1eC5jS",
        "fO3kW1fE6eD0pU1kY7xK","nE1jQ6qK5tW7rM8iD5vV"
    )
    private const val EM_SM4_2 = 2
    private const val EM_SM4_4 = 4
    private const val EM_SM4_NEW_BASE = 31

    fun hex(s: String): ByteArray {
        val clean = s.replace(" ", "").replace("\n", "")
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    fun zucKeystream(): IntArray = Zuc.generate(ZUC_KEY, ZUC_IV, 16)

    fun rsaExtract(signature: ByteArray, modulus: ByteArray): ByteArray {
        val c = BigInteger(1, signature.reversedArray())
        val n = BigInteger(1, modulus.reversedArray())
        val e = BigInteger.valueOf(65537L)
        val m = c.modPow(e, n)
        val raw = m.toByteArray().reversedArray()
        val padded = ByteArray(256)
        System.arraycopy(raw, 0, padded, 0, minOf(raw.size, 256))
        return meowmeow(padded)
    }

    private fun hashhash(buffer: ByteArray, n: Int): ByteArray {
        val out = ByteArray(n)
        var off = 0
        var round = 0
        while (off < n) {
            val md = MessageDigest.getInstance("SHA-1")
            md.update(buffer)
            md.update(round.toByte())
            val d = md.digest()
            val take = minOf(d.size, n - off)
            System.arraycopy(d, 0, out, off, take)
            off += take
            round++
        }
        return out
    }

    private fun xorRepeat(data: ByteArray, key: ByteArray): ByteArray {
        return ByteArray(data.size) { i -> (data[i].toInt() xor key[i % key.size].toInt()).toByte() }
    }

    private fun meowmeow(buffer: ByteArray): ByteArray {
        if (buffer.size < 43) return ByteArray(0)
        val sha1Size = 20
        var x1 = buffer.copyOfRange(1, 1 + sha1Size)
        var x2 = buffer.copyOfRange(1 + sha1Size, buffer.size)
        x1 = xorRepeat(x1, hashhash(x2, x1.size))
        x2 = xorRepeat(x2, hashhash(x1, x2.size))
        val part1 = x2.copyOfRange(0, sha1Size)
        val m = x2.copyOfRange(sha1Size, x2.size)
        var idx = 0
        while (idx < m.size && m[idx] == 0.toByte()) idx++
        if (idx < m.size) idx++
        return m.copyOfRange(idx, m.size)
    }

    fun decryptSimple1(data: ByteArray): ByteArray =
        ByteArray(data.size) { i -> (data[i].toInt() xor SIMPLE1_KEY).toByte() }

    fun decryptSimple2(data: ByteArray): ByteArray {
        require(data.size % 4 == 0) { "SIMPLE2 needs 4-byte aligned" }
        val initialKey = ((SIMPLE2_KEY[0].toInt() and 0xFF) shl 24) or
                ((SIMPLE2_KEY[1].toInt() and 0xFF) shl 16) or
                ((SIMPLE2_KEY[2].toInt() and 0xFF) shl 8) or
                (SIMPLE2_KEY[3].toInt() and 0xFF)
        var rolling = initialKey
        val out = ByteArray(data.size)
        var i = 0
        while (i < data.size) {
            val c = ((data[i].toInt() and 0xFF) shl 24) or
                    ((data[i+1].toInt() and 0xFF) shl 16) or
                    ((data[i+2].toInt() and 0xFF) shl 8) or
                    (data[i+3].toInt() and 0xFF)
            rolling = rolling xor c
            out[i] = (rolling ushr 24).toByte()
            out[i+1] = (rolling ushr 16).toByte()
            out[i+2] = (rolling ushr 8).toByte()
            out[i+3] = rolling.toByte()
            i += 4
        }
        return out
    }

    fun isSm4Method(m: Int): Boolean =
        m == EM_SM4_2 || m == EM_SM4_4 || (m and (EM_SM4_NEW_BASE.inv())) != 0
    fun isSimple1Method(m: Int) = m == 1
    fun isSimple2Method(m: Int) = m == 16 || m == 17

    fun deriveSm4Key(stem: String, method: Int): ByteArray {
        val secret = when {
            method == EM_SM4_2 -> SM4_SECRET_2
            method == EM_SM4_4 -> SM4_SECRET_4
            else -> {
                val idx = (method - EM_SM4_NEW_BASE) % SM4_SECRET_NEW.size
                SM4_SECRET_NEW[(idx + SM4_SECRET_NEW.size) % SM4_SECRET_NEW.size] + method
            }
        }
        val md = MessageDigest.getInstance("SHA-1")
        return md.digest((stem.lowercase() + secret).toByteArray()).copyOfRange(0, 16)
    }

    fun decryptSm4Block(cipher: ByteArray, stem: String, method: Int): ByteArray {
        val key = deriveSm4Key(stem, method)
        return Sm4.decryptBulk(key, cipher)
    }

    fun decryptIndexAes(ciphertext: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return cipher.doFinal(ciphertext)
    }

    fun generateBlockIndices(n: Int, method: Int): IntArray {
        if (!isSm4Method(method)) return IntArray(n) { it }
        val MASK_32 = 0xFFFFFFFFL
        val MSB = 0x80000000L
        var state = n
        fun wrap(x: Long): Long {
            val v = x and MASK_32
            return if ((v and MSB) == 0L) v else ((v + MSB) and MASK_32) - MSB
        }
        fun next(): Int {
            val x1 = wrap(1103515245L * state)
            state = wrap(x1 + 12345L).toInt()
            val x2 = if (state < 0) wrap(x1 + 77880L) else state.toLong()
            return (((x2 ushr 16) and MASK_32) % 32767L).toInt()
        }
        val perm = ArrayList<Int>(n)
        while (perm.size < n) {
            val x = ((next() % n) + n) % n
            if (x !in perm) perm.add(x)
        }
        val inv = IntArray(n)
        for (i in perm.indices) inv[perm[i]] = i
        return inv
    }

    fun alignEncryptedContentSize(size: Int, method: Int): Int {
        return when {
            isSimple2Method(method) -> ((size + 15) / 16) * 16
            isSm4Method(method) -> ((size + 15) / 16) * 16
            else -> size
        }
    }
}
