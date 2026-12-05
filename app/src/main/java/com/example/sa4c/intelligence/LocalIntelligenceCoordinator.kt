package com.example.sa4c.intelligence

import com.example.sa4c.core.BusMessage
import com.example.sa4c.core.BusPriority
import com.example.sa4c.core.BusTopic
import com.example.sa4c.core.InternalCommunicationBus
import com.example.sa4c.core.ModuleRegistry
import com.example.sa4c.core.ModuleStatus
import com.example.sa4c.core.SystemStateManager
import com.example.sa4c.database.AuditRepository
import com.example.sa4c.database.ChatMessageEntity
import com.example.sa4c.database.ChatRepository
import com.example.sa4c.database.KnowledgeRepository
import kotlinx.coroutines.flow.Flow

class LocalIntelligenceCoordinator(
    private val chatRepository: ChatRepository,
    private val knowledgeRepository: KnowledgeRepository,
    private val selfLearningEngine: SelfLearningEngine,
    private val systemStateManager: SystemStateManager,
    private val moduleRegistry: ModuleRegistry,
    private val auditRepository: AuditRepository,
    private val bus: InternalCommunicationBus
) {
    val chatMessages: Flow<List<ChatMessageEntity>> = chatRepository.messages

    suspend fun ensureGreetingIfEmpty(sessionId: String, isBengali: Boolean) {
        val existing = chatRepository.getRecentSnapshot(1)
        if (existing.isNotEmpty()) return

        val greeting = if (isBengali) {
            "হ্যালো! আমি SA4C-এর বিল্ট-ইন অফলাইন ইন্টেলিজেন্স কোর। কোনো মডেল সিলেক্ট বা ইন্টারনেট ছাড়াই আপনি আমার সাথে সরাসরি কথা বলতে পারেন, পাইথন কোড লিখতে বা ডিবাগ করতে বলতে পারেন, এবং যেকোনো ফাইল (.py, .txt, .md, .json) আপলোড করলে আমি নিজে থেকেই তা শিখে নেব।"
        } else {
            "Hello! I am SA4C's built-in offline intelligence core. No model selection or internet is needed—ask me anything, request or debug Python 3 code, or import local files (.py, .txt, .md, .json, .csv) so I can self-train and answer from your knowledge."
        }

        chatRepository.appendMessage(
            ChatMessageEntity(
                sessionId = sessionId,
                role = "ASSISTANT",
                content = greeting,
                codeBlock = null,
                languageDetected = if (isBengali) "bn" else "en",
                sourcesUsed = "SA4C Built-in Local Core",
                confidence = 1.0f,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun processUserMessage(
        sessionId: String,
        userText: String,
        callerModuleId: String
    ): ChatMessageEntity {
        val trimmed = userText.trim()
        val analyzed = BilingualNlpAnalyzer.analyze(trimmed)
        val langCode = if (analyzed.isBengali) "bn" else "en"

        // Save user message first
        chatRepository.appendMessage(
            ChatMessageEntity(
                sessionId = sessionId,
                role = "USER",
                content = trimmed,
                codeBlock = analyzed.extractedCodeBlock,
                languageDetected = langCode,
                sourcesUsed = "",
                confidence = 1.0f,
                timestamp = System.currentTimeMillis()
            )
        )

        val chunks = knowledgeRepository.getAllChunksSnapshot()
        val skills = knowledgeRepository.getAllSkillsSnapshot()
        val recentHistory = chatRepository.getRecentSnapshot(6)

        val reply = when (analyzed.intent) {
            UserIntent.TEACH_KNOWLEDGE -> {
                val cleanFact = trimmed.substringAfter(":").trim().ifEmpty { trimmed }
                val trainResult = selfLearningEngine.ingestAndTrainFromText(
                    sourceName = "chat.taught",
                    sourceType = "CHAT_TAUGHT",
                    rawText = cleanFact,
                    callerModuleId = callerModuleId
                )
                val msg = if (analyzed.isBengali) {
                    "ধন্যবাদ! আমি নতুন তথ্যটি শিখে ভলিউম v${trainResult.version}-এ সংরক্ষণ করেছি (+${trainResult.newChunksAdded}টি জ্ঞান অংশ, +${trainResult.skillsLearned}টি পাইথন স্কিল)। মোট শব্দভান্ডার: ${trainResult.vocabularySize}।"
                } else {
                    "Learned and indexed into local version v${trainResult.version} (+${trainResult.newChunksAdded} chunk(s), +${trainResult.skillsLearned} Python skill(s), vocabulary=${trainResult.vocabularySize}). I will use this offline from now on."
                }
                DraftReply(
                    content = msg,
                    codeBlock = null,
                    sources = "Self-Training v${trainResult.version}",
                    confidence = 0.96f
                )
            }

            UserIntent.PYTHON_ANALYZE -> {
                val codeToCheck = analyzed.extractedCodeBlock ?: trimmed
                val analysis = PythonExpertEngine.analyzePythonCode(codeToCheck, analyzed.isBengali)
                DraftReply(
                    content = analysis.explanation,
                    codeBlock = analysis.code,
                    sources = analysis.sourceLabel,
                    confidence = analysis.confidence
                )
            }

            UserIntent.PYTHON_SYNTHESIS -> {
                val matchedSkills = Bm25KnowledgeRetriever.searchSkills(analyzed.normalizedTokens, skills)
                val matchedChunks = Bm25KnowledgeRetriever.searchChunks(analyzed.normalizedTokens, chunks, topK = 2)
                val synth = PythonExpertEngine.synthesize(analyzed, matchedSkills, matchedChunks)
                synth.matchedSkillId?.let { knowledgeRepository.incrementSkillUsage(it) }
                DraftReply(
                    content = synth.explanation,
                    codeBlock = synth.code,
                    sources = synth.sourceLabel,
                    confidence = synth.confidence
                )
            }

            UserIntent.SYSTEM_INSPECT -> {
                val t = systemStateManager.refresh()
                val mods = moduleRegistry.registeredModules.value
                val activeCount = mods.count { it.status == ModuleStatus.ACTIVE }
                val latestVersion = knowledgeRepository.getMaxLearningVersion()
                val msg = if (analyzed.isBengali) {
                    "SA4C সম্পূর্ণ অফলাইনে সচল আছে।\n• অ্যাক্টিভ মডিউল: $activeCount/${mods.size}\n• ফ্রি র‍্যাম: ${t.availableRamMb}/${t.totalRamMb} MB | স্টোরেজ: ${t.availableStorageMb} MB ফ্রি\n• শেখা জ্ঞান ভলিউম: v$latestVersion (${chunks.size}টি অংশ, ${skills.size}টি পাইথন স্কিল)"
                } else {
                    "SA4C is running 100% offline.\n• Active Modules: $activeCount/${mods.size}\n• Memory: ${t.availableRamMb}/${t.totalRamMb} MB RAM free | Storage: ${t.availableStorageMb} MB free\n• Knowledge Corpus: v$latestVersion (${chunks.size} indexed chunks, ${skills.size} Python skills)"
                }
                DraftReply(
                    content = msg,
                    codeBlock = null,
                    sources = "SystemStateManager + KnowledgeStore",
                    confidence = 0.99f
                )
            }

            UserIntent.KNOWLEDGE_QUERY, UserIntent.CONVERSATIONAL -> {
                val matchedChunks = Bm25KnowledgeRetriever.searchChunks(analyzed.normalizedTokens, chunks, topK = 3)
                val matchedSkills = Bm25KnowledgeRetriever.searchSkills(analyzed.normalizedTokens, skills, topK = 1)

                when {
                    matchedChunks.isNotEmpty() && matchedChunks.first().score >= 0.45 -> {
                        val top = matchedChunks.first().chunk
                        val additional = matchedChunks.drop(1).joinToString(" • ") { it.chunk.title }
                        val header = if (analyzed.isBengali) {
                            "স্থানীয় জ্ঞান ভান্ডার (${top.sourceName}) থেকে প্রাপ্ত তথ্য:\n\n${top.content}"
                        } else {
                            "From local knowledge (${top.sourceName}):\n\n${top.content}"
                        }
                        val fullText = if (additional.isNotBlank()) {
                            "$header\n\n" + (if (analyzed.isBengali) "আরও প্রাসঙ্গিক: " else "Also related: ") + additional
                        } else header

                        DraftReply(
                            content = fullText,
                            codeBlock = top.codeSnippet ?: matchedSkills.firstOrNull()?.skill?.pythonTemplate,
                            sources = matchedChunks.joinToString(", ") { it.chunk.sourceName },
                            confidence = (0.70f + matchedChunks.first().score.toFloat() * 0.08f).coerceAtMost(0.95f)
                        )
                    }

                    matchedSkills.isNotEmpty() && matchedSkills.first().score >= 1.5 -> {
                        val skill = matchedSkills.first().skill
                        knowledgeRepository.incrementSkillUsage(skill.skillId)
                        DraftReply(
                            content = if (analyzed.isBengali) skill.explanationBn else skill.explanationEn,
                            codeBlock = skill.pythonTemplate,
                            sources = "Skill: ${skill.name}",
                            confidence = 0.85f
                        )
                    }

                    else -> {
                        val msg = buildConversationalResponse(analyzed, chunks.size, skills.size, recentHistory.size)
                        DraftReply(
                            content = msg,
                            codeBlock = null,
                            sources = "SA4C Bilingual Core",
                            confidence = 0.80f
                        )
                    }
                }
            }
        }

        val assistantMsg = ChatMessageEntity(
            sessionId = sessionId,
            role = "ASSISTANT",
            content = reply.content,
            codeBlock = reply.codeBlock,
            languageDetected = langCode,
            sourcesUsed = reply.sources,
            confidence = reply.confidence,
            timestamp = System.currentTimeMillis()
        )
        val savedId = chatRepository.appendMessage(assistantMsg)

        auditRepository.log(
            severity = "INFO",
            sourceModule = callerModuleId,
            action = "LOCAL_INFERENCE_${analyzed.intent.name}",
            details = "Lang=$langCode | Sources=${reply.sources}"
        )
        bus.publish(
            BusMessage(
                topic = BusTopic.INTELLIGENCE_REPLY,
                sourceModuleId = callerModuleId,
                priority = BusPriority.NORMAL,
                payload = mapOf("intent" to analyzed.intent.name, "lang" to langCode)
            )
        )

        return assistantMsg.copy(id = savedId)
    }

    private fun buildConversationalResponse(
        analyzed: AnalyzedPrompt,
        chunkCount: Int,
        skillCount: Int,
        historyTurns: Int
    ): String {
        val lower = analyzed.rawText.lowercase()
        val isGreeting = listOf("hi", "hello", "hey", "salam", "হ্যালো", "হাই", "কেমন", "সালাম").any { lower.contains(it) }
        return if (analyzed.isBengali) {
            if (isGreeting) {
                "হ্যালো ভাই! আমি পুরোপুরি অফলাইনে আপনার ফোনেই কাজ করছি—আলাদা কোনো মডেল বেছে নিতে হবে না। আমার ভেতরে এখন ${skillCount}টি পাইথন স্কিল এবং ${chunkCount}টি জ্ঞানের অংশ সংরক্ষিত আছে। আপনি চাইলে আমাকে পাইথন কোড লিখতে বলতে পারেন, কোড পেস্ট করে বাগ চেক করতে পারেন, অথবা 'মনে রাখো: ...' লিখে কিংবা নতুন ফাইল দিয়ে আমাকে শেখাতে পারেন!"
            } else {
                "আমি আপনার কথাটি বুঝেছি (কথোপকথন ধাপ: $historyTurns)। নির্দিষ্ট বিষয়ে উত্তর দিতে চাইলে:\n• পাইথন কোড চাইলে লিখুন: 'পাইথনে quicksort বা sqlite কোড লিখে দাও'\n• কোড যাচাই করতে চাইলে পাইথন কোড পেস্ট করুন\n• নতুন তথ্য শেখাতে চাইলে লিখুন: 'মনে রাখো: ...' অথবা Learn ট্যাব থেকে যেকোনো .py/.txt/.md ফাইল যোগ করুন।"
            }
        } else {
            if (isGreeting) {
                "Hello! I am running 100% offline inside SA4C with zero model selection required ($skillCount Python skills and $chunkCount knowledge chunks ready). Ask me to write or debug Python 3 code, type 'Remember: ...' to teach me directly, or import local files in the Learn tab."
            } else {
                "Got it (context turns: $historyTurns). To get the best offline result:\n• Ask for Python code (e.g., 'Write a Python asyncio pool or SQLite CRUD class')\n• Paste Python code to run my static syntax & safety checker\n• Teach me directly with 'Remember: <fact>' or import a .py / .txt / .md / .json file in the Learn tab."
            }
        }
    }

    private data class DraftReply(
        val content: String,
        val codeBlock: String?,
        val sources: String,
        val confidence: Float
    )
}
