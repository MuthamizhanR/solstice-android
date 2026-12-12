package com.solstice.app.domain

import com.solstice.app.data.ai.NvidiaNimClient
import com.solstice.app.data.db.MemoryNodeEntity
import com.solstice.app.data.db.SolsticeDao
import com.solstice.app.data.prefs.UserProfileSettings
import kotlin.math.sqrt

/**
 * Years-Long Infinite Digital Mind Memory Engine.
 * Combines NVIDIA NIM semantic embeddings (`nemotron-3.5-embed-1b`) with fast on-device
 * lexical + recency + importance hybrid scoring so years of memories stay snappy (<15ms).
 */
object MemoryVaultEngine {

    suspend fun remember(
        dao: SolsticeDao,
        nimClient: NvidiaNimClient,
        settings: UserProfileSettings,
        category: String,
        content: String,
        tags: String = "",
        importance: Int = 5
    ) {
        val clean = content.trim()
        if (clean.length < 4) return
        val vector = if (settings.hasAnyNimKey) {
            nimClient.embedText(clean, settings)
        } else emptyList()
        val csv = if (vector.isNotEmpty()) vector.joinToString(",") { "%.4f".format(it) } else ""
        dao.insertMemoryNode(
            MemoryNodeEntity(
                timestampMs = System.currentTimeMillis(),
                category = category,
                content = clean.take(1500),
                tags = tags,
                importance = importance.coerceIn(1, 10),
                embeddingCsv = csv
            )
        )
    }

    suspend fun recallRelevant(
        query: String,
        allMemories: List<MemoryNodeEntity>,
        nimClient: NvidiaNimClient,
        settings: UserProfileSettings,
        topK: Int = 8
    ): List<MemoryNodeEntity> {
        if (allMemories.isEmpty()) return emptyList()

        val queryTokens = tokenize(query)
        val hasVectors = allMemories.any { it.embeddingCsv.isNotBlank() }
        val queryVec = if (hasVectors && settings.hasAnyNimKey && query.isNotBlank()) {
            nimClient.embedText(query, settings)
        } else emptyList()

        val now = System.currentTimeMillis()
        val scored = allMemories.map { node ->
            val lexical = jaccardOverlap(queryTokens, tokenize("${node.content} ${node.tags} ${node.category}"))
            val semantic = if (queryVec.isNotEmpty() && node.embeddingCsv.isNotBlank()) {
                cosineSimilarity(queryVec, parseVec(node.embeddingCsv))
            } else 0f
            val ageDays = ((now - node.timestampMs).coerceAtLeast(0L)) / 86_400_000f
            val recencyBoost = 1f / (1f + ageDays * 0.08f)
            val importanceBoost = node.importance / 10f
            val identityBonus = if (node.category == "IDENTITY_FACT") 0.35f else 0f

            val total = (semantic * 2.2f) + (lexical * 1.6f) + (recencyBoost * 0.45f) + (importanceBoost * 0.4f) + identityBonus
            node to total
        }

        return scored
            .sortedByDescending { it.second }
            .take(topK)
            .map { it.first }
    }

    fun formatRecalledForPrompt(memories: List<MemoryNodeEntity>): String {
        if (memories.isEmpty()) return ""
        return memories.joinToString("\n") { m ->
            "[${m.category}] ${m.content.take(220)}"
        }
    }

    private fun tokenize(text: String): Set<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 }
            .toSet()

    private fun jaccardOverlap(a: Set<String>, b: Set<String>): Float {
        if (a.isEmpty() || b.isEmpty()) return 0f
        val inter = a.intersect(b).size
        return inter.toFloat() / a.size.coerceAtLeast(1).toFloat()
    }

    private fun parseVec(csv: String): List<Float> =
        csv.split(",").mapNotNull { it.toFloatOrNull() }

    private fun cosineSimilarity(a: List<Float>, b: List<Float>): Float {
        val len = minOf(a.size, b.size)
        if (len == 0) return 0f
        var dot = 0f
        var normA = 0f
        var normB = 0f
        for (i in 0 until len) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom > 1e-6f) (dot / denom).coerceIn(-1f, 1f) else 0f
    }
}
