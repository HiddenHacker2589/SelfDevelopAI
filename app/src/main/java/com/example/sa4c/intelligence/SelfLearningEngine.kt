package com.example.sa4c.intelligence

import com.example.sa4c.core.BusMessage
import com.example.sa4c.core.BusPriority
import com.example.sa4c.core.BusTopic
import com.example.sa4c.core.InternalCommunicationBus
import com.example.sa4c.database.AuditRepository
import com.example.sa4c.database.KnowledgeChunkEntity
import com.example.sa4c.database.KnowledgeRepository
import com.example.sa4c.database.LearningSnapshotEntity
import com.example.sa4c.database.ProceduralSkillEntity
import java.security.MessageDigest
import java.util.UUID

data class TrainingCycleResult(
    val version: Int,
    val chunksProcessed: Int,
    val newChunksAdded: Int,
    val duplicatesSkipped: Int,
    val skillsLearned: Int,
    val vocabularySize: Int,
    val syntaxWarnings: Int
)

class SelfLearningEngine(
    private val knowledgeRepository: KnowledgeRepository,
    private val auditRepository: AuditRepository,
    private val bus: InternalCommunicationBus
) {

    suspend fun seedBuiltinCorpusIfNeeded() {
        val currentVersion = knowledgeRepository.getMaxLearningVersion()
        if (currentVersion >= 1) return

        val now = System.currentTimeMillis()
        val builtinSkills = BuiltinPythonCorpus.skills(now)
        val builtinChunks = BuiltinPythonCorpus.chunks(now)

        knowledgeRepository.upsertSkills(builtinSkills)
        knowledgeRepository.insertChunks(builtinChunks)

        val vocabSize = computeVocabularySize(builtinChunks)
        knowledgeRepository.insertSnapshot(
            LearningSnapshotEntity(
                version = 1,
                triggerSource = "builtin.python.core",
                chunksProcessed = builtinChunks.size,
                newChunksAdded = builtinChunks.size,
                duplicatesSkipped = 0,
                skillsLearned = builtinSkills.size,
                vocabularySize = vocabSize,
                notes = "Initial offline Python 3 & SA4C core corpus indexed into SQLite BM25 store.",
                rolledBack = false,
                createdAt = now
            )
        )
        auditRepository.log(
            severity = "INFO",
            sourceModule = "mod.learning.engine",
            action = "CORPUS_SEEDED",
            details = "Seeded ${builtinChunks.size} knowledge chunks and ${builtinSkills.size} Python skills (v1)."
        )
    }

    suspend fun ingestAndTrainFromText(
        sourceName: String,
        sourceType: String,
        rawText: String,
        callerModuleId: String
    ): TrainingCycleResult {
        val cleanText = rawText.trim()
        require(cleanText.isNotEmpty()) { "Cannot train on empty content from $sourceName" }

        val nextVersion = knowledgeRepository.getMaxLearningVersion() + 1
        val now = System.currentTimeMillis()
        val isPythonFile = sourceName.endsWith(".py", ignoreCase = true)

        var syntaxWarnings = 0
        if (isPythonFile) {
            val analysis = PythonExpertEngine.analyzePythonCode(cleanText, isBengali = false)
            if (analysis.explanation.contains("Detected ")) {
                syntaxWarnings = 1
            }
        }

        val reliability = when {
            sourceType == "USER_FILE" && !isPythonFile -> 0.88f
            isPythonFile && syntaxWarnings == 0 -> 0.94f
            isPythonFile -> 0.72f
            else -> 0.82f
        }

        // 1. Chunk input into semantic windows (~450 chars with overlap)
        val rawSegments = segmentContent(cleanText)
        val newChunks = mutableListOf<KnowledgeChunkEntity>()
        var duplicatesSkipped = 0

        rawSegments.forEachIndexed { idx, segment ->
            val hash = sha256(segment)
            if (knowledgeRepository.existsByHash(hash)) {
                duplicatesSkipped++
            } else {
                val tokens = BilingualNlpAnalyzer.tokenize(segment).distinct()
                val title = extractTitle(sourceName, segment, idx + 1)
                val codeSnippet = if (isPythonFile || segment.contains("def ") || segment.contains("class ")) {
                    segment
                } else null

                newChunks += KnowledgeChunkEntity(
                    chunkId = "chk_" + UUID.randomUUID().toString().take(8),
                    sourceName = sourceName,
                    sourceType = sourceType,
                    title = title,
                    content = segment,
                    tokensCsv = tokens.joinToString(","),
                    codeSnippet = codeSnippet,
                    contentHash = hash,
                    reliabilityScore = reliability,
                    version = nextVersion,
                    createdAt = now
                )
            }
        }

        if (newChunks.isNotEmpty()) {
            knowledgeRepository.insertChunks(newChunks)
        }

        // 2. Extract reusable Python functions/classes as ProceduralSkills
        val extractedSkills = extractPythonSkills(cleanText, sourceName, nextVersion, now)
        if (extractedSkills.isNotEmpty()) {
            knowledgeRepository.upsertSkills(extractedSkills)
        }

        // 3. Recompute corpus vocabulary metric
        val allChunks = knowledgeRepository.getAllChunksSnapshot()
        val vocabSize = computeVocabularySize(allChunks)

        knowledgeRepository.insertSnapshot(
            LearningSnapshotEntity(
                version = nextVersion,
                triggerSource = sourceName,
                chunksProcessed = rawSegments.size,
                newChunksAdded = newChunks.size,
                duplicatesSkipped = duplicatesSkipped,
                skillsLearned = extractedSkills.size,
                vocabularySize = vocabSize,
                notes = "Ingested '$sourceName' ($sourceType): +${newChunks.size} chunks, +${extractedSkills.size} Python skills, $duplicatesSkipped duplicates skipped.",
                rolledBack = false,
                createdAt = now
            )
        )

        auditRepository.log(
            severity = "INFO",
            sourceModule = callerModuleId,
            action = "SELF_TRAINING_COMPLETED",
            details = "v$nextVersion from '$sourceName': +${newChunks.size} chunks, +${extractedSkills.size} skills, vocab=$vocabSize"
        )

        bus.publish(
            BusMessage(
                topic = BusTopic.LEARNING_CYCLE,
                sourceModuleId = callerModuleId,
                priority = BusPriority.HIGH,
                payload = mapOf(
                    "version" to nextVersion.toString(),
                    "source" to sourceName,
                    "newChunks" to newChunks.size.toString(),
                    "skills" to extractedSkills.size.toString()
                )
            )
        )

        return TrainingCycleResult(
            version = nextVersion,
            chunksProcessed = rawSegments.size,
            newChunksAdded = newChunks.size,
            duplicatesSkipped = duplicatesSkipped,
            skillsLearned = extractedSkills.size,
            vocabularySize = vocabSize,
            syntaxWarnings = syntaxWarnings
        )
    }

    suspend fun rollbackToVersion(targetVersion: Int, callerModuleId: String): Pair<Int, Int> {
        val safeTarget = targetVersion.coerceAtLeast(1)
        val (deletedChunks, deletedSkills) = knowledgeRepository.rollbackToVersion(safeTarget)
        auditRepository.log(
            severity = "WARN",
            sourceModule = callerModuleId,
            action = "LEARNING_ROLLBACK",
            details = "Rolled back learning index to v$safeTarget (removed $deletedChunks chunks, $deletedSkills skills)"
        )
        return deletedChunks to deletedSkills
    }

    private fun segmentContent(text: String): List<String> {
        val paragraphs = text.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotEmpty() }
        if (paragraphs.isEmpty()) return listOf(text)

        val chunks = mutableListOf<String>()
        val buffer = StringBuilder()
        for (p in paragraphs) {
            if (buffer.length + p.length > 550 && buffer.isNotEmpty()) {
                chunks += buffer.toString().trim()
                buffer.clear()
            }
            if (p.length > 700) {
                var start = 0
                while (start < p.length) {
                    val end = (start + 550).coerceAtMost(p.length)
                    chunks += p.substring(start, end).trim()
                    start += 480
                }
            } else {
                if (buffer.isNotEmpty()) buffer.append("\n\n")
                buffer.append(p)
            }
        }
        if (buffer.isNotEmpty()) chunks += buffer.toString().trim()
        return chunks.distinct()
    }

    private fun extractPythonSkills(
        text: String,
        sourceName: String,
        version: Int,
        now: Long
    ): List<ProceduralSkillEntity> {
        val lines = text.lines()
        val skills = mutableListOf<ProceduralSkillEntity>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val fnMatch = Regex("^(?:async\\s+)?def\\s+([a-zA-Z_][a-zA-Z0-9_]*)\\s*\\(").find(line)
            val clsMatch = Regex("^class\\s+([a-zA-Z_][a-zA-Z0-9_]*)").find(line)
            val symbolName = fnMatch?.groupValues?.get(1) ?: clsMatch?.groupValues?.get(1)

            if (symbolName != null) {
                val block = mutableListOf(line)
                var j = i + 1
                while (j < lines.size) {
                    val next = lines[j]
                    if (next.isBlank() || next.startsWith(" ") || next.startsWith("\t")) {
                        block += next
                        j++
                    } else {
                        break
                    }
                }
                val code = block.joinToString("\n").trim()
                if (code.length >= 20) {
                    val keywords = (listOf("python", symbolName) + BilingualNlpAnalyzer.tokenize(code))
                        .distinct()
                        .take(18)
                    skills += ProceduralSkillEntity(
                        skillId = "skl_" + sha256("$sourceName:$symbolName").take(10),
                        name = symbolName,
                        domain = "Learned from $sourceName",
                        keywordsCsv = keywords.joinToString(","),
                        pythonTemplate = code,
                        explanationEn = "Learned Python definition '$symbolName' extracted from '$sourceName'.",
                        explanationBn = "'$sourceName' ফাইল থেকে শেখা পাইথন ডেফিনিশন '$symbolName'।",
                        usageCount = 0,
                        sourceName = sourceName,
                        version = version,
                        createdAt = now
                    )
                }
                i = j
            } else {
                i++
            }
        }
        return skills.take(15)
    }

    private fun extractTitle(sourceName: String, segment: String, index: Int): String {
        val firstLine = segment.lines().firstOrNull { it.isNotBlank() }?.take(60)?.trim()
        return if (!firstLine.isNullOrBlank()) "$sourceName: $firstLine" else "$sourceName #$index"
    }

    private fun computeVocabularySize(chunks: List<KnowledgeChunkEntity>): Int {
        return chunks.flatMap { it.tokensCsv.split(",") }.filter { it.isNotBlank() }.toSet().size
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
