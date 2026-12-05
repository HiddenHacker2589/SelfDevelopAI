package com.example.sa4c.modules

import com.example.sa4c.core.ModuleCategory
import com.example.sa4c.core.ModuleDescriptor
import com.example.sa4c.core.ModuleExecutionRequest
import com.example.sa4c.core.ModuleExecutionResult
import com.example.sa4c.core.ModuleHealthReport
import com.example.sa4c.core.ModuleRuntimeContext
import com.example.sa4c.core.Sa4cModule
import com.example.sa4c.database.KnowledgeRepository
import com.example.sa4c.intelligence.LocalIntelligenceCoordinator
import com.example.sa4c.intelligence.SelfLearningEngine
import com.example.sa4c.security.Sa4cPermission

class LocalIntelligenceModule(
    private val coordinator: LocalIntelligenceCoordinator,
    private val knowledgeRepository: KnowledgeRepository
) : Sa4cModule {

    override val descriptor = ModuleDescriptor(
        id = ID,
        name = "Built-in Local Intelligence Core",
        version = "2.0.0",
        category = ModuleCategory.INTELLIGENCE,
        description = "Zero-config offline bilingual (EN/BN) chat, Python 3 code synthesizer, static analyzer, and BM25 retriever.",
        requiredPermissions = setOf(
            Sa4cPermission.READ_DATABASE,
            Sa4cPermission.WRITE_DATABASE,
            Sa4cPermission.PUBLISH_EVENTS
        ),
        isCritical = true
    )

    override suspend fun initialize(context: ModuleRuntimeContext): Boolean = true

    override suspend fun execute(request: ModuleExecutionRequest): ModuleExecutionResult {
        return when (request.command) {
            CMD_CHAT -> {
                val prompt = request.parameters["prompt"] ?: return ModuleExecutionResult(false, "Missing prompt")
                val sessionId = request.parameters["sessionId"] ?: "default"
                val reply = coordinator.processUserMessage(sessionId, prompt, ID)
                ModuleExecutionResult(
                    success = true,
                    summary = reply.content.take(120),
                    payload = mapOf("sources" to reply.sourcesUsed, "lang" to reply.languageDetected)
                )
            }
            else -> ModuleExecutionResult(false, "Unknown command: ${request.command}")
        }
    }

    override suspend fun healthCheck(): ModuleHealthReport {
        val skillsCount = knowledgeRepository.getAllSkillsSnapshot().size
        return ModuleHealthReport(
            healthy = skillsCount > 0,
            message = "Offline Core Ready ($skillsCount Python skills active, 0 external APIs)"
        )
    }

    override suspend fun shutdown() = Unit

    companion object {
        const val ID = "mod.intelligence.local"
        const val CMD_CHAT = "CHAT_INFERENCE"
    }
}

class SelfLearningModule(
    private val selfLearningEngine: SelfLearningEngine,
    private val knowledgeRepository: KnowledgeRepository
) : Sa4cModule {

    override val descriptor = ModuleDescriptor(
        id = ID,
        name = "Self-Learning & Knowledge Engine",
        version = "2.0.0",
        category = ModuleCategory.LEARNING,
        description = "Ingests local files (.py, .txt, .md, .json, .csv), deduplicates via SHA-256, extracts Python skills, and maintains versioned BM25 snapshots.",
        requiredPermissions = setOf(
            Sa4cPermission.READ_DATABASE,
            Sa4cPermission.WRITE_DATABASE,
            Sa4cPermission.PUBLISH_EVENTS
        ),
        isCritical = false
    )

    override suspend fun initialize(context: ModuleRuntimeContext): Boolean {
        selfLearningEngine.seedBuiltinCorpusIfNeeded()
        return true
    }

    override suspend fun execute(request: ModuleExecutionRequest): ModuleExecutionResult {
        return when (request.command) {
            CMD_TRAIN_TEXT -> {
                val source = request.parameters["sourceName"] ?: "user_input.txt"
                val text = request.parameters["text"] ?: return ModuleExecutionResult(false, "Empty training text")
                val res = selfLearningEngine.ingestAndTrainFromText(source, "USER_FILE", text, ID)
                ModuleExecutionResult(
                    success = true,
                    summary = "Trained v${res.version}: +${res.newChunksAdded} chunks, +${res.skillsLearned} skills",
                    payload = mapOf("version" to res.version.toString(), "vocab" to res.vocabularySize.toString())
                )
            }
            else -> ModuleExecutionResult(false, "Unsupported learning command: ${request.command}")
        }
    }

    override suspend fun healthCheck(): ModuleHealthReport {
        val version = knowledgeRepository.getMaxLearningVersion()
        val chunks = knowledgeRepository.getAllChunksSnapshot().size
        return ModuleHealthReport(
            healthy = version >= 1,
            message = "Index v$version ($chunks chunks indexed)"
        )
    }

    override suspend fun shutdown() = Unit

    companion object {
        const val ID = "mod.learning.engine"
        const val CMD_TRAIN_TEXT = "TRAIN_FROM_TEXT"
    }
}
