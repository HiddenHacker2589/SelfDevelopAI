package com.example.sa4c.core

import com.example.sa4c.database.AuditRepository
import com.example.sa4c.security.PermissionController
import com.example.sa4c.security.Sa4cPermission
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

enum class BusTopic {
    ENGINE_LIFECYCLE,
    MODULE_STATE,
    CONFIG_CHANGED,
    DIAGNOSTIC_REPORT,
    SECURITY_ALERT,
    TASK_EVENT,
    LOOPBACK_PING,
    INTELLIGENCE_REPLY,
    LEARNING_CYCLE
}

enum class BusPriority { LOW, NORMAL, HIGH, CRITICAL }

data class BusMessage(
    val id: String = UUID.randomUUID().toString().take(8),
    val topic: BusTopic,
    val sourceModuleId: String,
    val targetModuleId: String? = null,
    val priority: BusPriority = BusPriority.NORMAL,
    val payload: Map<String, String> = emptyMap(),
    val timestamp: Long = System.currentTimeMillis()
)

data class BusMetrics(
    val totalPublished: Long = 0,
    val totalRejected: Long = 0,
    val lastLatencyMs: Long = 0
)

class InternalCommunicationBus(
    private val permissionController: PermissionController,
    private val auditRepository: AuditRepository
) {
    private val _events = MutableSharedFlow<BusMessage>(replay = 0, extraBufferCapacity = 64)
    val events: SharedFlow<BusMessage> = _events.asSharedFlow()

    private val _recentMessages = MutableStateFlow<List<BusMessage>>(emptyList())
    val recentMessages: StateFlow<List<BusMessage>> = _recentMessages.asStateFlow()

    private val _metrics = MutableStateFlow(BusMetrics())
    val metrics: StateFlow<BusMetrics> = _metrics.asStateFlow()

    suspend fun publish(message: BusMessage): Boolean {
        val startNanos = System.nanoTime()
        val access = permissionController.checkAndAudit(
            moduleId = message.sourceModuleId,
            permission = Sa4cPermission.PUBLISH_EVENTS,
            operationName = "bus.publish(${message.topic.name})"
        )
        if (!access.granted) {
            _metrics.update { it.copy(totalRejected = it.totalRejected + 1) }
            return false
        }

        _events.emit(message)
        val elapsedMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(0L)
        _recentMessages.update { current ->
            (listOf(message) + current).take(50)
        }
        _metrics.update {
            it.copy(
                totalPublished = it.totalPublished + 1,
                lastLatencyMs = elapsedMs
            )
        }

        if (message.priority == BusPriority.HIGH || message.priority == BusPriority.CRITICAL) {
            auditRepository.log(
                severity = if (message.topic == BusTopic.SECURITY_ALERT) "SECURITY" else "INFO",
                sourceModule = message.sourceModuleId,
                action = "BUS_${message.topic.name}",
                details = message.payload.entries.joinToString(", ") { "${it.key}=${it.value}" }
                    .ifEmpty { "Event published to ${message.targetModuleId ?: "broadcast"}" }
            )
        }
        return true
    }
}
