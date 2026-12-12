package com.solstice.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SolsticeDao {
    // Body Scans
    @Query("SELECT * FROM body_scans ORDER BY timestampMs DESC")
    fun observeBodyScans(): Flow<List<BodyScanEntity>>

    @Query("SELECT * FROM body_scans ORDER BY timestampMs DESC")
    suspend fun getAllBodyScans(): List<BodyScanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBodyScan(scan: BodyScanEntity): Long

    // Medications
    @Query("SELECT * FROM medications WHERE active = 1 ORDER BY scheduleTime ASC")
    fun observeMedications(): Flow<List<MedicationEntity>>

    @Query("SELECT * FROM medications")
    suspend fun getAllMedications(): List<MedicationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedication(med: MedicationEntity): Long

    @Update
    suspend fun updateMedication(med: MedicationEntity)

    @Delete
    suspend fun deleteMedication(med: MedicationEntity)

    // Rehab Sessions
    @Query("SELECT * FROM rehab_sessions ORDER BY timestampMs DESC")
    fun observeRehabSessions(): Flow<List<RehabSessionEntity>>

    @Query("SELECT * FROM rehab_sessions ORDER BY timestampMs DESC")
    suspend fun getAllRehabSessions(): List<RehabSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRehabSession(session: RehabSessionEntity): Long

    // Sleep Logs
    @Query("SELECT * FROM sleep_logs ORDER BY timestampMs DESC LIMIT 14")
    fun observeRecentSleepLogs(): Flow<List<SleepLogEntity>>

    @Query("SELECT * FROM sleep_logs ORDER BY timestampMs DESC")
    suspend fun getAllSleepLogs(): List<SleepLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSleepLog(log: SleepLogEntity): Long

    // Mood Diary Entries
    @Query("SELECT * FROM mood_diary_entries ORDER BY timestampMs DESC LIMIT 100")
    fun observeMoodEntries(): Flow<List<MoodDiaryEntryEntity>>

    @Query("SELECT * FROM mood_diary_entries ORDER BY timestampMs DESC")
    suspend fun getAllMoodEntries(): List<MoodDiaryEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMoodEntries(entries: List<MoodDiaryEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMoodEntry(entry: MoodDiaryEntryEntity): Long

    // Companion Chat
    @Query("SELECT * FROM companion_messages ORDER BY timestampMs ASC")
    fun observeCompanionMessages(): Flow<List<CompanionMessageEntity>>

    @Query("SELECT * FROM companion_messages ORDER BY timestampMs ASC")
    suspend fun getAllCompanionMessages(): List<CompanionMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompanionMessage(msg: CompanionMessageEntity): Long

    // Daily Habits
    @Query("SELECT * FROM daily_habits ORDER BY id ASC")
    fun observeDailyHabits(): Flow<List<DailyHabitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDailyHabit(habit: DailyHabitEntity): Long

    @Update
    suspend fun updateDailyHabit(habit: DailyHabitEntity)

    // Digital Mind Infinite Memory Vault
    @Query("SELECT * FROM memory_nodes ORDER BY timestampMs DESC LIMIT 200")
    fun observeMemoryNodes(): Flow<List<MemoryNodeEntity>>

    @Query("SELECT * FROM memory_nodes ORDER BY timestampMs DESC")
    suspend fun getAllMemoryNodes(): List<MemoryNodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemoryNode(node: MemoryNodeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemoryNodes(nodes: List<MemoryNodeEntity>)

    // BitChord Real-Time Music History
    @Query("SELECT * FROM music_tracks ORDER BY timestampMs DESC LIMIT 50")
    fun observeRecentTracks(): Flow<List<MusicTrackEntity>>

    @Query("SELECT * FROM music_tracks ORDER BY timestampMs DESC")
    suspend fun getAllMusicTracks(): List<MusicTrackEntity>

    @Query("SELECT * FROM music_tracks ORDER BY timestampMs DESC LIMIT 1")
    suspend fun getLatestTrack(): MusicTrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMusicTrack(track: MusicTrackEntity): Long

    // Built-in Mindful Feed & Sanctuary
    @Query("SELECT * FROM feed_posts ORDER BY timestampMs DESC")
    fun observeFeedPosts(): Flow<List<FeedPostEntity>>

    @Query("SELECT * FROM feed_posts ORDER BY timestampMs DESC")
    suspend fun getAllFeedPosts(): List<FeedPostEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFeedPost(post: FeedPostEntity): Long

    @Update
    suspend fun updateFeedPost(post: FeedPostEntity)

    @Query("SELECT COUNT(*) FROM medications")
    suspend fun countMedications(): Int
}
