package com.solstice.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.solstice.app.data.db.MedicationEntity
import com.solstice.app.domain.FractureRehabEngine
import com.solstice.app.domain.PainGuardrailStatus
import com.solstice.app.domain.RehabPhase
import com.solstice.app.ui.theme.LocalSolsticeColors
import com.solstice.app.viewmodel.SolsticeUiState
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun RehabMedsScreen(
    state: SolsticeUiState,
    isTablet: Boolean,
    onToggleMedication: (MedicationEntity) -> Unit,
    onAddMedication: (String, String, String, String, Boolean, String) -> Unit,
    onDeleteMedication: (MedicationEntity) -> Unit,
    onLogRehabSession: (String, Boolean, Int, Int, Int, Int, Int, String) -> Unit,
    onUpdateRehabPhase: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddMedDialog by remember { mutableStateOf(false) }

    if (showAddMedDialog) {
        AddMedicationDialog(
            onDismiss = { showAddMedDialog = false },
            onSave = { name, type, dosage, time, withFood, notes ->
                onAddMedication(name, type, dosage, time, withFood, notes)
                showAddMedDialog = false
            }
        )
    }

    if (isTablet) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            LazyColumn(modifier = Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    FractureRehabCard(
                        state = state,
                        onLogRehabSession = onLogRehabSession,
                        onUpdateRehabPhase = onUpdateRehabPhase
                    )
                }
            }
            LazyColumn(modifier = Modifier.weight(0.9f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    MedicationTrackerCard(
                        medications = state.medications,
                        onToggleMedication = onToggleMedication,
                        onDeleteMedication = onDeleteMedication,
                        onOpenAddDialog = { showAddMedDialog = true }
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
            item {
                FractureRehabCard(
                    state = state,
                    onLogRehabSession = onLogRehabSession,
                    onUpdateRehabPhase = onUpdateRehabPhase
                )
            }
            item {
                MedicationTrackerCard(
                    medications = state.medications,
                    onToggleMedication = onToggleMedication,
                    onDeleteMedication = onDeleteMedication,
                    onOpenAddDialog = { showAddMedDialog = true }
                )
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }
}

@Composable
private fun FractureRehabCard(
    state: SolsticeUiState,
    onLogRehabSession: (String, Boolean, Int, Int, Int, Int, Int, String) -> Unit,
    onUpdateRehabPhase: (String) -> Unit
) {
    val ext = LocalSolsticeColors.current
    val currentPhase = RehabPhase.entries.find { it.id == state.settings.rehabPhase } ?: RehabPhase.EARLY_MOTION
    var isMicroFallback by remember(state.circadian.recentAllNighter) {
        mutableStateOf(state.circadian.recentAllNighter || state.circadian.rollingDebt7dHours >= 4f)
    }
    var painVasSlider by remember { mutableFloatStateOf(2f) }
    val painVas = painVasSlider.roundToInt()
    val guardrail = FractureRehabEngine.evaluatePainGuardrail(painVas)
    val exercises = remember(currentPhase, isMicroFallback) {
        FractureRehabEngine.exercisesFor(currentPhase, isMicroFallback)
    }
    val completedMap = remember(currentPhase, isMicroFallback) { mutableStateMapOf<String, Boolean>() }
    var activeTimerExerciseId by remember { mutableStateOf<String?>(null) }
    var timerSecondsLeft by remember { mutableIntStateOf(0) }

    LaunchedEffect(activeTimerExerciseId, timerSecondsLeft) {
        if (activeTimerExerciseId != null && timerSecondsLeft > 0) {
            delay(1000)
            timerSecondsLeft -= 1
            if (timerSecondsLeft == 0) {
                completedMap[activeTimerExerciseId!!] = true
                activeTimerExerciseId = null
            }
        }
    }

    val guardrailColor = when (guardrail) {
        PainGuardrailStatus.SAFE -> ext.painSafe
        PainGuardrailStatus.CAUTION -> ext.painCaution
        PainGuardrailStatus.HARD_STOP -> ext.painDanger
    }

    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Healing, null, tint = ext.healthMint, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Post-Fracture Physiotherapy",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${state.settings.fractureSite} · ${currentPhase.title} (${currentPhase.romTarget})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Phase selector chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(RehabPhase.entries) { phase ->
                    FilterChip(
                        selected = phase == currentPhase,
                        onClick = { onUpdateRehabPhase(phase.id) },
                        label = { Text(phase.weeksLabel) }
                    )
                }
            }

            // 5-Minute Post-All-Nighter Micro-Rehab Fallback Switch
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, ext.looksGold.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Exhausted / Post-All-Nighter Mode",
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.looksGold
                        )
                        Text(
                            text = "Switch to 5-min gentle micro-rehab (zero fracture load) so you never lose momentum.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = isMicroFallback, onCheckedChange = { isMicroFallback = it })
                }
            }

            // Pain VAS 0–10 Clinical Safety Guardrail
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = guardrailColor.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, guardrailColor.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (guardrail == PainGuardrailStatus.HARD_STOP) {
                                Icon(Icons.Rounded.Warning, null, tint = guardrailColor, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                text = guardrail.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = guardrailColor
                            )
                        }
                        Text(
                            text = "VAS $painVas / 10",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = guardrailColor
                        )
                    }
                    Slider(
                        value = painVasSlider,
                        onValueChange = { painVasSlider = it },
                        valueRange = 0f..10f,
                        steps = 9
                    )
                    Text(
                        text = guardrail.guidance,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Guided Exercise Checklist (disabled on HARD_STOP VAS >= 7)
            if (guardrail != PainGuardrailStatus.HARD_STOP) {
                exercises.forEach { ex ->
                    val done = completedMap[ex.id] == true
                    val isTiming = activeTimerExerciseId == ex.id
                    val effectiveHold = if (guardrail == PainGuardrailStatus.CAUTION) {
                        (ex.holdSeconds / 2).coerceAtLeast(3)
                    } else ex.holdSeconds

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { completedMap[ex.id] = !done }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (done) ext.healthMint else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ex.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                Text(ex.cue, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "${effectiveHold}s hold × ${ex.reps} reps",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.healthMint
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    activeTimerExerciseId = ex.id
                                    timerSecondsLeft = effectiveHold
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                                Text(if (isTiming) "${timerSecondsLeft}s" else "${effectiveHold}s")
                            }
                        }
                    }
                }

                val doneCount = exercises.count { completedMap[it.id] == true }
                Button(
                    onClick = {
                        onLogRehabSession(
                            currentPhase.id,
                            isMicroFallback,
                            painVas,
                            painVas,
                            doneCount.coerceAtLeast(1),
                            exercises.size,
                            if (isMicroFallback) 5 else 15,
                            if (isMicroFallback) "Completed gentle 5-min micro-rehab" else "Completed ${currentPhase.title}"
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Text("Save Rehab Session ($doneCount/${exercises.size} done)")
                }
            }
        }
    }
}

@Composable
private fun MedicationTrackerCard(
    medications: List<MedicationEntity>,
    onToggleMedication: (MedicationEntity) -> Unit,
    onDeleteMedication: (MedicationEntity) -> Unit,
    onOpenAddDialog: () -> Unit
) {
    val ext = LocalSolsticeColors.current
    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Medication, null, tint = ext.looksGold, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Medicines & Supplements",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${medications.count { it.takenToday }} of ${medications.size} taken today",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(onClick = onOpenAddDialog, shape = CircleShape) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }

            medications.forEach { med ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleMedication(med) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (med.takenToday) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = "Mark taken",
                            tint = if (med.takenToday) ext.healthMint else ext.looksGold,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${med.name} · ${med.dosage}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${med.scheduleTime} · ${if (med.withFood) "With food" else "Anytime"} · ${med.streakDays}d streak",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.looksGold
                            )
                            if (med.notes.isNotBlank()) {
                                Text(
                                    text = med.notes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { onDeleteMedication(med) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddMedicationDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Boolean, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var dosage by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("09:00") }
    var withFood by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Medicine or Supplement") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name (e.g. Omega-3, Calcium)") }, singleLine = true)
                OutlinedTextField(value = dosage, onValueChange = { dosage = it }, label = { Text("Dosage (e.g. 500 mg)") }, singleLine = true)
                OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("Schedule time (HH:mm)") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Purpose / notes") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = withFood, onCheckedChange = { withFood = it })
                    Text("Take with food")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, "MEDICATION", dosage, time, withFood, notes) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
