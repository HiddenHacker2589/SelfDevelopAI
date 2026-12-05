package com.example.sa4c.core

import com.example.sa4c.database.AuditRepository
import com.example.sa4c.security.PermissionController
import com.example.sa4c.security.Sa4cPermission
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class OrchestrationReport(
    val requestId: String,
    val objective: String,
    val targetModuleId: String,
    val success: Boolean,
    val summary: String,
    val payload: Map<String, String> = emptyMap(),
    val durationMs: Long,
    val timestamp: Long = System.currentTimeMillis()
)

class IntelligenceOrchestrator(
    private val moduleRegistry: ModuleRegistry,
    private val permissionController: PermissionController,
    private val taskScheduler: TaskScheduler,
    private val bus: InternalCommunicationBus,
    private val auditRepository: AuditRepository
) {
    private val _lastReport = MutableStateFlow<OrchestrationReport?>(null)
    val lastReport: StateFlow<OrchestrationReport?> = _lastReport.asStateFlow()

    fun dispatchCommand(
        callerModuleId: String,
        targetModuleId: String,
        command: String,
        objective: String,
        parameters: Map<String, String> = emptyMap(),
        requiredPermission: Sa4cPermission = Sa4cPermission.EXECUTE_DIAGNOSTICS
    ): String {
        val requestId = "req_" + UUID.randomUUID().toString().take(8)
        return taskScheduler.schedule(
            title = objective,
            targetModuleId = targetModuleId,
            priority = TaskPriority.HIGH
        ) {
            val start = System.currentTimeMillis()
            // Step 1: Central security permission check
            val access = permissionController.checkAndAudit(
                moduleId = callerModuleId,
                permission = requiredPermission,
                operationName = "orchestrate($targetModuleId.$command)"
            )
            if (!access.granted) {
                return@schedule Result.failure(SecurityException(access.reason))
            }

            // Step 2: Validate target module state
            val info = moduleRegistry.getModuleInfo(targetModuleId)
                ?: return@schedule Result.failure(IllegalArgumentException("Module '$targetModuleId' is not registered"))

            if (!info.enabled || info.status != ModuleStatus.ACTIVE) {
                return@schedule Result.failure(
                    IllegalStateException("Module '${info.descriptor.name}' is ${info.status} and cannot execute '$command'")
                )
            }

            val module = moduleRegistry.getModule(targetModuleId)
                ?: return@schedule Result.failure(IllegalStateException("Module instance unavailable: $targetModuleId"))

            // Step 3: Execute inside module boundary
            val execResult = module.execute(
                ModuleExecutionRequest(
                    command = command,
                    parameters = parameters,
                    correlationId = requestId
                )
            )
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)

            // Step 4: Publish verified event on Internal Communication Bus
            bus.publish(
                BusMessage(
                    topic = BusTopic.TASK_EVENT,
                    sourceModuleId = "core.mother_engine",
                    targetModuleId = targetModuleId,
                    priority = BusPriority.NORMAL,
                    payload = mapOf(
                        "requestId" to requestId,
                        "command" to command,
                        "success" to execResult.success.toString(),
                        "durationMs" to elapsed.toString()
                    )
                )
            )

            // Step 5: Record verifiable report
            val report = OrchestrationReport(
                requestId = requestId,
                objective = objective,
                targetModuleId = targetModuleId,
                success = execResult.success,
                summary = execResult.summary,
                payload = execResult.payload,
                durationMs = elapsed
            )
            _lastReport.value = report

            auditRepository.log(
                severity = if (execResult.success) "INFO" else "WARN",
                sourceModule = "core.orchestrator",
                action = "ORCHESTRATION_${if (execResult.success) "VERIFIED" else "FAILED"}",
                details = "$objective -> ${execResult.summary} (${elapsed}ms)"
            )

            if (execResult.success) {
                Result.success(execResult.summary)
            } else {
                Result.failure(IllegalStateException(execResult.summary))
            }
        }
    }
}
