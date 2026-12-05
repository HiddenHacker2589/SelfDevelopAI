package com.example.sa4c.core

import com.example.sa4c.database.AuditRepository
import com.example.sa4c.database.ModuleRepository
import com.example.sa4c.database.ModuleStateEntity
import com.example.sa4c.security.PermissionController
import com.example.sa4c.security.Sa4cPermission
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

class ModuleRegistry(
    private val moduleRepository: ModuleRepository,
    private val auditRepository: AuditRepository,
    private val permissionController: PermissionController,
    private val bus: InternalCommunicationBus
) {
    private val modules = ConcurrentHashMap<String, Sa4cModule>()
    private val runtimeStates = ConcurrentHashMap<String, RegisteredModuleInfo>()

    private val _registeredModules = MutableStateFlow<List<RegisteredModuleInfo>>(emptyList())
    val registeredModules: StateFlow<List<RegisteredModuleInfo>> = _registeredModules.asStateFlow()

    suspend fun register(module: Sa4cModule, runtimeContext: ModuleRuntimeContext) {
        val desc = module.descriptor
        modules[desc.id] = module

        permissionController.registerModulePolicy(
            moduleId = desc.id,
            permissions = desc.requiredPermissions,
            isCoreImmutable = desc.isCritical
        )

        val persisted = moduleRepository.getById(desc.id)
        val shouldEnable = persisted?.enabled ?: true

        val initialInfo = RegisteredModuleInfo(
            descriptor = desc,
            status = if (shouldEnable) ModuleStatus.INITIALIZING else ModuleStatus.DISABLED,
            enabled = shouldEnable,
            healthMessage = if (shouldEnable) "Initializing..." else "Disabled by user configuration",
            lastUpdatedAt = System.currentTimeMillis()
        )
        runtimeStates[desc.id] = initialInfo
        publishSnapshot()

        if (shouldEnable) {
            startModuleInternal(module, runtimeContext)
        } else {
            persistModuleState(initialInfo)
        }
    }

    fun getModule(moduleId: String): Sa4cModule? = modules[moduleId]

    fun getModuleInfo(moduleId: String): RegisteredModuleInfo? = runtimeStates[moduleId]

    suspend fun setModuleEnabled(
        callerModuleId: String,
        targetModuleId: String,
        enabled: Boolean,
        runtimeContext: ModuleRuntimeContext
    ): Result<RegisteredModuleInfo> {
        val access = permissionController.checkAndAudit(
            moduleId = callerModuleId,
            permission = Sa4cPermission.MANAGE_MODULES,
            operationName = "module.setEnabled($targetModuleId, $enabled)"
        )
        if (!access.granted) {
            return Result.failure(SecurityException(access.reason))
        }

        val module = modules[targetModuleId]
            ?: return Result.failure(IllegalArgumentException("Module not found: $targetModuleId"))

        if (!enabled && module.descriptor.isCritical) {
            auditRepository.log(
                severity = "SECURITY",
                sourceModule = callerModuleId,
                action = "CRITICAL_MODULE_PROTECTED",
                details = "Blocked attempt to disable critical module $targetModuleId"
            )
            return Result.failure(SecurityException("Critical core module '${module.descriptor.name}' cannot be disabled"))
        }

        return if (enabled) {
            val missingDeps = module.descriptor.dependencies.filter { depId ->
                runtimeStates[depId]?.status != ModuleStatus.ACTIVE
            }
            if (missingDeps.isNotEmpty()) {
                return Result.failure(IllegalStateException("Missing active dependencies: ${missingDeps.joinToString()}"))
            }
            val started = startModuleInternal(module, runtimeContext)
            Result.success(started)
        } else {
            module.shutdown()
            val updated = RegisteredModuleInfo(
                descriptor = module.descriptor,
                status = ModuleStatus.DISABLED,
                enabled = false,
                healthMessage = "Module cleanly shut down",
                lastUpdatedAt = System.currentTimeMillis()
            )
            runtimeStates[targetModuleId] = updated
            persistModuleState(updated)
            publishSnapshot()
            auditRepository.log(
                severity = "INFO",
                sourceModule = callerModuleId,
                action = "MODULE_DISABLED",
                details = "${module.descriptor.name} ($targetModuleId) disabled"
            )
            bus.publish(
                BusMessage(
                    topic = BusTopic.MODULE_STATE,
                    sourceModuleId = "core.mother_engine",
                    payload = mapOf("moduleId" to targetModuleId, "status" to ModuleStatus.DISABLED.name)
                )
            )
            Result.success(updated)
        }
    }

    suspend fun restartModule(
        callerModuleId: String,
        targetModuleId: String,
        runtimeContext: ModuleRuntimeContext
    ): Result<RegisteredModuleInfo> {
        val access = permissionController.checkAndAudit(
            moduleId = callerModuleId,
            permission = Sa4cPermission.MANAGE_MODULES,
            operationName = "module.restart($targetModuleId)"
        )
        if (!access.granted) return Result.failure(SecurityException(access.reason))

        val module = modules[targetModuleId]
            ?: return Result.failure(IllegalArgumentException("Module not found: $targetModuleId"))

        module.shutdown()
        val restarted = startModuleInternal(module, runtimeContext)
        auditRepository.log(
            severity = "INFO",
            sourceModule = callerModuleId,
            action = "MODULE_RESTARTED",
            details = "Restarted ${module.descriptor.name}: ${restarted.status}"
        )
        return Result.success(restarted)
    }

    suspend fun runHealthChecks(): List<Pair<String, ModuleHealthReport>> {
        val results = mutableListOf<Pair<String, ModuleHealthReport>>()
        for ((id, module) in modules) {
            val current = runtimeStates[id] ?: continue
            if (!current.enabled) continue
            val report = try {
                module.healthCheck()
            } catch (e: Exception) {
                ModuleHealthReport(healthy = false, message = e.message ?: "Health check exception")
            }
            val updated = current.copy(
                status = if (report.healthy) ModuleStatus.ACTIVE else ModuleStatus.ERROR,
                healthMessage = report.message,
                lastUpdatedAt = report.checkedAt
            )
            runtimeStates[id] = updated
            persistModuleState(updated)
            results += id to report
        }
        publishSnapshot()
        return results
    }

    suspend fun shutdownAll() {
        modules.values.forEach { module ->
            runCatching { module.shutdown() }
        }
    }

    private suspend fun startModuleInternal(
        module: Sa4cModule,
        runtimeContext: ModuleRuntimeContext
    ): RegisteredModuleInfo {
        val desc = module.descriptor
        val initOk = try {
            module.initialize(runtimeContext)
        } catch (e: Exception) {
            false
        }
        val health = if (initOk) {
            runCatching { module.healthCheck() }
                .getOrElse { ModuleHealthReport(false, it.message ?: "Health probe failed") }
        } else {
            ModuleHealthReport(false, "Initialization returned false")
        }

        val finalStatus = if (initOk && health.healthy) ModuleStatus.ACTIVE else ModuleStatus.ERROR
        val info = RegisteredModuleInfo(
            descriptor = desc,
            status = finalStatus,
            enabled = true,
            healthMessage = health.message,
            lastUpdatedAt = System.currentTimeMillis()
        )
        runtimeStates[desc.id] = info
        persistModuleState(info)
        publishSnapshot()

        auditRepository.log(
            severity = if (finalStatus == ModuleStatus.ACTIVE) "INFO" else "ERROR",
            sourceModule = desc.id,
            action = "MODULE_BOOT_${finalStatus.name}",
            details = "${desc.name} v${desc.version}: ${health.message}"
        )
        bus.publish(
            BusMessage(
                topic = BusTopic.MODULE_STATE,
                sourceModuleId = "core.mother_engine",
                payload = mapOf("moduleId" to desc.id, "status" to finalStatus.name)
            )
        )
        return info
    }

    private suspend fun persistModuleState(info: RegisteredModuleInfo) {
        moduleRepository.upsert(
            ModuleStateEntity(
                moduleId = info.descriptor.id,
                displayName = info.descriptor.name,
                version = info.descriptor.version,
                category = info.descriptor.category.label,
                status = info.status.name,
                enabled = info.enabled,
                healthMessage = info.healthMessage,
                lastUpdatedAt = info.lastUpdatedAt
            )
        )
    }

    private fun publishSnapshot() {
        _registeredModules.value = runtimeStates.values
            .sortedWith(compareBy({ it.descriptor.category.ordinal }, { it.descriptor.name }))
    }
}
