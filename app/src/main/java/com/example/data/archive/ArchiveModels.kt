package com.example.data.archive

import java.text.DecimalFormat

/**
 * Metadata header describing a binary archive container.
 */
data class ArchiveInfo(
    val formatName: String,
    val magic: Int,
    val version: Int,
    val fileCount: Int,
    val indexOffset: Long,
    val indexSize: Long,
    val flags: Int,
    val createdAtEpochMs: Long = 0L,
    val encrypted: Boolean = false
)

/**
 * Per-file metadata entry inside an Archive Studio (.astd) or standard ZIP container.
 */
data class ArchiveEntry(
    val name: String,
    val offset: Long,
    val size: Long,
    val uncompressedSize: Long,
    val compressionMethod: Int, // 0 = NONE, 1 = ZLIB/DEFLATE
    val encrypted: Boolean,
    val crc32: Long,
    val flags: Int = 0
) {
    val compressionLabel: String
        get() = when (compressionMethod) {
            1 -> "ZLIB"
            else -> "STORE"
        }
}

/**
 * Protection modes for user-owned files and archives.
 */
enum class ProtectionMode(val label: String, val subtitle: String, val flagBit: Int) {
    AES_CBC("AES-256-CBC", "Password-derived PBKDF2 + random IV", 1 shl 0),
    XOR_STREAM("Byte-XOR", "Repeating key stream transform", 1 shl 1),
    BLOCK_PERMUTE("Block Permute", "Seeded reversible 64-byte shuffle", 1 shl 2)
}

/**
 * Supported archive output container formats.
 */
enum class ArchiveFormat(val extension: String, val label: String) {
    ASTD(".astd", "Archive Studio Binary (.astd)"),
    ZIP(".zip", "Standard ZIP (.zip)")
}

/**
 * All 11 workspace tools available on the Archive Studio home dashboard.
 */
enum class StudioTool(
    val route: String,
    val title: String,
    val subtitle: String,
    val badge: String
) {
    READ_ARCHIVE("tool/read", "Read Archive", "Inspect & extract entries", "IO"),
    WRITE_ARCHIVE("tool/write", "Write Archive", "Pack folder to .astd / .zip", "PACK"),
    REBUILD_ARCHIVE("tool/rebuild", "Rebuild Archive", "Overlay & rebuild bundle", "SYNC"),
    PROTECT_ARCHIVE("tool/protect", "Protect Archive", "AES-CBC, XOR & permute", "SEC"),
    CUSTOM_ARCHIVE("tool/custom", "Custom Archive", "Custom version & layout", "PRO"),
    ASSET_CUSTOMIZER("tool/asset_customizer", "Asset Customizer", "Profile & manifest tweaks", "META"),
    ADVANCED_CUSTOMIZER("tool/advanced_customizer", "Advanced Customizer", "Alignment & batch rules", "ADV"),
    BYTECODE_EDITOR("tool/bytecode", "Bytecode Editor", "Hex & ASCII binary editor", "HEX"),
    TEXT_EDITOR("tool/text", "Text Editor", "JSON, XML & config editor", "TXT"),
    VAULT("tool/vault", "Vault", "AES-CBC local file vault", "KEY"),
    CLEANUP("tool/cleanup", "Cleanup", "Manage workspace storage", "DISK")
}

enum class LogLevel { INFO, SUCCESS, WARN, ERROR }

data class LogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val message: String
)

data class WorkspaceFolderInfo(
    val key: String,
    val title: String,
    val pathLabel: String,
    val fileCount: Int,
    val sizeBytes: Long,
    val isProtected: Boolean = false
)

data class VaultItem(
    val fileName: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val sha256Preview: String
)

data class ArchiveOperationState(
    val activeTool: StudioTool? = null,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val isCancelled: Boolean = false,
    val progress: Float = 0f,
    val processedCount: Int = 0,
    val totalCount: Int = 0,
    val statusText: String = "Ready",
    val selectedInputName: String = "",
    val selectedInputPath: String = "",
    val selectedOutputName: String = "App Workspace Output",
    val loadedInfo: ArchiveInfo? = null,
    val loadedEntries: List<ArchiveEntry> = emptyList(),
    val logs: List<LogEntry> = emptyList()
)

fun formatByteSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val df = DecimalFormat("0.0")
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "${df.format(kb)} KB"
    val mb = kb / 1024.0
    if (mb < 1024.0) return "${df.format(mb)} MB"
    return "${df.format(mb / 1024.0)} GB"
}
