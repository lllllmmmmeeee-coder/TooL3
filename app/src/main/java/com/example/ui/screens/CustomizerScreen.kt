package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.archive.ArchiveOperationState
import com.example.data.archive.StudioTool
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonButton
import com.example.ui.components.NeonGradientBackground
import com.example.ui.components.StudioLogConsole
import com.example.ui.components.StudioProgressCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.ConsoleBg
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.HotPinkNeon
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletGlow

@Composable
fun CustomizerScreen(
    isAdvanced: Boolean,
    state: ArchiveOperationState,
    onBack: () -> Unit,
    onApply: (profile: String, compression: Int, paddingAlign: Int, checksumMode: String, includeTimestamp: Boolean) -> Unit,
    onClearLogs: () -> Unit
) {
    val tool = if (isAdvanced) StudioTool.ADVANCED_CUSTOMIZER else StudioTool.ASSET_CUSTOMIZER
    val visual = toolVisualFor(tool)
    val profiles = if (isAdvanced) {
        listOf("Aligned-64", "Compact-Max", "Raw-Fast")
    } else {
        listOf("Standard", "Compact", "Balanced")
    }
    var selectedProfile by remember { mutableStateOf(profiles.first()) }
    var compressionLevel by remember { mutableFloatStateOf(if (isAdvanced) 8f else 6f) }
    var paddingAlign by remember { mutableIntStateOf(if (isAdvanced) 64 else 16) }
    var checksumMode by remember { mutableStateOf(if (isAdvanced) "SHA256" else "CRC32") }
    var includeTimestamp by remember { mutableStateOf(true) }

    val previewJson = remember(selectedProfile, compressionLevel, paddingAlign, checksumMode, includeTimestamp) {
        """
        {
          "bundle": "Archive Studio Bundle",
          "profile": "$selectedProfile",
          "mode": "${if (isAdvanced) "advanced" else "standard"}",
          "compressionLevel": ${compressionLevel.toInt()},
          "paddingAlign": $paddingAlign,
          "checksumMode": "$checksumMode",
          "includeTimestamp": $includeTimestamp
        }
        """.trimIndent()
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
                GlassCard(borderColor = visual.accent, contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("PROFILE PRESET", style = MaterialTheme.typography.labelSmall, color = visual.accent)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            profiles.forEach { profile ->
                                FilterChip(
                                    selected = selectedProfile == profile,
                                    onClick = {
                                        selectedProfile = profile
                                        when (profile) {
                                            "Compact", "Compact-Max" -> compressionLevel = 9f
                                            "Raw-Fast" -> compressionLevel = 0f
                                            "Aligned-64" -> paddingAlign = 64
                                            else -> compressionLevel = 6f
                                        }
                                    },
                                    label = { Text(profile) },
                                    colors = studioChipColors(visual.accent)
                                )
                            }
                        }

                        Column {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Compression Level", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                Text("${compressionLevel.toInt()}", fontFamily = JetBrainsMonoFamily, color = visual.accent)
                            }
                            Slider(
                                value = compressionLevel,
                                onValueChange = { compressionLevel = it },
                                valueRange = 0f..9f,
                                steps = 8,
                                colors = SliderDefaults.colors(
                                    thumbColor = visual.accent,
                                    activeTrackColor = visual.accent,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                                )
                            )
                        }

                        Text("Byte Alignment", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(8, 16, 32, 64).forEach { align ->
                                FilterChip(
                                    selected = paddingAlign == align,
                                    onClick = { paddingAlign = align },
                                    label = { Text("${align}B") },
                                    colors = studioChipColors(CyanNeon)
                                )
                            }
                        }

                        Text("Checksum Algorithm", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("CRC32", "SHA256").forEach { mode ->
                                FilterChip(
                                    selected = checksumMode == mode,
                                    onClick = { checksumMode = mode },
                                    label = { Text(mode) },
                                    colors = studioChipColors(HotPinkNeon)
                                )
                            }
                        }

                        ToggleRow(
                            title = "Embed Updated Timestamp",
                            subtitle = "Write Unix epoch into manifest.json",
                            checked = includeTimestamp
                        ) { includeTimestamp = it }
                    }
                }

                GlassCard(borderColor = VioletGlow, contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("MANIFEST PREVIEW", style = MaterialTheme.typography.labelSmall, color = VioletGlow)
                        Text(
                            text = previewJson,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = CyanNeon,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ConsoleBg)
                                .padding(12.dp)
                        )
                    }
                }

                NeonButton(
                    text = if (state.isRunning) "APPLYING..." else "APPLY & REBUILD",
                    icon = Icons.Default.AutoFixHigh,
                    enabled = !state.isRunning,
                    color1 = HotPinkNeon,
                    color2 = visual.accent,
                    testTag = "apply_customizer_button",
                    onClick = {
                        onApply(selectedProfile, compressionLevel.toInt(), paddingAlign, checksumMode, includeTimestamp)
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                StudioProgressCard(
                    progress = state.progress,
                    processedCount = state.processedCount,
                    totalCount = state.totalCount,
                    statusText = state.statusText,
                    isRunning = state.isRunning,
                    isPaused = state.isPaused,
                    accentColor = visual.accent
                )

                StudioLogConsole(logs = state.logs, onClear = onClearLogs, minHeight = 130.dp)
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
