package com.example.data.archive

import kotlinx.coroutines.delay
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.Deflater
import java.util.zip.Inflater
import java.util.zip.ZipInputStream

/**
 * Handles reading, inspecting, and extracting Archive Studio (.astd) binary containers
 * as well as standard .zip archives.
 *
 * ASTD v1 Binary Layout (little-endian):
 *   Header (32 bytes):
 *     u4 magic = 0x44545341 ("ASTD")
 *     u2 version (1 or 2)
 *     u2 flags (bit0=AES_CBC, bit1=XOR_STREAM, bit2=BLOCK_PERMUTE)
 *     u4 fileCount
 *     u8 indexOffset
 *     u8 indexSize
 *     u4 reserved/headerCrc
 *   Payload region:
 *     raw / compressed / optionally transformed file payloads
 *   Index region (at indexOffset):
 *     u8 createdAtEpochMs
 *     For each entry:
 *       string name
 *       u8 offset
 *       u8 size (stored size)
 *       u8 uncompressedSize
 *       u1 compressionMethod (0=STORE, 1=ZLIB)
 *       u1 encrypted (0/1)
 *       u4 crc32
 *       u4 flags
 */
class ArchiveFile private constructor(
    val sourceName: String,
    val info: ArchiveInfo,
    val entries: List<ArchiveEntry>,
    private val entryDataProvider: (ArchiveEntry, String?) -> ByteArray
) {
    private val entryMap = entries.associateBy { it.name }

    fun readSingle(fileName: String, password: String? = null): ByteArray? {
        val entry = entryMap[fileName] ?: return null
        return entryDataProvider(entry, password)
    }

    suspend fun readAll(
        outDir: File,
        password: String? = null,
        onProgress: (processed: Int, total: Int, currentName: String) -> Unit,
        onLog: (String) -> Unit,
        isPaused: () -> Boolean,
        isCancelled: () -> Boolean
    ): Int {
        if (!outDir.exists()) outDir.mkdirs()
        val total = entries.size
        var extracted = 0
        val canonicalRoot = outDir.canonicalPath + File.separator

        for ((index, entry) in entries.withIndex()) {
            while (isPaused() && !isCancelled()) {
                delay(120)
            }
            if (isCancelled()) {
                onLog("Extraction cancelled after $extracted/$total files.")
                break
            }

            // Guard against path traversal inside archive names
            val cleanRelative = entry.name.trimStart('/', '\\').replace('\\', '/')
            val target = File(outDir, cleanRelative)
            if (!target.canonicalPath.startsWith(canonicalRoot)) {
                onLog("Skipped unsafe entry path: ${entry.name}")
                continue
            }
            target.parentFile?.mkdirs()

            val bytes = entryDataProvider(entry, password)
            target.writeBytes(bytes)
            extracted++
            onProgress(index + 1, total, entry.name)
            onLog("Extracted ${entry.name} (${formatByteSize(bytes.size.toLong())})")
            // Small yield so UI visibly animates progress for small sample archives
            delay(45)
        }
        return extracted
    }

    companion object {
        const val MAGIC_ASTD: Int = 0x44545341 // ASCII "ASTD" little-endian
        const val FLAG_AES_CBC: Int = 1 shl 0
        const val FLAG_XOR: Int = 1 shl 1
        const val FLAG_PERMUTE: Int = 1 shl 2
        const val HEADER_SIZE: Int = 32
        const val DEFAULT_PERMUTE_SEED: Long = 0x5A3C91L

        fun isAstd(bytes: ByteArray): Boolean {
            if (bytes.size < HEADER_SIZE) return false
            return BinaryReader(bytes).i4() == MAGIC_ASTD
        }

        fun isZip(bytes: ByteArray): Boolean {
            return bytes.size >= 4 &&
                bytes[0] == 0x50.toByte() &&
                bytes[1] == 0x4B.toByte() &&
                (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte())
        }

        fun loadFromFile(file: File, password: String? = null, xorKey: ByteArray? = null): ArchiveFile {
            require(file.exists() && file.isFile) { "Archive file not found: ${file.name}" }
            return load(file.readBytes(), file.name, password, xorKey)
        }

        fun load(
            bytes: ByteArray,
            sourceName: String = "archive",
            password: String? = null,
            xorKey: ByteArray? = null
        ): ArchiveFile {
            return when {
                isAstd(bytes) -> loadAstd(bytes, sourceName, password, xorKey)
                isZip(bytes) -> loadZip(bytes, sourceName)
                else -> throw IllegalArgumentException(
                    "Unsupported archive format for '$sourceName'. Expected .astd or .zip."
                )
            }
        }

        private fun loadAstd(
            bytes: ByteArray,
            sourceName: String,
            password: String?,
            xorKey: ByteArray?
        ): ArchiveFile {
            val reader = BinaryReader(bytes)
            val magic = reader.i4()
            val version = reader.u2()
            val flags = reader.u2()
            val fileCount = reader.u4().toInt()
            val indexOffset = reader.u8()
            val indexSize = reader.u8()
            reader.u4() // reserved / headerCrc

            require(indexOffset >= HEADER_SIZE && indexOffset + indexSize <= bytes.size) {
                "Archive index bounds are invalid (offset=$indexOffset, size=$indexSize, file=${bytes.size})"
            }

            reader.seek(indexOffset.toInt())
            val createdAt = reader.u8()
            val entries = mutableListOf<ArchiveEntry>()
            for (i in 0 until fileCount) {
                val name = reader.string()
                val offset = reader.u8()
                val size = reader.u8()
                val uncompressedSize = reader.u8()
                val compressionMethod = reader.u1()
                val encrypted = reader.u1() != 0
                val crc32 = reader.u4()
                val entryFlags = reader.u4().toInt()
                entries += ArchiveEntry(
                    name = name,
                    offset = offset,
                    size = size,
                    uncompressedSize = uncompressedSize,
                    compressionMethod = compressionMethod,
                    encrypted = encrypted,
                    crc32 = crc32,
                    flags = entryFlags
                )
            }

            val isEncrypted = (flags and FLAG_AES_CBC) != 0 || entries.any { it.encrypted }
            val info = ArchiveInfo(
                formatName = "ASTD",
                magic = magic,
                version = version,
                fileCount = fileCount,
                indexOffset = indexOffset,
                indexSize = indexSize,
                flags = flags,
                createdAtEpochMs = createdAt,
                encrypted = isEncrypted
            )

            return ArchiveFile(sourceName, info, entries) { entry, overridePassword ->
                val start = entry.offset.toInt()
                val end = (entry.offset + entry.size).toInt()
                require(start >= HEADER_SIZE && end <= bytes.size) {
                    "Entry '${entry.name}' points outside archive bounds"
                }
                var data = bytes.copyOfRange(start, end)
                val effectivePassword = overridePassword?.takeIf { it.isNotEmpty() } ?: password

                if ((entry.flags and FLAG_PERMUTE) != 0) {
                    data = CipherModule.permuteBlocks(data, blockSize = 64, seed = DEFAULT_PERMUTE_SEED, inverse = true)
                }
                if ((entry.flags and FLAG_XOR) != 0) {
                    val key = xorKey ?: effectivePassword?.toByteArray() ?: byteArrayOf(0x5A)
                    data = CipherModule.xorTransform(data, key)
                }
                if (entry.encrypted) {
                    require(!effectivePassword.isNullOrEmpty()) {
                        "Entry '${entry.name}' is AES-CBC encrypted. Enter passphrase first."
                    }
                    data = CipherModule.aesDecrypt(data, effectivePassword)
                }
                if (entry.compressionMethod == 1) {
                    data = inflateZlib(data)
                }
                data
            }
        }

        private fun loadZip(bytes: ByteArray, sourceName: String): ArchiveFile {
            val entries = mutableListOf<ArchiveEntry>()
            val payloads = mutableMapOf<String, ByteArray>()
            var runningOffset = 0L

            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var zipEntry = zis.nextEntry
                while (zipEntry != null) {
                    if (!zipEntry.isDirectory) {
                        val content = zis.readBytes()
                        payloads[zipEntry.name] = content
                        val compressedSize = if (zipEntry.compressedSize >= 0) zipEntry.compressedSize else content.size.toLong()
                        entries += ArchiveEntry(
                            name = zipEntry.name,
                            offset = runningOffset,
                            size = compressedSize,
                            uncompressedSize = content.size.toLong(),
                            compressionMethod = if (zipEntry.method == 8) 1 else 0,
                            encrypted = false,
                            crc32 = if (zipEntry.crc >= 0) zipEntry.crc else CipherModule.crc32(content),
                            flags = 0
                        )
                        runningOffset += compressedSize
                    }
                    zis.closeEntry()
                    zipEntry = zis.nextEntry
                }
            }

            val info = ArchiveInfo(
                formatName = "ZIP",
                magic = 0x04034B50,
                version = 20,
                fileCount = entries.size,
                indexOffset = bytes.size.toLong(),
                indexSize = 0L,
                flags = 0,
                createdAtEpochMs = System.currentTimeMillis(),
                encrypted = false
            )

            return ArchiveFile(sourceName, info, entries) { entry, _ ->
                payloads[entry.name] ?: ByteArray(0)
            }
        }

        fun deflateZlib(data: ByteArray, level: Int = Deflater.DEFAULT_COMPRESSION): ByteArray {
            val deflater = Deflater(level.coerceIn(0, 9))
            deflater.setInput(data)
            deflater.finish()
            val out = ByteArrayOutputStream(data.size.coerceAtLeast(64))
            val buf = ByteArray(4096)
            while (!deflater.finished()) {
                val count = deflater.deflate(buf)
                if (count == 0) break
                out.write(buf, 0, count)
            }
            deflater.end()
            return out.toByteArray()
        }

        fun inflateZlib(data: ByteArray): ByteArray {
            val inflater = Inflater()
            inflater.setInput(data)
            val out = ByteArrayOutputStream(data.size.coerceAtLeast(64))
            val buf = ByteArray(4096)
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                if (count == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
                out.write(buf, 0, count)
            }
            inflater.end()
            return out.toByteArray()
        }
    }
}
