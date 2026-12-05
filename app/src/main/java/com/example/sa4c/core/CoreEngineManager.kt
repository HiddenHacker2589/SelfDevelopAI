package com.example.sa4c.core

import android.content.Context
import com.example.sa4c.database.AuditRepository
import com.example.sa4c.database.ChatRepository
import com.example.sa4c.database.ConfigRepository
import com.example.sa4c.database.DatabaseInspectorRepository
import com.example.sa4c.database.KnowledgeRepository
import com.example.sa4c.database.ModuleRepository
import com.example.sa4c.database.Sa4cDatabase
import com.example.sa4c.database.TaskRepository
import com.example.sa4c.intelligence.LocalIntelligenceCoordinator
import com.example.sa4c.intelligence.SelfLearningEngine
import com.example.sa4c.modules.ConfigStorageModule
import com.example.sa4c.modules.DiagnosticsModule
import com.example.sa4c.modules.LocalIntelligenceModule
import com.example.sa4c.modules.ResourceMonitorModule
import com.example.sa4c.modules.SecurityAuditModule
import com.example.sa4c.modules.SelfLearningModule
import com.example.sa4c.security.PermissionController
import com.example.sa4c.security.Sa4cPermission
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class EngineBootState {
    OFFLINE,
    BOOTING,
    RUNNING,
    DEGRADED,
    ERROR
}

class CoreEngineManager(appContext: Context) {
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: Sa4cDatabase = Sa4cDatabase.getInstance(appContext)
    val moduleRepository = ModuleRepository(database.moduleDao())
    val configRepository = ConfigRepository(database.configDao())
    val auditRepository = AuditRepository(database.auditLogDao())
    val taskRepository = TaskRepository(database.systemTaskDao())
    val chatRepository = ChatRepository(database.chatDao())
    val knowledgeRepository = KnowledgeRepository(
        knowledgeDao = database.knowledgeDao(),
        skillDao = database.proceduralSkillDao(),
        snapshotDao = database.learningSnapshotDao()
    )
    val dbInspectorRepository = DatabaseInspectorRepository(appContext, database)

    val contextManager = ContextManager()
    val systemStateManager = SystemStateManager(appContext)
    val permissionController = PermissionController(auditRepository)
    val errorManagementSystem = ErrorManagementSystem(auditRepository)
    val internalBus = InternalCommunicationBus(permissionController, auditRepository)
    val configurationManager = ConfigurationManager(
        configRepository = configRepository,
        auditRepository = auditRepository,
        permissionController = permissionController,
        contextManager = contextManager
    )
    val taskScheduler = TaskScheduler(
        scope = engineScope,
        taskRepository = taskRepository,
        auditRepository = auditRepository,
        errorManagementSystem = errorManagementSystem
    )
    val moduleRegistry = ModuleRegistry(
        moduleRepository = moduleRepository,
        auditRepository = auditRepository,
        permissionController = permissionController,
        bus = internalBus
    )
    val orchestrator = IntelligenceOrchestrator(
        moduleRegistry = moduleRegistry,
        permissionController = permissionController,
        taskScheduler = taskScheduler,
        bus = internalBus,
        auditRepository = auditRepository
    )

    val selfLearningEngine = SelfLearningEngine(
        knowledgeRepository = knowledgeRepository,
        auditRepository = auditRepository,
        bus = internalBus
    )
    val localIntelligence = LocalIntelligenceCoordinator(
        chatRepository = chatRepository,
        knowledgeRepository = knowledgeRepository,
        selfLearningEngine = selfLearningEngine,
        systemStateManager = systemStateManager,
        moduleRegistry = moduleRegistry,
        auditRepository = auditRepository,
        bus = internalBus
    )

    private val _bootState = MutableStateFlow(EngineBootState.OFFLINE)
    val bootState: StateFlow<EngineBootState> = _bootState.asStateFlow()

    private val _engineStartedAt = MutableStateFlow(0L)
    val engineStartedAt: StateFlow<Long> = _engineStartedAt.asStateFlow()

    private val _lastIntegrityResult = MutableStateFlow<Pair<Boolean, String>?>(null)
    val lastIntegrityResult: StateFlow<Pair<Boolean, String>?> = _lastIntegrityResult.asStateFlow()

    private var booted = false

    val runtimeContext: ModuleRuntimeContext by lazy {
        ModuleRuntimeContext(
            bus = internalBus,
            configManager = configurationManager,
            systemStateManager = systemStateManager,
            contextManager = contextManager
        )
    }

    fun bootIfNeeded() {
        if (booted) return
        booted = true
        engineScope.launch {
            bootEngine()
        }
    }

    suspend fun bootEngine() {
        _bootState.value = EngineBootState.BOOTING
        _engineStartedAt.value = System.currentTimeMillis()

        permissionController.registerModulePolicy(
            moduleId = MOTHER_ENGINE_ID,
            permissions = Sa4cPermission.entries.toSet(),
            isCoreImmutable = true
        )

        configurationManager.initializeDefaults()
        val telemetry = systemStateManager.refresh()

        // Seed built-in offline Python & SA4C corpus before registering intelligence modules
        selfLearningEngine.seedBuiltinCorpusIfNeeded()

        val modules = listOf(
            LocalIntelligenceModule(localIntelligence, knowledgeRepository),
            SelfLearningModule(selfLearningEngine, knowledgeRepository),
            DiagnosticsModule(dbInspectorRepository, moduleRegistry),
            ResourceMonitorModule(systemStateManager),
            SecurityAuditModule(permissionController, auditRepository),
            ConfigStorageModule(configurationManager, auditRepository)
        )
        modules.forEach { module ->
            moduleRegistry.register(module, runtimeContext)
        }

        localIntelligence.ensureGreetingIfEmpty(
            sessionId = contextManager.context.value.sessionId,
            isBengali = contextManager.context.value.language == AppLanguage.BENGALI
        )

        val autoVerify = configurationManager.getBoolean(ConfigurationManager.KEY_AUTO_BOOT_DIAGNOSTIC, true)
        var integrityOk = true
        if (autoVerify) {
            val integrity = dbInspectorRepository.verifyIntegrity()
            _lastIntegrityResult.value = integrity
            integrityOk = integrity.first
        }

        val activeErrors = moduleRegistry.registeredModules.value.any {
            it.enabled && it.status == ModuleStatus.ERROR
        }

        _bootState.value = when {
            !integrityOk || activeErrors -> EngineBootState.DEGRADED
            else -> EngineBootState.RUNNING
        }

        auditRepository.log(
            severity = "INFO",
            sourceModule = MOTHER_ENGINE_ID,
            action = "MOTHER_ENGINE_BOOTED",
            details = "State=${_bootState.value} | Modules=${modules.size} | Tier=${telemetry.hardwareTier.name} | OfflineReady=true"
        )

        internalBus.publish(
            BusMessage(
                topic = BusTopic.ENGINE_LIFECYCLE,
                sourceModuleId = MOTHER_ENGINE_ID,
                priority = BusPriority.HIGH,
                payload = mapOf(
                    "state" to _bootState.value.name,
                    "hardwareTier" to telemetry.hardwareTier.name
                )
            )
        )
    }

    fun runFullDiagnostic() {
        orchestrator.dispatchCommand(
            callerModuleId = MOTHER_ENGINE_ID,
            targetModuleId = DiagnosticsModule.ID,
            command = DiagnosticsModule.CMD_FULL_DIAGNOSTIC,
            objective = "Full Mother Engine Self-Diagnostic",
            requiredPermission = Sa4cPermission.EXECUTE_DIAGNOSTICS
        )
    }

    fun sendBusLoopbackPing() {
        engineScope.launch {
            val sent = internalBus.publish(
                BusMessage(
                    topic = BusTopic.LOOPBACK_PING,
                    sourceModuleId = MOTHER_ENGINE_ID,
                    targetModuleId = DiagnosticsModule.ID,
                    priority = BusPriority.NORMAL,
                    payload = mapOf("pingAt" to System.currentTimeMillis().toString(), "origin" to "UserConsole")
                )
            )
            if (sent) {
                auditRepository.log(
                    severity = "INFO",
                    sourceModule = MOTHER_ENGINE_ID,
                    action = "BUS_LOOPBACK_PING",
                    details = "Loopback message verified on InternalCommunicationBus"
                )
            }
        }
    }

    suspend fun verifyDatabaseIntegrity(): Pair<Boolean, String> {
        val result = dbInspectorRepository.verifyIntegrity()
        _lastIntegrityResult.value = result
        auditRepository.log(
            severity = if (result.first) "INFO" else "ERROR",
            sourceModule = MOTHER_ENGINE_ID,
            action = "SQLITE_INTEGRITY_CHECK",
            details = "PRAGMA integrity_check -> ${result.second}"
        )
        return result
    }

    companion object {
        const val MOTHER_ENGINE_ID = "core.mother_engine"
    }
}
