package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.archive.ArchiveFormat
import com.example.data.archive.ArchiveOperationState
import com.example.data.archive.ProtectionMode
import com.example.data.archive.StudioTool
import com.example.data.archive.formatByteSize
import com.example.ui.components.GlassActionButton
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonButton
import com.example.ui.components.NeonGradientBackground
import com.example.ui.components.StudioLogConsole
import com.example.ui.components.StudioProgressCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassWhite08
import com.example.ui.theme.HotPinkNeon
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletGlow

@Composable
fun OperationScreen(
    tool: StudioTool,
    state: ArchiveOperationState,
    onBack: () -> Unit,
    onPickFile: (android.net.Uri, String) -> Unit,
    onPickOutputTree: (android.net.Uri) -> Unit,
    onLoadSample: () -> Unit,
    onStartRead: (password: String) -> Unit,
    onStartWrite: (format: ArchiveFormat, compress: Boolean, password: String, outName: String) -> Unit,
    onStartRebuild: (readPassword: String, writePassword: String, compress: Boolean) -> Unit,
    onStartProtect: (mode: ProtectionMode, readPassword: String, writePassword: String) -> Unit,
    onStartCustom: (outName: String, version: Int, compressionLevel: Int, password: String, xor: Boolean, permute: Boolean) -> Unit,
    onTogglePause: () -> Unit,
    onCancel: () -> Unit,
    onClearLogs: () -> Unit,
    onInspectEntry: (name: String, password: String, asHex: Boolean) -> Unit
) {
    val visual = toolVisualFor(tool)
    var passphrase by remember { mutableStateOf("") }
    var readPassphrase by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var compress by remember { mutableStateOf(true) }
    var outputBaseName by remember {
        mutableStateOf(
            when (tool) {
                StudioTool.CUSTOM_ARCHIVE -> "custom_bundle"
                else -> "packed_bundle"
            }
        )
    }
    var selectedFormat by remember { mutableStateOf(ArchiveFormat.ASTD) }
    var protectionMode by remember { mutableStateOf(ProtectionMode.AES_CBC) }
    var customVersion by remember { mutableIntStateOf(2) }
    var compressionLevel by remember { mutableFloatStateOf(6f) }
    var applyXor by remember { mutableStateOf(false) }
    var applyPermute by remember { mutableStateOf(true) }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onPickFile(uri, readPassphrase.ifEmpty { passphrase })
    }

    val openTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onPickOutputTree(uri)
    }

    NeonGradientBackground(animateOrbs = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            StudioTopBar(
                title = tool.title,
                subtitle = tool.subtitle,
                badge = tool.badge,
                accentColor = visual.accent,
                onBack = onBack
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                // SAF Pickers card
                GlassCard(borderColor = visual.accent, contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "SOURCE & OUTPUT (SAF)",
                            style = MaterialTheme.typography.labelSmall,
                            color = visual.accent
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            GlassActionButton(
                                text = "Pick File",
                                icon = Icons.Default.FolderOpen,
                                accent = CyanNeon,
                                onClick = { openDocLauncher.launch(arrayOf("*/*")) },
                                testTag = "pick_file_button",
                                modifier = Modifier.weight(1f)
                            )
                            GlassActionButton(
                                text = "Output Folder",
                                icon = Icons.Default.CreateNewFolder,
                                accent = HotPinkNeon,
                                onClick = { openTreeLauncher.launch(null) },
                                testTag = "pick_folder_button",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GlassWhite08)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Input: ${state.selectedInputName.ifEmpty { "demo_bundle.astd" }}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Output: ${state.selectedOutputName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            GlassActionButton(
                                text = "Demo",
                                icon = Icons.Default.Science,
                                accent = AmberWarn,
                                onClick = onLoadSample,
                                testTag = "load_sample_button"
                            )
                        }
                    }
                }

                // Tool-specific configuration card
                GlassCard(borderColor = VioletGlow, contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "CONFIGURATION",
                            style = MaterialTheme.typography.labelSmall,
                            color = VioletGlow
                        )

                        if (tool == StudioTool.WRITE_ARCHIVE || tool == StudioTool.CUSTOM_ARCHIVE) {
                            OutlinedTextField(
                                value = outputBaseName,
                                onValueChange = { outputBaseName = it },
                                label = { Text("Output Archive Name") },
                                singleLine = true,
                                colors = studioFieldColors(CyanNeon),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("output_name_input")
                            )
                        }

                        if (tool == StudioTool.WRITE_ARCHIVE) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ArchiveFormat.entries.forEach { fmt ->
                                    FilterChip(
                                        selected = selectedFormat == fmt,
                                        onClick = { selectedFormat = fmt },
                                        label = { Text(fmt.extension.uppercase()) },
                                        colors = studioChipColors(HotPinkNeon)
                                    )
                                }
                            }
                        }

                        if (tool == StudioTool.PROTECT_ARCHIVE) {
                            Text(
                                text = "Protection Mode",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                ProtectionMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = protectionMode == mode,
                                        onClick = { protectionMode = mode },
                                        label = { Text(mode.label, maxLines = 1) },
                                        colors = studioChipColors(EmeraldSuccess)
                                    )
                                }
                            }
                            Text(
                                text = protectionMode.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }

                        if (tool == StudioTool.REBUILD_ARCHIVE || tool == StudioTool.PROTECT_ARCHIVE) {
                            OutlinedTextField(
                                value = readPassphrase,
                                onValueChange = { readPassphrase = it },
                                label = { Text("Input Passphrase (if encrypted)") },
                                singleLine = true,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                colors = studioFieldColors(VioletGlow),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        OutlinedTextField(
                            value = passphrase,
                            onValueChange = { passphrase = it },
                            label = {
                                Text(
                                    when (tool) {
                                        StudioTool.READ_ARCHIVE -> "Passphrase (if AES-CBC encrypted)"
                                        StudioTool.PROTECT_ARCHIVE -> "Protection Passphrase / Key"
                                        else -> "Optional AES-256-CBC Passphrase"
                                    }
                                )
                            },
                            singleLine = true,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle password visibility",
                                        tint = TextSecondary
                                    )
                                }
                            },
                            colors = studioFieldColors(visual.accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("passphrase_input")
                        )

                        if (tool == StudioTool.WRITE_ARCHIVE || tool == StudioTool.REBUILD_ARCHIVE) {
                            ToggleRow("ZLIB Compression", "Reduce binary footprint", compress) {
                                compress = it
                            }
                        }

                        if (tool == StudioTool.CUSTOM_ARCHIVE) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Format Version:", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                listOf(1, 2).forEach { v ->
                                    FilterChip(
                                        selected = customVersion == v,
                                        onClick = { customVersion = v },
                                        label = { Text("v$v") },
                                        colors = studioChipColors(AmberWarn)
                                    )
                                }
                            }
                            Column {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("ZLIB Level", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                    Text("${compressionLevel.toInt()}", fontFamily = JetBrainsMonoFamily, color = AmberWarn)
                                }
                                Slider(
                                    value = compressionLevel,
                                    onValueChange = { compressionLevel = it },
                                    valueRange = 0f..9f,
                                    steps = 8,
                                    colors = SliderDefaults.colors(
                                        thumbColor = AmberWarn,
                                        activeTrackColor = AmberWarn,
                                        inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                                    )
                                )
                            }
                            ToggleRow("Byte-XOR Transform", "Apply repeating key XOR pass", applyXor) {
                                applyXor = it
                            }
                            ToggleRow("Block Permutation", "Seeded 64-byte reversible shuffle", applyPermute) {
                                applyPermute = it
                            }
                        }
                    }
                }

                // Primary START + Pause/Resume/Cancel controls
                NeonButton(
                    text = if (state.isRunning) "RUNNING..." else "START ${tool.badge}",
                    icon = Icons.Default.PlayArrow,
                    enabled = !state.isRunning,
                    color1 = HotPinkNeon,
                    color2 = visual.accent,
                    testTag = "start_operation_button",
                    onClick = {
                        when (tool) {
                            StudioTool.READ_ARCHIVE -> onStartRead(passphrase)
                            StudioTool.WRITE_ARCHIVE -> onStartWrite(selectedFormat, compress, passphrase, outputBaseName)
                            StudioTool.REBUILD_ARCHIVE -> onStartRebuild(readPassphrase, passphrase, compress)
                            StudioTool.PROTECT_ARCHIVE -> onStartProtect(protectionMode, readPassphrase, passphrase)
                            StudioTool.CUSTOM_ARCHIVE -> onStartCustom(
                                outputBaseName, customVersion, compressionLevel.toInt(), passphrase, applyXor, applyPermute
                            )
                            else -> Unit
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    GlassActionButton(
                        text = if (state.isPaused) "Resume" else "Pause",
                        icon = if (state.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        accent = AmberWarn,
                        enabled = state.isRunning,
                        onClick = onTogglePause,
                        testTag = "pause_resume_button",
                        modifier = Modifier.weight(1f)
                    )
                    GlassActionButton(
                        text = "Cancel",
                        icon = Icons.Default.Cancel,
                        accent = CoralError,
                        enabled = state.isRunning,
                        onClick = onCancel,
                        testTag = "cancel_operation_button",
                        modifier = Modifier.weight(1f)
                    )
                }

                StudioProgressCard(
                    progress = state.progress,
                    processedCount = state.processedCount,
                    totalCount = state.totalCount,
                    statusText = state.statusText,
                    isRunning = state.isRunning,
                    isPaused = state.isPaused,
                    accentColor = visual.accent
                )

                // Loaded entry inspector on Read Archive
                if (tool == StudioTool.READ_ARCHIVE && state.loadedEntries.isNotEmpty()) {
                    GlassCard(borderColor = CyanNeon, contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "ARCHIVE ENTRIES (${state.loadedEntries.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanNeon
                            )
                            state.loadedEntries.take(20).forEach { entry ->
                                val isBin = entry.name.endsWith(".bin") || entry.name.endsWith(".dat")
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(GlassWhite08)
                                        .clickable { onInspectEntry(entry.name, passphrase, isBin) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isBin) Icons.Default.Code else Icons.Default.Description,
                                        contentDescription = null,
                                        tint = if (isBin) VioletGlow else CyanNeon,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${formatByteSize(entry.uncompressedSize)} • ${entry.compressionLabel}" +
                                                if (entry.encrypted) " • AES" else "",
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted
                                        )
                                    }
                                    Text(
                                        text = if (isBin) "HEX" else "EDIT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = visual.accent
                                    )
                                }
                            }
                        }
                    }
                }

                StudioLogConsole(
                    logs = state.logs,
                    onClear = onClearLogs
                )

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
internal fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = HotPinkNeon,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = Color.White.copy(alpha = 0.14f)
            )
        )
    }
}

@Composable
internal fun studioFieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accent,
    unfocusedBorderColor = Color.White.copy(alpha = 0.28f),
    focusedLabelColor = accent,
    unfocusedLabelColor = TextSecondary,
    cursorColor = accent,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary
)

@Composable
internal fun studioChipColors(accent: Color) = FilterChipDefaults.filterChipColors(
    selectedContainerColor = accent.copy(alpha = 0.25f),
    selectedLabelColor = Color.White,
    containerColor = Color.White.copy(alpha = 0.08f),
    labelColor = TextSecondary
)
