package com.example.sa4c.core

import com.example.sa4c.security.Sa4cPermission

enum class ModuleCategory(val label: String) {
    CORE("Core Engine"),
    INTELLIGENCE("Local Intelligence"),
    LEARNING("Self-Learning"),
    DIAGNOSTICS("Diagnostics"),
    SECURITY("Security"),
    RESOURCE("Resource Monitor"),
    STORAGE("Config & Storage")
}

enum class ModuleStatus {
    UNINITIALIZED,
    INITIALIZING,
    ACTIVE,
    PAUSED,
    DISABLED,
    ERROR
}

data class ModuleDescriptor(
    val id: String,
    val name: String,
    val version: String,
    val category: ModuleCategory,
    val description: String,
    val requiredPermissions: Set<Sa4cPermission>,
    val dependencies: Set<String> = emptySet(),
    val isCritical: Boolean = false
)

data class ModuleHealthReport(
    val healthy: Boolean,
    val message: String,
    val checkedAt: Long = System.currentTimeMillis()
)

data class ModuleExecutionRequest(
    val command: String,
    val parameters: Map<String, String> = emptyMap(),
    val correlationId: String
)

data class ModuleExecutionResult(
    val success: Boolean,
    val summary: String,
    val payload: Map<String, String> = emptyMap(),
    val durationMs: Long = 0L
)

interface Sa4cModule {
    val descriptor: ModuleDescriptor

    suspend fun initialize(context: ModuleRuntimeContext): Boolean
    suspend fun execute(request: ModuleExecutionRequest): ModuleExecutionResult
    suspend fun healthCheck(): ModuleHealthReport
    suspend fun shutdown()
}

data class ModuleRuntimeContext(
    val bus: InternalCommunicationBus,
    val configManager: ConfigurationManager,
    val systemStateManager: SystemStateManager,
    val contextManager: ContextManager
)

data class RegisteredModuleInfo(
    val descriptor: ModuleDescriptor,
    val status: ModuleStatus,
    val enabled: Boolean,
    val healthMessage: String,
    val lastUpdatedAt: Long
)
