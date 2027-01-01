package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BuildCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.archive.ArchiveOperationState
import com.example.data.archive.StudioTool
import com.example.data.archive.WorkspaceFolderInfo
import com.example.data.archive.formatByteSize
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientBackground
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.HotPinkNeon
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletGlow

data class ToolVisual(val icon: ImageVector, val accent: Color)

fun toolVisualFor(tool: StudioTool): ToolVisual = when (tool) {
    StudioTool.READ_ARCHIVE -> ToolVisual(Icons.Default.Unarchive, CyanNeon)
    StudioTool.WRITE_ARCHIVE -> ToolVisual(Icons.Default.FolderZip, HotPinkNeon)
    StudioTool.REBUILD_ARCHIVE -> ToolVisual(Icons.Default.Sync, VioletGlow)
    StudioTool.PROTECT_ARCHIVE -> ToolVisual(Icons.Default.Security, EmeraldSuccess)
    StudioTool.CUSTOM_ARCHIVE -> ToolVisual(Icons.Default.BuildCircle, AmberWarn)
    StudioTool.ASSET_CUSTOMIZER -> ToolVisual(Icons.Default.Palette, HotPinkNeon)
    StudioTool.ADVANCED_CUSTOMIZER -> ToolVisual(Icons.Default.Tune, CyanNeon)
    StudioTool.BYTECODE_EDITOR -> ToolVisual(Icons.Default.Code, VioletGlow)
    StudioTool.TEXT_EDITOR -> ToolVisual(Icons.Default.EditNote, CyanNeon)
    StudioTool.VAULT -> ToolVisual(Icons.Default.Lock, EmeraldSuccess)
    StudioTool.CLEANUP -> ToolVisual(Icons.Default.CleaningServices, CoralError)
}

@Composable
fun HomeScreen(
    opState: ArchiveOperationState,
    folders: List<WorkspaceFolderInfo>,
    onToolSelected: (StudioTool) -> Unit
) {
    val totalWorkspaceBytes = folders.sumOf { it.sizeBytes }
    val totalWorkspaceFiles = folders.sumOf { it.fileCount }

    NeonGradientBackground(animateOrbs = true) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 158.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val previewPainter = if (LocalInspectionMode.current) {
                            painterResource(R.drawable.img_archive_emblem)
                        } else null
                        AsyncImage(
                            model = R.drawable.img_archive_emblem,
                            contentDescription = "Archive Studio emblem",
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .border(
                                    1.5.dp,
                                    Brush.linearGradient(listOf(CyanNeon, HotPinkNeon)),
                                    CircleShape
                                )
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ARCHIVE STUDIO",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    brush = Brush.horizontalGradient(listOf(CyanNeon, Color.White, HotPinkNeon))
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Binary Archive Suite • 11 Tools Ready",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    GlassCard(
                        borderColor = CyanNeon,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            MetricPill(
                                label = "ACTIVE ARCHIVE",
                                value = opState.selectedInputName.ifEmpty { "demo_bundle.astd" },
                                color = CyanNeon,
                                modifier = Modifier.weight(1.3f)
                            )
                            MetricPill(
                                label = "ENTRIES",
                                value = "${opState.loadedEntries.size}",
                                color = HotPinkNeon,
                                modifier = Modifier.weight(0.65f)
                            )
                            MetricPill(
                                label = "WORKSPACE",
                                value = "${formatByteSize(totalWorkspaceBytes)} ($totalWorkspaceFiles)",
                                color = EmeraldSuccess,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.DashboardCustomize,
                            contentDescription = null,
                            tint = HotPinkNeon,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "STUDIO MODULES",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            items(StudioTool.entries, key = { it.name }) { tool ->
                val visual = toolVisualFor(tool)
                GlassCard(
                    borderColor = visual.accent,
                    cornerRadius = 20.dp,
                    contentPadding = PaddingValues(14.dp),
                    testTag = "tool_card_${tool.name.lowercase()}",
                    onClick = { onToolSelected(tool) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(visual.accent.copy(alpha = 0.20f))
                                    .border(1.dp, visual.accent.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                            ) {
                                Icon(
                                    imageVector = visual.icon,
                                    contentDescription = tool.title,
                                    tint = visual.accent,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                            Text(
                                text = tool.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = visual.accent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(visual.accent.copy(alpha = 0.14f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Column {
                            Text(
                                text = tool.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = tool.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun MetricPill(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(end = 6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary.copy(alpha = 0.8f),
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
