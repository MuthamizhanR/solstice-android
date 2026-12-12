package com.solstice.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.solstice.app.ui.screens.CompanionScreen
import com.solstice.app.ui.screens.SettingsDialog
import com.solstice.app.ui.theme.SolsticeTheme
import com.solstice.app.viewmodel.SolsticeViewModel

/**
 * Pure, focused AI Girlfriend WhatsApp foundation — zero extra tabs or distractions,
 * responsive and centered cleanly on both phones and wide tablets.
 */
@Composable
fun SolsticeApp(viewModel: SolsticeViewModel) {
    val state by viewModel.uiState.collectAsState()
    var showSettings by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    SolsticeTheme(darkTheme = state.darkTheme) {
        if (showSettings) {
            SettingsDialog(
                settings = state.settings,
                onDismiss = { showSettings = false },
                onSave = viewModel::updateSettings,
                onTestNimConnection = viewModel::testNimConnection,
                onSyncDriveApi = viewModel::syncEncryptedVaultToDriveApi,
                onGoogleAccountSelected = viewModel::setGoogleAccount
            )
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.surface,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                CompanionScreen(
                    state = state,
                    onSendMessage = viewModel::sendMessageToAria,
                    onOpenSettings = { showSettings = true },
                    onToggleTheme = viewModel::toggleDarkTheme,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 840.dp)
                )
            }
        }
    }
}
