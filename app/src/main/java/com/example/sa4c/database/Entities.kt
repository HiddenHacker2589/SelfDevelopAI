package com.example.sa4c.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "module_states")
data class ModuleStateEntity(
    @PrimaryKey val moduleId: String,
    val displayName: String,
    val version: String,
    val category: String,
    val status: String,
    val enabled: Boolean,
    val healthMessage: String,
    val lastUpdatedAt: Long
)

@Entity(tableName = "config_entries")
data class ConfigEntryEntity(
    @PrimaryKey val key: String,
    val value: String,
    val valueType: String,
    val category: String,
    val description: String,
    val isMutable: Boolean = true,
    val updatedAt: Long
)

@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["timestamp"]), Index(value = ["severity"]), Index(value = ["sourceModule"])]
)
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val severity: String,
    val sourceModule: String,
    val action: String,
    val details: String,
    val verified: Boolean = true
)

@Entity(
    tableName = "system_tasks",
    indices = [Index(value = ["createdAt"]), Index(value = ["status"])]
)
data class SystemTaskEntity(
    @PrimaryKey val taskId: String,
    val title: String,
    val targetModuleId: String,
    val priority: String,
    val status: String,
    val durationMs: Long,
    val resultSummary: String,
    val createdAt: Long,
    val completedAt: Long?
)

@Entity(
    tableName = "chat_messages",
    indices = [Index(value = ["timestamp"]), Index(value = ["sessionId"])]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    val role: String,
    val content: String,
    val codeBlock: String? = null,
    val languageDetected: String = "en",
    val sourcesUsed: String = "",
    val confidence: Float = 1.0f,
    val timestamp: Long
)

@Entity(
    tableName = "knowledge_chunks",
    indices = [Index(value = ["contentHash"], unique = true), Index(value = ["version"]), Index(value = ["sourceType"])]
)
data class KnowledgeChunkEntity(
    @PrimaryKey val chunkId: String,
    val sourceName: String,
    val sourceType: String,
    val title: String,
    val content: String,
    val tokensCsv: String,
    val codeSnippet: String? = null,
    val contentHash: String,
    val reliabilityScore: Float,
    val version: Int,
    val createdAt: Long
)

@Entity(
    tableName = "procedural_skills",
    indices = [Index(value = ["domain"]), Index(value = ["version"])]
)
data class ProceduralSkillEntity(
    @PrimaryKey val skillId: String,
    val name: String,
    val domain: String,
    val keywordsCsv: String,
    val pythonTemplate: String,
    val explanationEn: String,
    val explanationBn: String,
    val usageCount: Int = 0,
    val sourceName: String,
    val version: Int,
    val createdAt: Long
)

@Entity(
    tableName = "learning_snapshots",
    indices = [Index(value = ["version"], unique = true)]
)
data class LearningSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val version: Int,
    val triggerSource: String,
    val chunksProcessed: Int,
    val newChunksAdded: Int,
    val duplicatesSkipped: Int,
    val skillsLearned: Int,
    val vocabularySize: Int,
    val notes: String,
    val rolledBack: Boolean = false,
    val createdAt: Long
)
