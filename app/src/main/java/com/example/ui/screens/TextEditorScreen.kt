package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.archive.StudioTool
import com.example.ui.components.GlassActionButton
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonButton
import com.example.ui.components.NeonGradientBackground
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.HotPinkNeon
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TextPrimary
import org.json.JSONObject

@Composable
fun TextEditorScreen(
    fileName: String,
    content: String,
    onBack: () -> Unit,
    onOpenFile: (android.net.Uri) -> Unit,
    onContentChange: (String) -> Unit,
    onSave: () -> Unit
) {
    val visual = toolVisualFor(StudioTool.TEXT_EDITOR)
    var statusBanner by remember { mutableStateOf("UTF-8 • Ready") }
    var statusColor by remember { mutableStateOf(EmeraldSuccess) }

    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            onOpenFile(uri)
            statusBanner = "Opened file from SAF"
            statusColor = CyanNeon
        }
    }

    val lineCount = remember(content) { content.count { it == '\n' } + 1 }

    NeonGradientBackground(animateOrbs = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            StudioTopBar(
                title = StudioTool.TEXT_EDITOR.title,
                subtitle = "$fileName • $lineCount lines • ${content.length} chars",
                badge = "TXT",
                accentColor = visual.accent,
                onBack = onBack
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    GlassActionButton(
                        text = "Open",
                        icon = Icons.Default.FolderOpen,
                        accent = CyanNeon,
                        onClick = { openLauncher.launch(arrayOf("text/*", "application/json", "*/*")) },
                        testTag = "text_open_button",
                        modifier = Modifier.weight(1f)
                    )
                    GlassActionButton(
                        text = "Format JSON",
                        icon = Icons.Default.DataObject,
                        accent = AmberWarn,
                        onClick = {
                            runCatching {
                                val formatted = JSONObject(content).toString(2)
                                onContentChange(formatted)
                                statusBanner = "Valid JSON formatted"
                                statusColor = EmeraldSuccess
                            }.onFailure { err ->
                                statusBanner = "JSON error: ${err.message?.take(48)}"
                                statusColor = CoralError
                            }
                        },
                        testTag = "format_json_button",
                        modifier = Modifier.weight(1f)
                    )
                }

                GlassCard(
                    borderColor = visual.accent,
                    contentPadding = PaddingValues(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = content,
                        onValueChange = {
                            onContentChange(it)
                            statusBanner = "Modified • Unsaved"
                            statusColor = AmberWarn
                        },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = TextPrimary
                        ),
                        colors = studioFieldColors(visual.accent),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("text_editor_field")
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusBanner,
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor,
                        modifier = Modifier.weight(1f)
                    )
                }

                NeonButton(
                    text = "SAVE TO WORKSPACE",
                    icon = Icons.Default.Save,
                    color1 = HotPinkNeon,
                    color2 = CyanNeon,
                    testTag = "text_save_button",
                    onClick = {
                        onSave()
                        statusBanner = "Saved '$fileName'"
                        statusColor = EmeraldSuccess
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                )
            }
        }
    }
}
