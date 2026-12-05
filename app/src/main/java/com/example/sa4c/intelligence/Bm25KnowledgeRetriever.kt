package com.example.sa4c.intelligence

import com.example.sa4c.database.KnowledgeChunkEntity
import com.example.sa4c.database.ProceduralSkillEntity
import kotlin.math.ln

data class ScoredChunk(
    val chunk: KnowledgeChunkEntity,
    val score: Double
)

data class ScoredSkill(
    val skill: ProceduralSkillEntity,
    val score: Double
)

object Bm25KnowledgeRetriever {

    private const val K1 = 1.5
    private const val B = 0.75

    fun searchChunks(
        queryTokens: List<String>,
        corpus: List<KnowledgeChunkEntity>,
        topK: Int = 4
    ): List<ScoredChunk> {
        if (queryTokens.isEmpty() || corpus.isEmpty()) return emptyList()

        val tokenizedDocs = corpus.map { chunk ->
            val tokens = if (chunk.tokensCsv.isNotBlank()) {
                chunk.tokensCsv.split(",")
            } else {
                BilingualNlpAnalyzer.tokenize("${chunk.title} ${chunk.content}")
            }
            chunk to tokens
        }

        val totalDocs = tokenizedDocs.size.toDouble()
        val avgDocLen = tokenizedDocs.sumOf { it.second.size }.toDouble().coerceAtLeast(1.0) / totalDocs
        val uniqueQuery = queryTokens.distinct()

        // Document frequency per query term
        val dfMap = uniqueQuery.associateWith { term ->
            tokenizedDocs.count { (_, tokens) -> term in tokens }.toDouble()
        }

        return tokenizedDocs.mapNotNull { (chunk, docTokens) ->
            val docLen = docTokens.size.toDouble().coerceAtLeast(1.0)
            val freqMap = docTokens.groupingBy { it }.eachCount()
            var score = 0.0

            for (term in uniqueQuery) {
                val tf = (freqMap[term] ?: 0).toDouble()
                if (tf <= 0.0) continue
                val df = dfMap[term] ?: 0.0
                val idf = ln((totalDocs - df + 0.5) / (df + 0.5) + 1.0)
                val numerator = tf * (K1 + 1.0)
                val denominator = tf + K1 * (1.0 - B + B * (docLen / avgDocLen))
                score += idf * (numerator / denominator)
            }

            // Slight boost for higher reliability & user-taught facts
            val weighted = score * (0.75 + 0.25 * chunk.reliabilityScore)
            if (weighted > 0.05) ScoredChunk(chunk, weighted) else null
        }
            .sortedByDescending { it.score }
            .take(topK)
    }

    fun searchSkills(
        queryTokens: List<String>,
        skills: List<ProceduralSkillEntity>,
        topK: Int = 3
    ): List<ScoredSkill> {
        if (queryTokens.isEmpty() || skills.isEmpty()) return emptyList()
        val querySet = queryTokens.toSet()

        return skills.mapNotNull { skill ->
            val skillTokens = skill.keywordsCsv.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
            val nameTokens = BilingualNlpAnalyzer.tokenize(skill.name).toSet()
            val exactMatches = querySet.count { it in skillTokens }
            val nameMatches = querySet.count { it in nameTokens }
            val prefixMatches = querySet.count { q ->
                q.length >= 3 && skillTokens.any { it.startsWith(q) || q.startsWith(it) }
            }
            val score = exactMatches * 2.5 + nameMatches * 1.5 + prefixMatches * 0.8
            if (score > 0.5) ScoredSkill(skill, score) else null
        }
            .sortedByDescending { it.score }
            .take(topK)
    }
}
