package com.solstice.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.solstice.app.ui.screens.CompanionScreen
import com.solstice.app.ui.screens.HomeScreen
import com.solstice.app.ui.screens.RehabMedsScreen
import com.solstice.app.ui.screens.SanctuaryFeedScreen
import com.solstice.app.ui.screens.ScanScreen
import com.solstice.app.ui.screens.SettingsDialog
import com.solstice.app.ui.screens.SleepMindScreen
import com.solstice.app.ui.theme.SolsticeTheme
import com.solstice.app.viewmodel.SolsticeViewModel

private data class SolsticeDestination(
    val index: Int,
    val label: String,
    val icon: ImageVector
)

private val SolsticeDestinations = listOf(
    SolsticeDestination(0, "Today", Icons.Rounded.Home),
    SolsticeDestination(1, "Scan", Icons.Rounded.CameraAlt),
    SolsticeDestination(2, "Rehab", Icons.Rounded.Healing),
    SolsticeDestination(3, "Diary", Icons.Rounded.AutoAwesome),
    SolsticeDestination(4, "Aria", Icons.Rounded.Favorite)
)

@Composable
fun SolsticeApp(viewModel: SolsticeViewModel) {
    val state by viewModel.uiState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var diarySubTab by remember { mutableIntStateOf(0) } // 0 = Mood Diary & Sleep, 1 = Sanctuary Feed, BitChord & Vault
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

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isTablet = maxWidth >= 720.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.surface,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!isTablet) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                            SolsticeDestinations.forEach { dest ->
                                NavigationBarItem(
                                    selected = selectedTab == dest.index,
                                    onClick = { selectedTab = dest.index },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label, style = MaterialTheme.typography.labelMedium) }
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (!isTablet && selectedTab == 0) {
                        FloatingActionButton(
                            onClick = { selectedTab = 1 },
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = "Quick Daily Scan")
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isTablet) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            header = {
                                FloatingActionButton(
                                    onClick = { selectedTab = 1 },
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ) {
                                    Icon(Icons.Rounded.CameraAlt, contentDescription = "Daily Scan")
                                }
                            }
                        ) {
                            SolsticeDestinations.forEach { dest ->
                                NavigationRailItem(
                                    selected = selectedTab == dest.index,
                                    onClick = { selectedTab = dest.index },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label) }
                                )
                            }
                        }
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        when (selectedTab) {
                            0 -> {
                                if (isTablet) {
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        HomeScreen(
                                            state = state,
                                            isTablet = true,
                                            onNavigateToTab = { selectedTab = it },
                                            onToggleHabit = viewModel::toggleHabit,
                                            onOpenSettings = { showSettings = true },
                                            onToggleTheme = viewModel::toggleDarkTheme,
                                            modifier = Modifier.weight(0.58f)
                                        )
                                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                        CompanionScreen(
                                            state = state,
                                            onSendMessage = viewModel::sendMessageToAria,
                                            onSelectAvatar = viewModel::selectAvatar,
                                            compactDock = true,
                                            modifier = Modifier.weight(0.42f)
                                        )
                                    }
                                } else {
                                    HomeScreen(
                                        state = state,
                                        isTablet = false,
                                        onNavigateToTab = { selectedTab = it },
                                        onToggleHabit = viewModel::toggleHabit,
                                        onOpenSettings = { showSettings = true },
                                        onToggleTheme = viewModel::toggleDarkTheme
                                    )
                                }
                            }
                            1 -> ScanScreen(
                                state = state,
                                isTablet = isTablet,
                                onPhotoCaptured = viewModel::analyzeCapturedPhoto
                            )
                            2 -> RehabMedsScreen(
                                state = state,
                                isTablet = isTablet,
                                onToggleMedication = viewModel::toggleMedicationTaken,
                                onAddMedication = viewModel::addMedication,
                                onDeleteMedication = viewModel::deleteMedication,
                                onLogRehabSession = viewModel::logRehabSession,
                                onUpdateRehabPhase = { phaseId ->
                                    viewModel.updateSettings { it.copy(rehabPhase = phaseId) }
                                }
                            )
                            3 -> {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        FilterChip(
                                            selected = diarySubTab == 0,
                                            onClick = { diarySubTab = 0 },
                                            label = { Text("Mood Diary & Sleep") }
                                        )
                                        FilterChip(
                                            selected = diarySubTab == 1,
                                            onClick = { diarySubTab = 1 },
                                            label = { Text("Feed, BitChord & Drive Vault") }
                                        )
                                    }
                                    if (diarySubTab == 0) {
                                        SleepMindScreen(
                                            state = state,
                                            isTablet = isTablet,
                                            onLogSleep = viewModel::logSleep,
                                            onImportMoodUri = viewModel::importMoodDiaryUri,
                                            onLogQuickMood = viewModel::logQuickMood,
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        SanctuaryFeedScreen(
                                            state = state,
                                            onImportPhotoMemory = viewModel::importGooglePhotoToMemory,
                                            onLogSanctuarySearch = viewModel::logSanctuaryThoughtOrSearch,
                                            onToggleLike = viewModel::toggleFeedLike,
                                            onExportEncryptedVault = viewModel::exportEncryptedVaultToUri,
                                            onRestoreEncryptedVault = viewModel::restoreEncryptedVaultFromUri,
                                            onSyncMoodiaryMcp = viewModel::syncMoodiaryLocalMcp,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            4 -> CompanionScreen(
                                state = state,
                                onSendMessage = viewModel::sendMessageToAria,
                                onSelectAvatar = viewModel::selectAvatar
                            )
                        }
                    }
                }
            }
        }
    }
}
