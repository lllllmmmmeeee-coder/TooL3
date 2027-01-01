package com.example.data.archive

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.DataFormatException
import java.util.zip.Inflater

class TencentPakFile(
    val sourceFile: File,
    private val fileBytes: ByteArray
) {
    val pakInfo: TencentPakInfo
    val index: MutableMap<String, MutableMap<String, TencentPakEntry>> = mutableMapOf()
    val flatFiles: MutableList<TencentPakEntry> = mutableListOf()
    var mountPoint: String = ""

    init {
        val ks = PakCrypto.zucKeystream()
        pakInfo = TencentPakInfo(fileBytes, ks)
        loadIndex()
    }

    private fun loadIndex() {
        val start = pakInfo.indexOffset.toInt()
        val end = (pakInfo.indexOffset + pakInfo.indexSize).toInt()
        require(start in 0..fileBytes.size && end in start..fileBytes.size) {
            "Invalid index range: offset=$start size=${pakInfo.indexSize}"
        }
        val raw = fileBytes.copyOfRange(start, end)

        val candidates = mutableListOf<ByteArray>()
        if (pakInfo.indexEncrypted) {
            if (pakInfo.version > 7) {
                runCatching {
                    val key = PakCrypto.rsaExtract(pakInfo.packedKey, PakCrypto.RSA_MOD_1)
                    val iv = PakCrypto.rsaExtract(pakInfo.packedIv, PakCrypto.RSA_MOD_1)
                    if (key.size == 32 && iv.size >= 16) {
                        candidates.add(PakCrypto.decryptIndexAes(raw, key, iv.copyOfRange(0, 16)))
                    }
                }
                runCatching {
                    val key = PakCrypto.rsaExtract(pakInfo.packedKey, PakCrypto.RSA_MOD_2)
                    val iv = PakCrypto.rsaExtract(pakInfo.packedIv, PakCrypto.RSA_MOD_2)
                    if (key.size == 32 && iv.size >= 16) {
                        candidates.add(PakCrypto.decryptIndexAes(raw, key, iv.copyOfRange(0, 16)))
                    }
                }
                runCatching { candidates.add(PakCrypto.decryptSimple1(raw)) }
            } else {
                runCatching { candidates.add(PakCrypto.decryptSimple1(raw)) }
            }
        }
        candidates.add(raw)

        for (data in candidates) {
            runCatching {
                index.clear()
                flatFiles.clear()
                parseIndex(data)
                if (index.isNotEmpty() || flatFiles.isNotEmpty()) return
            }
        }
    }

    private fun parseIndex(data: ByteArray) {
        val reader = BinaryReader(data)
        mountPoint = runCatching { reader.string() }.getOrDefault("")
        val nFiles = reader.u4().toInt().coerceIn(0, 200_000)
        for (i in 0 until nFiles) {
            flatFiles.add(readEntry(reader, pakInfo.version))
        }
        val nDirs = reader.u8().coerceIn(0, 200_000).toInt()
        for (d in 0 until nDirs) {
            val dirPath = runCatching { reader.string() }.getOrDefault("")
            val count = reader.u8().coerceIn(0, 200_000).toInt()
            val dirMap = mutableMapOf<String, TencentPakEntry>()
            for (f in 0 until count) {
                val name = reader.string()
                val idxSigned = reader.i4()
                val mapped = idxSigned.inv()
                if (mapped in flatFiles.indices) dirMap[name] = flatFiles[mapped]
            }
            index[dirPath] = dirMap
        }
    }

    private fun readEntry(r: BinaryReader, version: Int): TencentPakEntry {
        val contentHash = r.bytes(20)
        if (version <= 1) r.u8()
        val offset = r.u8()
        val uncompressedSize = r.u8()
        val compressionMethod = r.u4().toInt() and 0x0F
        val size = r.u8()
        val unk1 = if (version >= 5) r.u1() else 0
        val unk2 = if (version >= 5) r.bytes(20) else ByteArray(0)
        val blocks = mutableListOf<PakCompressedBlock>()
        if (compressionMethod != 0 && version >= 3) {
            val cnt = r.u4().toInt().coerceIn(0, 100_000)
            for (i in 0 until cnt) blocks.add(PakCompressedBlock(r.u8(), r.u8()))
        }
        val blockSize = if (version >= 4) r.u4().toInt() else 0
        val encrypted = if (version >= 4) r.u1() == 1 else false
        val encMethod = if (version >= 12) r.u4().toInt() else 0
        val indexNewSep = if (version >= 12) r.u4().toInt() else 0
        return TencentPakEntry(contentHash, offset, uncompressedSize, compressionMethod, size,
            unk1, unk2, blocks, blockSize, encrypted, encMethod, indexNewSep)
    }

    suspend fun readAll(
        outDir: File,
        password: String? = null,
        onProgress: (Int, Int, String) -> Unit = { _, _, _ -> },
        onLog: (String) -> Unit = {},
        isPaused: () -> Boolean = { false },
        isCancelled: () -> Boolean = { false }
    ): Int = withContext(Dispatchers.IO) {
        outDir.mkdirs()
        val total = flatFiles.size
        var extracted = 0
        for ((i, e) in flatFiles.withIndex()) {
            while (isPaused() && !isCancelled()) delay(120)
            if (isCancelled()) break
            val name = findNameFor(e) ?: "file_$i.bin"
            val out = File(outDir, name.replace("\\", "/").trimStart('/'))
            out.parentFile?.mkdirs()
            runCatching {
                out.writeBytes(readEntryBytes(e, name))
                extracted++
                onProgress(i + 1, total, name)
                onLog("Extracted $name")
            }.onFailure { onLog("Failed $name: ${it.message}") }
        }
        extracted
    }

    fun readSingle(fileName: String): ByteArray? {
        val e = flatFiles.find { findNameFor(it) == fileName } ?: return null
        return readEntryBytes(e, fileName)
    }

    private fun findNameFor(entry: TencentPakEntry): String? {
        for ((dir, map) in index) {
            for ((name, e) in map) {
                if (e === entry) return if (dir.isEmpty()) name else "$dir/$name".replace("//","/")
            }
        }
        return null
    }

    private fun readEntryBytes(entry: TencentPakEntry, name: String): ByteArray {
        val em = entry.encryptionMethod
        val stem = File(name).nameWithoutExtension
        if (entry.compressionMethod == 0) {
            val start = entry.offset.toInt()
            val end = (entry.offset + entry.size).toInt()
            var data = fileBytes.copyOfRange(start, end)
            if (entry.encrypted) data = decryptByMethod(data, stem, em)
            return data.copyOfRange(0, entry.uncompressedSize.toInt().coerceAtMost(data.size))
        }
        val out = ByteArrayOutputStream()
        if (entry.compressedBlocks.isEmpty()) {
            val start = entry.offset.toInt()
            val end = (entry.offset + entry.size).toInt()
            var data = fileBytes.copyOfRange(start, end)
            if (entry.encrypted) data = decryptByMethod(data, stem, em)
            return decompress(data, entry.compressionMethod)
        }
        val order = PakCrypto.generateBlockIndices(entry.compressedBlocks.size, em)
        for (logicalIdx in order) {
            val blk = entry.compressedBlocks[logicalIdx]
            val start = blk.start.toInt()
            val end = blk.end.toInt()
            var data = fileBytes.copyOfRange(start, end)
            if (entry.encrypted) data = decryptByMethod(data, stem, em)
            out.write(decompress(data, entry.compressionMethod))
        }
        return out.toByteArray()
    }

    private fun decryptByMethod(data: ByteArray, stem: String, method: Int): ByteArray {
        return when {
            PakCrypto.isSimple1Method(method) -> PakCrypto.decryptSimple1(data)
            PakCrypto.isSimple2Method(method) -> PakCrypto.decryptSimple2(data)
            PakCrypto.isSm4Method(method) -> PakCrypto.decryptSm4Block(data, stem, method)
            else -> data
        }
    }

    private fun decompress(data: ByteArray, method: Int): ByteArray {
        return when (method) {
            1 -> inflateZlib(data)
            6, 8 -> inflateZstd(data)
            else -> data
        }
    }

    private fun inflateZlib(data: ByteArray): ByteArray {
        val inflater = Inflater()
        inflater.setInput(data)
        val out = ByteArrayOutputStream(data.size.coerceAtLeast(64))
        val buf = ByteArray(4096)
        try {
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
                out.write(buf, 0, n)
            }
        } catch (_: DataFormatException) {}
        inflater.end()
        return out.toByteArray()
    }

    private fun inflateZstd(data: ByteArray): ByteArray {
        return runCatching {
            val cls = Class.forName("com.github.luben.zstd.Zstd")
            val decompress = cls.getMethod("decompress", ByteArray::class.java)
            decompress.invoke(null, data) as ByteArray
        }.getOrDefault(data)
    }
}
