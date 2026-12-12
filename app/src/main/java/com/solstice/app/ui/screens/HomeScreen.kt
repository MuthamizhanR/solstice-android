package com.solstice.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.solstice.app.data.db.DailyHabitEntity
import com.solstice.app.domain.CircadianEngine
import com.solstice.app.ui.components.AriaAvatarPortrait
import com.solstice.app.ui.components.EvolutionTrendChart
import com.solstice.app.ui.components.PillarSummaryCard
import com.solstice.app.ui.theme.LocalSolsticeColors
import com.solstice.app.viewmodel.SolsticeUiState

@Composable
fun HomeScreen(
    state: SolsticeUiState,
    isTablet: Boolean,
    onNavigateToTab: (Int) -> Unit,
    onToggleHabit: (DailyHabitEntity) -> Unit,
    onOpenSettings: () -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalSolsticeColors.current
    val latestScan = state.scans.firstOrNull()
    val latestMood = state.moodEntries.firstOrNull()
    val medsTaken = state.medications.count { it.takenToday }
    val medsTotal = state.medications.size
    val lastRehab = state.rehabSessions.firstOrNull()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header: Golden Hour + Mood Sync + Theme & Settings
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.WbTwilight,
                            contentDescription = "Sunset",
                            tint = ext.looksGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = state.circadian.sunsetCountdownLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.looksGold
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Welcome back, ${state.settings.userName}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (state.darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle Light or Dark Theme",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings & NVIDIA NIM API Key",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Status Pills Row: Mood Diary Sync + NVIDIA NIM API Status
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.clickable { onNavigateToTab(3) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = ext.companionRose,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (latestMood != null) {
                                "Mood: ${latestMood.moodLabel} (${latestMood.moodScore}/5)"
                            } else {
                                "Connect F-Droid Mood Diary"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = if (state.settings.hasAnyAiKey) {
                        ext.healthMint.copy(alpha = 0.16f)
                    } else {
                        ext.looksGold.copy(alpha = 0.16f)
                    },
                    modifier = Modifier.clickable { onOpenSettings() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (state.settings.hasAnyAiKey) ext.healthMint else ext.looksGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = when {
                                state.settings.geminiKeyPool.isNotEmpty() -> "Gemini Fast Active"
                                state.settings.hasAnyNimKey -> "NIM Ready (${state.settings.nimKeyPool.size} keys)"
                                else -> "Sign in & Add AI Key"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.settings.hasAnyAiKey) ext.healthMint else ext.looksGold
                        )
                    }
                }
            }
        }

        // Hero Companion Card ("Aria")
        item {
            val ariaMessage = when {
                state.circadian.recentAllNighter ->
                    "You survived a brutal all-nighter. Zero pressure today—let's hydrate, do 5 mins of gentle fracture mobility, and catch the golden hour sunset together."
                state.isLowMoodStreak ->
                    "I noticed your mood diary has been heavy these past days. You don't have to carry everything alone—one tiny step today is more than enough."
                else ->
                    "I'm right here with you. Let's protect your sleep anchor, take care of your healing fracture, and watch your vitality climb day by day."
            }

            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, ext.companionRose.copy(alpha = 0.32f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    ext.twilightGradientStart,
                                    MaterialTheme.colorScheme.surfaceContainer
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AriaAvatarPortrait(
                            avatar = state.settings.selectedAvatar,
                            size = 74.dp
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Aria",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = ext.companionRose.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = state.settings.selectedAvatar.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ext.companionRose,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = ariaMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onNavigateToTab(4) },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Text("Talk to Aria", style = MaterialTheme.typography.labelLarge)
                                }
                                Button(
                                    onClick = { onNavigateToTab(1) },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Rounded.CameraAlt, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Daily Scan", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Four Life-Maxxing Pillars (4-column strip on tablet, 2x2 grid on mobile)
        item {
            val looksStat = latestScan?.let { "${it.compositeScore}/100" } ?: "Ready"
            val looksSub = latestScan?.let { "Skin ${it.skinClarity} · Posture ${it.facialSymmetryPosture}" }
                ?: "Capture daily photo for VLM score"
            val healthStat = "$medsTaken/$medsTotal Meds"
            val healthSub = lastRehab?.let { "Last rehab VAS ${it.painVasAfter}/10" }
                ?: "Fracture physio + 5m fallback ready"
            val sleepStat = CircadianEngine.formatHoursMinutes(state.circadian.rollingDebt7dHours)
            val sleepSub = if (state.circadian.recentAllNighter) "All-Nighter Recovery" else "7d Sleep Debt"
            val mindStat = state.circadian.recommendedFocusMode.label.substringBefore(" ")
            val mindSub = "${state.circadian.recommendedFocusMode.workMinutes}m sprint · ${state.circadian.recommendedFocusMode.maxBlocks} blocks max"

            if (isTablet) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PillarSummaryCard("Looksmaxxing", looksStat, looksSub, ext.looksGold, Icons.Rounded.FaceRetouchingNatural, { onNavigateToTab(1) }, Modifier.weight(1f))
                    PillarSummaryCard("Health & Rehab", healthStat, healthSub, ext.healthMint, Icons.Rounded.Healing, { onNavigateToTab(2) }, Modifier.weight(1f))
                    PillarSummaryCard("Sleepmaxxing", sleepStat, sleepSub, ext.sleepViolet, Icons.Rounded.Bedtime, { onNavigateToTab(3) }, Modifier.weight(1f))
                    PillarSummaryCard("Knowledgemax", mindStat, mindSub, ext.mindSky, Icons.Rounded.Psychology, { onNavigateToTab(3) }, Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PillarSummaryCard("Looksmaxxing", looksStat, looksSub, ext.looksGold, Icons.Rounded.FaceRetouchingNatural, { onNavigateToTab(1) }, Modifier.weight(1f))
                        PillarSummaryCard("Health & Rehab", healthStat, healthSub, ext.healthMint, Icons.Rounded.Healing, { onNavigateToTab(2) }, Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PillarSummaryCard("Sleepmaxxing", sleepStat, sleepSub, ext.sleepViolet, Icons.Rounded.Bedtime, { onNavigateToTab(3) }, Modifier.weight(1f))
                        PillarSummaryCard("Knowledgemax", mindStat, mindSub, ext.mindSky, Icons.Rounded.Psychology, { onNavigateToTab(3) }, Modifier.weight(1f))
                    }
                }
            }
        }

        // Right Now Adaptive Micro-Actions
        item {
            Text(
                text = "Right Now — Gentle Turnaround Actions",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.habits.forEach { habit ->
                    val accent = when (habit.pillar) {
                        "LOOKS" -> ext.looksGold
                        "HEALTH" -> ext.healthMint
                        "SLEEP" -> ext.sleepViolet
                        else -> ext.mindSky
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleHabit(habit) },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (habit.completedToday) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = "Complete habit",
                                tint = if (habit.completedToday) ext.healthMint else accent,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = habit.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = habit.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = accent.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "${habit.durationMinutes}m",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Institutional Evolution Trend Chart (Scans or Sleep Recovery)
        item {
            val scanPoints = state.scans.take(7).reversed().mapIndexed { idx, s ->
                "S${idx + 1}" to s.compositeScore.toFloat()
            }
            val sleepPoints = state.sleepLogs.take(7).reversed().mapIndexed { idx, s ->
                "D${idx + 1}" to (s.hoursSlept * 12.5f).coerceIn(0f, 100f)
            }
            val chartPoints = if (scanPoints.size >= 2) scanPoints else sleepPoints
            val chartTitle = if (scanPoints.size >= 2) {
                "Looks & Vitality Evolution (Daily Camera Scans)"
            } else {
                "Circadian Recovery Vitality Index (Recent Days)"
            }
            EvolutionTrendChart(
                title = chartTitle,
                points = chartPoints,
                lineColor = ext.looksGold,
                unitSuffix = ""
            )
            Spacer(Modifier.height(64.dp))
        }
    }
}
