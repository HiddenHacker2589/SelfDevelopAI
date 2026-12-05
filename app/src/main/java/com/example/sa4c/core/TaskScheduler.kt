package com.example.sa4c.core

import com.example.sa4c.database.AuditRepository
import com.example.sa4c.database.SystemTaskEntity
import com.example.sa4c.database.TaskRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class TaskPriority { LOW, NORMAL, HIGH, CRITICAL }
enum class TaskStatus { PENDING, RUNNING, COMPLETED, FAILED, CANCELLED }

class TaskScheduler(
    private val scope: CoroutineScope,
    private val taskRepository: TaskRepository,
    private val auditRepository: AuditRepository,
    private val errorManagementSystem: ErrorManagementSystem
) {
    val recentTasks: Flow<List<SystemTaskEntity>> = taskRepository.observeRecent(50)

    private val _activeTaskCount = MutableStateFlow(0)
    val activeTaskCount: StateFlow<Int> = _activeTaskCount.asStateFlow()

    private val runningJobs = ConcurrentHashMap<String, Job>()

    fun schedule(
        title: String,
        targetModuleId: String,
        priority: TaskPriority = TaskPriority.NORMAL,
        block: suspend () -> Result<String>
    ): String {
        val taskId = "tsk_" + UUID.randomUUID().toString().take(8)
        val createdAt = System.currentTimeMillis()

        val job = scope.launch(Dispatchers.Default) {
            _activeTaskCount.value = runningJobs.size
            val runningEntity = SystemTaskEntity(
                taskId = taskId,
                title = title,
                targetModuleId = targetModuleId,
                priority = priority.name,
                status = TaskStatus.RUNNING.name,
                durationMs = 0L,
                resultSummary = "Executing...",
                createdAt = createdAt,
                completedAt = null
            )
            taskRepository.upsert(runningEntity)

            val startMs = System.currentTimeMillis()
            try {
                val result = block()
                val duration = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                val completedAt = System.currentTimeMillis()
                if (result.isSuccess) {
                    val summary = result.getOrDefault("Completed")
                    taskRepository.upsert(
                        runningEntity.copy(
                            status = TaskStatus.COMPLETED.name,
                            durationMs = duration,
                            resultSummary = summary,
                            completedAt = completedAt
                        )
                    )
                    auditRepository.log(
                        severity = "INFO",
                        sourceModule = targetModuleId,
                        action = "TASK_COMPLETED",
                        details = "$title ($duration ms): $summary"
                    )
                } else {
                    val ex = result.exceptionOrNull() ?: IllegalStateException("Task failed")
                    errorManagementSystem.reportError(targetModuleId, ex, title)
                    taskRepository.upsert(
                        runningEntity.copy(
                            status = TaskStatus.FAILED.name,
                            durationMs = duration,
                            resultSummary = ex.message ?: "Failed",
                            completedAt = completedAt
                        )
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                val duration = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                taskRepository.upsert(
                    runningEntity.copy(
                        status = TaskStatus.CANCELLED.name,
                        durationMs = duration,
                        resultSummary = "Cancelled by user or engine",
                        completedAt = System.currentTimeMillis()
                    )
                )
                throw e
            } catch (e: Exception) {
                val duration = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                errorManagementSystem.reportError(targetModuleId, e, title)
                taskRepository.upsert(
                    runningEntity.copy(
                        status = TaskStatus.FAILED.name,
                        durationMs = duration,
                        resultSummary = e.message ?: "Unhandled exception",
                        completedAt = System.currentTimeMillis()
                    )
                )
            } finally {
                runningJobs.remove(taskId)
                _activeTaskCount.value = runningJobs.size
            }
        }
        runningJobs[taskId] = job
        _activeTaskCount.value = runningJobs.size
        return taskId
    }

    suspend fun cancelTask(taskId: String): Boolean {
        val job = runningJobs[taskId] ?: return false
        job.cancel()
        auditRepository.log(
            severity = "WARN",
            sourceModule = "core.task_scheduler",
            action = "TASK_CANCELLED",
            details = "Cancelled task $taskId"
        )
        return true
    }
}
