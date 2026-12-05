package com.example.sa4c.core

import com.example.sa4c.database.AuditRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

enum class ErrorCategory {
    TRANSIENT,
    CONFIGURATION,
    PERMISSION_DENIED,
    RESOURCE_EXHAUSTED,
    MODULE_FAULT,
    DATABASE_INTEGRITY
}

enum class RecoveryRisk { LOW_REVERSIBLE, HIGH_REQUIRES_APPROVAL }

data class EngineErrorRecord(
    val id: String = UUID.randomUUID().toString().take(8),
    val category: ErrorCategory,
    val sourceModuleId: String,
    val message: String,
    val recoveryProposal: String,
    val recoveryRisk: RecoveryRisk,
    val resolved: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

class ErrorManagementSystem(
    private val auditRepository: AuditRepository
) {
    private val _errors = MutableStateFlow<List<EngineErrorRecord>>(emptyList())
    val errors: StateFlow<List<EngineErrorRecord>> = _errors.asStateFlow()

    suspend fun reportError(
        sourceModuleId: String,
        throwable: Throwable,
        contextAction: String
    ): EngineErrorRecord {
        val category = classify(throwable)
        val (proposal, risk) = buildRecoveryProposal(category, sourceModuleId)
        val record = EngineErrorRecord(
            category = category,
            sourceModuleId = sourceModuleId,
            message = "$contextAction: ${throwable.message ?: throwable::class.simpleName}",
            recoveryProposal = proposal,
            recoveryRisk = risk
        )
        _errors.update { (listOf(record) + it).take(30) }
        auditRepository.log(
            severity = if (category == ErrorCategory.PERMISSION_DENIED) "SECURITY" else "ERROR",
            sourceModule = sourceModuleId,
            action = "ERROR_${category.name}",
            details = "${record.message} | Proposal: ${record.recoveryProposal}"
        )
        return record
    }

    suspend fun markResolved(errorId: String, resolutionNote: String) {
        _errors.update { list ->
            list.map { if (it.id == errorId) it.copy(resolved = true) else it }
        }
        auditRepository.log(
            severity = "INFO",
            sourceModule = "core.error_manager",
            action = "ERROR_RESOLVED",
            details = "Error $errorId resolved: $resolutionNote"
        )
    }

    private fun classify(t: Throwable): ErrorCategory = when (t) {
        is SecurityException -> ErrorCategory.PERMISSION_DENIED
        is IllegalArgumentException, is IllegalStateException -> ErrorCategory.CONFIGURATION
        is OutOfMemoryError -> ErrorCategory.RESOURCE_EXHAUSTED
        else -> ErrorCategory.MODULE_FAULT
    }

    private fun buildRecoveryProposal(category: ErrorCategory, moduleId: String): Pair<String, RecoveryRisk> {
        return when (category) {
            ErrorCategory.PERMISSION_DENIED ->
                "Review module permission policy for $moduleId (security override prohibited)" to RecoveryRisk.HIGH_REQUIRES_APPROVAL
            ErrorCategory.CONFIGURATION ->
                "Validate and restore affected configuration key to safe default" to RecoveryRisk.LOW_REVERSIBLE
            ErrorCategory.RESOURCE_EXHAUSTED ->
                "Pause non-critical modules and trim runtime buffers" to RecoveryRisk.LOW_REVERSIBLE
            ErrorCategory.DATABASE_INTEGRITY ->
                "Run SQLite PRAGMA integrity_check and restore latest verified checkpoint" to RecoveryRisk.HIGH_REQUIRES_APPROVAL
            ErrorCategory.TRANSIENT, ErrorCategory.MODULE_FAULT ->
                "Restart $moduleId via ModuleLifecycleManager" to RecoveryRisk.LOW_REVERSIBLE
        }
    }
}
