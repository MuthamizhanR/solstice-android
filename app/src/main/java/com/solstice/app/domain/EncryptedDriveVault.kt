package com.solstice.app.domain

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.solstice.app.data.db.BodyScanEntity
import com.solstice.app.data.db.CompanionMessageEntity
import com.solstice.app.data.db.FeedPostEntity
import com.solstice.app.data.db.MedicationEntity
import com.solstice.app.data.db.MemoryNodeEntity
import com.solstice.app.data.db.MoodDiaryEntryEntity
import com.solstice.app.data.db.MusicTrackEntity
import com.solstice.app.data.db.RehabSessionEntity
import com.solstice.app.data.db.SleepLogEntity
import com.solstice.app.data.db.SolsticeDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class SolsticeVaultSnapshot(
    val version: Int = 2,
    val exportedAtMs: Long,
    val memories: List<MemoryNodeEntity>,
    val moodEntries: List<MoodDiaryEntryEntity>,
    val musicTracks: List<MusicTrackEntity>,
    val scans: List<BodyScanEntity>,
    val medications: List<MedicationEntity>,
    val rehabSessions: List<RehabSessionEntity>,
    val sleepLogs: List<SleepLogEntity>,
    val messages: List<CompanionMessageEntity>,
    val feedPosts: List<FeedPostEntity>
)

@Serializable
private data class EncryptedEnvelope(
    val alg: String = "AES-256-GCM-PBKDF2",
    val saltB64: String,
    val ivB64: String,
    val cipherB64: String
)

/**
 * Zero-Knowledge AES-256-GCM Encrypted Digital Mind & Moodiary Vault.
 * Supports:
 * 1. Direct Google Drive REST API v3 mount (`appDataFolder` / Drive file sync with OAuth2 token)
 * 2. Native Android SAF Google Drive / local file export & restore (works immediately with any Google account signed into Android Drive)
 */
object EncryptedDriveVault {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val http = OkHttpClient()

    suspend fun exportEncryptedJson(dao: SolsticeDao, passphrase: String): String = withContext(Dispatchers.IO) {
        require(passphrase.length >= 6) { "Vault passphrase must be at least 6 characters." }
        val snapshot = SolsticeVaultSnapshot(
            exportedAtMs = System.currentTimeMillis(),
            memories = dao.getAllMemoryNodes(),
            moodEntries = dao.getAllMoodEntries(),
            musicTracks = dao.getAllMusicTracks(),
            scans = dao.getAllBodyScans(),
            medications = dao.getAllMedications(),
            rehabSessions = dao.getAllRehabSessions(),
            sleepLogs = dao.getAllSleepLogs(),
            messages = dao.getAllCompanionMessages(),
            feedPosts = dao.getAllFeedPosts()
        )
        val plainBytes = json.encodeToString(snapshot).toByteArray(Charsets.UTF_8)
        encryptEnvelope(plainBytes, passphrase)
    }

    suspend fun importEncryptedJson(dao: SolsticeDao, encryptedJson: String, passphrase: String): String =
        withContext(Dispatchers.IO) {
            require(passphrase.length >= 6) { "Enter your vault passphrase (min 6 chars) to decrypt." }
            val plainBytes = decryptEnvelope(encryptedJson, passphrase)
            val snapshot = json.decodeFromString<SolsticeVaultSnapshot>(plainBytes.toString(Charsets.UTF_8))

            dao.insertMemoryNodes(snapshot.memories)
            dao.insertMoodEntries(snapshot.moodEntries)
            snapshot.musicTracks.forEach { dao.insertMusicTrack(it) }
            snapshot.scans.forEach { dao.insertBodyScan(it) }
            snapshot.medications.forEach { dao.insertMedication(it) }
            snapshot.rehabSessions.forEach { dao.insertRehabSession(it) }
            snapshot.sleepLogs.forEach { dao.insertSleepLog(it) }
            snapshot.messages.forEach { dao.insertCompanionMessage(it) }
            snapshot.feedPosts.forEach { dao.insertFeedPost(it) }

            "Decrypted & restored ${snapshot.memories.size} memories, ${snapshot.moodEntries.size} Moodiary entries, and ${snapshot.musicTracks.size} BitChord tracks."
        }

    suspend fun writeEncryptedToUri(context: Context, uri: Uri, dao: SolsticeDao, passphrase: String): String =
        withContext(Dispatchers.IO) {
            val encrypted = exportEncryptedJson(dao, passphrase)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(encrypted.toByteArray(Charsets.UTF_8))
            } ?: error("Could not open Drive/file output stream")
            "Encrypted AES-256-GCM Digital Mind Vault saved! (${encrypted.length / 1024} KB)"
        }

    suspend fun restoreEncryptedFromUri(context: Context, uri: Uri, dao: SolsticeDao, passphrase: String): String =
        withContext(Dispatchers.IO) {
            val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?: error("Could not read encrypted vault file")
            importEncryptedJson(dao, raw, passphrase)
        }

    /**
     * Direct Google Drive REST API v3 sync into `appDataFolder` (zero-knowledge encrypted blob).
     */
    suspend fun uploadToGoogleDriveApi(dao: SolsticeDao, passphrase: String, oauthToken: String): Result<String> =
        withContext(Dispatchers.IO) {
            if (oauthToken.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Add a Google Drive OAuth token or use 'Mount & Save to Google Drive (SAF)' below."))
            }
            runCatching {
                val encrypted = exportEncryptedJson(dao, passphrase)
                val metadata = """{"name":"solstice_digital_mind.vault","parents":["appDataFolder"]}"""
                val body = MultipartBody.Builder()
                    .setType("multipart/related".toMediaType())
                    .addPart(metadata.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .addPart(encrypted.toRequestBody("application/octet-stream".toMediaType()))
                    .build()

                val req = Request.Builder()
                    .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")
                    .addHeader("Authorization", "Bearer $oauthToken")
                    .post(body)
                    .build()

                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Google Drive HTTP ${resp.code}: ${resp.message}")
                    "Mounted & synced AES-256-GCM Digital Mind Vault to Google Drive appDataFolder!"
                }
            }
        }

    suspend fun downloadFromGoogleDriveApi(dao: SolsticeDao, passphrase: String, oauthToken: String): Result<String> =
        withContext(Dispatchers.IO) {
            if (oauthToken.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Add a Google Drive OAuth token or use 'Restore from Google Drive (SAF)'."))
            }
            runCatching {
                val listReq = Request.Builder()
                    .url("https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&q=name='solstice_digital_mind.vault'&orderBy=modifiedTime%20desc&pageSize=1")
                    .addHeader("Authorization", "Bearer $oauthToken")
                    .get()
                    .build()
                val fileId = http.newCall(listReq).execute().use { resp ->
                    if (!resp.isSuccessful) error("Google Drive list HTTP ${resp.code}")
                    val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                    root["files"]?.jsonArray?.firstOrNull()?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull
                        ?: error("No Solstice vault found in Google Drive appDataFolder yet.")
                }
                val dlReq = Request.Builder()
                    .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
                    .addHeader("Authorization", "Bearer $oauthToken")
                    .get()
                    .build()
                val encrypted = http.newCall(dlReq).execute().use { resp ->
                    if (!resp.isSuccessful) error("Google Drive download HTTP ${resp.code}")
                    resp.body?.string().orEmpty()
                }
                importEncryptedJson(dao, encrypted, passphrase)
            }
        }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 65536, 256)
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    private fun encryptEnvelope(plain: ByteArray, passphrase: String): String {
        val rng = SecureRandom()
        val salt = ByteArray(16).also { rng.nextBytes(it) }
        val iv = ByteArray(12).also { rng.nextBytes(it) }
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plain)
        return json.encodeToString(
            EncryptedEnvelope(
                saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP),
                ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP),
                cipherB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
            )
        )
    }

    private fun decryptEnvelope(envelopeJson: String, passphrase: String): ByteArray {
        val env = json.decodeFromString<EncryptedEnvelope>(envelopeJson)
        val salt = Base64.decode(env.saltB64, Base64.NO_WRAP)
        val iv = Base64.decode(env.ivB64, Base64.NO_WRAP)
        val cipherBytes = Base64.decode(env.cipherB64, Base64.NO_WRAP)
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(cipherBytes)
    }
}
