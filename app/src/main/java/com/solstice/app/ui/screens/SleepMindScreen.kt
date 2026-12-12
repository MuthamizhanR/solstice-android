package com.solstice.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.solstice.app.domain.CircadianEngine
import com.solstice.app.ui.theme.LocalSolsticeColors
import com.solstice.app.viewmodel.SolsticeUiState
import kotlinx.coroutines.delay

@Composable
fun SleepMindScreen(
    state: SolsticeUiState,
    isTablet: Boolean,
    onLogSleep: (Float, Boolean, Int, Boolean, Int, String) -> Unit,
    onImportMoodUri: (Uri) -> Unit,
    onLogQuickMood: (Int, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportMoodUri(uri) }

    if (isTablet) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item { SleepRecoveryCard(state = state, onLogSleep = onLogSleep) }
                item { KnowledgeFocusCard(state = state) }
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    MoodDiarySyncCard(
                        state = state,
                        onOpenPicker = { filePicker.launch(arrayOf("*/*")) },
                        onLogQuickMood = onLogQuickMood
                    )
                }
            }
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { SleepRecoveryCard(state = state, onLogSleep = onLogSleep) }
            item { KnowledgeFocusCard(state = state) }
            item {
                MoodDiarySyncCard(
                    state = state,
                    onOpenPicker = { filePicker.launch(arrayOf("*/*")) },
                    onLogQuickMood = onLogQuickMood
                )
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }
}

@Composable
private fun SleepRecoveryCard(
    state: SolsticeUiState,
    onLogSleep: (Float, Boolean, Int, Boolean, Int, String) -> Unit
) {
    val ext = LocalSolsticeColors.current
    var hoursSlept by remember { mutableFloatStateOf(6.0f) }
    var isAllNighter by remember { mutableStateOf(false) }
    var nsdrDone by remember { mutableStateOf(false) }
    var nsdrRunning by remember { mutableStateOf(false) }
    var nsdrSeconds by remember { mutableIntStateOf(20 * 60) }

    LaunchedEffect(nsdrRunning, nsdrSeconds) {
        if (nsdrRunning && nsdrSeconds > 0) {
            delay(1000)
            nsdrSeconds -= 1
            if (nsdrSeconds == 0) {
                nsdrRunning = false
                nsdrDone = true
            }
        }
    }

    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bedtime, null, tint = ext.sleepViolet, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sleepmaxxing & All-Nighter Recovery", style = MaterialTheme.typography.titleLarge)
                    Text(state.circadian.sunsetCountdownLabel, style = MaterialTheme.typography.labelMedium, color = ext.looksGold)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("7-Day Sleep Debt", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = CircadianEngine.formatHoursMinutes(state.circadian.rollingDebt7dHours),
                            style = MaterialTheme.typography.headlineSmall,
                            color = if (state.circadian.isHighDebt) ext.painDanger else ext.sleepViolet
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Caffeine Cutoff", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "%02d:00".format(state.circadian.caffeineCutoffHour),
                            style = MaterialTheme.typography.headlineSmall,
                            color = ext.looksGold
                        )
                    }
                }
            }

            Text(
                text = state.circadian.recoveryGuidance,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // 20-Min NSDR Power-Nap Guided Timer
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ext.sleepViolet.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, ext.sleepViolet.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.SelfImprovement, null, tint = ext.sleepViolet, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("20-Min NSDR Deep Rest", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (nsdrRunning) {
                                "Breathe gently · %02d:%02d left".format(nsdrSeconds / 60, nsdrSeconds % 60)
                            } else "Window: 13:00–15:30 · Resets adenosine without grogginess",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (nsdrRunning) {
                                nsdrRunning = false
                            } else {
                                nsdrSeconds = 20 * 60
                                nsdrRunning = true
                            }
                        },
                        shape = CircleShape
                    ) {
                        Icon(if (nsdrRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (nsdrRunning) "Stop" else "Start")
                    }
                }
            }

            // Quick Log Last Night's Sleep
            Text(
                text = "Log Last Night: ${"%.1f".format(if (isAllNighter) 0f else hoursSlept)} hours",
                style = MaterialTheme.typography.titleMedium
            )
            Slider(
                value = if (isAllNighter) 0f else hoursSlept,
                onValueChange = {
                    isAllNighter = false
                    hoursSlept = it
                },
                valueRange = 0f..10f,
                steps = 19
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = isAllNighter, onCheckedChange = { isAllNighter = it })
                Text("I pulled an all-nighter (activate gentle recovery)", style = MaterialTheme.typography.bodyMedium)
            }
            Button(
                onClick = {
                    onLogSleep(
                        if (isAllNighter) 0f else hoursSlept,
                        isAllNighter,
                        state.circadian.caffeineCutoffHour,
                        nsdrDone,
                        10,
                        if (isAllNighter) "All-nighter shift" else "Logged via Solstice"
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Text("Save Sleep & Rebalance Today")
            }
        }
    }
}

@Composable
private fun KnowledgeFocusCard(state: SolsticeUiState) {
    val ext = LocalSolsticeColors.current
    val mode = state.circadian.recommendedFocusMode
    var timerRunning by remember { mutableStateOf(false) }
    var secondsLeft by remember(mode) { mutableIntStateOf(mode.workMinutes * 60) }

    LaunchedEffect(timerRunning, secondsLeft) {
        if (timerRunning && secondsLeft > 0) {
            delay(1000)
            secondsLeft -= 1
            if (secondsLeft == 0) timerRunning = false
        }
    }

    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Psychology, null, tint = ext.mindSky, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Knowledgemaxxing · ${mode.label}", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${mode.workMinutes}m focus / ${mode.breakMinutes}m break · Max ${mode.maxBlocks} blocks",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.mindSky
                    )
                }
            }
            Text(mode.guidance, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "%02d:%02d".format(secondsLeft / 60, secondsLeft % 60),
                    style = MaterialTheme.typography.displaySmall,
                    color = ext.mindSky
                )
                Button(
                    onClick = {
                        if (timerRunning) timerRunning = false else {
                            if (secondsLeft == 0) secondsLeft = mode.workMinutes * 60
                            timerRunning = true
                        }
                    },
                    shape = CircleShape
                ) {
                    Icon(if (timerRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (timerRunning) "Pause Sprint" else "Start ${mode.workMinutes}m Sprint")
                }
            }
        }
    }
}

@Composable
private fun MoodDiarySyncCard(
    state: SolsticeUiState,
    onOpenPicker: () -> Unit,
    onLogQuickMood: (Int, String) -> Unit
) {
    val ext = LocalSolsticeColors.current
    var selectedMood by remember { mutableIntStateOf(3) }
    var diaryNote by remember { mutableStateOf("") }

    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.WbTwilight, null, tint = ext.companionRose, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("F-Droid Mood Diary Connector", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Source: ${state.settings.connectedMoodApp}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.companionRose
                    )
                }
            }

            Text(
                text = "Import backups directly from Daily You, Pixels, StoryPad, Daylio CSV, or JSON/ZIP — or tap Share → Solstice inside your F-Droid mood diary app. Aria adapts her emotional care from your real entries.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = onOpenPicker,
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            ) {
                Icon(Icons.Rounded.FileUpload, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Import F-Droid Mood Diary Backup (JSON / CSV / ZIP)")
            }

            // Quick Native Mood Check-in
            Text("Or Quick Check-In Right Now", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1 to "1", 2 to "2", 3 to "3", 4 to "4", 5 to "5").forEach { (score, lbl) ->
                    FilterChip(
                        selected = selectedMood == score,
                        onClick = { selectedMood = score },
                        label = { Text(lbl) }
                    )
                }
            }
            OutlinedTextField(
                value = diaryNote,
                onValueChange = { diaryNote = it },
                label = { Text("How is your heart & energy right now?") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
            OutlinedButton(
                onClick = {
                    onLogQuickMood(selectedMood, diaryNote)
                    diaryNote = ""
                },
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape
            ) {
                Text("Save Mood Entry")
            }

            if (state.moodEntries.isNotEmpty()) {
                Text(
                    text = "Recent Synced Diary (${state.moodEntries.size} entries)",
                    style = MaterialTheme.typography.titleMedium
                )
                state.moodEntries.take(5).forEach { entry ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${entry.moodLabel} (${entry.moodScore}/5) · ${entry.dateKey}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.companionRose
                                )
                                Text(
                                    text = entry.sourceApp,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = entry.diaryText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3
                            )
                        }
                    }
                }
            }
        }
    }
}
