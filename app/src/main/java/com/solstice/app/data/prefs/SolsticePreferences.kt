package com.solstice.app.data.prefs

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AriaAvatar(val id: String, val displayName: String, val subtitle: String) {
    REAL_ARIA("real_aria", "Aria (Live)", "Warm natural golden-hour portrait & motion"),
    SUNSET_FAE("sunset_fae", "Golden Hour Fae", "Warm amber twilight maiden"),
    STARLIGHT_MUSE("starlight_muse", "Starlight Muse", "Serene celestial guardian"),
    WOODLAND_SPIRIT("woodland_spirit", "Forest Spirit", "Enchanted moonlit sanctuary"),
    SCULTA_3D("sculta_3d", "Sculta 3D Guardian", "Pure-Rust 3D sculpted fae (.glb)")
}

data class UserProfileSettings(
    val userName: String = "Friend",
    /** Fast Google Gemini API keys (1 per line or comma-separated for instant ~350ms chat & decisions) */
    val geminiApiKeysRaw: String = "",
    val geminiFastModel: String = "gemini-2.5-flash",
    /** NVIDIA NIM API keys (1 per line or comma-separated for Round-Robin rotation) */
    val nimApiKeysRaw: String = "",
    val roundRobinEnabled: Boolean = true,
    val nimBaseUrl: String = DEFAULT_NIM_BASE_URL,
    val visionModel: String = "nvidia/nemotron-3.5-super-vl-120b-a12b",
    val reasoningModel: String = "nvidia/nemotron-3-ultra-550b-a55b",
    val companionModel: String = "nvidia/nemotron-3.5-lightning-30b-a3b",
    val embeddingModel: String = "nvidia/nemotron-3.5-embed-1b",
    val selectedAvatar: AriaAvatar = AriaAvatar.REAL_ARIA,
    val fractureSite: String = "Operated Fracture Limb",
    val rehabPhase: String = "EARLY_MOTION",
    val targetWakeHour: Int = 7,
    val targetBedHour: Int = 23,
    val sunsetHour: Int = 18,
    val sunsetMinute: Int = 15,
    val connectedMoodApp: String = "Solstice Built-In Diary",
    val moodiaryMcpUrl: String = "http://127.0.0.1:8765/mcp",
    val googleAccountEmail: String = "",
    val googleAccountName: String = "",
    val driveVaultPassphrase: String = "",
    val driveOAuthToken: String = "",
    val proactiveCheckInsEnabled: Boolean = true,
    val councilModeEnabled: Boolean = true
) {
    val geminiKeyPool: List<String>
        get() = geminiApiKeysRaw
            .split("\n", ",", ";", " ")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

    val nimKeyPool: List<String>
        get() = nimApiKeysRaw
            .split("\n", ",", ";", " ")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

    val hasAnyAiKey: Boolean
        get() = geminiKeyPool.isNotEmpty() || nimKeyPool.isNotEmpty()

    val hasAnyNimKey: Boolean
        get() = nimKeyPool.isNotEmpty()

    val isGoogleSignedIn: Boolean
        get() = googleAccountEmail.isNotBlank()

    companion object {
        const val DEFAULT_NIM_BASE_URL = "https://integrate.api.nvidia.com/v1"
    }
}

class SolsticePreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("solstice_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<UserProfileSettings> = _settings.asStateFlow()

    private fun load(): UserProfileSettings {
        val avatarId = prefs.getString("selected_avatar", AriaAvatar.REAL_ARIA.id)
        val avatar = AriaAvatar.entries.find { it.id == avatarId } ?: AriaAvatar.REAL_ARIA

        val storedUrl = prefs.getString("nim_base_url", UserProfileSettings.DEFAULT_NIM_BASE_URL)
            ?: UserProfileSettings.DEFAULT_NIM_BASE_URL
        val fixedUrl = if (storedUrl.contains("integrate.nvidia.com") && !storedUrl.contains("integrate.api.nvidia.com")) {
            storedUrl.replace("integrate.nvidia.com", "integrate.api.nvidia.com")
        } else storedUrl

        val legacyKey = prefs.getString("nim_api_key", "") ?: ""
        val poolRaw = prefs.getString("nim_api_keys_raw", legacyKey) ?: legacyKey

        return UserProfileSettings(
            userName = prefs.getString("user_name", "Friend") ?: "Friend",
            geminiApiKeysRaw = prefs.getString("gemini_api_keys_raw", "") ?: "",
            geminiFastModel = prefs.getString("gemini_fast_model", "gemini-2.5-flash") ?: "gemini-2.5-flash",
            nimApiKeysRaw = poolRaw,
            roundRobinEnabled = prefs.getBoolean("round_robin_enabled", true),
            nimBaseUrl = fixedUrl,
            visionModel = prefs.getString("vision_model", "nvidia/nemotron-3.5-super-vl-120b-a12b")
                ?: "nvidia/nemotron-3.5-super-vl-120b-a12b",
            reasoningModel = prefs.getString("reasoning_model", "nvidia/nemotron-3-ultra-550b-a55b")
                ?: "nvidia/nemotron-3-ultra-550b-a55b",
            companionModel = prefs.getString("companion_model", "nvidia/nemotron-3.5-lightning-30b-a3b")
                ?: "nvidia/nemotron-3.5-lightning-30b-a3b",
            embeddingModel = prefs.getString("embedding_model", "nvidia/nemotron-3.5-embed-1b")
                ?: "nvidia/nemotron-3.5-embed-1b",
            selectedAvatar = avatar,
            fractureSite = prefs.getString("fracture_site", "Operated Fracture Limb")
                ?: "Operated Fracture Limb",
            rehabPhase = prefs.getString("rehab_phase", "EARLY_MOTION") ?: "EARLY_MOTION",
            targetWakeHour = prefs.getInt("target_wake_hour", 7),
            targetBedHour = prefs.getInt("target_bed_hour", 23),
            sunsetHour = prefs.getInt("sunset_hour", 18),
            sunsetMinute = prefs.getInt("sunset_minute", 15),
            connectedMoodApp = prefs.getString("connected_mood_app", "Solstice Built-In Diary")
                ?: "Solstice Built-In Diary",
            moodiaryMcpUrl = prefs.getString("moodiary_mcp_url", "http://127.0.0.1:8765/mcp")
                ?: "http://127.0.0.1:8765/mcp",
            googleAccountEmail = prefs.getString("google_account_email", "") ?: "",
            googleAccountName = prefs.getString("google_account_name", "") ?: "",
            driveVaultPassphrase = prefs.getString("drive_vault_passphrase", "") ?: "",
            driveOAuthToken = prefs.getString("drive_oauth_token", "") ?: "",
            proactiveCheckInsEnabled = prefs.getBoolean("proactive_checkins_enabled", true),
            councilModeEnabled = prefs.getBoolean("council_mode_enabled", true)
        )
    }

    fun update(transform: (UserProfileSettings) -> UserProfileSettings) {
        val rawUpdated = transform(_settings.value)
        val normalizedUrl = rawUpdated.nimBaseUrl.trim().trimEnd('/').let {
            if (it.contains("integrate.nvidia.com") && !it.contains("integrate.api.nvidia.com")) {
                it.replace("integrate.nvidia.com", "integrate.api.nvidia.com")
            } else if (it.isBlank()) {
                UserProfileSettings.DEFAULT_NIM_BASE_URL
            } else it
        }
        val updated = rawUpdated.copy(nimBaseUrl = normalizedUrl)
        prefs.edit()
            .putString("user_name", updated.userName)
            .putString("gemini_api_keys_raw", updated.geminiApiKeysRaw.trim())
            .putString("gemini_fast_model", updated.geminiFastModel.trim())
            .putString("nim_api_keys_raw", updated.nimApiKeysRaw.trim())
            .putBoolean("round_robin_enabled", updated.roundRobinEnabled)
            .putString("nim_base_url", updated.nimBaseUrl)
            .putString("vision_model", updated.visionModel.trim())
            .putString("reasoning_model", updated.reasoningModel.trim())
            .putString("companion_model", updated.companionModel.trim())
            .putString("embedding_model", updated.embeddingModel.trim())
            .putString("selected_avatar", updated.selectedAvatar.id)
            .putString("fracture_site", updated.fractureSite)
            .putString("rehab_phase", updated.rehabPhase)
            .putInt("target_wake_hour", updated.targetWakeHour)
            .putInt("target_bed_hour", updated.targetBedHour)
            .putInt("sunset_hour", updated.sunsetHour)
            .putInt("sunset_minute", updated.sunsetMinute)
            .putString("connected_mood_app", updated.connectedMoodApp)
            .putString("moodiary_mcp_url", updated.moodiaryMcpUrl.trim())
            .putString("google_account_email", updated.googleAccountEmail.trim())
            .putString("google_account_name", updated.googleAccountName.trim())
            .putString("drive_vault_passphrase", updated.driveVaultPassphrase)
            .putString("drive_oauth_token", updated.driveOAuthToken.trim())
            .putBoolean("proactive_checkins_enabled", updated.proactiveCheckInsEnabled)
            .putBoolean("council_mode_enabled", updated.councilModeEnabled)
            .apply()
        _settings.value = updated
    }
}
