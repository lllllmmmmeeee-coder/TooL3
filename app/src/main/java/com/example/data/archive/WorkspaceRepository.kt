package com.example.data.archive

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.runBlocking
import java.io.File

/**
 * Manages the app-private Archive Studio workspace, sample archive generation,
 * SAF import/export helpers, and storage cleanup reporting.
 */
class WorkspaceRepository(private val context: Context) {

    val rootDir: File = File(context.filesDir, "archive_studio_workspace").apply { mkdirs() }
    val unpackedDir: File = File(rootDir, "unpacked").apply { mkdirs() }
    val editedDir: File = File(rootDir, "edited").apply { mkdirs() }
    val outputDir: File = File(rootDir, "output").apply { mkdirs() }
    val vaultDir: File = File(rootDir, "vault").apply { mkdirs() }
    val samplesDir: File = File(rootDir, "samples").apply { mkdirs() }
    val importsDir: File = File(rootDir, "imports").apply { mkdirs() }

    val sampleArchiveFile: File get() = File(samplesDir, "demo_bundle.astd")

    fun ensureSampleArchiveExists() {
        if (!sampleArchiveFile.exists()) {
            val sampleItems = listOf(
                "manifest.json" to """
                    {
                      "bundle": "Archive Studio Demo",
                      "version": "1.0.0",
                      "profile": "Standard",
                      "compressionLevel": 6,
                      "paddingAlign": 16,
                      "checksumMode": "CRC32"
                    }
                """.trimIndent().toByteArray(),
                "config/app_settings.cfg" to """
                    # Archive Studio Sample Configuration
                    mode=balanced
                    encoding=utf-8
                    verify_crc=true
                    auto_backup=false
                """.trimIndent().toByteArray(),
                "docs/readme.txt" to """
                    Welcome to Archive Studio!
                    This sample .astd binary archive is safe to inspect,
                    extract, edit, customize, rebuild, or protect.
                """.trimIndent().toByteArray(),
                "data/header_sample.bin" to byteArrayOf(
                    0x41, 0x53, 0x54, 0x44, 0x01, 0x00, 0x10, 0x00,
                    0x00, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07,
                    0x7F, 0x45, 0x4C, 0x46, 0x20, 0x4E, 0x45, 0x4F,
                    0x4E, 0x20, 0x53, 0x54, 0x55, 0x44, 0x49, 0x4F
                )
            )
            runBlocking {
                RepackEngine.writeAstd(sampleItems, sampleArchiveFile, version = 1, compress = true)
            }
            // Seed edited directory with editable copy so Write/Rebuild work right away
            if (editedDir.listFiles().isNullOrEmpty()) {
                sampleItems.forEach { (rel, bytes) ->
                    val target = File(editedDir, rel)
                    target.parentFile?.mkdirs()
                    target.writeBytes(bytes)
                }
            }
        }
    }

    fun copyUriToWorkspace(uri: Uri, targetFolder: File = importsDir): File {
        takePersistablePermission(uri)
        val displayName = resolveDisplayName(uri) ?: "imported_${System.currentTimeMillis()}.bin"
        val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val dest = File(targetFolder, safeName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("Unable to open selected file stream.")
        return dest
    }

    fun exportFileToTree(sourceFile: File, treeUri: Uri, mimeType: String = "application/octet-stream"): Boolean {
        takePersistablePermission(treeUri)
        val tree = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull() ?: return false
        tree.findFile(sourceFile.name)?.delete()
        val created = tree.createFile(mimeType, sourceFile.name) ?: return false
        context.contentResolver.openOutputStream(created.uri)?.use { out ->
            sourceFile.inputStream().use { input -> input.copyTo(out) }
        } ?: return false
        return true
    }

    fun resolveDisplayName(uri: Uri): String? {
        takePersistablePermission(uri)
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    fun listFolders(): List<WorkspaceFolderInfo> {
        val entries = listOf(
            Triple("unpacked", "Unpacked Files", unpackedDir),
            Triple("edited", "Edited Staging", editedDir),
            Triple("output", "Output Archives", outputDir),
            Triple("imports", "Imported Cache", importsDir),
            Triple("vault", "Encrypted Vault", vaultDir),
            Triple("samples", "Demo Samples", samplesDir)
        )
        return entries.map { (key, title, dir) ->
            val files = dir.walkTopDown().filter { it.isFile }.toList()
            WorkspaceFolderInfo(
                key = key,
                title = title,
                pathLabel = "workspace/$key",
                fileCount = files.size,
                sizeBytes = files.sumOf { it.length() },
                isProtected = key == "vault"
            )
        }
    }

    fun clearFolder(key: String): Int {
        val target = when (key) {
            "unpacked" -> unpackedDir
            "edited" -> editedDir
            "output" -> outputDir
            "imports" -> importsDir
            "vault" -> vaultDir
            "samples" -> samplesDir
            else -> return 0
        }
        val files = target.walkTopDown().filter { it.isFile }.toList()
        val count = files.size
        target.listFiles()?.forEach { it.deleteRecursively() }
        return count
    }

    fun listVaultItems(): List<VaultItem> {
        return vaultDir.listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                val hash = runCatching { CipherModule.sha256Short(file.readBytes()) }.getOrDefault("—")
                VaultItem(
                    fileName = file.name,
                    sizeBytes = file.length(),
                    lastModifiedMs = file.lastModified(),
                    sha256Preview = hash
                )
            } ?: emptyList()
    }

    fun takePersistablePermission(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
    }
}
