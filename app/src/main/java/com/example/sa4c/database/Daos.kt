package com.example.sa4c.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ModuleDao {
    @Query("SELECT * FROM module_states ORDER BY category ASC, displayName ASC")
    fun observeAll(): Flow<List<ModuleStateEntity>>

    @Query("SELECT * FROM module_states WHERE moduleId = :moduleId LIMIT 1")
    suspend fun getById(moduleId: String): ModuleStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ModuleStateEntity)

    @Query("SELECT COUNT(*) FROM module_states")
    fun observeCount(): Flow<Int>
}

@Dao
interface ConfigDao {
    @Query("SELECT * FROM config_entries ORDER BY category ASC, key ASC")
    fun observeAll(): Flow<List<ConfigEntryEntity>>

    @Query("SELECT * FROM config_entries WHERE key = :key LIMIT 1")
    suspend fun getByKey(key: String): ConfigEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ConfigEntryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(entries: List<ConfigEntryEntity>)

    @Query("SELECT COUNT(*) FROM config_entries")
    fun observeCount(): Flow<Int>
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int = 200): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC, id DESC")
    suspend fun getAllSnapshot(): List<AuditLogEntity>

    @Insert
    suspend fun insert(entry: AuditLogEntity): Long

    @Query("DELETE FROM audit_logs")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM audit_logs")
    fun observeCount(): Flow<Int>
}

@Dao
interface SystemTaskDao {
    @Query("SELECT * FROM system_tasks ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<SystemTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: SystemTaskEntity)

    @Query("SELECT COUNT(*) FROM system_tasks")
    fun observeCount(): Flow<Int>
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC, id ASC")
    fun observeAllMessages(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun getRecentSnapshot(limit: Int = 12): List<ChatMessageEntity>

    @Insert
    suspend fun insert(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}

@Dao
interface KnowledgeDao {
    @Query("SELECT * FROM knowledge_chunks ORDER BY createdAt DESC")
    fun observeAllChunks(): Flow<List<KnowledgeChunkEntity>>

    @Query("SELECT * FROM knowledge_chunks")
    suspend fun getAllChunksSnapshot(): List<KnowledgeChunkEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM knowledge_chunks WHERE contentHash = :hash)")
    suspend fun existsByHash(hash: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(chunks: List<KnowledgeChunkEntity>)

    @Query("DELETE FROM knowledge_chunks WHERE version >= :fromVersion AND sourceType != 'BUILTIN_PYTHON'")
    suspend fun deleteFromVersion(fromVersion: Int): Int

    @Query("SELECT COUNT(*) FROM knowledge_chunks")
    fun observeChunkCount(): Flow<Int>
}

@Dao
interface ProceduralSkillDao {
    @Query("SELECT * FROM procedural_skills ORDER BY usageCount DESC, createdAt DESC")
    fun observeAllSkills(): Flow<List<ProceduralSkillEntity>>

    @Query("SELECT * FROM procedural_skills")
    suspend fun getAllSkillsSnapshot(): List<ProceduralSkillEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(skills: List<ProceduralSkillEntity>)

    @Query("UPDATE procedural_skills SET usageCount = usageCount + 1 WHERE skillId = :skillId")
    suspend fun incrementUsage(skillId: String)

    @Query("DELETE FROM procedural_skills WHERE version >= :fromVersion AND sourceName != 'builtin.python.core'")
    suspend fun deleteFromVersion(fromVersion: Int): Int

    @Query("SELECT COUNT(*) FROM procedural_skills")
    fun observeSkillCount(): Flow<Int>
}

@Dao
interface LearningSnapshotDao {
    @Query("SELECT * FROM learning_snapshots ORDER BY version DESC")
    fun observeSnapshots(): Flow<List<LearningSnapshotEntity>>

    @Query("SELECT COALESCE(MAX(version), 0) FROM learning_snapshots")
    suspend fun getMaxVersion(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(snapshot: LearningSnapshotEntity): Long

    @Query("UPDATE learning_snapshots SET rolledBack = 1 WHERE version >= :fromVersion AND version > 1")
    suspend fun markRolledBackFrom(fromVersion: Int)
}
