package com.keyforge.app

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.keyforge.app.ui.GeneratorViewModel
import com.keyforge.app.ui.screens.ConstraintsScreen
import com.keyforge.app.ui.screens.GeneratorScreen
import com.keyforge.app.ui.screens.HistorySheet
import com.keyforge.app.ui.screens.SettingsSheet
import com.keyforge.app.ui.theme.KeyForgeTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var clipboardClearJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val viewModel: GeneratorViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()

            fun copySecret(secret: String) {
                copySensitiveToClipboard(secret)
                val autoClearSec = state.settings.autoClearClipboardSeconds
                clipboardClearJob?.cancel()
                if (autoClearSec > 0) {
                    clipboardClearJob = scope.launch {
                        delay(autoClearSec * 1_000L)
                        clearClipboardIfMatches(secret)
                    }
                }
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val msg = if (autoClearSec > 0) {
                        "Password copied (clears in ${autoClearSec}s)"
                    } else {
                        "Password copied to clipboard"
                    }
                    snackbarHostState.showSnackbar(msg)
                }
            }

            KeyForgeTheme(
                themeMode = state.settings.themeMode,
                dynamicColor = state.settings.dynamicColor
            ) {
                if (state.showConstraintsScreen) {
                    BackHandler { viewModel.openConstraints(false) }
                    ConstraintsScreen(
                        initialConfig = state.config,
                        validate = viewModel::validateConfig,
                        onBack = { viewModel.openConstraints(false) },
                        onApply = { updated ->
                            viewModel.updateConfig { updated }
                            viewModel.openConstraints(false)
                        }
                    )
                } else {
                    GeneratorScreen(
                        state = state,
                        snackbarHostState = snackbarHostState,
                        onSelectMode = viewModel::selectMode,
                        onApplyProfile = viewModel::applyProfile,
                        onUpdateConfig = viewModel::updateConfig,
                        onRegenerate = { viewModel.regenerate(recordHistory = true) },
                        onCopy = ::copySecret,
                        onToggleMask = viewModel::toggleMask,
                        onOpenConstraints = { viewModel.openConstraints(true) },
                        onOpenHistory = { viewModel.openHistory(true) },
                        onOpenSettings = { viewModel.openSettings(true) },
                        onOpenSaveDialog = { viewModel.openSaveProfileDialog(true) },
                        onDismissSaveDialog = { viewModel.openSaveProfileDialog(false) },
                        onSaveProfile = viewModel::saveCurrentProfile,
                        onDeleteProfile = viewModel::deleteSavedProfile
                    )

                    if (state.showHistorySheet) {
                        HistorySheet(
                            history = state.sessionHistory,
                            onCopy = { secret ->
                                copySecret(secret)
                                viewModel.openHistory(false)
                            },
                            onClear = viewModel::clearSessionHistory,
                            onDismiss = { viewModel.openHistory(false) }
                        )
                    }

                    if (state.showSettingsSheet) {
                        SettingsSheet(
                            settings = state.settings,
                            onSelectTheme = viewModel::updateThemeMode,
                            onToggleDynamicColor = viewModel::updateDynamicColor,
                            onSelectAutoClear = viewModel::updateAutoClearSeconds,
                            onDismiss = { viewModel.openSettings(false) }
                        )
                    }
                }
            }
        }
    }

    private fun copySensitiveToClipboard(secret: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("KeyForge Password", secret).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
        }
        clipboard.setPrimaryClip(clip)
    }

    private fun clearClipboardIfMatches(secret: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val current = clipboard.primaryClip?.getItemAt(0)?.text?.toString()
        if (current == secret) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                clipboard.clearPrimaryClip()
            } else {
                clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
            }
        }
    }
}
