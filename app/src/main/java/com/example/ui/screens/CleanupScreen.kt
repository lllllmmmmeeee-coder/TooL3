package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.archive.ArchiveOperationState
import com.example.data.archive.StudioTool
import com.example.data.archive.WorkspaceFolderInfo
import com.example.data.archive.formatByteSize
import com.example.ui.components.GlassActionButton
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonButton
import com.example.ui.components.NeonGradientBackground
import com.example.ui.components.StudioLogConsole
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralError
import com.example.ui.theme.CosmicIndigo
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.HotPinkNeon
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CleanupScreen(
    folders: List<WorkspaceFolderInfo>,
    state: ArchiveOperationState,
    onBack: () -> Unit,
    onDeleteFolder: (String) -> Unit,
    onCleanTemp: () -> Unit,
    onRegenerateDemo: () -> Unit,
    onClearLogs: () -> Unit
) {
    val visual = toolVisualFor(StudioTool.CLEANUP)
    var pendingDelete by remember { mutableStateOf<WorkspaceFolderInfo?>(null) }
    val totalBytes = folders.sumOf { it.sizeBytes }.coerceAtLeast(1L)
    val totalFiles = folders.sumOf { it.fileCount }

    if (pendingDelete != null) {
        val folder = pendingDelete!!
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = CosmicIndigo,
            title = { Text("Clear ${folder.title}?", color = TextPrimary) },
            text = {
                Text(
                    "This will permanently delete ${folder.fileCount} file(s) (${formatByteSize(folder.sizeBytes)}) from ${folder.pathLabel}.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteFolder(folder.key)
                    pendingDelete = null
                }) {
                    Text("Delete", color = CoralError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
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
                title = StudioTool.CLEANUP.title,
                subtitle = "Manage workspace folders & cache",
                badge = "DISK",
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
                GlassCard(borderColor = CyanNeon, contentPadding = PaddingValues(16.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text("TOTAL WORKSPACE", style = MaterialTheme.typography.labelSmall, color = CyanNeon)
                            Text(
                                text = formatByteSize(folders.sumOf { it.sizeBytes }),
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = "$totalFiles files",
                            fontFamily = JetBrainsMonoFamily,
                            color = HotPinkNeon
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    NeonButton(
                        text = "CLEAN TEMP",
                        icon = Icons.Default.CleaningServices,
                        color1 = CoralError,
                        color2 = HotPinkNeon,
                        testTag = "clean_temp_button",
                        onClick = onCleanTemp,
                        modifier = Modifier.weight(1f)
                    )
                    GlassActionButton(
                        text = "Reset Demo",
                        icon = Icons.Default.Refresh,
                        accent = EmeraldSuccess,
                        onClick = onRegenerateDemo,
                        testTag = "reset_demo_button",
                        modifier = Modifier.weight(0.85f)
                    )
                }

                folders.forEach { folder ->
                    val ratio = folder.sizeBytes.toFloat() / totalBytes.toFloat()
                    val accent = if (folder.isProtected) AmberWarn else CoralError
                    GlassCard(
                        borderColor = if (folder.isProtected) AmberWarn else CyanNeon.copy(alpha = 0.7f),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(accent.copy(alpha = 0.16f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(folder.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        text = "${folder.fileCount} files • ${formatByteSize(folder.sizeBytes)}",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                                IconButton(
                                    onClick = { pendingDelete = folder },
                                    enabled = folder.fileCount > 0,
                                    modifier = Modifier.testTag("delete_folder_${folder.key}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteForever,
                                        contentDescription = "Delete ${folder.title}",
                                        tint = if (folder.fileCount > 0) CoralError else TextMuted
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = { ratio.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = accent,
                                trackColor = Color.White.copy(alpha = 0.12f),
                                strokeCap = StrokeCap.Round
                            )
                        }
                    }
                }

                StudioLogConsole(logs = state.logs, onClear = onClearLogs, minHeight = 120.dp)
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
