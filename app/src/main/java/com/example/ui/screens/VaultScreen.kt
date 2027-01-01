package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.archive.ArchiveOperationState
import com.example.data.archive.StudioTool
import com.example.data.archive.VaultItem
import com.example.data.archive.formatByteSize
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonButton
import com.example.ui.components.NeonGradientBackground
import com.example.ui.components.StudioLogConsole
import com.example.ui.components.StudioProgressCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassWhite08
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun VaultScreen(
    vaultItems: List<VaultItem>,
    state: ArchiveOperationState,
    onBack: () -> Unit,
    onEncryptUri: (android.net.Uri, String) -> Unit,
    onDecryptItem: (fileName: String, password: String) -> Unit,
    onDeleteItem: (fileName: String) -> Unit,
    onClearLogs: () -> Unit
) {
    val visual = toolVisualFor(StudioTool.VAULT)
    var passphrase by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val encryptPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onEncryptUri(uri, passphrase)
    }

    NeonGradientBackground(animateOrbs = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            StudioTopBar(
                title = StudioTool.VAULT.title,
                subtitle = "AES-256-CBC encrypted local vault",
                badge = "KEY",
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
                GlassCard(borderColor = EmeraldSuccess, contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("VAULT PASSPHRASE", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                        OutlinedTextField(
                            value = passphrase,
                            onValueChange = { passphrase = it },
                            label = { Text("Enter passphrase (min 4 chars)") },
                            singleLine = true,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle password",
                                        tint = TextSecondary
                                    )
                                }
                            },
                            colors = studioFieldColors(EmeraldSuccess),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vault_passphrase_input")
                        )
                        NeonButton(
                            text = "PICK & ENCRYPT FILE",
                            icon = Icons.Default.Lock,
                            color1 = EmeraldSuccess,
                            color2 = CyanNeon,
                            enabled = !state.isRunning && passphrase.length >= 4,
                            testTag = "vault_encrypt_button",
                            onClick = { encryptPicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                StudioProgressCard(
                    progress = state.progress,
                    processedCount = state.processedCount,
                    totalCount = state.totalCount,
                    statusText = state.statusText,
                    isRunning = state.isRunning,
                    isPaused = state.isPaused,
                    accentColor = EmeraldSuccess
                )

                GlassCard(borderColor = CyanNeon, contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "STORED FILES (${vaultItems.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanNeon
                        )
                        if (vaultItems.isEmpty()) {
                            Text(
                                text = "Vault is empty. Enter a passphrase above and pick a file to store it as an AES-256-CBC .avlt package.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        } else {
                            vaultItems.forEach { item ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(GlassWhite08)
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = EmeraldSuccess,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.fileName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${formatByteSize(item.sizeBytes)} • SHA ${item.sha256Preview}",
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDecryptItem(item.fileName, passphrase) },
                                        modifier = Modifier.testTag("vault_decrypt_${item.fileName}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LockOpen,
                                            contentDescription = "Decrypt ${item.fileName}",
                                            tint = CyanNeon
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteItem(item.fileName) },
                                        modifier = Modifier.testTag("vault_delete_${item.fileName}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete ${item.fileName}",
                                            tint = CoralError
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                StudioLogConsole(logs = state.logs, onClear = onClearLogs, minHeight = 120.dp)
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
