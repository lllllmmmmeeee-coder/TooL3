package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.archive.ArchiveFile
import com.example.data.archive.TencentPakFile
import com.example.data.archive.ArchiveFormat
import com.example.data.archive.ArchiveOperationState
import com.example.data.archive.CipherModule
import com.example.data.archive.LogEntry
import com.example.data.archive.LogLevel
import com.example.data.archive.ProtectionMode
import com.example.data.archive.RepackEngine
import com.example.data.archive.StudioTool
import com.example.data.archive.VaultItem
import com.example.data.archive.WorkspaceFolderInfo
import com.example.data.archive.WorkspaceRepository
import com.example.data.archive.formatByteSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

class ArchiveStudioViewModel(application: Application) : AndroidViewModel(application) {

    val repository = WorkspaceRepository(application.applicationContext)

    private val _opState = MutableStateFlow(ArchiveOperationState())
    val opState: StateFlow<ArchiveOperationState> = _opState.asStateFlow()

    private val _folders = MutableStateFlow<List<WorkspaceFolderInfo>>(emptyList())
    val folders: StateFlow<List<WorkspaceFolderInfo>> = _folders.asStateFlow()

    private val _vaultItems = MutableStateFlow<List<VaultItem>>(emptyList())
    val vaultItems: StateFlow<List<VaultItem>> = _vaultItems.asStateFlow()

    // Text Editor state
    private val _textFileName = MutableStateFlow("manifest.json")
    val textFileName: StateFlow<String> = _textFileName.asStateFlow()

    private val _textContent = MutableStateFlow("")
    val textContent: StateFlow<String> = _textContent.asStateFlow()

    private var activeTextFile: File? = null

    // Bytecode / Hex Editor state
    private val _hexFileName = MutableStateFlow("header_sample.bin")
    val hexFileName: StateFlow<String> = _hexFileName.asStateFlow()

    private val _hexBytes = MutableStateFlow(ByteArray(0))
    val hexBytes: StateFlow<ByteArray> = _hexBytes.asStateFlow()

    private var activeHexFile: File? = null

    private var activeArchive: ArchiveFile? = null
    private var activeArchiveFile: File? = null
    private var selectedTreeUri: Uri? = null
    private var activeJob: Job? = null

    private val pausedFlag = AtomicBoolean(false)
    private val cancelledFlag = AtomicBoolean(false)
    private val logIdCounter = AtomicLong(1L)
    private val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale.US)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureSampleArchiveExists()
            refreshWorkspace()
            loadDefaultEditorFiles()
            loadSampleArchiveInternal(logLoaded = false)
        }
    }

    private fun loadDefaultEditorFiles() {
        val manifestFile = File(repository.editedDir, "manifest.json")
        if (manifestFile.exists()) {
            activeTextFile = manifestFile
            _textFileName.value = manifestFile.name
            _textContent.value = manifestFile.readText()
        }
        val binFile = File(repository.editedDir, "data/header_sample.bin")
        if (binFile.exists()) {
            activeHexFile = binFile
            _hexFileName.value = binFile.name
            _hexBytes.value = binFile.readBytes()
        }
    }

    fun prepareTool(tool: StudioTool) {
        _opState.update { it.copy(activeTool = tool) }
    }

    fun appendLog(message: String, level: LogLevel = LogLevel.INFO) {
        val entry = LogEntry(
            id = logIdCounter.getAndIncrement(),
            timestamp = timeFormatter.format(Date()),
            level = level,
            message = message
        )
        _opState.update { state ->
            val updated = (state.logs + entry).takeLast(160)
            state.copy(logs = updated)
        }
    }

    fun clearLogs() {
        _opState.update { it.copy(logs = emptyList()) }
    }

    fun refreshWorkspace() {
        viewModelScope.launch(Dispatchers.IO) {
            val folderList = repository.listFolders()
            val vaultList = repository.listVaultItems()
            _folders.value = folderList
            _vaultItems.value = vaultList
        }
    }

    fun loadSampleArchive() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureSampleArchiveExists()
            loadSampleArchiveInternal(logLoaded = true)
            refreshWorkspace()
        }
    }

    private fun loadSampleArchiveInternal(logLoaded: Boolean) {
        runCatching {
            val sample = repository.sampleArchiveFile
            val loaded = ArchiveFile.loadFromFile(sample)
            activeArchive = loaded
            activeArchiveFile = sample
            _opState.update {
                it.copy(
                    selectedInputName = sample.name,
                    selectedInputPath = sample.absolutePath,
                    loadedInfo = loaded.info,
                    loadedEntries = loaded.entries,
                    statusText = "Loaded ${loaded.entries.size} entries"
                )
            }
            if (logLoaded) {
                appendLog(
                    "Loaded demo_bundle.astd (${loaded.info.formatName} v${loaded.info.version}, ${loaded.entries.size} entries).",
                    LogLevel.SUCCESS
                )
            }
        }.onFailure { err ->
            appendLog("Failed to load sample: ${err.message}", LogLevel.ERROR)
        }
    }

    fun pickArchiveUri(uri: Uri, password: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val copied = repository.copyUriToWorkspace(uri)
                appendLog("Imported '${copied.name}' (${formatByteSize(copied.length())})", LogLevel.INFO)
                val loaded = ArchiveFile.loadFromFile(copied, password.ifEmpty { null })
                activeArchive = loaded
                activeArchiveFile = copied
                _opState.update {
                    it.copy(
                        selectedInputName = copied.name,
                        selectedInputPath = copied.absolutePath,
                        loadedInfo = loaded.info,
                        loadedEntries = loaded.entries,
                        statusText = "Loaded ${loaded.entries.size} entries"
                    )
                }
                appendLog(
                    "Parsed ${loaded.info.formatName} v${loaded.info.version}: ${loaded.entries.size} entries found.",
                    LogLevel.SUCCESS
                )
                refreshWorkspace()
            }.onFailure { err ->
                // Still keep file reference so user can retry with passphrase or inspect raw bytes
                _opState.update {
                    it.copy(
                        selectedInputName = repository.resolveDisplayName(uri) ?: "selected_file",
                        statusText = "Load failed"
                    )
                }
                appendLog("Archive error: ${err.message}", LogLevel.ERROR)
            }
        }
    }

    fun pickOutputTreeUri(uri: Uri) {
        selectedTreeUri = uri
        runCatching { repository.takePersistablePermission(uri) }
        val name = runCatching { repository.resolveDisplayName(uri) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "Selected SAF Folder"
        _opState.update { it.copy(selectedOutputName = name) }
        appendLog("Output folder set to: $name", LogLevel.INFO)
    }

    fun togglePauseResume() {
        val next = !pausedFlag.get()
        pausedFlag.set(next)
        _opState.update {
            it.copy(
                isPaused = next,
                statusText = if (next) "Paused" else "Running..."
            )
        }
        appendLog(if (next) "Operation paused." else "Operation resumed.", LogLevel.WARN)
    }

    fun cancelOperation() {
        cancelledFlag.set(true)
        pausedFlag.set(false)
        _opState.update { it.copy(isCancelled = true, isPaused = false, statusText = "Cancelling...") }
        appendLog("Cancel requested...", LogLevel.WARN)
    }

    private fun beginOperation(label: String) {
        activeJob?.cancel()
        pausedFlag.set(false)
        cancelledFlag.set(false)
        _opState.update {
            it.copy(
                isRunning = true,
                isPaused = false,
                isCancelled = false,
                progress = 0f,
                processedCount = 0,
                totalCount = 0,
                statusText = label
            )
        }
    }

    private fun finishOperation(finalStatus: String, success: Boolean) {
        pausedFlag.set(false)
        _opState.update {
            it.copy(
                isRunning = false,
                isPaused = false,
                progress = if (success && !cancelledFlag.get()) 1f else it.progress,
                statusText = finalStatus
            )
        }
        refreshWorkspace()
    }

    private fun exportIfNeeded(outFile: File) {
        val tree = selectedTreeUri ?: return
        val exported = runCatching { repository.exportFileToTree(outFile, tree) }.getOrDefault(false)
        if (exported) {
            appendLog("Exported '${outFile.name}' to selected SAF folder.", LogLevel.SUCCESS)
        } else {
            appendLog("Saved inside app workspace (${outFile.name}). SAF export skipped.", LogLevel.WARN)
        }
    }

    // --- 1. READ ARCHIVE ---
    fun runReadArchive(password: String) {
        activeJob?.cancel()
        beginOperation("Extracting archive...")
        activeJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val file = activeArchiveFile ?: repository.sampleArchiveFile.also {
                    repository.ensureSampleArchiveExists()
                }
                val firstBytes = file.readBytes()
                val ext = file.extension.lowercase()
                val isTencentPak = firstBytes.size > 45 && (ext == "pak" || ext == "obb")

                if (isTencentPak) {
                    appendLog("Detected Tencent PAK/OBB — using PAK engine (v${file.name})", LogLevel.INFO)
                    val pak = TencentPakFile(file, firstBytes)
                    val outDir = File(repository.unpackedDir, file.nameWithoutExtension)
                    val count = pak.readAll(
                        outDir = outDir,
                        password = password.ifEmpty { null },
                        onProgress = { processed, total, current ->
                            _opState.update {
                                it.copy(
                                    processedCount = processed,
                                    totalCount = total,
                                    progress = if (total > 0) processed.toFloat() / total else 1f,
                                    statusText = "Extracting $current"
                                )
                            }
                        },
                        onLog = { appendLog(it, LogLevel.INFO) },
                        isPaused = { pausedFlag.get() },
                        isCancelled = { cancelledFlag.get() }
                    )
                    if (cancelledFlag.get()) {
                        finishOperation("Cancelled ($count extracted)", false)
                    } else {
                        appendLog("Done! Extracted $count PAK entries to workspace/unpacked/${file.nameWithoutExtension}", LogLevel.SUCCESS)
                        finishOperation("Extracted $count files", true)
                    }
                    return@launch
                }

                val archive = ArchiveFile.loadFromFile(file, password.ifEmpty { null })
                activeArchive = archive
                _opState.update { it.copy(loadedInfo = archive.info, loadedEntries = archive.entries) }
                appendLog("Reading '${file.name}' (${archive.entries.size} entries)...", LogLevel.INFO)

                val outDir = File(repository.unpackedDir, file.nameWithoutExtension)
                val count = archive.readAll(
                    outDir = outDir,
                    password = password.ifEmpty { null },
                    onProgress = { processed, total, current ->
                        _opState.update {
                            it.copy(
                                processedCount = processed,
                                totalCount = total,
                                progress = if (total > 0) processed.toFloat() / total else 1f,
                                statusText = "Extracting $current"
                            )
                        }
                    },
                    onLog = { appendLog(it, LogLevel.INFO) },
                    isPaused = { pausedFlag.get() },
                    isCancelled = { cancelledFlag.get() }
                )
                if (cancelledFlag.get()) {
                    finishOperation("Cancelled ($count extracted)", false)
                } else {
                    appendLog("Done! Extracted $count entries to workspace/unpacked/${file.nameWithoutExtension}", LogLevel.SUCCESS)
                    finishOperation("Extracted $count files", true)
                }
            }.onFailure { err ->
                appendLog("Read failed: ${err.message}", LogLevel.ERROR)
                finishOperation("Error", false)
            }
        }
    }

    fun inspectEntryInEditor(entryName: String, password: String, openAsHex: Boolean, onReady: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val archive = activeArchive ?: ArchiveFile.loadFromFile(repository.sampleArchiveFile)
                val bytes = archive.readSingle(entryName, password.ifEmpty { null })
                    ?: throw IllegalStateException("Entry not found: $entryName")
                val outFile = File(repository.editedDir, entryName)
                outFile.parentFile?.mkdirs()
                outFile.writeBytes(bytes)
                if (openAsHex) {
                    activeHexFile = outFile
                    _hexFileName.value = outFile.name
                    _hexBytes.value = bytes
                } else {
                    activeTextFile = outFile
                    _textFileName.value = outFile.name
                    _textContent.value = bytes.decodeToString()
                }
                appendLog("Loaded '$entryName' into ${if (openAsHex) "Bytecode" else "Text"} Editor.", LogLevel.INFO)
                withContext(Dispatchers.Main) { onReady() }
            }.onFailure { err ->
                appendLog("Cannot open entry: ${err.message}", LogLevel.ERROR)
            }
        }
    }

    // --- 2. WRITE ARCHIVE ---
    fun runWriteArchive(
        format: ArchiveFormat,
        compress: Boolean,
        password: String,
        outputBaseName: String
    ) {
        beginOperation("Packing workspace...")
        activeJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val srcDir = if (repository.editedDir.walkTopDown().any { it.isFile }) {
                    repository.editedDir
                } else {
                    repository.unpackedDir
                }
                val cleanName = outputBaseName.trim().ifEmpty { "packed_bundle" }
                    .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val outFile = File(repository.outputDir, "$cleanName${format.extension}")
                appendLog("Packing '${srcDir.name}' -> '${outFile.name}'...", LogLevel.INFO)

                val count = RepackEngine.repack(
                    editDir = srcDir,
                    outFile = outFile,
                    format = format,
                    compress = compress,
                    password = password.ifEmpty { null },
                    onProgress = { processed, total, name ->
                        _opState.update {
                            it.copy(
                                processedCount = processed,
                                totalCount = total,
                                progress = if (total > 0) processed.toFloat() / total else 1f,
                                statusText = "Packing $name"
                            )
                        }
                    },
                    onLog = { appendLog(it, LogLevel.INFO) },
                    isPaused = { pausedFlag.get() },
                    isCancelled = { cancelledFlag.get() }
                )
                if (!cancelledFlag.get()) {
                    appendLog("Created ${outFile.name} ($count entries, ${formatByteSize(outFile.length())})", LogLevel.SUCCESS)
                    exportIfNeeded(outFile)
                    finishOperation("Packed $count files", true)
                } else {
                    finishOperation("Cancelled", false)
                }
            }.onFailure { err ->
                appendLog("Write failed: ${err.message}", LogLevel.ERROR)
                finishOperation("Error", false)
            }
        }
    }

    // --- 3. REBUILD ARCHIVE ---
    fun runRebuildArchive(readPassword: String, writePassword: String, compress: Boolean) {
        beginOperation("Rebuilding archive...")
        activeJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val srcFile = activeArchiveFile ?: repository.sampleArchiveFile
                val source = ArchiveFile.loadFromFile(srcFile, readPassword.ifEmpty { null })
                val outFile = File(repository.outputDir, "${srcFile.nameWithoutExtension}_rebuilt.astd")
                appendLog("Rebuilding '${srcFile.name}' with workspace overlay...", LogLevel.INFO)
                val count = RepackEngine.rebuildAll(
                    sourceArchive = source,
                    overlayDir = repository.editedDir,
                    outFile = outFile,
                    readPassword = readPassword.ifEmpty { null },
                    writePassword = writePassword.ifEmpty { null },
                    compress = compress,
                    onProgress = { processed, total, name ->
                        _opState.update {
                            it.copy(
                                processedCount = processed,
                                totalCount = total,
                                progress = if (total > 0) processed.toFloat() / total else 1f,
                                statusText = "Rebuilding $name"
                            )
                        }
                    },
                    onLog = { appendLog(it, LogLevel.INFO) },
                    isPaused = { pausedFlag.get() },
                    isCancelled = { cancelledFlag.get() }
                )
                if (!cancelledFlag.get()) {
                    appendLog("Rebuilt ${outFile.name} ($count entries, ${formatByteSize(outFile.length())})", LogLevel.SUCCESS)
                    exportIfNeeded(outFile)
                    finishOperation("Rebuilt $count files", true)
                } else {
                    finishOperation("Cancelled", false)
                }
            }.onFailure { err ->
                appendLog("Rebuild failed: ${err.message}", LogLevel.ERROR)
                finishOperation("Error", false)
            }
        }
    }

    // --- 4. PROTECT ARCHIVE ---
    fun runProtectArchive(mode: ProtectionMode, readPassword: String, writePassword: String) {
        beginOperation("Protecting archive...")
        activeJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                require(writePassword.isNotEmpty() || mode == ProtectionMode.BLOCK_PERMUTE) {
                    "Enter a passphrase or key for ${mode.label}."
                }
                val srcFile = activeArchiveFile ?: repository.sampleArchiveFile
                val source = ArchiveFile.loadFromFile(srcFile, readPassword.ifEmpty { null })
                val outFile = File(repository.outputDir, "${srcFile.nameWithoutExtension}_protected.astd")
                appendLog("Applying ${mode.label} to '${srcFile.name}'...", LogLevel.INFO)
                val count = RepackEngine.protectArchive(
                    sourceArchive = source,
                    outFile = outFile,
                    mode = mode,
                    readPassword = readPassword.ifEmpty { null },
                    writePassword = writePassword,
                    onProgress = { processed, total, name ->
                        _opState.update {
                            it.copy(
                                processedCount = processed,
                                totalCount = total,
                                progress = if (total > 0) processed.toFloat() / total else 1f,
                                statusText = "Securing $name"
                            )
                        }
                    },
                    onLog = { appendLog(it, LogLevel.INFO) },
                    isPaused = { pausedFlag.get() },
                    isCancelled = { cancelledFlag.get() }
                )
                if (!cancelledFlag.get()) {
                    appendLog("Protected ${outFile.name} with ${mode.label} ($count entries)", LogLevel.SUCCESS)
                    exportIfNeeded(outFile)
                    finishOperation("Protected $count files", true)
                } else {
                    finishOperation("Cancelled", false)
                }
            }.onFailure { err ->
                appendLog("Protect failed: ${err.message}", LogLevel.ERROR)
                finishOperation("Error", false)
            }
        }
    }

    // --- 5. CUSTOM ARCHIVE ---
    fun runCustomArchive(
        outputBaseName: String,
        version: Int,
        compressionLevel: Int,
        password: String,
        applyXor: Boolean,
        applyPermute: Boolean
    ) {
        beginOperation("Building custom archive...")
        activeJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val srcDir = repository.editedDir
                val cleanName = outputBaseName.trim().ifEmpty { "custom_bundle" }
                    .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val outFile = File(repository.outputDir, "$cleanName.astd")
                appendLog(
                    "Custom build: v$version, ZLIB lvl=$compressionLevel, XOR=$applyXor, Permute=$applyPermute",
                    LogLevel.INFO
                )
                val count = RepackEngine.repack(
                    editDir = srcDir,
                    outFile = outFile,
                    format = ArchiveFormat.ASTD,
                    version = version,
                    compress = compressionLevel > 0,
                    compressionLevel = compressionLevel,
                    password = password.ifEmpty { null },
                    applyXor = applyXor,
                    applyPermute = applyPermute,
                    onProgress = { processed, total, name ->
                        _opState.update {
                            it.copy(
                                processedCount = processed,
                                totalCount = total,
                                progress = if (total > 0) processed.toFloat() / total else 1f,
                                statusText = "Building $name"
                            )
                        }
                    },
                    onLog = { appendLog(it, LogLevel.INFO) },
                    isPaused = { pausedFlag.get() },
                    isCancelled = { cancelledFlag.get() }
                )
                if (!cancelledFlag.get()) {
                    appendLog("Custom archive ready: ${outFile.name} (${formatByteSize(outFile.length())})", LogLevel.SUCCESS)
                    exportIfNeeded(outFile)
                    finishOperation("Built $count files", true)
                } else {
                    finishOperation("Cancelled", false)
                }
            }.onFailure { err ->
                appendLog("Custom build failed: ${err.message}", LogLevel.ERROR)
                finishOperation("Error", false)
            }
        }
    }

    // --- 6 & 7. ASSET / ADVANCED CUSTOMIZER ---
    fun applyCustomizerProfile(
        profileName: String,
        compressionLevel: Int,
        paddingAlign: Int,
        checksumMode: String,
        includeTimestamp: Boolean,
        isAdvanced: Boolean
    ) {
        beginOperation("Applying $profileName profile...")
        activeJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val manifestFile = File(repository.editedDir, "manifest.json")
                manifestFile.parentFile?.mkdirs()
                val tsLine = if (includeTimestamp) ",\n  \"updatedAt\": ${System.currentTimeMillis()}" else ""
                val updatedJson = """
                    {
                      "bundle": "Archive Studio Bundle",
                      "profile": "$profileName",
                      "mode": "${if (isAdvanced) "advanced" else "standard"}",
                      "compressionLevel": $compressionLevel,
                      "paddingAlign": $paddingAlign,
                      "checksumMode": "$checksumMode"$tsLine
                    }
                """.trimIndent()
                manifestFile.writeText(updatedJson)
                activeTextFile = manifestFile
                _textFileName.value = manifestFile.name
                _textContent.value = updatedJson
                appendLog("Updated manifest.json ($profileName, align=${paddingAlign}B, $checksumMode)", LogLevel.INFO)
                delay(180)

                val outFile = File(
                    repository.outputDir,
                    if (isAdvanced) "advanced_custom.astd" else "asset_custom.astd"
                )
                val count = RepackEngine.repack(
                    editDir = repository.editedDir,
                    outFile = outFile,
                    format = ArchiveFormat.ASTD,
                    version = if (isAdvanced) 2 else 1,
                    compress = compressionLevel > 0,
                    compressionLevel = compressionLevel,
                    onProgress = { processed, total, name ->
                        _opState.update {
                            it.copy(
                                processedCount = processed,
                                totalCount = total,
                                progress = if (total > 0) processed.toFloat() / total else 1f,
                                statusText = "Applying to $name"
                            )
                        }
                    },
                    onLog = { appendLog(it, LogLevel.INFO) },
                    isPaused = { pausedFlag.get() },
                    isCancelled = { cancelledFlag.get() }
                )
                appendLog("Built ${outFile.name} ($count entries, ${formatByteSize(outFile.length())})", LogLevel.SUCCESS)
                finishOperation("Profile applied ($count files)", true)
            }.onFailure { err ->
                appendLog("Customizer failed: ${err.message}", LogLevel.ERROR)
                finishOperation("Error", false)
            }
        }
    }

    // --- 8. BYTECODE / HEX EDITOR ---
    fun openHexUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val file = repository.copyUriToWorkspace(uri)
                val bytes = file.readBytes().take(8192).toByteArray() // keep responsive in UI
                activeHexFile = file
                _hexFileName.value = file.name
                _hexBytes.value = bytes
                appendLog("Loaded '${file.name}' (${bytes.size} bytes shown in hex editor).", LogLevel.SUCCESS)
            }.onFailure { err ->
                appendLog("Hex load failed: ${err.message}", LogLevel.ERROR)
            }
        }
    }

    fun updateHexByte(offset: Int, newValue: Byte) {
        val current = _hexBytes.value.copyOf()
        if (offset in current.indices) {
            current[offset] = newValue
            _hexBytes.value = current
        }
    }

    fun saveHexFile() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val target = activeHexFile ?: File(repository.editedDir, _hexFileName.value)
                target.parentFile?.mkdirs()
                target.writeBytes(_hexBytes.value)
                val crc = CipherModule.crc32(_hexBytes.value).toString(16).uppercase()
                appendLog("Saved ${target.name} (${_hexBytes.value.size} B, CRC32=$crc)", LogLevel.SUCCESS)
                refreshWorkspace()
            }.onFailure { err ->
                appendLog("Hex save failed: ${err.message}", LogLevel.ERROR)
            }
        }
    }

    // --- 9. TEXT EDITOR ---
    fun openTextUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val file = repository.copyUriToWorkspace(uri)
                activeTextFile = file
                _textFileName.value = file.name
                _textContent.value = file.readText()
                appendLog("Opened '${file.name}' in Text Editor.", LogLevel.SUCCESS)
            }.onFailure { err ->
                appendLog("Text load failed: ${err.message}", LogLevel.ERROR)
            }
        }
    }

    fun updateTextContent(newText: String) {
        _textContent.value = newText
    }

    fun saveTextFile() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val target = activeTextFile ?: File(repository.editedDir, _textFileName.value)
                target.parentFile?.mkdirs()
                target.writeText(_textContent.value)
                appendLog("Saved '${target.name}' (${_textContent.value.length} chars).", LogLevel.SUCCESS)
                refreshWorkspace()
            }.onFailure { err ->
                appendLog("Text save failed: ${err.message}", LogLevel.ERROR)
            }
        }
    }

    // --- 10. VAULT ---
    fun encryptIntoVault(uri: Uri, password: String) {
        beginOperation("Encrypting to Vault...")
        activeJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                require(password.length >= 4) { "Passphrase must be at least 4 characters." }
                val imported = repository.copyUriToWorkspace(uri)
                val raw = imported.readBytes()
                _opState.update { it.copy(progress = 0.4f, statusText = "AES-256-CBC encrypting...") }
                delay(180)
                val encrypted = CipherModule.aesEncrypt(raw, password)
                val vaultFile = File(repository.vaultDir, "${imported.name}.avlt")
                vaultFile.writeBytes(encrypted)
                val sha = CipherModule.sha256Short(encrypted)
                appendLog("Vault stored '${vaultFile.name}' (${formatByteSize(encrypted.size.toLong())}, SHA=$sha)", LogLevel.SUCCESS)
                finishOperation("Encrypted to Vault", true)
            }.onFailure { err ->
                appendLog("Vault encrypt failed: ${err.message}", LogLevel.ERROR)
                finishOperation("Error", false)
            }
        }
    }

    fun decryptFromVault(fileName: String, password: String) {
        beginOperation("Decrypting from Vault...")
        activeJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                require(password.isNotEmpty()) { "Enter vault passphrase to decrypt." }
                val vaultFile = File(repository.vaultDir, fileName)
                require(vaultFile.exists()) { "Vault item missing: $fileName" }
                _opState.update { it.copy(progress = 0.45f, statusText = "Decrypting $fileName...") }
                delay(150)
                val plain = CipherModule.aesDecrypt(vaultFile.readBytes(), password)
                val restoredName = fileName.removeSuffix(".avlt")
                val outFile = File(repository.outputDir, restoredName)
                outFile.writeBytes(plain)
                appendLog("Decrypted -> workspace/output/$restoredName (${formatByteSize(plain.size.toLong())})", LogLevel.SUCCESS)
                exportIfNeeded(outFile)
                finishOperation("Decrypted $restoredName", true)
            }.onFailure { err ->
                appendLog("Vault decrypt failed: Check passphrase (${err.message})", LogLevel.ERROR)
                finishOperation("Decryption failed", false)
            }
        }
    }

    fun deleteVaultItem(fileName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            File(repository.vaultDir, fileName).delete()
            appendLog("Removed '$fileName' from Vault.", LogLevel.WARN)
            refreshWorkspace()
        }
    }

    // --- 11. CLEANUP ---
    fun deleteWorkspaceFolder(key: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val count = repository.clearFolder(key)
            appendLog("Cleared workspace/$key ($count files removed).", LogLevel.SUCCESS)
            if (key == "samples") {
                repository.ensureSampleArchiveExists()
            }
            refreshWorkspace()
        }
    }

    fun cleanTempFolders() {
        viewModelScope.launch(Dispatchers.IO) {
            val total = repository.clearFolder("unpacked") +
                repository.clearFolder("imports") +
                repository.clearFolder("output")
            appendLog("Cleaned temporary workspace folders ($total files removed).", LogLevel.SUCCESS)
            refreshWorkspace()
        }
    }

    fun regenerateDemoArchive() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.sampleArchiveFile.delete()
            repository.ensureSampleArchiveExists()
            loadSampleArchiveInternal(logLoaded = true)
            refreshWorkspace()
        }
    }
}
