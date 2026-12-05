package com.example.sa4c.security

import com.example.sa4c.database.AuditRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap

enum class Sa4cPermission(val label: String, val riskLevel: RiskLevel) {
    READ_CONFIG("Read Configuration", RiskLevel.LOW),
    WRITE_CONFIG("Write Configuration", RiskLevel.MEDIUM),
    READ_DATABASE("Read Local Database", RiskLevel.LOW),
    WRITE_DATABASE("Write Local Database", RiskLevel.MEDIUM),
    PUBLISH_EVENTS("Publish Bus Events", RiskLevel.LOW),
    EXECUTE_DIAGNOSTICS("Execute System Diagnostics", RiskLevel.LOW),
    MANAGE_MODULES("Manage Module Lifecycle", RiskLevel.HIGH),
    EXPORT_DATA("Export Local Data", RiskLevel.MEDIUM)
}

enum class RiskLevel { LOW, MEDIUM, HIGH }

data class PermissionPolicyRecord(
    val moduleId: String,
    val grantedPermissions: Set<Sa4cPermission>,
    val isCoreImmutable: Boolean = false
)

data class AccessCheckResult(
    val granted: Boolean,
    val moduleId: String,
    val permission: Sa4cPermission,
    val reason: String
)

class PermissionController(
    private val auditRepository: AuditRepository
) {
    private val policies = ConcurrentHashMap<String, PermissionPolicyRecord>()
    private val _policySnapshot = MutableStateFlow<Map<String, PermissionPolicyRecord>>(emptyMap())
    val policySnapshot: StateFlow<Map<String, PermissionPolicyRecord>> = _policySnapshot.asStateFlow()

    private val _strictMode = MutableStateFlow(true)
    val strictMode: StateFlow<Boolean> = _strictMode.asStateFlow()

    private val _deniedAttemptCount = MutableStateFlow(0)
    val deniedAttemptCount: StateFlow<Int> = _deniedAttemptCount.asStateFlow()

    fun setStrictMode(enabled: Boolean) {
        _strictMode.value = enabled
    }

    fun registerModulePolicy(
        moduleId: String,
        permissions: Set<Sa4cPermission>,
        isCoreImmutable: Boolean = false
    ) {
        policies[moduleId] = PermissionPolicyRecord(
            moduleId = moduleId,
            grantedPermissions = permissions,
            isCoreImmutable = isCoreImmutable
        )
        _policySnapshot.value = policies.toMap()
    }

    fun hasPermission(moduleId: String, permission: Sa4cPermission): Boolean {
        val record = policies[moduleId] ?: return false
        return permission in record.grantedPermissions
    }

    suspend fun checkAndAudit(
        moduleId: String,
        permission: Sa4cPermission,
        operationName: String
    ): AccessCheckResult {
        val record = policies[moduleId]
        val granted = record != null && permission in record.grantedPermissions
        return if (granted) {
            AccessCheckResult(
                granted = true,
                moduleId = moduleId,
                permission = permission,
                reason = "Authorized for $operationName"
            )
        } else {
            _deniedAttemptCount.update { it + 1 }
            val reason = if (record == null) {
                "Unregistered module '$moduleId' attempted $operationName without ${permission.name}"
            } else {
                "Module '$moduleId' lacks ${permission.name} for $operationName"
            }
            auditRepository.log(
                severity = "SECURITY",
                sourceModule = "security.permission_controller",
                action = "PERMISSION_DENIED",
                details = reason,
                verified = true
            )
            AccessCheckResult(
                granted = false,
                moduleId = moduleId,
                permission = permission,
                reason = reason
            )
        }
    }

    suspend fun toggleModulePermission(
        moduleId: String,
        permission: Sa4cPermission
    ): Boolean {
        val existing = policies[moduleId] ?: return false
        if (existing.isCoreImmutable) {
            auditRepository.log(
                severity = "SECURITY",
                sourceModule = "security.permission_controller",
                action = "IMMUTABLE_POLICY_PROTECTED",
                details = "Blocked attempt to modify immutable core security policy for $moduleId",
                verified = true
            )
            return false
        }
        val updatedSet = if (permission in existing.grantedPermissions) {
            existing.grantedPermissions - permission
        } else {
            existing.grantedPermissions + permission
        }
        policies[moduleId] = existing.copy(grantedPermissions = updatedSet)
        _policySnapshot.value = policies.toMap()
        auditRepository.log(
            severity = "SECURITY",
            sourceModule = "security.permission_controller",
            action = if (permission in updatedSet) "PERMISSION_GRANTED" else "PERMISSION_REVOKED",
            details = "${permission.name} for $moduleId",
            verified = true
        )
        return true
    }
}
