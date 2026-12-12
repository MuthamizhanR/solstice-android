package com.solstice.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "body_scans")
data class BodyScanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val photoPath: String,
    val focusArea: String,
    val skinClarity: Int,
    val periorbitalVitality: Int,
    val facialSymmetryPosture: Int,
    val groomingPresentation: Int,
    val colorVitality: Int,
    val expressionComposure: Int,
    val compositeScore: Int,
    val consistencyFlags: String,
    val aiInsight: String,
    val analyzedByModel: String
)

@Serializable
@Entity(tableName = "medications")
data class MedicationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val dosage: String,
    val scheduleTime: String,
    val withFood: Boolean,
    val notes: String,
    val active: Boolean = true,
    val takenToday: Boolean = false,
    val streakDays: Int = 0
)

@Serializable
@Entity(tableName = "rehab_sessions")
data class RehabSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val phase: String,
    val fractureSite: String,
    val isMicroRehabFallback: Boolean,
    val painVasBefore: Int,
    val painVasAfter: Int,
    val completedExercisesCount: Int,
    val totalExercisesCount: Int,
    val durationMinutes: Int,
    val notes: String
)

@Serializable
@Entity(tableName = "sleep_logs")
data class SleepLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateKey: String,
    val timestampMs: Long,
    val hoursSlept: Float,
    val isAllNighter: Boolean,
    val lastCaffeineHour: Int,
    val nsdrCompleted: Boolean,
    val sunsetLightMinutes: Int,
    val notes: String
)

@Serializable
@Entity(tableName = "mood_diary_entries")
data class MoodDiaryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val dateKey: String,
    val sourceApp: String,
    val moodScore: Int,
    val moodLabel: String,
    val diaryText: String,
    val tags: String
)

@Serializable
@Entity(tableName = "companion_messages")
data class CompanionMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val isUser: Boolean,
    val text: String,
    val modelUsed: String,
    val emotionTag: String,
    val councilNotes: String = "" // Parallel insights from Kai/Vex/Nora/Sora
)

@Serializable
@Entity(tableName = "daily_habits")
data class DailyHabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val pillar: String,
    val subtitle: String,
    val durationMinutes: Int,
    val completedToday: Boolean = false,
    val energyTier: String
)

/**
 * Infinite Digital Mind Memory Node — persists for years in SQLite + encrypted Google Drive vault.
 */
@Serializable
@Entity(tableName = "memory_nodes")
data class MemoryNodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val category: String, // IDENTITY_FACT, CHAT, MOODIARY, BITCHORD_MUSIC, PHOTO_MEMORY, FEED_POST, SEARCH_THOUGHT, HEALTH
    val content: String,
    val tags: String,
    val importance: Int = 5, // 1..10
    val embeddingCsv: String = "" // Compact float vector from nemotron-3.5-embed-1b
)

/**
 * Real-time music listening history captured from BitChord (com.music.bitchord) or any media player.
 */
@Serializable
@Entity(tableName = "music_tracks")
data class MusicTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val title: String,
    val artist: String,
    val album: String,
    val sourcePackage: String,
    val inferredVibe: String
)

/**
 * Built-in Mindful Visual Feed & Private Sanctuary posts/reflections observed by Aria.
 */
@Serializable
@Entity(tableName = "feed_posts")
data class FeedPostEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val author: String, // "You", "Aria", "Google Photos Memory", "Sanctuary Search"
    val caption: String,
    val imageUri: String,
    val moodTag: String,
    val ariaReflection: String,
    val liked: Boolean = false
)
