package com.example.omniagent.data.memory

import com.example.omniagent.data.model.HiveMemoryEntity
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

data class ScoredMemory(
    val memory: HiveMemoryEntity,
    val score: Float, // 0f..1f blended relevance score
    val cosineSimilarity: Float,
    val matchedTerms: List<String>
)

data class MemorySearchBatch(
    val results: List<ScoredMemory>,
    val latencyMicros: Long
)

/**
 * Pure-Kotlin on-device vector memory reranker for sub-10ms semantic recall across
 * all Android API levels (API 24+) without FTS5 or external native model dependencies.
 *
 * Uses deterministic 256-dim L2-normalized hashed TF-IDF vectors (unigrams + bigrams),
 * cosine similarity, and importance/pin/recency weighting.
 */
object MemoryVectorIndex {
    private const val VECTOR_DIM = 256
    private const val HALF_LIFE_MS = 7.0 * 24.0 * 60.0 * 60.0 * 1000.0 // 7 days

    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "that", "this", "from", "are", "was", "were",
        "into", "your", "have", "has", "not", "but", "can", "will", "all", "via"
    )

    fun rank(
        query: String,
        memories: List<HiveMemoryEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        limit: Int = memories.size
    ): MemorySearchBatch {
        val startNs = System.nanoTime()
        val trimmed = query.trim()
        if (memories.isEmpty()) {
            return MemorySearchBatch(emptyList(), (System.nanoTime() - startNs) / 1000L)
        }
        if (trimmed.isEmpty()) {
            val defaultRanked = memories
                .sortedWith(
                    compareByDescending<HiveMemoryEntity> { it.isPinned }
                        .thenByDescending { it.importance }
                        .thenByDescending { it.lastAccessedAt }
                )
                .take(limit)
                .map {
                    ScoredMemory(
                        memory = it,
                        score = it.importance.coerceIn(0f, 1f),
                        cosineSimilarity = 0f,
                        matchedTerms = emptyList()
                    )
                }
            return MemorySearchBatch(defaultRanked, (System.nanoTime() - startNs) / 1000L)
        }

        val queryTokens = tokenize(trimmed)
        if (queryTokens.isEmpty()) {
            return MemorySearchBatch(emptyList(), (System.nanoTime() - startNs) / 1000L)
        }
        val queryTokenSet = queryTokens.toSet()

        // Build corpus token lists & document frequencies for IDF weighting
        val docsTokens = memories.map { mem ->
            val combined = "${mem.title} ${mem.title} ${mem.tags} ${mem.category} ${mem.content}"
            tokenizeWithBigrams(combined)
        }

        val docCount = memories.size.toDouble()
        val df = HashMap<String, Int>()
        docsTokens.forEach { tokens ->
            tokens.toSet().forEach { term ->
                df[term] = (df[term] ?: 0) + 1
            }
        }

        fun idf(term: String): Double {
            val count = df[term] ?: 0
            return ln((docCount + 1.0) / (count + 1.0)) + 1.0
        }

        val queryFeatures = buildFeatures(queryTokens)
        val queryVec = embed(queryFeatures, ::idf)

        val scored = ArrayList<ScoredMemory>(memories.size)
        for (i in memories.indices) {
            val mem = memories[i]
            val docTokens = docsTokens[i]
            val docVec = embed(docTokens, ::idf)
            val cos = cosine(queryVec, docVec).coerceIn(0f, 1f)

            val matched = queryTokenSet.filter { qTok ->
                docTokens.any { dTok -> dTok == qTok || dTok.contains(qTok) }
            }
            val exactPhraseBoost = if (
                mem.title.contains(trimmed, ignoreCase = true) ||
                mem.tags.contains(trimmed, ignoreCase = true)
            ) 0.22f else 0f

            val ageMs = (nowMillis - mem.lastAccessedAt).coerceAtLeast(0L).toDouble()
            val recencyFactor = (1.0 / (1.0 + ageMs / HALF_LIFE_MS)).toFloat()
            val pinBoost = if (mem.isPinned) 0.08f else 0f

            val rawScore = (cos * 0.62f) +
                (matched.size.toFloat() / queryTokenSet.size.toFloat()) * 0.18f +
                (mem.importance.coerceIn(0f, 1f) * 0.10f) +
                (recencyFactor * 0.05f) +
                pinBoost +
                exactPhraseBoost

            if (cos > 0.02f || matched.isNotEmpty() || exactPhraseBoost > 0f) {
                scored.add(
                    ScoredMemory(
                        memory = mem,
                        score = rawScore.coerceIn(0f, 1f),
                        cosineSimilarity = cos,
                        matchedTerms = matched
                    )
                )
            }
        }

        val sorted = scored
            .sortedWith(
                compareByDescending<ScoredMemory> { it.score }
                    .thenByDescending { it.memory.isPinned }
                    .thenByDescending { it.memory.importance }
            )
            .take(limit)

        val elapsedMicros = ((System.nanoTime() - startNs) / 1000L).coerceAtLeast(1L)
        return MemorySearchBatch(sorted, elapsedMicros)
    }

    internal fun tokenize(text: String): List<String> {
        return text.lowercase()
            .split(Regex("[^a-z0-9_]+"))
            .filter { it.length >= 2 && it !in STOP_WORDS }
    }

    private fun buildFeatures(unigrams: List<String>): List<String> {
        if (unigrams.size <= 1) return unigrams
        val out = ArrayList<String>(unigrams.size * 2)
        out.addAll(unigrams)
        for (i in 0 until unigrams.size - 1) {
            out.add("${unigrams[i]}_${unigrams[i + 1]}")
        }
        return out
    }

    private fun tokenizeWithBigrams(text: String): List<String> = buildFeatures(tokenize(text))

    private fun embed(features: List<String>, idfFn: (String) -> Double): FloatArray {
        val vec = FloatArray(VECTOR_DIM)
        val tf = HashMap<String, Int>()
        for (f in features) {
            tf[f] = (tf[f] ?: 0) + 1
        }
        for ((term, count) in tf) {
            val weight = (1.0 + ln(count.toDouble())) * idfFn(term)
            val hash = term.hashCode()
            val bucket = abs(hash) % VECTOR_DIM
            val sign = if ((hash and 0x100) == 0) 1f else -1f
            vec[bucket] += (weight.toFloat() * sign)
        }
        var normSq = 0f
        for (v in vec) normSq += v * v
        val norm = sqrt(normSq)
        if (norm > 1e-6f) {
            for (i in vec.indices) vec[i] /= norm
        }
        return vec
    }

    private fun cosine(a: FloatArray, b: FloatArray): Float {
        var dot = 0f
        for (i in a.indices) dot += a[i] * b[i]
        return dot
    }
}
