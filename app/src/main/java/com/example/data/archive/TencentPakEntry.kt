package com.example.data.archive

data class TencentPakEntry(
    var contentHash: ByteArray,
    var offset: Long,
    var uncompressedSize: Long,
    var compressionMethod: Int,
    var size: Long,
    var unk1: Int,
    var unk2: ByteArray,
    var compressedBlocks: MutableList<PakCompressedBlock> = mutableListOf(),
    var compressionBlockSize: Int = 0,
    var encrypted: Boolean = false,
    var encryptionMethod: Int = 0,
    var indexNewSep: Int = 0
)

data class PakCompressedBlock(
    var start: Long,
    var end: Long
)
