package com.example.sa4c.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ModuleStateEntity::class,
        ConfigEntryEntity::class,
        AuditLogEntity::class,
        SystemTaskEntity::class,
        ChatMessageEntity::class,
        KnowledgeChunkEntity::class,
        ProceduralSkillEntity::class,
        LearningSnapshotEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class Sa4cDatabase : RoomDatabase() {
    abstract fun moduleDao(): ModuleDao
    abstract fun configDao(): ConfigDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun systemTaskDao(): SystemTaskDao
    abstract fun chatDao(): ChatDao
    abstract fun knowledgeDao(): KnowledgeDao
    abstract fun proceduralSkillDao(): ProceduralSkillDao
    abstract fun learningSnapshotDao(): LearningSnapshotDao

    fun runIntegrityCheck(): Pair<Boolean, String> {
        return try {
            openHelper.writableDatabase.query("PRAGMA integrity_check").use { cursor ->
                if (cursor.moveToFirst()) {
                    val result = cursor.getString(0)
                    (result.equals("ok", ignoreCase = true)) to result
                } else {
                    false to "Empty integrity_check result"
                }
            }
        } catch (e: Exception) {
            false to (e.message ?: "Integrity check failed")
        }
    }

    companion object {
        const val DB_NAME = "sa4c_core.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS chat_messages (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        sessionId TEXT NOT NULL,
                        role TEXT NOT NULL,
                        content TEXT NOT NULL,
                        codeBlock TEXT,
                        languageDetected TEXT NOT NULL,
                        sourcesUsed TEXT NOT NULL,
                        confidence REAL NOT NULL,
                        timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_messages_timestamp ON chat_messages(timestamp)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_messages_sessionId ON chat_messages(sessionId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS knowledge_chunks (
                        chunkId TEXT NOT NULL PRIMARY KEY,
                        sourceName TEXT NOT NULL,
                        sourceType TEXT NOT NULL,
                        title TEXT NOT NULL,
                        content TEXT NOT NULL,
                        tokensCsv TEXT NOT NULL,
                        codeSnippet TEXT,
                        contentHash TEXT NOT NULL,
                        reliabilityScore REAL NOT NULL,
                        version INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_knowledge_chunks_contentHash ON knowledge_chunks(contentHash)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_knowledge_chunks_version ON knowledge_chunks(version)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_knowledge_chunks_sourceType ON knowledge_chunks(sourceType)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS procedural_skills (
                        skillId TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        domain TEXT NOT NULL,
                        keywordsCsv TEXT NOT NULL,
                        pythonTemplate TEXT NOT NULL,
                        explanationEn TEXT NOT NULL,
                        explanationBn TEXT NOT NULL,
                        usageCount INTEGER NOT NULL,
                        sourceName TEXT NOT NULL,
                        version INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_procedural_skills_domain ON procedural_skills(domain)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_procedural_skills_version ON procedural_skills(version)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS learning_snapshots (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        version INTEGER NOT NULL,
                        triggerSource TEXT NOT NULL,
                        chunksProcessed INTEGER NOT NULL,
                        newChunksAdded INTEGER NOT NULL,
                        duplicatesSkipped INTEGER NOT NULL,
                        skillsLearned INTEGER NOT NULL,
                        vocabularySize INTEGER NOT NULL,
                        notes TEXT NOT NULL,
                        rolledBack INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_learning_snapshots_version ON learning_snapshots(version)")
            }
        }

        @Volatile
        private var INSTANCE: Sa4cDatabase? = null

        fun getInstance(context: Context): Sa4cDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    Sa4cDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
