package com.example.sa4c.core

import com.example.sa4c.database.AuditRepository
import com.example.sa4c.database.ConfigEntryEntity
import com.example.sa4c.database.ConfigRepository
import com.example.sa4c.security.PermissionController
import com.example.sa4c.security.Sa4cPermission
import kotlinx.coroutines.flow.Flow

class ConfigurationManager(
    private val configRepository: ConfigRepository,
    private val auditRepository: AuditRepository,
    private val permissionController: PermissionController,
    private val contextManager: ContextManager
) {
    val configs: Flow<List<ConfigEntryEntity>> = configRepository.configs

    suspend fun initializeDefaults() {
        val now = System.currentTimeMillis()
        val defaults = listOf(
            ConfigEntryEntity(
                key = KEY_LOCALE,
                value = "en",
                valueType = "ENUM(en,bn)",
                category = "Interface",
                description = "Primary interface & intelligence language (English / Bengali)",
                isMutable = true,
                updatedAt = now
            ),
            ConfigEntryEntity(
                key = KEY_LOG_LEVEL,
                value = "INFO",
                valueType = "ENUM(DEBUG,INFO,WARN,ERROR)",
                category = "Diagnostics",
                description = "Minimum audit severity captured during routine operations",
                isMutable = true,
                updatedAt = now
            ),
            ConfigEntryEntity(
                key = KEY_MAX_CONCURRENT_TASKS,
                value = "4",
                valueType = "INT(1..16)",
                category = "Scheduler",
                description = "Maximum parallel tasks scheduled by Mother Engine",
                isMutable = true,
                updatedAt = now
            ),
            ConfigEntryEntity(
                key = KEY_STRICT_PERMISSIONS,
                value = "true",
                valueType = "BOOLEAN",
                category = "Security",
                description = "Enforce least-privilege permission gates across all modules",
                isMutable = false,
                updatedAt = now
            ),
            ConfigEntryEntity(
                key = KEY_PREFER_OFFLINE,
                value = "true",
                valueType = "BOOLEAN",
                category = "Runtime",
                description = "Prioritize local-only operation without external API dependencies",
                isMutable = true,
                updatedAt = now
            ),
            ConfigEntryEntity(
                key = KEY_AUTO_BOOT_DIAGNOSTIC,
                value = "true",
                valueType = "BOOLEAN",
                category = "Diagnostics",
                description = "Run database & module integrity verification automatically on boot",
                isMutable = true,
                updatedAt = now
            )
        )
        configRepository.seedDefaults(defaults)
        syncRuntimeContextFromDb()
    }

    suspend fun syncRuntimeContextFromDb() {
        val locale = configRepository.getByKey(KEY_LOCALE)?.value ?: "en"
        contextManager.setLanguage(if (locale == "bn") AppLanguage.BENGALI else AppLanguage.ENGLISH)

        val offline = configRepository.getByKey(KEY_PREFER_OFFLINE)?.value?.toBooleanStrictOrNull() ?: true
        contextManager.setPreferOfflineMode(offline)

        val strict = configRepository.getByKey(KEY_STRICT_PERMISSIONS)?.value?.toBooleanStrictOrNull() ?: true
        permissionController.setStrictMode(strict)
    }

    suspend fun updateConfig(
        callerModuleId: String,
        key: String,
        newValue: String
    ): Result<ConfigEntryEntity> {
        val access = permissionController.checkAndAudit(
            moduleId = callerModuleId,
            permission = Sa4cPermission.WRITE_CONFIG,
            operationName = "config.update($key)"
        )
        if (!access.granted) {
            return Result.failure(SecurityException(access.reason))
        }

        val existing = configRepository.getByKey(key)
            ?: return Result.failure(IllegalArgumentException("Unknown config key: $key"))

        if (!existing.isMutable) {
            auditRepository.log(
                severity = "SECURITY",
                sourceModule = callerModuleId,
                action = "IMMUTABLE_CONFIG_BLOCKED",
                details = "Blocked attempt to mutate protected key $key"
            )
            return Result.failure(SecurityException("Configuration key '$key' is security-protected"))
        }

        val validated = validateValue(existing, newValue)
            ?: return Result.failure(IllegalArgumentException("Invalid value '$newValue' for ${existing.valueType}"))

        val updated = existing.copy(value = validated, updatedAt = System.currentTimeMillis())
        configRepository.upsert(updated)
        syncRuntimeContextFromDb()
        auditRepository.log(
            severity = "INFO",
            sourceModule = callerModuleId,
            action = "CONFIG_UPDATED",
            details = "$key changed from '${existing.value}' to '$validated'"
        )
        return Result.success(updated)
    }

    suspend fun resetDefaults(callerModuleId: String): Boolean {
        val access = permissionController.checkAndAudit(
            moduleId = callerModuleId,
            permission = Sa4cPermission.WRITE_CONFIG,
            operationName = "config.resetDefaults"
        )
        if (!access.granted) return false

        val now = System.currentTimeMillis()
        val defaults = mapOf(
            KEY_LOCALE to "en",
            KEY_LOG_LEVEL to "INFO",
            KEY_MAX_CONCURRENT_TASKS to "4",
            KEY_PREFER_OFFLINE to "true",
            KEY_AUTO_BOOT_DIAGNOSTIC to "true"
        )
        defaults.forEach { (key, defaultVal) ->
            configRepository.getByKey(key)?.let { current ->
                if (current.isMutable && current.value != defaultVal) {
                    configRepository.upsert(current.copy(value = defaultVal, updatedAt = now))
                }
            }
        }
        syncRuntimeContextFromDb()
        auditRepository.log(
            severity = "INFO",
            sourceModule = callerModuleId,
            action = "CONFIG_RESET_DEFAULTS",
            details = "Mutable configuration keys restored to factory defaults"
        )
        return true
    }

    suspend fun getString(key: String, fallback: String): String {
        return configRepository.getByKey(key)?.value ?: fallback
    }

    suspend fun getBoolean(key: String, fallback: Boolean): Boolean {
        return configRepository.getByKey(key)?.value?.toBooleanStrictOrNull() ?: fallback
    }

    private fun validateValue(entry: ConfigEntryEntity, raw: String): String? {
        val trimmed = raw.trim()
        return when {
            entry.valueType == "BOOLEAN" -> {
                if (trimmed.equals("true", true) || trimmed.equals("false", true)) {
                    trimmed.lowercase()
                } else null
            }
            entry.valueType == "INT(1..16)" -> {
                val n = trimmed.toIntOrNull()
                if (n != null && n in 1..16) n.toString() else null
            }
            entry.valueType == "ENUM(en,bn)" -> {
                val lower = trimmed.lowercase()
                if (lower == "en" || lower == "bn") lower else null
            }
            entry.valueType == "ENUM(DEBUG,INFO,WARN,ERROR)" -> {
                val upper = trimmed.uppercase()
                if (upper in setOf("DEBUG", "INFO", "WARN", "ERROR")) upper else null
            }
            else -> trimmed.ifEmpty { null }
        }
    }

    companion object {
        const val KEY_LOCALE = "engine.locale"
        const val KEY_LOG_LEVEL = "engine.log_level"
        const val KEY_MAX_CONCURRENT_TASKS = "engine.max_concurrent_tasks"
        const val KEY_STRICT_PERMISSIONS = "security.strict_permission_mode"
        const val KEY_PREFER_OFFLINE = "runtime.prefer_offline_mode"
        const val KEY_AUTO_BOOT_DIAGNOSTIC = "diagnostics.auto_verify_on_boot"
    }
}
