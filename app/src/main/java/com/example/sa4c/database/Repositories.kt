package com.example.sa4c.database

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.io.File

data class DatabaseMetrics(
    val dbName: String,
    val dbFileSizeBytes: Long,
    val moduleRows: Int,
    val configRows: Int,
    val auditLogRows: Int,
    val taskRows: Int,
    val knowledgeRows: Int = 0,
    val skillRows: Int = 0,
    val schemaVersion: Int = 2
)

class ModuleRepository(private val dao: ModuleDao) {
    val modules: Flow<List<ModuleStateEntity>> = dao.observeAll()

    suspend fun getById(moduleId: String): ModuleStateEntity? = dao.getById(moduleId)

    suspend fun upsert(entity: ModuleStateEntity) = dao.upsert(entity)
}

class ConfigRepository(private val dao: ConfigDao) {
    val configs: Flow<List<ConfigEntryEntity>> = dao.observeAll()

    suspend fun getByKey(key: String): ConfigEntryEntity? = dao.getByKey(key)

    suspend fun upsert(entity: ConfigEntryEntity) = dao.upsert(entity)

    suspend fun seedDefaults(defaults: List<ConfigEntryEntity>) = dao.insertIfAbsent(defaults)
}

class AuditRepository(private val dao: AuditLogDao) {
    fun observeRecent(limit: Int = 200): Flow<List<AuditLogEntity>> = dao.observeRecent(limit)

    suspend fun log(
        severity: String,
        sourceModule: String,
        action: String,
        details: String,
        verified: Boolean = true
    ): Long {
        return dao.insert(
            AuditLogEntity(
                timestamp = System.currentTimeMillis(),
                severity = severity,
                sourceModule = sourceModule,
                action = action,
                details = details,
                verified = verified
            )
        )
    }

    suspend fun exportAllAsJson(): String = withContext(Dispatchers.IO) {
        val rows = dao.getAllSnapshot()
        buildString {
            append("[\n")
            rows.forEachIndexed { index, row ->
                val escapedAction = row.action.replace("\"", "\\\"")
                val escapedDetails = row.details.replace("\"", "\\\"").replace("\n", " ")
                append("  {\"id\":${row.id},\"timestamp\":${row.timestamp},\"severity\":\"${row.severity}\",\"source\":\"${row.sourceModule}\",\"action\":\"$escapedAction\",\"details\":\"$escapedDetails\",\"verified\":${row.verified}}")
                if (index < rows.lastIndex) append(",")
                append("\n")
            }
            append("]")
        }
    }

    suspend fun clearNonSecurityLogs() = dao.clearAll()
}

class TaskRepository(private val dao: SystemTaskDao) {
    fun observeRecent(limit: Int = 50): Flow<List<SystemTaskEntity>> = dao.observeRecent(limit)

    suspend fun upsert(task: SystemTaskEntity) = dao.upsert(task)
}

class ChatRepository(private val dao: ChatDao) {
    val messages: Flow<List<ChatMessageEntity>> = dao.observeAllMessages()

    suspend fun getRecentSnapshot(limit: Int = 12): List<ChatMessageEntity> =
        dao.getRecentSnapshot(limit)

    suspend fun appendMessage(message: ChatMessageEntity): Long = dao.insert(message)

    suspend fun clearHistory() = dao.clearAll()
}

class KnowledgeRepository(
    private val knowledgeDao: KnowledgeDao,
    private val skillDao: ProceduralSkillDao,
    private val snapshotDao: LearningSnapshotDao
) {
    val chunks: Flow<List<KnowledgeChunkEntity>> = knowledgeDao.observeAllChunks()
    val skills: Flow<List<ProceduralSkillEntity>> = skillDao.observeAllSkills()
    val snapshots: Flow<List<LearningSnapshotEntity>> = snapshotDao.observeSnapshots()

    suspend fun getAllChunksSnapshot(): List<KnowledgeChunkEntity> =
        knowledgeDao.getAllChunksSnapshot()

    suspend fun getAllSkillsSnapshot(): List<ProceduralSkillEntity> =
        skillDao.getAllSkillsSnapshot()

    suspend fun existsByHash(hash: String): Boolean = knowledgeDao.existsByHash(hash)

    suspend fun insertChunks(chunks: List<KnowledgeChunkEntity>) = knowledgeDao.insertAll(chunks)

    suspend fun upsertSkills(skills: List<ProceduralSkillEntity>) = skillDao.upsertAll(skills)

    suspend fun incrementSkillUsage(skillId: String) = skillDao.incrementUsage(skillId)

    suspend fun getMaxLearningVersion(): Int = snapshotDao.getMaxVersion()

    suspend fun insertSnapshot(snapshot: LearningSnapshotEntity): Long = snapshotDao.insert(snapshot)

    suspend fun rollbackToVersion(targetVersion: Int): Pair<Int, Int> {
        val fromVersion = targetVersion + 1
        val deletedChunks = knowledgeDao.deleteFromVersion(fromVersion)
        val deletedSkills = skillDao.deleteFromVersion(fromVersion)
        snapshotDao.markRolledBackFrom(fromVersion)
        return deletedChunks to deletedSkills
    }
}

class DatabaseInspectorRepository(
    private val context: Context,
    private val database: Sa4cDatabase
) {
    fun observeMetrics(): Flow<DatabaseMetrics> {
        val coreCounts = combine(
            database.moduleDao().observeCount(),
            database.configDao().observeCount(),
            database.auditLogDao().observeCount(),
            database.systemTaskDao().observeCount()
        ) { modules, configs, audits, tasks ->
            arrayOf(modules, configs, audits, tasks)
        }

        return combine(
            coreCounts,
            database.knowledgeDao().observeChunkCount(),
            database.proceduralSkillDao().observeSkillCount()
        ) { counts, chunks, skills ->
            val dbFile: File = context.getDatabasePath(Sa4cDatabase.DB_NAME)
            val walFile = File(dbFile.path + "-wal")
            val shmFile = File(dbFile.path + "-shm")
            val totalSize = (if (dbFile.exists()) dbFile.length() else 0L) +
                (if (walFile.exists()) walFile.length() else 0L) +
                (if (shmFile.exists()) shmFile.length() else 0L)
            DatabaseMetrics(
                dbName = Sa4cDatabase.DB_NAME,
                dbFileSizeBytes = totalSize,
                moduleRows = counts[0],
                configRows = counts[1],
                auditLogRows = counts[2],
                taskRows = counts[3],
                knowledgeRows = chunks,
                skillRows = skills,
                schemaVersion = 2
            )
        }
    }

    suspend fun verifyIntegrity(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        database.runIntegrityCheck()
    }
}
