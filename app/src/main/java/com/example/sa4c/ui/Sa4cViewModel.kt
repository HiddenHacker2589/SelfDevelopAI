package com.example.sa4c.ui

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.sa4c.core.AppLanguage
import com.example.sa4c.core.BusMessage
import com.example.sa4c.core.BusMetrics
import com.example.sa4c.core.ConfigurationManager
import com.example.sa4c.core.CoreEngineManager
import com.example.sa4c.core.DeviceTelemetry
import com.example.sa4c.core.EngineBootState
import com.example.sa4c.core.EngineErrorRecord
import com.example.sa4c.core.OperationalContext
import com.example.sa4c.core.OrchestrationReport
import com.example.sa4c.core.RegisteredModuleInfo
import com.example.sa4c.database.AuditLogEntity
import com.example.sa4c.database.ChatMessageEntity
import com.example.sa4c.database.ConfigEntryEntity
import com.example.sa4c.database.DatabaseMetrics
import com.example.sa4c.database.KnowledgeChunkEntity
import com.example.sa4c.database.LearningSnapshotEntity
import com.example.sa4c.database.ProceduralSkillEntity
import com.example.sa4c.database.SystemTaskEntity
import com.example.sa4c.intelligence.BilingualNlpAnalyzer
import com.example.sa4c.intelligence.Bm25KnowledgeRetriever
import com.example.sa4c.intelligence.ScoredChunk
import com.example.sa4c.modules.LocalIntelligenceModule
import com.example.sa4c.modules.SelfLearningModule
import com.example.sa4c.security.PermissionPolicyRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class Sa4cViewModel(
    private val engine: CoreEngineManager
) : ViewModel() {

    val bootState: StateFlow<EngineBootState> = engine.bootState
    val telemetry: StateFlow<DeviceTelemetry> = engine.systemStateManager.telemetry
    val operationalContext: StateFlow<OperationalContext> = engine.contextManager.context
    val modules: StateFlow<List<RegisteredModuleInfo>> = engine.moduleRegistry.registeredModules
    val recentBusMessages: StateFlow<List<BusMessage>> = engine.internalBus.recentMessages
    val busMetrics: StateFlow<BusMetrics> = engine.internalBus.metrics
    val lastOrchestration: StateFlow<OrchestrationReport?> = engine.orchestrator.lastReport
    val lastIntegrityResult: StateFlow<Pair<Boolean, String>?> = engine.lastIntegrityResult
    val errors: StateFlow<List<EngineErrorRecord>> = engine.errorManagementSystem.errors
    val activeTaskCount: StateFlow<Int> = engine.taskScheduler.activeTaskCount
    val permissionPolicies: StateFlow<Map<String, PermissionPolicyRecord>> = engine.permissionController.policySnapshot
    val deniedAttemptCount: StateFlow<Int> = engine.permissionController.deniedAttemptCount

    val chatMessages: StateFlow<List<ChatMessageEntity>> = engine.localIntelligence.chatMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val knowledgeChunks: StateFlow<List<KnowledgeChunkEntity>> = engine.knowledgeRepository.chunks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val proceduralSkills: StateFlow<List<ProceduralSkillEntity>> = engine.knowledgeRepository.skills
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val learningSnapshots: StateFlow<List<LearningSnapshotEntity>> = engine.knowledgeRepository.snapshots
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val configs: StateFlow<List<ConfigEntryEntity>> = engine.configurationManager.configs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = engine.auditRepository.observeRecent(200)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentTasks: StateFlow<List<SystemTaskEntity>> = engine.taskScheduler.recentTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dbMetrics: StateFlow<DatabaseMetrics?> = engine.dbInspectorRepository.observeMetrics()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _knowledgeSearchQuery = MutableStateFlow("")
    val knowledgeSearchQuery: StateFlow<String> = _knowledgeSearchQuery.asStateFlow()

    val searchResults: StateFlow<List<ScoredChunk>> = combine(
        _knowledgeSearchQuery,
        knowledgeChunks
    ) { query, corpus ->
        if (query.isBlank()) {
            corpus.take(8).map { ScoredChunk(it, 1.0) }
        } else {
            val tokens = BilingualNlpAnalyzer.tokenize(query)
            Bm25KnowledgeRetriever.searchChunks(tokens, corpus, topK = 10)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _darkTheme = MutableStateFlow(true)
    val darkTheme: StateFlow<Boolean> = _darkTheme.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _exportedAuditJson = MutableStateFlow<String?>(null)
    val exportedAuditJson: StateFlow<String?> = _exportedAuditJson.asStateFlow()

    init {
        engine.bootIfNeeded()
    }

    fun toggleDarkTheme() {
        _darkTheme.value = !_darkTheme.value
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            val next = if (operationalContext.value.language == AppLanguage.ENGLISH) "bn" else "en"
            val result = engine.configurationManager.updateConfig(
                callerModuleId = CoreEngineManager.MOTHER_ENGINE_ID,
                key = ConfigurationManager.KEY_LOCALE,
                newValue = next
            )
            result.onFailure { _statusBanner.value = it.message }
        }
    }

    fun sendChatMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || _isThinking.value) return
        viewModelScope.launch {
            _isThinking.value = true
            try {
                engine.localIntelligence.processUserMessage(
                    sessionId = operationalContext.value.sessionId,
                    userText = clean,
                    callerModuleId = LocalIntelligenceModule.ID
                )
            } catch (e: Exception) {
                _statusBanner.value = e.message ?: "Chat processing error"
            } finally {
                _isThinking.value = false
            }
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            engine.chatRepository.clearHistory()
            engine.localIntelligence.ensureGreetingIfEmpty(
                sessionId = operationalContext.value.sessionId,
                isBengali = operationalContext.value.language == AppLanguage.BENGALI
            )
            _statusBanner.value = "Chat session reset"
        }
    }

    fun updateKnowledgeSearchQuery(query: String) {
        _knowledgeSearchQuery.value = query
    }

    fun trainFromDirectInput(sourceName: String, content: String) {
        val clean = content.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                engine.selfLearningEngine.ingestAndTrainFromText(
                    sourceName = sourceName.ifBlank { "manual_notes.txt" },
                    sourceType = "CHAT_TAUGHT",
                    rawText = clean,
                    callerModuleId = SelfLearningModule.ID
                )
            }.onSuccess { res ->
                _statusBanner.value = "Self-trained v${res.version}: +${res.newChunksAdded} chunks, +${res.skillsLearned} Python skills"
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Training failed"
            }
        }
    }

    fun importAndTrainFromUri(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val (fileName, text) = withContext(Dispatchers.IO) {
                    val name = resolveFileName(contentResolver, uri)
                    val rawBytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Unable to open selected file")
                    val decoded = rawBytes.take(512_000).toByteArray().toString(Charsets.UTF_8)
                    name to decoded
                }
                engine.selfLearningEngine.ingestAndTrainFromText(
                    sourceName = fileName,
                    sourceType = "USER_FILE",
                    rawText = text,
                    callerModuleId = SelfLearningModule.ID
                )
            }.onSuccess { res ->
                _statusBanner.value = "Trained from file (v${res.version}): +${res.newChunksAdded} chunks, +${res.skillsLearned} skills"
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "File training failed"
            }
        }
    }

    fun rollbackLearningToVersion(version: Int) {
        viewModelScope.launch {
            val (chunksRemoved, skillsRemoved) = engine.selfLearningEngine.rollbackToVersion(
                targetVersion = version,
                callerModuleId = SelfLearningModule.ID
            )
            _statusBanner.value = "Rolled back to v$version (-$chunksRemoved chunks, -$skillsRemoved skills)"
        }
    }

    fun runFullDiagnostic() {
        engine.runFullDiagnostic()
        _statusBanner.value = "Mother Engine diagnostic scheduled"
    }

    fun refreshHardwareTelemetry() {
        engine.systemStateManager.refresh()
        _statusBanner.value = "Hardware telemetry refreshed"
    }

    fun sendBusPing() {
        engine.sendBusLoopbackPing()
        _statusBanner.value = "Bus loopback ping published"
    }

    fun setModuleEnabled(moduleId: String, enabled: Boolean) {
        viewModelScope.launch {
            val result = engine.moduleRegistry.setModuleEnabled(
                callerModuleId = CoreEngineManager.MOTHER_ENGINE_ID,
                targetModuleId = moduleId,
                enabled = enabled,
                runtimeContext = engine.runtimeContext
            )
            result.onFailure {
                _statusBanner.value = it.message ?: "Module action blocked"
            }
        }
    }

    fun restartModule(moduleId: String) {
        viewModelScope.launch {
            val result = engine.moduleRegistry.restartModule(
                callerModuleId = CoreEngineManager.MOTHER_ENGINE_ID,
                targetModuleId = moduleId,
                runtimeContext = engine.runtimeContext
            )
            result.onSuccess {
                _statusBanner.value = "${it.descriptor.name} restarted (${it.status})"
            }.onFailure {
                _statusBanner.value = it.message ?: "Restart failed"
            }
        }
    }

    fun updateConfig(key: String, newValue: String) {
        viewModelScope.launch {
            val result = engine.configurationManager.updateConfig(
                callerModuleId = CoreEngineManager.MOTHER_ENGINE_ID,
                key = key,
                newValue = newValue
            )
            result.onSuccess {
                _statusBanner.value = "Saved ${it.key} = ${it.value}"
            }.onFailure {
                _statusBanner.value = it.message ?: "Config update rejected"
            }
        }
    }

    fun resetConfigsToDefaults() {
        viewModelScope.launch {
            val ok = engine.configurationManager.resetDefaults(CoreEngineManager.MOTHER_ENGINE_ID)
            _statusBanner.value = if (ok) "Defaults restored" else "Reset denied"
        }
    }

    fun verifyDatabaseIntegrity() {
        viewModelScope.launch {
            val (ok, msg) = engine.verifyDatabaseIntegrity()
            _statusBanner.value = if (ok) "SQLite integrity verified: $msg" else "SQLite fault: $msg"
        }
    }

    fun exportAuditJson() {
        viewModelScope.launch {
            _exportedAuditJson.value = engine.auditRepository.exportAllAsJson()
        }
    }

    fun dismissExportDialog() {
        _exportedAuditJson.value = null
    }

    fun resolveError(errorId: String) {
        viewModelScope.launch {
            engine.errorManagementSystem.markResolved(errorId, "Approved via Mother Engine Console")
            _statusBanner.value = "Recovery marked applied for $errorId"
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    private fun resolveFileName(resolver: ContentResolver, uri: Uri): String {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "imported_file.txt"
    }

    companion object {
        fun factory(engine: CoreEngineManager): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return Sa4cViewModel(engine) as T
                }
            }
    }
}
