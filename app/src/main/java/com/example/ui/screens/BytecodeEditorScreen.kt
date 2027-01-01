package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.archive.ArchiveOperationState
import com.example.data.archive.CipherModule
import com.example.data.archive.StudioTool
import com.example.ui.components.GlassActionButton
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonButton
import com.example.ui.components.NeonGradientBackground
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.ConsoleBg
import com.example.ui.theme.CosmicIndigo
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.HotPinkNeon
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletGlow

@Composable
fun BytecodeEditorScreen(
    fileName: String,
    bytes: ByteArray,
    opState: ArchiveOperationState,
    onBack: () -> Unit,
    onOpenFile: (android.net.Uri) -> Unit,
    onUpdateByte: (offset: Int, value: Byte) -> Unit,
    onSave: () -> Unit
) {
    val visual = toolVisualFor(StudioTool.BYTECODE_EDITOR)
    var editingOffset by remember { mutableStateOf<Int?>(null) }
    var hexInput by remember { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }

    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onOpenFile(uri)
    }

    val rows = remember(bytes) {
        (bytes.indices step 8).toList()
    }
    val crcHex = remember(bytes) {
        if (bytes.isEmpty()) "00000000" else "%08X".format(CipherModule.crc32(bytes))
    }
    val shaPreview = remember(bytes) {
        if (bytes.isEmpty()) "—" else CipherModule.sha256Short(bytes)
    }

    if (editingOffset != null) {
        val offset = editingOffset!!
        AlertDialog(
            onDismissRequest = { editingOffset = null },
            containerColor = CosmicIndigo,
            title = {
                Text(
                    "Edit Byte @ 0x%04X".format(offset),
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter a 2-digit hexadecimal value (00 to FF).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = {
                            hexInput = it.uppercase().filter { ch -> ch in '0'..'9' || ch in 'A'..'F' }.take(2)
                            inputError = null
                        },
                        label = { Text("Hex Value") },
                        singleLine = true,
                        isError = inputError != null,
                        colors = studioFieldColors(CyanNeon)
                    )
                    if (inputError != null) {
                        Text(inputError!!, color = HotPinkNeon, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsed = hexInput.toIntOrNull(16)
                    if (parsed == null || parsed !in 0..255) {
                        inputError = "Invalid hex byte"
                    } else {
                        onUpdateByte(offset, parsed.toByte())
                        editingOffset = null
                    }
                }) {
                    Text("Apply", color = CyanNeon, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingOffset = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    NeonGradientBackground(animateOrbs = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            StudioTopBar(
                title = StudioTool.BYTECODE_EDITOR.title,
                subtitle = fileName,
                badge = "HEX",
                accentColor = visual.accent,
                onBack = onBack
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                GlassCard(borderColor = visual.accent, contentPadding = PaddingValues(12.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text("SIZE", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Text("${bytes.size} B", fontFamily = JetBrainsMonoFamily, color = TextPrimary, fontSize = 12.sp)
                        }
                        Column {
                            Text("CRC32", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Text(crcHex, fontFamily = JetBrainsMonoFamily, color = CyanNeon, fontSize = 12.sp)
                        }
                        Column {
                            Text("SHA-256", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Text(shaPreview, fontFamily = JetBrainsMonoFamily, color = EmeraldSuccess, fontSize = 12.sp)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    GlassActionButton(
                        text = "Open File",
                        icon = Icons.Default.FolderOpen,
                        accent = CyanNeon,
                        onClick = { openLauncher.launch(arrayOf("*/*")) },
                        testTag = "hex_open_button",
                        modifier = Modifier.weight(1f)
                    )
                    NeonButton(
                        text = "Save Binary",
                        icon = Icons.Default.Save,
                        color1 = VioletGlow,
                        color2 = CyanNeon,
                        onClick = onSave,
                        testTag = "hex_save_button",
                        modifier = Modifier.weight(1f)
                    )
                }

                GlassCard(
                    borderColor = VioletGlow,
                    contentPadding = PaddingValues(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Text(
                            text = "Tap any byte cell to edit its hexadecimal value.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ConsoleBg)
                                .padding(8.dp)
                        ) {
                            items(rows, key = { it }) { rowStart ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "%04X".format(rowStart),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        color = HotPinkNeon,
                                        modifier = Modifier.width(36.dp)
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        for (i in 0 until 8) {
                                            val idx = rowStart + i
                                            if (idx < bytes.size) {
                                                val b = bytes[idx].toInt() and 0xFF
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(5.dp))
                                                        .background(if (b == 0) Color.White.copy(alpha = 0.05f) else CyanNeon.copy(alpha = 0.14f))
                                                        .border(0.5.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(5.dp))
                                                        .clickable {
                                                            hexInput = "%02X".format(b)
                                                            inputError = null
                                                            editingOffset = idx
                                                        }
                                                        .padding(vertical = 8.dp)
                                                ) {
                                                    Text(
                                                        text = "%02X".format(b),
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontSize = 10.sp,
                                                        color = if (b == 0) TextMuted else TextPrimary
                                                    )
                                                }
                                            } else {
                                                Spacer(Modifier.weight(1f))
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    val ascii = buildString {
                                        for (i in 0 until 8) {
                                            val idx = rowStart + i
                                            if (idx < bytes.size) {
                                                val c = bytes[idx].toInt() and 0xFF
                                                append(if (c in 32..126) c.toChar() else '.')
                                            }
                                        }
                                    }
                                    Text(
                                        text = ascii,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        color = EmeraldSuccess,
                                        modifier = Modifier.width(56.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (opState.statusText.isNotEmpty()) {
                    Text(
                        text = opState.logs.lastOrNull()?.message ?: "Ready • CRC32=$crcHex",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = CyanNeon,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
            }
        }
    }
}
