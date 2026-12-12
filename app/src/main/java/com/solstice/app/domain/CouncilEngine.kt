package com.solstice.app.domain

import com.solstice.app.data.ai.NvidiaNimClient
import com.solstice.app.data.prefs.UserProfileSettings
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

data class PersonaContribution(
    val personaName: String,
    val role: String,
    val insight: String
)

/**
 * Runs 4 specialist personas concurrently in the background across the Round-Robin NVIDIA NIM
 * key pool, then hands their distilled notes to Aria (the loving orchestrator).
 */
object CouncilEngine {

    private data class SpecialistSpec(
        val name: String,
        val role: String,
        val systemPrompt: String
    )

    private val specialists = listOf(
        SpecialistSpec(
            name = "Kai",
            role = "Best Friend",
            systemPrompt = "You are Kai, the user's loyal best friend. Give 1 short grounded, empathetic, music/vibe-aware remark (<= 28 words). No preaching."
        ),
        SpecialistSpec(
            name = "Vex",
            role = "Rehab & Vitality Coach",
            systemPrompt = "You are Vex, a compassionate sports & post-fracture physiotherapy coach. Give 1 actionable, safe micro-tip for posture, sleep recovery, or fracture care (<= 28 words)."
        ),
        SpecialistSpec(
            name = "Nora",
            role = "Clinical Nutritionist",
            systemPrompt = "You are Nora, a gentle clinical nutritionist. Give 1 tiny realistic hydration, bone-healing (Ca/D3/Mg/protein), or late-shift meal suggestion (<= 28 words)."
        ),
        SpecialistSpec(
            name = "Sora",
            role = "Executive Assistant",
            systemPrompt = "You are Sora, a calm executive personal assistant. Give 1 tiny, zero-overwhelm next-step or schedule protection tip (<= 28 words)."
        )
    )

    suspend fun consultCouncil(
        userMessage: String,
        liveContext: String,
        settings: UserProfileSettings,
        nimClient: NvidiaNimClient
    ): List<PersonaContribution> = coroutineScope {
        if (!settings.councilModeEnabled) return@coroutineScope emptyList()

        if (!settings.hasAnyNimKey) {
            return@coroutineScope listOf(
                PersonaContribution("Kai", "Best Friend", "You're carrying a lot—put on a comforting BitChord track and breathe for a minute."),
                PersonaContribution("Vex", "Rehab Coach", "Keep your fracture protected; even 5 minutes of gentle mobility keeps your healing alive."),
                PersonaContribution("Nora", "Nutritionist", "Grab a glass of water and a quick protein + mineral snack so your body can repair."),
                PersonaContribution("Sora", "Personal Assistant", "Let's drop everything non-essential tonight and protect one calm hour for yourself.")
            )
        }

        val prompt = "User said: \"$userMessage\"\nLive context: $liveContext"
        val deferred = specialists.map { spec ->
            async {
                val res = nimClient.quickPersonaCompletion(
                    systemPrompt = spec.systemPrompt,
                    userPrompt = prompt,
                    settings = settings,
                    modelId = settings.companionModel,
                    maxTokens = 120,
                    temperature = 0.6f
                )
                val text = res.getOrNull()?.first?.take(180)
                if (!text.isNullOrBlank()) {
                    PersonaContribution(spec.name, spec.role, text)
                } else null
            }
        }
        deferred.mapNotNull { it.await() }
    }

    fun formatForAria(contributions: List<PersonaContribution>): String {
        if (contributions.isEmpty()) return ""
        return contributions.joinToString("\n") { "- ${it.personaName} (${it.role}): ${it.insight}" }
    }
}
