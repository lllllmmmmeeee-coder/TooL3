package com.example.data.archive

class TencentPakInfo(fileBytes: ByteArray, keystream: IntArray) {
    var indexEncrypted: Boolean = false; private set
    var magic: Int = 0; private set
    var version: Int = 0; private set
    var indexHash: ByteArray = ByteArray(0); private set
    var indexSize: Long = 0L; private set
    var indexOffset: Long = 0L; private set
    var packedKey: ByteArray = ByteArray(0); private set
    var packedIv: ByteArray = ByteArray(0); private set
    var packedIndexHash: ByteArray = ByteArray(0); private set
    var stemHash: Int = 0; private set
    var contentOrgHash: ByteArray = ByteArray(0); private set

    init {
        val totalFooterSize = detectTotalFooterSize(fileBytes)
        val reader = BinaryReader(fileBytes, fileBytes.size - totalFooterSize)
        indexEncrypted = (reader.u1() xor (keystream[3] and 0xFF)) == 1
        magic = reader.u4().toInt() xor (keystream[2])
        version = reader.u4().toInt()
        if (version >= 6) {
            val hashRaw = reader.bytes(20)
            val hKey = byteArrayOf(
                (keystream[4] and 0xFF).toByte(), (keystream[5] and 0xFF).toByte(),
                (keystream[6] and 0xFF).toByte(), (keystream[7] and 0xFF).toByte(),
                (keystream[8] and 0xFF).toByte()
            )
            indexHash = ByteArray(20) { i -> (hashRaw[i].toInt() xor hKey[i].toInt()).toByte() }
        }
        indexSize = reader.u8() xor ((keystream[10].toLong() shl 32) or (keystream[11].toLong() and 0xFFFFFFFFL))
        indexOffset = reader.u8() xor ((keystream[0].toLong() shl 32) or (keystream[1].toLong() and 0xFFFFFFFFL))
        if (version <= 3) indexEncrypted = false

        if (version >= 7) reader.bytes(32)
        if (version >= 8) {
            packedKey = reader.bytes(256)
            packedIv = reader.bytes(256)
            packedIndexHash = reader.bytes(256)
        }
        if (version >= 9) {
            stemHash = reader.u4().toInt()
            reader.u4()
        }
        if (version >= 12) contentOrgHash = reader.bytes(20)
    }

    private fun detectTotalFooterSize(fileBytes: ByteArray): Int {
        runCatching {
            val reader = BinaryReader(fileBytes, fileBytes.size - 45)
            reader.u1()
            reader.u4()
            val v = reader.u4().toInt()
            if (v in 1..20) {
                version = v
                return memSize(v)
            }
        }
        return memSize(12)
    }

    companion object {
        fun memSize(version: Int): Int {
            if (version < 0) return 45
            var s = 45
            if (version >= 7) s += 32
            if (version >= 8) s += 768
            if (version >= 9) s += 8
            if (version >= 12) s += 20
            return s
        }
    }
}
