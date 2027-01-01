package com.example.data.archive

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

/**
 * Little-endian binary reader over an in-memory byte buffer.
 */
class BinaryReader(
    private val buffer: ByteArray,
    var cursor: Int = 0
) {
    val size: Int get() = buffer.size

    fun remaining(): Int = (buffer.size - cursor).coerceAtLeast(0)

    fun seek(position: Int) {
        require(position in 0..buffer.size) { "Seek out of bounds: $position (size=${buffer.size})" }
        cursor = position
    }

    private fun requireAvailable(count: Int) {
        if (count < 0 || cursor + count > buffer.size) {
            throw IndexOutOfBoundsException(
                "Unexpected end of stream at offset $cursor (needed $count bytes, size=${buffer.size})"
            )
        }
    }

    fun u1(): Int {
        requireAvailable(1)
        return buffer[cursor++].toInt() and 0xFF
    }

    fun u2(): Int {
        requireAvailable(2)
        val b0 = buffer[cursor++].toInt() and 0xFF
        val b1 = buffer[cursor++].toInt() and 0xFF
        return b0 or (b1 shl 8)
    }

    fun i4(): Int {
        requireAvailable(4)
        val b0 = buffer[cursor++].toInt() and 0xFF
        val b1 = buffer[cursor++].toInt() and 0xFF
        val b2 = buffer[cursor++].toInt() and 0xFF
        val b3 = buffer[cursor++].toInt() and 0xFF
        return b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
    }

    fun u4(): Long = i4().toLong() and 0xFFFFFFFFL

    fun u8(): Long {
        requireAvailable(8)
        var value = 0L
        for (i in 0 until 8) {
            value = value or ((buffer[cursor++].toLong() and 0xFFL) shl (i * 8))
        }
        return value
    }

    fun bytes(count: Int): ByteArray {
        requireAvailable(count)
        val out = buffer.copyOfRange(cursor, cursor + count)
        cursor += count
        return out
    }

    /**
     * Reads a 4-byte little-endian length-prefixed UTF-8 string.
     */
    fun string(): String {
        val len = i4()
        require(len >= 0 && len <= remaining()) { "Invalid string length $len at offset $cursor" }
        return String(bytes(len), StandardCharsets.UTF_8)
    }
}

/**
 * Little-endian binary writer backed by an expanding ByteArrayOutputStream.
 */
class BinaryWriter(initialCapacity: Int = 256) {
    private val stream = ByteArrayOutputStream(initialCapacity)

    val size: Int get() = stream.size()

    fun u1(value: Int) {
        stream.write(value and 0xFF)
    }

    fun u2(value: Int) {
        stream.write(value and 0xFF)
        stream.write((value ushr 8) and 0xFF)
    }

    fun i4(value: Int) {
        stream.write(value and 0xFF)
        stream.write((value ushr 8) and 0xFF)
        stream.write((value ushr 16) and 0xFF)
        stream.write((value ushr 24) and 0xFF)
    }

    fun u4(value: Long) {
        i4((value and 0xFFFFFFFFL).toInt())
    }

    fun u8(value: Long) {
        for (i in 0 until 8) {
            stream.write(((value ushr (i * 8)) and 0xFFL).toInt())
        }
    }

    fun bytes(data: ByteArray) {
        stream.write(data)
    }

    fun string(value: String) {
        val encoded = value.toByteArray(StandardCharsets.UTF_8)
        i4(encoded.size)
        stream.write(encoded)
    }

    fun toByteArray(): ByteArray = stream.toByteArray()
}
