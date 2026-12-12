package com.solstice.app.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.solstice.app.SolsticeApplication
import com.solstice.app.data.db.BodyScanEntity
import com.solstice.app.data.db.CompanionMessageEntity
import com.solstice.app.data.db.DailyHabitEntity
import com.solstice.app.data.db.FeedPostEntity
import com.solstice.app.data.db.MedicationEntity
import com.solstice.app.data.db.MemoryNodeEntity
import com.solstice.app.data.db.MoodDiaryEntryEntity
import com.solstice.app.data.db.MusicTrackEntity
import com.solstice.app.data.db.RehabSessionEntity
import com.solstice.app.data.db.SleepLogEntity
import com.solstice.app.data.prefs.AriaAvatar
import com.solstice.app.data.prefs.UserProfileSettings
import com.solstice.app.domain.CircadianEngine
import com.solstice.app.domain.CircadianSummary
import com.solstice.app.domain.CouncilEngine
import com.solstice.app.domain.EncryptedDriveVault
import com.solstice.app.domain.MemoryVaultEngine
import com.solstice.app.domain.MoodDiaryImporter
import com.solstice.app.domain.MoodiaryMcpConnector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

data class SolsticeUiState(
    val settings: UserProfileSettings = UserProfileSettings(),
    val darkTheme: Boolean = true,
    val scans: List<BodyScanEntity> = emptyList(),
    val medications: List<MedicationEntity> = emptyList(),
    val rehabSessions: List<RehabSessionEntity> = emptyList(),
    val sleepLogs: List<SleepLogEntity> = emptyList(),
    val moodEntries: List<MoodDiaryEntryEntity> = emptyList(),
    val companionMessages: List<CompanionMessageEntity> = emptyList(),
    val habits: List<DailyHabitEntity> = emptyList(),
    val memories: List<MemoryNodeEntity> = emptyList(),
    val musicTracks: List<MusicTrackEntity> = emptyList(),
    val feedPosts: List<FeedPostEntity> = emptyList(),
    val circadian: CircadianSummary = CircadianEngine.analyze(emptyList(), null, 23, 18, 15),
    val isLowMoodStreak: Boolean = false,
    val isAnalyzingScan: Boolean = false,
    val isAriaTyping: Boolean = false,
    val statusBanner: String? = null
)

class SolsticeViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SolsticeApplication
    private val dao = app.database.dao()
    private val prefs = app.preferences
    private val nim = app.nimClient

    private val _darkTheme = MutableStateFlow(true)
    private val _isAnalyzingScan = MutableStateFlow(false)
    private val _isAriaTyping = MutableStateFlow(false)
    private val _statusBanner = MutableStateFlow<String?>(null)

    private val coreDbFlow = combine(
        dao.observeBodyScans(),
        dao.observeMedications(),
        dao.observeRehabSessions(),
        dao.observeRecentSleepLogs(),
        dao.observeMoodEntries()
    ) { scans, meds, rehab, sleep, moods ->
        CoreDbBundle(scans, meds, rehab, sleep, moods)
    }

    private val mindDbFlow = combine(
        dao.observeCompanionMessages(),
        dao.observeDailyHabits(),
        dao.observeMemoryNodes(),
        dao.observeRecentTracks(),
        dao.observeFeedPosts()
    ) { messages, habits, memories, tracks, posts ->
        MindDbBundle(messages, habits, memories, tracks, posts)
    }

    private val uiFlagsFlow = combine(
        _darkTheme,
        _isAnalyzingScan,
        _isAriaTyping,
        _statusBanner
    ) { dark, analyzing, typing, banner ->
        UiFlags(dark, analyzing, typing, banner)
    }

    val uiState: StateFlow<SolsticeUiState> = combine(
        prefs.settings,
        coreDbFlow,
        mindDbFlow,
        uiFlagsFlow
    ) { settings, core, mind, flags ->
        val latestMood = core.moods.firstOrNull()?.moodScore
        val circadian = CircadianEngine.analyze(
            recentLogs = core.sleep,
            latestMoodScore = latestMood,
            targetBedHour = settings.targetBedHour,
            sunsetHour = settings.sunsetHour,
            sunsetMinute = settings.sunsetMinute
        )
        SolsticeUiState(
            settings = settings,
            darkTheme = flags.dark,
            scans = core.scans,
            medications = core.meds,
            rehabSessions = core.rehab,
            sleepLogs = core.sleep,
            moodEntries = core.moods,
            companionMessages = mind.messages,
            habits = mind.habits,
            memories = mind.memories,
            musicTracks = mind.tracks,
            feedPosts = mind.posts,
            circadian = circadian,
            isLowMoodStreak = MoodDiaryImporter.hasLowMoodStreak(core.moods),
            isAnalyzingScan = flags.analyzing,
            isAriaTyping = flags.typing,
            statusBanner = flags.banner
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SolsticeUiState())

    init {
        seedInitialDataIfNeeded()
    }

    private fun seedInitialDataIfNeeded() {
        viewModelScope.launch(Dispatchers.IO) {
            if (dao.countMedications() > 0) return@launch
            val now = System.currentTimeMillis()

            dao.insertMedication(
                MedicationEntity(
                    name = "Vitamin D3 + K2",
                    type = "SUPPLEMENT",
                    dosage = "2000 IU",
                    scheduleTime = "09:00",
                    withFood = true,
                    notes = "Supports bone remodeling & mood resilience",
                    streakDays = 2
                )
            )
            dao.insertMedication(
                MedicationEntity(
                    name = "Calcium Citrate",
                    type = "SUPPLEMENT",
                    dosage = "500 mg",
                    scheduleTime = "13:00",
                    withFood = true,
                    notes = "Post-fracture mineral support",
                    streakDays = 2
                )
            )
            dao.insertMedication(
                MedicationEntity(
                    name = "Magnesium Glycinate",
                    type = "SUPPLEMENT",
                    dosage = "300 mg",
                    scheduleTime = "22:30",
                    withFood = false,
                    notes = "Calms nervous system & deepens recovery sleep",
                    streakDays = 3
                )
            )

            dao.insertSleepLog(
                SleepLogEntity(
                    dateKey = LocalDate.now().minusDays(1).toString(),
                    timestampMs = now - 86_400_000L,
                    hoursSlept = 6.0f,
                    isAllNighter = false,
                    lastCaffeineHour = 15,
                    nsdrCompleted = true,
                    sunsetLightMinutes = 10,
                    notes = "Baseline circadian log"
                )
            )

            dao.insertDailyHabit(
                DailyHabitEntity(
                    title = "5-Min Gentle Fracture Mobility",
                    pillar = "HEALTH",
                    subtitle = "Zero guilt micro-rehab — keep joint gliding safely",
                    durationMinutes = 5,
                    energyTier = "SURVIVAL"
                )
            )
            dao.insertDailyHabit(
                DailyHabitEntity(
                    title = "Hydrate 2.5L + Protein Anchor Meal",
                    pillar = "LOOKS",
                    subtitle = "Restores skin glow, hair strength & mental clarity",
                    durationMinutes = 10,
                    energyTier = "ANY"
                )
            )
            dao.insertDailyHabit(
                DailyHabitEntity(
                    title = "Golden Hour Sunset Pause",
                    pillar = "SLEEP",
                    subtitle = "10 min outdoor sunset light — reset cortisol & breathe",
                    durationMinutes = 10,
                    energyTier = "ANY"
                )
            )
            dao.insertDailyHabit(
                DailyHabitEntity(
                    title = "Energy-Matched Focus Sprint",
                    pillar = "KNOWLEDGE",
                    subtitle = "Auto-scaled to your sleep debt so you never burn out",
                    durationMinutes = 15,
                    energyTier = "MODERATE"
                )
            )

            dao.insertMemoryNode(
                MemoryNodeEntity(
                    timestampMs = now,
                    category = "IDENTITY_FACT",
                    content = "User wants to rebuild looks, health, sleep, mental clarity, and post-fracture physiotherapy with unconditional warmth and zero judgment.",
                    tags = "identity,goals,fracture,sunset",
                    importance = 10
                )
            )

            dao.insertFeedPost(
                FeedPostEntity(
                    timestampMs = now,
                    author = "Aria · Golden Hour",
                    caption = "Your private mindful feed. Import moments from Google Photos, save thoughts or searches in Sanctuary, and I'll remember what moves your soul.",
                    imageUri = "",
                    moodTag = "Sunset Sanctuary",
                    ariaReflection = "Whenever life feels overwhelming, come here instead of doomscrolling. I'm watching alongside you."
                )
            )

            dao.insertCompanionMessage(
                CompanionMessageEntity(
                    timestampMs = now,
                    isUser = false,
                    text = "Hey, I'm Aria. My Council of Five (Kai, Vex, Nora, and Sora) is awake with me in the background, and our Digital Mind Vault is ready to remember your journey for years. Let's take this one calm breath at a time.",
                    modelUsed = "Aria Orchestrator",
                    emotionTag = "warm",
                    councilNotes = "Kai: Ready to vibe with your BitChord tracks.\nVex: Fracture rehab safety guardrails armed.\nNora: Hydration & bone nutrition ready.\nSora: Daily micro-plan standing by."
                )
            )
        }
    }

    fun toggleDarkTheme() { _darkTheme.value = !_darkTheme.value }
    fun clearStatusBanner() { _statusBanner.value = null }
    fun updateSettings(transform: (UserProfileSettings) -> UserProfileSettings) { prefs.update(transform) }

    fun selectAvatar(avatar: AriaAvatar) {
        prefs.update { it.copy(selectedAvatar = avatar) }
        _statusBanner.value = "Aria switched to ${avatar.displayName}"
    }

    fun testNimConnection() {
        viewModelScope.launch {
            _statusBanner.value = "Testing NVIDIA NIM key pool (integrate.api.nvidia.com)..."
            val res = nim.testConnection(uiState.value.settings)
            _statusBanner.value = res.fold(
                onSuccess = { it },
                onFailure = { "NIM check failed: ${it.message}" }
            )
        }
    }

    fun toggleHabit(habit: DailyHabitEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.updateDailyHabit(habit.copy(completedToday = !habit.completedToday))
        }
    }

    fun toggleMedicationTaken(med: MedicationEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val nowTaken = !med.takenToday
            val nextStreak = if (nowTaken) med.streakDays + 1 else (med.streakDays - 1).coerceAtLeast(0)
            dao.updateMedication(med.copy(takenToday = nowTaken, streakDays = nextStreak))
        }
    }

    fun addMedication(name: String, type: String, dosage: String, time: String, withFood: Boolean, notes: String) {
        if (name.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertMedication(
                MedicationEntity(
                    name = name.trim(),
                    type = type,
                    dosage = dosage.trim().ifBlank { "1 dose" },
                    scheduleTime = time.trim().ifBlank { "09:00" },
                    withFood = withFood,
                    notes = notes.trim()
                )
            )
        }
    }

    fun deleteMedication(med: MedicationEntity) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteMedication(med) }
    }

    fun logRehabSession(
        phase: String,
        isMicroFallback: Boolean,
        painBefore: Int,
        painAfter: Int,
        completedCount: Int,
        totalCount: Int,
        durationMinutes: Int,
        notes: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertRehabSession(
                RehabSessionEntity(
                    timestampMs = System.currentTimeMillis(),
                    phase = phase,
                    fractureSite = uiState.value.settings.fractureSite,
                    isMicroRehabFallback = isMicroFallback,
                    painVasBefore = painBefore,
                    painVasAfter = painAfter,
                    completedExercisesCount = completedCount,
                    totalExercisesCount = totalCount,
                    durationMinutes = durationMinutes,
                    notes = notes
                )
            )
            MemoryVaultEngine.remember(
                dao, nim, uiState.value.settings,
                category = "HEALTH",
                content = "Completed fracture physiotherapy ($phase, micro=$isMicroFallback): $completedCount/$totalCount exercises, pain VAS $painAfter/10.",
                tags = "rehab,fracture,physio",
                importance = 7
            )
            _statusBanner.value = if (isMicroFallback) {
                "5-min gentle micro-rehab logged & remembered!"
            } else {
                "Physiotherapy session saved ($completedCount/$totalCount)."
            }
        }
    }

    fun logSleep(hoursSlept: Float, isAllNighter: Boolean, lastCaffeineHour: Int, nsdrDone: Boolean, sunsetMins: Int, notes: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertSleepLog(
                SleepLogEntity(
                    dateKey = LocalDate.now().toString(),
                    timestampMs = System.currentTimeMillis(),
                    hoursSlept = hoursSlept,
                    isAllNighter = isAllNighter,
                    lastCaffeineHour = lastCaffeineHour,
                    nsdrCompleted = nsdrDone,
                    sunsetLightMinutes = sunsetMins,
                    notes = notes
                )
            )
            MemoryVaultEngine.remember(
                dao, nim, uiState.value.settings,
                category = "HEALTH",
                content = if (isAllNighter) "Pulled an all-nighter shift; activating gentle recovery." else "Slept ${"%.1f".format(hoursSlept)}h; NSDR=$nsdrDone.",
                tags = "sleep,circadian",
                importance = 6
            )
            _statusBanner.value = if (isAllNighter) {
                "All-nighter recovery protocol activated."
            } else {
                "Sleep logged (${"%.1f".format(hoursSlept)}h)."
            }
        }
    }

    fun logQuickMood(score: Int, diaryText: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val label = MoodDiaryImporter.labelForScore(score)
            dao.insertMoodEntry(
                MoodDiaryEntryEntity(
                    timestampMs = System.currentTimeMillis(),
                    dateKey = LocalDate.now().toString(),
                    sourceApp = "Solstice Check-in",
                    moodScore = score,
                    moodLabel = label,
                    diaryText = diaryText.ifBlank { "Mood check-in: $label" },
                    tags = "check-in"
                )
            )
            MemoryVaultEngine.remember(
                dao, nim, uiState.value.settings,
                category = "MOODIARY",
                content = "Mood check-in ($label, $score/5): ${diaryText.ifBlank { label }}",
                tags = "mood,$label",
                importance = 8
            )
            _statusBanner.value = "Mood check-in saved ($label) to Digital Mind."
        }
    }

    fun importMoodDiaryUri(uri: Uri) {
        viewModelScope.launch {
            _statusBanner.value = "Importing Moodiary backup..."
            val result = withContext(Dispatchers.IO) {
                runCatching { MoodiaryMcpConnector.importMoodiaryZipOrFile(app, uri) }
            }
            result.onSuccess { imported ->
                if (imported.entries.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        dao.insertMoodEntries(imported.entries)
                        imported.entries.take(25).forEach { entry ->
                            MemoryVaultEngine.remember(
                                dao, nim, uiState.value.settings,
                                category = "MOODIARY",
                                content = "${entry.dateKey} (${entry.moodLabel} ${entry.moodScore}/5): ${entry.diaryText}",
                                tags = "moodiary,${entry.moodLabel},${entry.tags}",
                                importance = 8
                            )
                        }
                    }
                    prefs.update { it.copy(connectedMoodApp = imported.sourceApp) }
                }
                _statusBanner.value = imported.summary
            }.onFailure { err ->
                _statusBanner.value = "Moodiary import failed: ${err.message}"
            }
        }
    }

    fun syncMoodiaryLocalMcp() {
        viewModelScope.launch {
            val url = uiState.value.settings.moodiaryMcpUrl
            _statusBanner.value = "Connecting to Moodiary Local MCP ($url)..."
            val res = MoodiaryMcpConnector.syncFromLocalMcp(url)
            res.onSuccess { imported ->
                withContext(Dispatchers.IO) {
                    dao.insertMoodEntries(imported.entries)
                    imported.entries.take(20).forEach { entry ->
                        MemoryVaultEngine.remember(
                            dao, nim, uiState.value.settings,
                            category = "MOODIARY",
                            content = "${entry.dateKey} (${entry.moodLabel}): ${entry.diaryText}",
                            tags = "moodiary,mcp",
                            importance = 8
                        )
                    }
                }
                prefs.update { it.copy(connectedMoodApp = "Moodiary (Local MCP Live)") }
                _statusBanner.value = imported.summary
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Could not reach Moodiary MCP."
            }
        }
    }

    fun importSharedMoodText(rawText: String) {
        viewModelScope.launch {
            val imported = withContext(Dispatchers.IO) {
                MoodDiaryImporter.parseText(rawText, "Moodiary (Shared)")
            }
            if (imported.entries.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    dao.insertMoodEntries(imported.entries)
                    imported.entries.forEach { entry ->
                        MemoryVaultEngine.remember(
                            dao, nim, uiState.value.settings,
                            category = "MOODIARY",
                            content = "${entry.dateKey}: ${entry.diaryText}",
                            tags = "moodiary,shared",
                            importance = 8
                        )
                    }
                }
                prefs.update { it.copy(connectedMoodApp = imported.sourceApp) }
                _statusBanner.value = imported.summary
            }
        }
    }

    fun importGooglePhotoToMemory(uri: Uri) {
        viewModelScope.launch {
            _statusBanner.value = "Aria is studying your Google Photo memory..."
            withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(app.filesDir, "photo_memories").apply { mkdirs() }
                    val file = File(dir, "mem_${System.currentTimeMillis()}.jpg")
                    app.contentResolver.openInputStream(uri)?.use { input ->
                        file.outputStream().use { output -> input.copyTo(output) }
                    }
                    val desc = nim.describeMemoryPhoto(file, uiState.value.settings)
                    dao.insertFeedPost(
                        FeedPostEntity(
                            timestampMs = System.currentTimeMillis(),
                            author = "Google Photos Memory",
                            caption = desc,
                            imageUri = file.absolutePath,
                            moodTag = "Cherished Memory",
                            ariaReflection = "I've stored this moment inside our Digital Mind Vault so I'll always remember it."
                        )
                    )
                    MemoryVaultEngine.remember(
                        dao, nim, uiState.value.settings,
                        category = "PHOTO_MEMORY",
                        content = "Photo memory: $desc",
                        tags = "google-photos,memory",
                        importance = 9
                    )
                    _statusBanner.value = "Photo memory preserved in Aria's Digital Mind!"
                }.onFailure {
                    _statusBanner.value = "Could not import photo: ${it.message}"
                }
            }
        }
    }

    fun logSanctuaryThoughtOrSearch(queryText: String, isPrivateReflection: Boolean) {
        val clean = queryText.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val tag = if (isPrivateReflection) "Private Sanctuary Thought" else "Curiosity & Search"
            val reflection = if (uiState.value.settings.hasAnyNimKey) {
                nim.quickPersonaCompletion(
                    systemPrompt = "You are Aria, a warm loving companion. Respond in 1 gentle, caring sentence to what the user just searched or thought about privately.",
                    userPrompt = clean,
                    settings = uiState.value.settings,
                    maxTokens = 90
                ).getOrNull()?.first ?: "I heard this thought and tucked it gently into our shared memory."
            } else {
                "I've remembered this for you—no judgment, just warmth and understanding."
            }
            dao.insertFeedPost(
                FeedPostEntity(
                    timestampMs = System.currentTimeMillis(),
                    author = "You · $tag",
                    caption = clean,
                    imageUri = "",
                    moodTag = tag,
                    ariaReflection = reflection
                )
            )
            MemoryVaultEngine.remember(
                dao, nim, uiState.value.settings,
                category = "SEARCH_THOUGHT",
                content = "$tag: $clean",
                tags = "sanctuary,private",
                importance = 7
            )
            _statusBanner.value = "Saved to your Sanctuary Feed & Digital Mind."
        }
    }

    fun toggleFeedLike(post: FeedPostEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.updateFeedPost(post.copy(liked = !post.liked))
        }
    }

    fun exportEncryptedVaultToUri(uri: Uri) {
        viewModelScope.launch {
            val pass = uiState.value.settings.driveVaultPassphrase
            if (pass.length < 6) {
                _statusBanner.value = "Set a Vault Passphrase (min 6 chars) in Settings first!"
                return@launch
            }
            _statusBanner.value = "Encrypting Digital Mind with AES-256-GCM..."
            runCatching {
                EncryptedDriveVault.writeEncryptedToUri(app, uri, dao, pass)
            }.onSuccess { _statusBanner.value = it }
                .onFailure { _statusBanner.value = "Vault export failed: ${it.message}" }
        }
    }

    fun restoreEncryptedVaultFromUri(uri: Uri) {
        viewModelScope.launch {
            val pass = uiState.value.settings.driveVaultPassphrase
            if (pass.length < 6) {
                _statusBanner.value = "Enter your Vault Passphrase in Settings first!"
                return@launch
            }
            _statusBanner.value = "Decrypting Digital Mind Vault..."
            runCatching {
                EncryptedDriveVault.restoreEncryptedFromUri(app, uri, dao, pass)
            }.onSuccess { _statusBanner.value = it }
                .onFailure { _statusBanner.value = "Vault restore failed: ${it.message}" }
        }
    }

    fun syncEncryptedVaultToDriveApi() {
        viewModelScope.launch {
            val s = uiState.value.settings
            if (s.driveVaultPassphrase.length < 6) {
                _statusBanner.value = "Set a Vault Passphrase (min 6 chars) in Settings first."
                return@launch
            }
            _statusBanner.value = "Encrypting & uploading to Google Drive appDataFolder..."
            val res = EncryptedDriveVault.uploadToGoogleDriveApi(dao, s.driveVaultPassphrase, s.driveOAuthToken)
            _statusBanner.value = res.fold({ it }, { it.message ?: "Drive sync failed" })
        }
    }

    fun analyzeCapturedPhoto(imageFile: File, focusArea: String) {
        viewModelScope.launch {
            _isAnalyzingScan.value = true
            _statusBanner.value = "Analyzing $focusArea scan with ${uiState.value.settings.visionModel}..."
            val result = nim.analyzeDailyScanImage(
                imageFile = imageFile,
                focusArea = focusArea,
                settings = uiState.value.settings,
                sleepDebtHours = uiState.value.circadian.rollingDebt7dHours
            )
            result.onSuccess { analysis ->
                withContext(Dispatchers.IO) {
                    dao.insertBodyScan(
                        BodyScanEntity(
                            timestampMs = System.currentTimeMillis(),
                            photoPath = imageFile.absolutePath,
                            focusArea = focusArea,
                            skinClarity = analysis.skinClarity,
                            periorbitalVitality = analysis.periorbitalVitality,
                            facialSymmetryPosture = analysis.facialSymmetryPosture,
                            groomingPresentation = analysis.groomingPresentation,
                            colorVitality = analysis.colorVitality,
                            expressionComposure = analysis.expressionComposure,
                            compositeScore = analysis.compositeScore,
                            consistencyFlags = analysis.consistencyFlags.joinToString(", "),
                            aiInsight = analysis.insight,
                            analyzedByModel = analysis.modelUsed
                        )
                    )
                    MemoryVaultEngine.remember(
                        dao, nim, uiState.value.settings,
                        category = "HEALTH",
                        content = "Daily $focusArea scan scored ${analysis.compositeScore}/100 (skin ${analysis.skinClarity}, posture ${analysis.facialSymmetryPosture}): ${analysis.insight}",
                        tags = "scan,$focusArea,looksmaxxing",
                        importance = 7
                    )
                }
                _statusBanner.value = "Scan scored ${analysis.compositeScore}/100"
            }.onFailure { err ->
                _statusBanner.value = "Vision analysis error: ${err.message}"
            }
            _isAnalyzingScan.value = false
        }
    }

    fun setGoogleAccount(email: String, name: String) {
        prefs.update {
            it.copy(
                googleAccountEmail = email,
                googleAccountName = name,
                userName = if (it.userName == "Friend" && name.isNotBlank()) name.substringBefore(" ") else it.userName
            )
        }
        _statusBanner.value = if (email.isNotBlank()) "Signed in with Google ($email)" else "Signed out of Google"
    }

    fun generateActiveIntervention() {
        viewModelScope.launch {
            val state = uiState.value
            val liveContext = buildLiveContextSummary(state)
            _isAriaTyping.value = true
            val prompt = "Based on my current state ($liveContext), proactively check in on me like a caring partner on WhatsApp and suggest ONE tiny, concrete thing I should do right now (hydrate, 5-min fracture stretch, sunset pause, or rest). 2 short warm sentences max."
            val res = nim.chatWithAria(
                userMessage = prompt,
                history = state.companionMessages.takeLast(4),
                settings = state.settings,
                liveContextSummary = liveContext,
                recalledMemories = "",
                isLowMoodStreak = state.isLowMoodStreak
            )
            res.onSuccess { (reply, model) ->
                withContext(Dispatchers.IO) {
                    dao.insertCompanionMessage(
                        CompanionMessageEntity(
                            timestampMs = System.currentTimeMillis(),
                            isUser = false,
                            text = reply,
                            modelUsed = model,
                            emotionTag = "proactive"
                        )
                    )
                }
            }
            _isAriaTyping.value = false
        }
    }

    fun sendMessageToAria(userText: String) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() || _isAriaTyping.value) return
        viewModelScope.launch {
            val state = uiState.value
            val now = System.currentTimeMillis()
            // 1. Instantly show user's WhatsApp message bubble
            withContext(Dispatchers.IO) {
                dao.insertCompanionMessage(
                    CompanionMessageEntity(
                        timestampMs = now,
                        isUser = true,
                        text = trimmed,
                        modelUsed = "user",
                        emotionTag = "user"
                    )
                )
            }

            // 2. Show WhatsApp "typing..." immediately & check if live web search / Instagram Reel is needed
            _isAriaTyping.value = true
            val lower = trimmed.lowercase()
            val wantsReel = listOf("reel", "insta", "instagram").any { lower.contains(it) }
            val wantsWeb = listOf("search", "look up", "latest", "news", "weather", "who won", "price of").any { lower.contains(it) }

            val liveContext = buildLiveContextSummary(state) + buildString {
                if (wantsReel) {
                    val reel = com.solstice.app.domain.WebSearchAndReelsEngine.findRealInstagramReel(trimmed)
                    if (reel != null) {
                        append("; RealInstagramReelFound: title=\"${reel.title}\" url=${reel.reelUrl} (include this exact URL casually in your reply!)")
                    }
                } else if (wantsWeb) {
                    val hits = com.solstice.app.domain.WebSearchAndReelsEngine.searchWeb(trimmed, maxResults = 2)
                    if (hits.isNotEmpty()) {
                        append("; LiveWebInfo: " + hits.joinToString(" | ") { "${it.title}: ${it.snippet.take(120)}" })
                    }
                }
            }
            // Fast local-only memory recall (<5ms, zero network round-trip!)
            val recalled = withContext(Dispatchers.IO) {
                val nodes = MemoryVaultEngine.recallRelevant(
                    query = trimmed,
                    allMemories = dao.getAllMemoryNodes(),
                    nimClient = nim,
                    settings = state.settings.copy(nimApiKeysRaw = ""), // instant local recall, zero network wait!
                    topK = 6
                )
                MemoryVaultEngine.formatRecalledForPrompt(nodes)
            }

            val replyRes = nim.chatWithAria(
                userMessage = trimmed,
                history = state.companionMessages,
                settings = state.settings,
                liveContextSummary = liveContext,
                recalledMemories = recalled,
                isLowMoodStreak = state.isLowMoodStreak
            )

            replyRes.fold(
                onSuccess = { (replyText, modelUsed) ->
                    withContext(Dispatchers.IO) {
                        dao.insertCompanionMessage(
                            CompanionMessageEntity(
                                timestampMs = System.currentTimeMillis(),
                                isUser = false,
                                text = replyText,
                                modelUsed = modelUsed,
                                emotionTag = if (state.isLowMoodStreak) "extra-gentle" else "warm"
                            )
                        )
                    }
                },
                onFailure = { err ->
                    withContext(Dispatchers.IO) {
                        dao.insertCompanionMessage(
                            CompanionMessageEntity(
                                timestampMs = System.currentTimeMillis(),
                                isUser = false,
                                text = "hmm my connection flickered for a second (${err.message?.take(60)}) — try sending that again, i'm right here.",
                                modelUsed = "fallback",
                                emotionTag = "supportive"
                            )
                        )
                    }
                }
            )
            _isAriaTyping.value = false

            // 3. Fire-and-forget background memory embedding AFTER Aria has already replied!
            launch(Dispatchers.IO) {
                MemoryVaultEngine.remember(
                    dao, nim, state.settings,
                    category = "CHAT",
                    content = "${state.settings.userName}: $trimmed",
                    tags = "chat",
                    importance = 6
                )
            }
        }
    }

    private fun buildLiveContextSummary(state: SolsticeUiState): String {
        val latestScan = state.scans.firstOrNull()
        val latestMood = state.moodEntries.firstOrNull()
        val latestTrack = state.musicTracks.firstOrNull()
        val medsDone = state.medications.count { it.takenToday }
        return buildString {
            append("SleepDebt7d=${"%.1f".format(state.circadian.rollingDebt7dHours)}h; ")
            append("AllNighter=${state.circadian.recentAllNighter}; ")
            append("FocusMode=${state.circadian.recommendedFocusMode.label}; ")
            append("Meds=$medsDone/${state.medications.size}; ")
            append("Fracture=${state.settings.fractureSite} (${state.settings.rehabPhase}); ")
            if (latestScan != null) append("LatestScan=${latestScan.compositeScore}/100; ")
            if (latestTrack != null) append("Now/RecentMusic=\"${latestTrack.title}\" by ${latestTrack.artist} on ${latestTrack.sourcePackage} (${latestTrack.inferredVibe}); ")
            if (latestMood != null) append("Moodiary=${latestMood.moodLabel}(${latestMood.moodScore}/5): \"${latestMood.diaryText.take(120)}\"")
        }
    }

    private data class CoreDbBundle(
        val scans: List<BodyScanEntity>,
        val meds: List<MedicationEntity>,
        val rehab: List<RehabSessionEntity>,
        val sleep: List<SleepLogEntity>,
        val moods: List<MoodDiaryEntryEntity>
    )

    private data class MindDbBundle(
        val messages: List<CompanionMessageEntity>,
        val habits: List<DailyHabitEntity>,
        val memories: List<MemoryNodeEntity>,
        val tracks: List<MusicTrackEntity>,
        val posts: List<FeedPostEntity>
    )

    private data class UiFlags(
        val dark: Boolean,
        val analyzing: Boolean,
        val typing: Boolean,
        val banner: String?
    )
}
