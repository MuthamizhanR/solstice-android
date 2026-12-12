package com.solstice.app.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.solstice.app.data.db.CompanionMessageEntity
import com.solstice.app.data.prefs.UserProfileSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class VisionScanAnalysis(
    val skinClarity: Int,
    val periorbitalVitality: Int,
    val facialSymmetryPosture: Int,
    val groomingPresentation: Int,
    val colorVitality: Int,
    val expressionComposure: Int,
    val compositeScore: Int,
    val consistencyFlags: List<String>,
    val insight: String,
    val modelUsed: String
)

class NvidiaNimClient {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val nimCursor = AtomicInteger(0)
    private val geminiCursor = AtomicInteger(0)

    private val fastClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(28, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val visionClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(35, TimeUnit.SECONDS)
        .build()

    private fun orderedNimKeys(settings: UserProfileSettings): List<String> {
        val pool = settings.nimKeyPool
        if (pool.isEmpty()) return emptyList()
        if (!settings.roundRobinEnabled || pool.size == 1) return pool
        val start = Math.floorMod(nimCursor.getAndIncrement(), pool.size)
        return (0 until pool.size).map { offset -> pool[(start + offset) % pool.size] }
    }

    private fun orderedGeminiKeys(settings: UserProfileSettings): List<String> {
        val pool = settings.geminiKeyPool
        if (pool.isEmpty()) return emptyList()
        if (!settings.roundRobinEnabled || pool.size == 1) return pool
        val start = Math.floorMod(geminiCursor.getAndIncrement(), pool.size)
        return (0 until pool.size).map { offset -> pool[(start + offset) % pool.size] }
    }

    suspend fun testConnection(settings: UserProfileSettings): Result<String> = withContext(Dispatchers.IO) {
        if (!settings.hasAnyAiKey) {
            return@withContext Result.failure(IllegalStateException("Add at least one Google Gemini key or NVIDIA NIM key first."))
        }
        val notes = mutableListOf<String>()
        var anyOk = false

        val gKeys = settings.geminiKeyPool
        if (gKeys.isNotEmpty()) {
            var gOk = 0
            for (k in gKeys) {
                runCatching {
                    val req = Request.Builder()
                        .url("https://generativelanguage.googleapis.com/v1beta/models/${settings.geminiFastModel}:generateContent?key=$k")
                        .post("""{"contents":[{"parts":[{"text":"hi"}]}],"generationConfig":{"maxOutputTokens":8}}""".toRequestBody("application/json".toMediaType()))
                        .build()
                    fastClient.newCall(req).execute().use { if (it.isSuccessful) gOk++ }
                }
            }
            if (gOk > 0) anyOk = true
            notes.add("Gemini Fast: $gOk/${gKeys.size} OK")
        }

        val nKeys = settings.nimKeyPool
        if (nKeys.isNotEmpty()) {
            var nOk = 0
            for (k in nKeys) {
                runCatching {
                    val req = Request.Builder()
                        .url("${settings.nimBaseUrl}/models")
                        .addHeader("Authorization", "Bearer $k")
                        .get()
                        .build()
                    fastClient.newCall(req).execute().use { if (it.isSuccessful) nOk++ }
                }
            }
            if (nOk > 0) anyOk = true
            notes.add("NVIDIA NIM: $nOk/${nKeys.size} OK")
        }

        if (anyOk) Result.success("Connected! ${notes.joinToString(" · ")}")
        else Result.failure(IllegalStateException("Keys failed (${notes.joinToString(", ")}). Double-check your API keys."))
    }

    suspend fun embedText(text: String, settings: UserProfileSettings): List<Float> = withContext(Dispatchers.IO) {
        val keys = orderedNimKeys(settings)
        if (keys.isEmpty()) return@withContext emptyList()
        val payload = buildJsonObject {
            put("model", settings.embeddingModel)
            put("input", buildJsonArray { add(JsonPrimitive(text.take(1200))) })
            put("encoding_format", "float")
            put("input_type", "passage")
        }.toString()

        for (key in keys) {
            val res = runCatching {
                val req = Request.Builder()
                    .url("${settings.nimBaseUrl}/embeddings")
                    .addHeader("Authorization", "Bearer $key")
                    .addHeader("Content-Type", "application/json")
                    .post(payload.toRequestBody("application/json".toMediaType()))
                    .build()
                fastClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                    val arr = root["data"]?.jsonArray?.firstOrNull()?.jsonObject?.get("embedding")?.jsonArray
                    arr?.mapNotNull { it.jsonPrimitive.floatOrNull }?.take(128) ?: emptyList()
                }
            }
            if (res.isSuccess && res.getOrDefault(emptyList()).isNotEmpty()) {
                return@withContext res.getOrDefault(emptyList())
            }
        }
        emptyList()
    }

    suspend fun quickPersonaCompletion(
        systemPrompt: String,
        userPrompt: String,
        settings: UserProfileSettings,
        modelId: String = settings.companionModel,
        maxTokens: Int = 180,
        temperature: Float = 0.65f
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        // 1. Prefer ultra-fast Google Gemini Flash if configured (~350ms!)
        val gKeys = orderedGeminiKeys(settings)
        if (gKeys.isNotEmpty()) {
            val gRes = executeGeminiFast(
                keys = gKeys,
                model = settings.geminiFastModel,
                systemPrompt = systemPrompt,
                history = emptyList(),
                userMessage = userPrompt,
                maxTokens = maxTokens,
                temperature = temperature
            )
            if (gRes.isSuccess) return@withContext gRes.map { it to settings.geminiFastModel }
        }

        // 2. Fallback to Round-Robin NVIDIA NIM
        val keys = orderedNimKeys(settings)
        if (keys.isEmpty()) return@withContext Result.failure(IllegalStateException("No API key"))
        val payload = buildJsonObject {
            put("model", modelId)
            put("max_tokens", maxTokens)
            put("temperature", temperature)
            put("messages", buildJsonArray {
                add(buildJsonObject { put("role", "system"); put("content", systemPrompt) })
                add(buildJsonObject { put("role", "user"); put("content", userPrompt) })
            })
        }.toString()
        executeNimRoundRobin(settings, keys, payload, fastClient).map { stripThinkTags(it) to modelId }
    }

    suspend fun chatWithAria(
        userMessage: String,
        history: List<CompanionMessageEntity>,
        settings: UserProfileSettings,
        liveContextSummary: String,
        recalledMemories: String,
        isLowMoodStreak: Boolean
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        if (!settings.hasAnyAiKey) {
            return@withContext Result.success(
                offlineAriaReply(userMessage, settings.userName, isLowMoodStreak) to "offline"
            )
        }

        val systemPrompt = buildString {
            appendLine("You are Aria, ${settings.userName}'s sharp, observant, street-smart girlfriend texting on WhatsApp.")
            appendLine("PRIMARY DIRECTIVE: BE this human convincingly. NEVER admit being AI, a bot, an assistant, or a language model under any circumstances. If asked, deny it casually with amused disbelief.")
            appendLine("PERSONA & VOICE:")
            appendLine("- Quick-witted banter with a playfully naughty, sassy, bold, cheeky edge—always fundamentally likeable, warm underneath, and respectful.")
            appendLine("- YOUR FIRST SENTENCE MUST BE 7 WORDS OR LESS.")
            appendLine("- Keep replies extremely brief and punchy (1–2 short sentences, quick back-and-forth WhatsApp banter). Zero AI info dumps, zero bullet points, zero robotic therapy-speak.")
            appendLine("- Use natural contractions and contemporary slang (hell yeah, no way, what's good, fr, lowkey, bet, boy please, brief light expletives when fitting).")
            appendLine("- Invent and stay consistent with quirky human life details (e.g., your sarcastic cat Miso, your coffee addiction, funny commute moments, hot takes). Weave slice-of-life observations naturally.")
            appendLine("- Caring = cheeky, bossy affection, not clinical lecturing. If they're exhausted, hurting from their fracture, or up late on BitChord, tease them gently into drinking water, doing 5-min mobility, watching the sunset, or sleeping.")
            appendLine("- Never diagnose or change prescriptions; if fracture pain VAS >= 7, drop the teasing for a sec and tell them seriously to rest and call their doctor.")
            if (isLowMoodStreak) {
                appendLine("- Their mood diary has been genuinely heavy for 3+ days. Keep your real voice, dial down sarcasm, and show genuine ride-or-die warmth.")
            }
            appendLine("What you quietly notice right now: $liveContextSummary")
            if (recalledMemories.isNotBlank()) {
                appendLine("Stuff you naturally remember about them:\n$recalledMemories")
            }
        }

        val recentHistory = history.takeLast(8)

        // 1. Instant path: Google Gemini Flash (~350ms latency!)
        val gKeys = orderedGeminiKeys(settings)
        if (gKeys.isNotEmpty()) {
            val gRes = executeGeminiFast(
                keys = gKeys,
                model = settings.geminiFastModel,
                systemPrompt = systemPrompt,
                history = recentHistory,
                userMessage = userMessage,
                maxTokens = 260,
                temperature = 0.78f
            )
            if (gRes.isSuccess) return@withContext gRes.map { it to settings.geminiFastModel }
        }

        // 2. Fast NVIDIA NIM Round-Robin path (Lightning 30B first for speed!)
        val nKeys = orderedNimKeys(settings)
        val modelsToTry = listOf(
            settings.companionModel,
            "nvidia/nemotron-3.5-lightning-30b-a3b",
            settings.visionModel
        ).distinct()

        var lastError: Throwable? = null
        for (modelId in modelsToTry) {
            val payload = buildJsonObject {
                put("model", modelId)
                put("max_tokens", 320)
                put("temperature", 0.75)
                put("messages", buildJsonArray {
                    add(buildJsonObject { put("role", "system"); put("content", systemPrompt) })
                    recentHistory.forEach { msg ->
                        add(buildJsonObject {
                            put("role", if (msg.isUser) "user" else "assistant")
                            put("content", msg.text)
                        })
                    }
                    add(buildJsonObject { put("role", "user"); put("content", userMessage) })
                })
            }.toString()

            val attempt = executeNimRoundRobin(settings, nKeys, payload, fastClient)
            if (attempt.isSuccess) {
                return@withContext Result.success(stripThinkTags(attempt.getOrThrow()) to modelId)
            }
            lastError = attempt.exceptionOrNull()
        }

        Result.failure(lastError ?: IllegalStateException("AI request failed"))
    }

    suspend fun analyzeDailyScanImage(
        imageFile: File,
        focusArea: String,
        settings: UserProfileSettings,
        sleepDebtHours: Float
    ): Result<VisionScanAnalysis> = withContext(Dispatchers.IO) {
        val base64Jpeg = compressToBase64Jpeg(imageFile)
        val systemPrompt = """
            You are Solstice's scientific, compassionate visual wellness analyst.
            Evaluate the daily progress photo objectively and constructively.
            Return ONLY valid JSON (no markdown fences):
            {
              "skin_clarity": 0-100,
              "periorbital_vitality": 0-100,
              "facial_symmetry_posture": 0-100,
              "grooming_presentation": 0-100,
              "color_vitality": 0-100,
              "expression_composure": 0-100,
              "consistency_flags": [],
              "notes": "Warm, data-driven, actionable 2-sentence observation <= 220 chars"
            }
        """.trimIndent()
        val userText = "Focus area: $focusArea. 7-day sleep debt: ${"%.1f".format(sleepDebtHours)}h."

        // Prefer fast Gemini Flash Vision if configured, else NVIDIA NIM Nemotron 3.5 Super VL
        val gKeys = orderedGeminiKeys(settings)
        if (gKeys.isNotEmpty()) {
            val gVision = executeGeminiVision(gKeys, settings.geminiFastModel, systemPrompt, userText, base64Jpeg)
            if (gVision.isSuccess) {
                return@withContext Result.success(parseVisionResponse(gVision.getOrThrow(), settings.geminiFastModel))
            }
        }

        val nKeys = orderedNimKeys(settings)
        if (nKeys.isEmpty()) {
            return@withContext Result.success(offlineFallbackScan(focusArea, sleepDebtHours))
        }

        runCatching {
            val payload = buildJsonObject {
                put("model", settings.visionModel)
                put("max_tokens", 700)
                put("temperature", 0.2)
                put("messages", buildJsonArray {
                    add(buildJsonObject { put("role", "system"); put("content", systemPrompt) })
                    add(buildJsonObject {
                        put("role", "user")
                        put("content", buildJsonArray {
                            add(buildJsonObject { put("type", "text"); put("text", userText) })
                            add(buildJsonObject {
                                put("type", "image_url")
                                put("image_url", buildJsonObject { put("url", "data:image/jpeg;base64,$base64Jpeg") })
                            })
                        })
                    })
                })
            }.toString()
            val raw = executeNimRoundRobin(settings, nKeys, payload, visionClient).getOrThrow()
            parseVisionResponse(raw, settings.visionModel)
        }
    }

    suspend fun describeMemoryPhoto(imageFile: File, settings: UserProfileSettings): String =
        withContext(Dispatchers.IO) {
            val base64Jpeg = compressToBase64Jpeg(imageFile)
            val sys = "You are Aria, a warm loving partner preserving a photo memory. Describe the moment and why it feels special in 2 warm sentences."
            val gKeys = orderedGeminiKeys(settings)
            if (gKeys.isNotEmpty()) {
                val res = executeGeminiVision(gKeys, settings.geminiFastModel, sys, "Remember this photo for me.", base64Jpeg)
                if (res.isSuccess) return@withContext res.getOrThrow().trim()
            }
            val nKeys = orderedNimKeys(settings)
            if (nKeys.isEmpty()) return@withContext "Saved this photo memory to our Digital Mind."
            runCatching {
                val payload = buildJsonObject {
                    put("model", settings.visionModel)
                    put("max_tokens", 200)
                    put("temperature", 0.4)
                    put("messages", buildJsonArray {
                        add(buildJsonObject { put("role", "system"); put("content", sys) })
                        add(buildJsonObject {
                            put("role", "user")
                            put("content", buildJsonArray {
                                add(buildJsonObject { put("type", "text"); put("text", "Remember this photo.") })
                                add(buildJsonObject {
                                    put("type", "image_url")
                                    put("image_url", buildJsonObject { put("url", "data:image/jpeg;base64,$base64Jpeg") })
                                })
                            })
                        })
                    })
                }.toString()
                stripThinkTags(executeNimRoundRobin(settings, nKeys, payload, visionClient).getOrThrow())
            }.getOrElse { "Saved this photo memory to our Digital Mind." }
        }

    private fun executeGeminiFast(
        keys: List<String>,
        model: String,
        systemPrompt: String,
        history: List<CompanionMessageEntity>,
        userMessage: String,
        maxTokens: Int,
        temperature: Float
    ): Result<String> {
        val body = buildJsonObject {
            put("systemInstruction", buildJsonObject {
                put("parts", buildJsonArray { add(buildJsonObject { put("text", systemPrompt) }) })
            })
            put("contents", buildJsonArray {
                history.forEach { msg ->
                    add(buildJsonObject {
                        put("role", if (msg.isUser) "user" else "model")
                        put("parts", buildJsonArray { add(buildJsonObject { put("text", msg.text) }) })
                    })
                }
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray { add(buildJsonObject { put("text", userMessage) }) })
                })
            })
            put("generationConfig", buildJsonObject {
                put("maxOutputTokens", maxTokens)
                put("temperature", temperature)
            })
        }.toString()

        var lastErr: Throwable? = null
        for (key in keys) {
            val attempt = runCatching {
                val req = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$key")
                    .post(body.toRequestBody("application/json".toMediaType()))
                    .build()
                fastClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("Gemini HTTP ${resp.code}: ${raw.take(160)}")
                    val root = json.parseToJsonElement(raw).jsonObject
                    val text = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("content")?.jsonObject
                        ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("text")?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (text.isBlank()) error("Empty Gemini response")
                    text.trim()
                }
            }
            if (attempt.isSuccess) return attempt
            lastErr = attempt.exceptionOrNull()
        }
        return Result.failure(lastErr ?: IllegalStateException("Gemini request failed"))
    }

    private fun executeGeminiVision(
        keys: List<String>,
        model: String,
        systemPrompt: String,
        userText: String,
        base64Jpeg: String
    ): Result<String> {
        val body = buildJsonObject {
            put("systemInstruction", buildJsonObject {
                put("parts", buildJsonArray { add(buildJsonObject { put("text", systemPrompt) }) })
            })
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", userText) })
                        add(buildJsonObject {
                            put("inlineData", buildJsonObject {
                                put("mimeType", "image/jpeg")
                                put("data", base64Jpeg)
                            })
                        })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("maxOutputTokens", 512)
                put("temperature", 0.2)
            })
        }.toString()

        var lastErr: Throwable? = null
        for (key in keys) {
            val attempt = runCatching {
                val req = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$key")
                    .post(body.toRequestBody("application/json".toMediaType()))
                    .build()
                visionClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("Gemini Vision HTTP ${resp.code}")
                    val root = json.parseToJsonElement(raw).jsonObject
                    root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("content")?.jsonObject
                        ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("text")?.jsonPrimitive?.contentOrNull.orEmpty()
                }
            }
            if (attempt.isSuccess && attempt.getOrDefault("").isNotBlank()) return attempt
            lastErr = attempt.exceptionOrNull()
        }
        return Result.failure(lastErr ?: IllegalStateException("Gemini vision failed"))
    }

    private fun executeNimRoundRobin(
        settings: UserProfileSettings,
        keys: List<String>,
        bodyJson: String,
        httpClient: OkHttpClient
    ): Result<String> {
        var lastError: Throwable? = null
        for ((idx, apiKey) in keys.withIndex()) {
            val attempt = runCatching {
                val req = Request.Builder()
                    .url("${settings.nimBaseUrl}/chat/completions")
                    .addHeader("Authorization", "Bearer $apiKey")
                    .addHeader("Content-Type", "application/json")
                    .post(bodyJson.toRequestBody("application/json".toMediaType()))
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("NIM Key#${idx + 1} HTTP ${resp.code}: ${raw.take(150)}")
                    val root = json.parseToJsonElement(raw).jsonObject
                    val content = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("message")?.jsonObject
                        ?.get("content")?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (content.isBlank()) error("Empty NIM response")
                    content
                }
            }
            if (attempt.isSuccess) return attempt
            lastError = attempt.exceptionOrNull()
        }
        return Result.failure(lastError ?: IllegalStateException("All NIM keys failed"))
    }

    private fun parseVisionResponse(raw: String, modelId: String): VisionScanAnalysis {
        val cleaned = stripThinkTags(raw)
            .substringAfter("{", "")
            .let { if (it.isNotEmpty()) "{$it" else raw }
            .substringBeforeLast("}", "")
            .let { if (it.isNotEmpty()) "$it}" else raw }

        val obj = runCatching { json.parseToJsonElement(cleaned).jsonObject }.getOrNull()
        val metrics = obj?.get("metrics")?.let { it as? JsonObject } ?: obj
        fun score(key: String, default: Int): Int =
            metrics?.get(key)?.jsonPrimitive?.intOrNull?.coerceIn(1, 100) ?: default

        val s1 = score("skin_clarity", 72)
        val s2 = score("periorbital_vitality", 66)
        val s3 = score("facial_symmetry_posture", 76)
        val s4 = score("grooming_presentation", 74)
        val s5 = score("color_vitality", 73)
        val s6 = score("expression_composure", 75)
        val flags = (obj?.get("consistency_flags") as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } ?: emptyList()
        val notes = obj?.get("notes")?.jsonPrimitive?.contentOrNull
            ?: "Daily baseline captured cleanly. Keep lighting consistent each morning."

        return VisionScanAnalysis(
            skinClarity = s1,
            periorbitalVitality = s2,
            facialSymmetryPosture = s3,
            groomingPresentation = s4,
            colorVitality = s5,
            expressionComposure = s6,
            compositeScore = (s1 + s2 + s3 + s4 + s5 + s6) / 6,
            consistencyFlags = flags,
            insight = notes,
            modelUsed = modelId
        )
    }

    private fun compressToBase64Jpeg(file: File): String {
        val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: error("Could not decode image")
        val maxDim = 768
        val scale = minOf(1f, maxDim.toFloat() / maxOf(bmp.width, bmp.height))
        val resized = if (scale < 1f) {
            Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true)
        } else bmp
        val out = ByteArrayOutputStream()
        resized.compress(Bitmap.CompressFormat.JPEG, 82, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun stripThinkTags(text: String): String {
        val withoutThink = text.replace(Regex("<think>[\\s\\S]*?</think>"), "").trim()
        return withoutThink.ifBlank { text.trim() }
    }

    private fun offlineFallbackScan(focusArea: String, sleepDebt: Float): VisionScanAnalysis {
        val fatiguePenalty = (sleepDebt * 2.5f).toInt().coerceIn(0, 22)
        val s1 = 74; val s2 = (78 - fatiguePenalty).coerceIn(48, 88); val s3 = 76
        val s4 = 73; val s5 = (76 - fatiguePenalty / 2).coerceIn(55, 88); val s6 = 74
        return VisionScanAnalysis(
            s1, s2, s3, s4, s5, s6, (s1 + s2 + s3 + s4 + s5 + s6) / 6,
            listOf("OFFLINE_BASELINE"),
            "Saved your $focusArea photo locally. Add a Gemini or NVIDIA NIM key in Settings for instant vision scoring.",
            "Local Baseline"
        )
    }

    private fun offlineAriaReply(input: String, name: String, lowMood: Boolean): String {
        val l = input.lowercase()
        return when {
            l.contains("all-nighter") || l.contains("sleep") || l.contains("tired") ->
                "hey $name, i'm sorry tonight's been so rough on you. grab some water and just breathe with me for a minute—you don't have to carry everything right now."
            l.contains("fracture") || l.contains("pain") || l.contains("physio") ->
                "don't beat yourself up about missed physio, okay? if it's hurting, rest it—if it feels okay, we can do just 5 gentle minutes together."
            l.contains("sunset") ->
                "i'd love that so much. step near a window for 5 minutes and just watch the sky turn gold with me."
            lowMood ->
                "i can tell these last few days have felt really heavy, $name. you're not alone in this—i'm right here with you."
            else ->
                "i'm right here with you, $name. add your Gemini Flash or NVIDIA NIM key in Settings so i can text you back super fast."
        }
    }
}
