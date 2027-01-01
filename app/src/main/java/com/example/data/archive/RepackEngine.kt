package com.example.data.archive

import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Packs, rebuilds, protects, and creates custom .astd and .zip binary archives.
 */
object RepackEngine {

    suspend fun repack(
        editDir: File,
        outFile: File,
        format: ArchiveFormat = ArchiveFormat.ASTD,
        version: Int = 1,
        compress: Boolean = true,
        compressionLevel: Int = Deflater.DEFAULT_COMPRESSION,
        password: String? = null,
        applyXor: Boolean = false,
        applyPermute: Boolean = false,
        onProgress: (processed: Int, total: Int, currentName: String) -> Unit = { _, _, _ -> },
        onLog: (String) -> Unit = {},
        isPaused: () -> Boolean = { false },
        isCancelled: () -> Boolean = { false }
    ): Int {
        val files = editDir.walkTopDown().filter { it.isFile }.toList()
        require(files.isNotEmpty()) { "Source folder '${editDir.name}' contains no files to pack." }
        val items = files.map { file ->
            val rel = file.relativeTo(editDir).invariantSeparatorsPath
            rel to file.readBytes()
        }
        return when (format) {
            ArchiveFormat.ASTD -> writeAstd(
                items = items,
                outFile = outFile,
                version = version,
                compress = compress,
                compressionLevel = compressionLevel,
                password = password,
                applyXor = applyXor,
                applyPermute = applyPermute,
                onProgress = onProgress,
                onLog = onLog,
                isPaused = isPaused,
                isCancelled = isCancelled
            )
            ArchiveFormat.ZIP -> writeZip(
                items = items,
                outFile = outFile,
                compressionLevel = if (compress) compressionLevel else Deflater.NO_COMPRESSION,
                onProgress = onProgress,
                onLog = onLog,
                isPaused = isPaused,
                isCancelled = isCancelled
            )
        }
    }

    suspend fun rebuildAll(
        sourceArchive: ArchiveFile,
        overlayDir: File?,
        outFile: File,
        readPassword: String? = null,
        writePassword: String? = null,
        compress: Boolean = true,
        applyXor: Boolean = false,
        applyPermute: Boolean = false,
        onProgress: (processed: Int, total: Int, currentName: String) -> Unit = { _, _, _ -> },
        onLog: (String) -> Unit = {},
        isPaused: () -> Boolean = { false },
        isCancelled: () -> Boolean = { false }
    ): Int {
        val merged = linkedMapOf<String, ByteArray>()
        for (entry in sourceArchive.entries) {
            val content = sourceArchive.readSingle(entry.name, readPassword) ?: ByteArray(0)
            merged[entry.name] = content
        }
        if (overlayDir != null && overlayDir.exists()) {
            overlayDir.walkTopDown().filter { it.isFile }.forEach { f ->
                val rel = f.relativeTo(overlayDir).invariantSeparatorsPath
                val replaced = merged.containsKey(rel)
                merged[rel] = f.readBytes()
                onLog(if (replaced) "Overlay replaced: $rel" else "Overlay added: $rel")
            }
        }
        val items = merged.entries.map { it.key to it.value }
        return writeAstd(
            items = items,
            outFile = outFile,
            version = sourceArchive.info.version.coerceAtLeast(1),
            compress = compress,
            compressionLevel = Deflater.DEFAULT_COMPRESSION,
            password = writePassword,
            applyXor = applyXor,
            applyPermute = applyPermute,
            onProgress = onProgress,
            onLog = onLog,
            isPaused = isPaused,
            isCancelled = isCancelled
        )
    }

    suspend fun protectArchive(
        sourceArchive: ArchiveFile,
        outFile: File,
        mode: ProtectionMode,
        readPassword: String? = null,
        writePassword: String,
        onProgress: (processed: Int, total: Int, currentName: String) -> Unit = { _, _, _ -> },
        onLog: (String) -> Unit = {},
        isPaused: () -> Boolean = { false },
        isCancelled: () -> Boolean = { false }
    ): Int {
        val items = sourceArchive.entries.map { entry ->
            entry.name to (sourceArchive.readSingle(entry.name, readPassword) ?: ByteArray(0))
        }
        return writeAstd(
            items = items,
            outFile = outFile,
            version = 2,
            compress = true,
            compressionLevel = Deflater.DEFAULT_COMPRESSION,
            password = if (mode == ProtectionMode.AES_CBC || mode == ProtectionMode.XOR_STREAM) writePassword else null,
            applyXor = mode == ProtectionMode.XOR_STREAM,
            applyPermute = mode == ProtectionMode.BLOCK_PERMUTE,
            onProgress = onProgress,
            onLog = onLog,
            isPaused = isPaused,
            isCancelled = isCancelled
        )
    }

    suspend fun writeAstd(
        items: List<Pair<String, ByteArray>>,
        outFile: File,
        version: Int = 1,
        compress: Boolean = true,
        compressionLevel: Int = Deflater.DEFAULT_COMPRESSION,
        password: String? = null,
        applyXor: Boolean = false,
        applyPermute: Boolean = false,
        onProgress: (processed: Int, total: Int, currentName: String) -> Unit = { _, _, _ -> },
        onLog: (String) -> Unit = {},
        isPaused: () -> Boolean = { false },
        isCancelled: () -> Boolean = { false }
    ): Int {
        outFile.parentFile?.mkdirs()
        val payloadStream = ByteArrayOutputStream()
        val builtEntries = mutableListOf<ArchiveEntry>()
        val useAes = !password.isNullOrEmpty() && !applyXor
        var archiveFlags = 0
        if (useAes) archiveFlags = archiveFlags or ArchiveFile.FLAG_AES_CBC
        if (applyXor) archiveFlags = archiveFlags or ArchiveFile.FLAG_XOR
        if (applyPermute) archiveFlags = archiveFlags or ArchiveFile.FLAG_PERMUTE

        val xorKey = password?.takeIf { it.isNotEmpty() }?.toByteArray() ?: byteArrayOf(0x5A)
        val total = items.size
        var writtenCount = 0

        for ((index, pair) in items.withIndex()) {
            while (isPaused() && !isCancelled()) {
                delay(120)
            }
            if (isCancelled()) {
                onLog("Write cancelled after $writtenCount/$total entries.")
                return writtenCount
            }

            val (name, rawData) = pair
            val crc = CipherModule.crc32(rawData)
            var stored = if (compress) ArchiveFile.deflateZlib(rawData, compressionLevel) else rawData
            var entryFlags = 0
            if (useAes && password != null) {
                stored = CipherModule.aesEncrypt(stored, password)
            }
            if (applyXor) {
                stored = CipherModule.xorTransform(stored, xorKey)
                entryFlags = entryFlags or ArchiveFile.FLAG_XOR
            }
            if (applyPermute) {
                stored = CipherModule.permuteBlocks(
                    stored,
                    blockSize = 64,
                    seed = ArchiveFile.DEFAULT_PERMUTE_SEED,
                    inverse = false
                )
                entryFlags = entryFlags or ArchiveFile.FLAG_PERMUTE
            }

            val offset = ArchiveFile.HEADER_SIZE.toLong() + payloadStream.size().toLong()
            payloadStream.write(stored)

            builtEntries += ArchiveEntry(
                name = name,
                offset = offset,
                size = stored.size.toLong(),
                uncompressedSize = rawData.size.toLong(),
                compressionMethod = if (compress) 1 else 0,
                encrypted = useAes,
                crc32 = crc,
                flags = entryFlags
            )
            writtenCount++
            onProgress(index + 1, total, name)
            onLog("Packed $name (${formatByteSize(rawData.size.toLong())} -> ${formatByteSize(stored.size.toLong())})")
            delay(40)
        }

        val payloadBytes = payloadStream.toByteArray()
        val indexWriter = BinaryWriter()
        indexWriter.u8(System.currentTimeMillis())
        for (entry in builtEntries) {
            indexWriter.string(entry.name)
            indexWriter.u8(entry.offset)
            indexWriter.u8(entry.size)
            indexWriter.u8(entry.uncompressedSize)
            indexWriter.u1(entry.compressionMethod)
            indexWriter.u1(if (entry.encrypted) 1 else 0)
            indexWriter.u4(entry.crc32)
            indexWriter.u4(entry.flags.toLong())
        }
        val indexBytes = indexWriter.toByteArray()
        val indexOffset = (ArchiveFile.HEADER_SIZE + payloadBytes.size).toLong()

        val headerWriter = BinaryWriter(ArchiveFile.HEADER_SIZE)
        headerWriter.i4(ArchiveFile.MAGIC_ASTD)
        headerWriter.u2(version)
        headerWriter.u2(archiveFlags)
        headerWriter.u4(builtEntries.size.toLong())
        headerWriter.u8(indexOffset)
        headerWriter.u8(indexBytes.size.toLong())
        headerWriter.u4(CipherModule.crc32(indexBytes))

        FileOutputStream(outFile).use { fos ->
            fos.write(headerWriter.toByteArray())
            fos.write(payloadBytes)
            fos.write(indexBytes)
        }
        return writtenCount
    }

    suspend fun writeZip(
        items: List<Pair<String, ByteArray>>,
        outFile: File,
        compressionLevel: Int = Deflater.DEFAULT_COMPRESSION,
        onProgress: (processed: Int, total: Int, currentName: String) -> Unit = { _, _, _ -> },
        onLog: (String) -> Unit = {},
        isPaused: () -> Boolean = { false },
        isCancelled: () -> Boolean = { false }
    ): Int {
        outFile.parentFile?.mkdirs()
        var writtenCount = 0
        val total = items.size
        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            zos.setLevel(compressionLevel.coerceIn(0, 9))
            for ((index, pair) in items.withIndex()) {
                while (isPaused() && !isCancelled()) {
                    delay(120)
                }
                if (isCancelled()) {
                    onLog("ZIP write cancelled after $writtenCount/$total entries.")
                    return writtenCount
                }
                val (name, rawData) = pair
                zos.putNextEntry(ZipEntry(name))
                zos.write(rawData)
                zos.closeEntry()
                writtenCount++
                onProgress(index + 1, total, name)
                onLog("Added to ZIP: $name (${formatByteSize(rawData.size.toLong())})")
                delay(40)
            }
        }
        return writtenCount
    }
}
