package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.archive.StudioTool
import com.example.ui.screens.BytecodeEditorScreen
import com.example.ui.screens.CleanupScreen
import com.example.ui.screens.CustomizerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OperationScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TextEditorScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.ArchiveStudioTheme
import com.example.ui.viewmodel.ArchiveStudioViewModel

object Routes {
    const val SPLASH = "splash"
    const val HOME = "home"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            ArchiveStudioTheme {
                ArchiveStudioApp()
            }
        }
    }
}

@Composable
fun ArchiveStudioApp(vm: ArchiveStudioViewModel = viewModel()) {
    val navController = rememberNavController()
    val opState by vm.opState.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val vaultItems by vm.vaultItems.collectAsStateWithLifecycle()
    val textFileName by vm.textFileName.collectAsStateWithLifecycle()
    val textContent by vm.textContent.collectAsStateWithLifecycle()
    val hexFileName by vm.hexFileName.collectAsStateWithLifecycle()
    val hexBytes by vm.hexBytes.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH,
        enterTransition = {
            fadeIn(animationSpec = tween(260)) + slideInHorizontally(
                animationSpec = tween(260),
                initialOffsetX = { it / 6 }
            )
        },
        exitTransition = {
            fadeOut(animationSpec = tween(200)) + slideOutHorizontally(
                animationSpec = tween(200),
                targetOffsetX = { -it / 10 }
            )
        },
        popEnterTransition = {
            fadeIn(animationSpec = tween(240)) + slideInHorizontally(
                animationSpec = tween(240),
                initialOffsetX = { -it / 8 }
            )
        },
        popExitTransition = {
            fadeOut(animationSpec = tween(200)) + slideOutHorizontally(
                animationSpec = tween(200),
                targetOffsetX = { it / 6 }
            )
        }
    ) {
        composable(Routes.SPLASH) {
            SplashScreen(
                onFinished = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.HOME) {
            HomeScreen(
                opState = opState,
                folders = folders,
                onToolSelected = { tool ->
                    vm.prepareTool(tool)
                    if (tool == StudioTool.CLEANUP || tool == StudioTool.VAULT) {
                        vm.refreshWorkspace()
                    }
                    navController.navigate(tool.route)
                }
            )
        }

        val standardOps = listOf(
            StudioTool.READ_ARCHIVE,
            StudioTool.WRITE_ARCHIVE,
            StudioTool.REBUILD_ARCHIVE,
            StudioTool.PROTECT_ARCHIVE,
            StudioTool.CUSTOM_ARCHIVE
        )

        standardOps.forEach { tool ->
            composable(tool.route) {
                OperationScreen(
                    tool = tool,
                    state = opState,
                    onBack = { navController.popBackStack() },
                    onPickFile = vm::pickArchiveUri,
                    onPickOutputTree = vm::pickOutputTreeUri,
                    onLoadSample = vm::loadSampleArchive,
                    onStartRead = vm::runReadArchive,
                    onStartWrite = vm::runWriteArchive,
                    onStartRebuild = vm::runRebuildArchive,
                    onStartProtect = vm::runProtectArchive,
                    onStartCustom = vm::runCustomArchive,
                    onTogglePause = vm::togglePauseResume,
                    onCancel = vm::cancelOperation,
                    onClearLogs = vm::clearLogs,
                    onInspectEntry = { entryName, password, asHex ->
                        vm.inspectEntryInEditor(entryName, password, asHex) {
                            val target = if (asHex) {
                                StudioTool.BYTECODE_EDITOR.route
                            } else {
                                StudioTool.TEXT_EDITOR.route
                            }
                            navController.navigate(target)
                        }
                    }
                )
            }
        }

        composable(StudioTool.ASSET_CUSTOMIZER.route) {
            CustomizerScreen(
                isAdvanced = false,
                state = opState,
                onBack = { navController.popBackStack() },
                onApply = { profile, comp, align, checksum, includeTs ->
                    vm.applyCustomizerProfile(profile, comp, align, checksum, includeTs, isAdvanced = false)
                },
                onClearLogs = vm::clearLogs
            )
        }

        composable(StudioTool.ADVANCED_CUSTOMIZER.route) {
            CustomizerScreen(
                isAdvanced = true,
                state = opState,
                onBack = { navController.popBackStack() },
                onApply = { profile, comp, align, checksum, includeTs ->
                    vm.applyCustomizerProfile(profile, comp, align, checksum, includeTs, isAdvanced = true)
                },
                onClearLogs = vm::clearLogs
            )
        }

        composable(StudioTool.BYTECODE_EDITOR.route) {
            BytecodeEditorScreen(
                fileName = hexFileName,
                bytes = hexBytes,
                opState = opState,
                onBack = { navController.popBackStack() },
                onOpenFile = vm::openHexUri,
                onUpdateByte = vm::updateHexByte,
                onSave = vm::saveHexFile
            )
        }

        composable(StudioTool.TEXT_EDITOR.route) {
            TextEditorScreen(
                fileName = textFileName,
                content = textContent,
                onBack = { navController.popBackStack() },
                onOpenFile = vm::openTextUri,
                onContentChange = vm::updateTextContent,
                onSave = vm::saveTextFile
            )
        }

        composable(StudioTool.VAULT.route) {
            VaultScreen(
                vaultItems = vaultItems,
                state = opState,
                onBack = { navController.popBackStack() },
                onEncryptUri = vm::encryptIntoVault,
                onDecryptItem = vm::decryptFromVault,
                onDeleteItem = vm::deleteVaultItem,
                onClearLogs = vm::clearLogs
            )
        }

        composable(StudioTool.CLEANUP.route) {
            CleanupScreen(
                folders = folders,
                state = opState,
                onBack = { navController.popBackStack() },
                onDeleteFolder = vm::deleteWorkspaceFolder,
                onCleanTemp = vm::cleanTempFolders,
                onRegenerateDemo = vm::regenerateDemoArchive,
                onClearLogs = vm::clearLogs
            )
        }
    }
}
