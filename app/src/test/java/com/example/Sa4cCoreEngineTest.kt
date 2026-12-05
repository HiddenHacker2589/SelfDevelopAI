package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.sa4c.core.AppLanguage
import com.example.sa4c.core.BusMessage
import com.example.sa4c.core.BusTopic
import com.example.sa4c.core.ConfigurationManager
import com.example.sa4c.core.CoreEngineManager
import com.example.sa4c.core.EngineBootState
import com.example.sa4c.core.ModuleStatus
import com.example.sa4c.intelligence.PythonExpertEngine
import com.example.sa4c.modules.DiagnosticsModule
import com.example.sa4c.modules.LocalIntelligenceModule
import com.example.sa4c.modules.ResourceMonitorModule
import com.example.sa4c.modules.SelfLearningModule
import com.example.sa4c.security.Sa4cPermission
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Sa4cCoreEngineTest {

    @Test
    fun `mother engine boots cleanly with all 6 modules and seeded python corpus`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = CoreEngineManager(context)
        engine.bootEngine()

        assertEquals(EngineBootState.RUNNING, engine.bootState.value)
        assertEquals(6, engine.moduleRegistry.registeredModules.value.size)
        assertTrue(engine.moduleRegistry.registeredModules.value.all { it.status == ModuleStatus.ACTIVE })

        val skills = engine.knowledgeRepository.getAllSkillsSnapshot()
        assertTrue("Expected built-in Python skills seeded", skills.size >= 16)

        val (dbOk, dbMsg) = engine.verifyDatabaseIntegrity()
        assertTrue("Expected SQLite integrity ok, got $dbMsg", dbOk)
    }

    @Test
    fun `offline python expert synthesizes code and detects syntax or safety issues`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = CoreEngineManager(context)
        engine.bootEngine()

        // Direct Python synthesis in Bengali without selecting any external model
        val reply = engine.localIntelligence.processUserMessage(
            sessionId = "test-session",
            userText = "পাইথনে sqlite3 ডাটাবেস কোড লিখে দাও",
            callerModuleId = LocalIntelligenceModule.ID
        )
        assertEquals("bn", reply.languageDetected)
        assertNotNull(reply.codeBlock)
        assertTrue(reply.codeBlock!!.contains("sqlite3"))

        // Python static analyzer catches missing colon, mutable default, bare except, eval
        val buggyCode = """
            def bad_fn(items=[])
                try:
                    return eval(items)
                except:
                    return None
        """.trimIndent()
        val analysis = PythonExpertEngine.analyzePythonCode(buggyCode, isBengali = false)
        assertTrue(analysis.explanation.contains("Missing ':'"))
        assertTrue(analysis.explanation.contains("Mutable default"))
        assertTrue(analysis.explanation.contains("Bare 'except:'"))
        assertTrue(analysis.explanation.contains("eval()/exec()"))
    }

    @Test
    fun `self-training ingests new python file, answers from it, deduplicates, and rolls back`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = CoreEngineManager(context)
        engine.bootEngine()

        val baseVersion = engine.knowledgeRepository.getMaxLearningVersion()
        val sampleFile = """
            def calculate_quantum_flux(alpha: float, beta: float) -> float:
                \"\"\"Computes custom flux metric for SA4C lab.\"\"\"
                return (alpha * 3.14159) + beta
        """.trimIndent()

        val train1 = engine.selfLearningEngine.ingestAndTrainFromText(
            sourceName = "quantum_lab.py",
            sourceType = "USER_FILE",
            rawText = sampleFile,
            callerModuleId = SelfLearningModule.ID
        )
        assertEquals(baseVersion + 1, train1.version)
        assertTrue(train1.newChunksAdded >= 1)
        assertTrue(train1.skillsLearned >= 1)

        // Duplicate file re-import skips duplicate chunks
        val trainDup = engine.selfLearningEngine.ingestAndTrainFromText(
            sourceName = "quantum_lab_copy.py",
            sourceType = "USER_FILE",
            rawText = sampleFile,
            callerModuleId = SelfLearningModule.ID
        )
        assertEquals(0, trainDup.newChunksAdded)
        assertTrue(trainDup.duplicatesSkipped >= 1)

        // Chat query retrieves newly learned function offline
        val queryReply = engine.localIntelligence.processUserMessage(
            sessionId = "test-session",
            userText = "Write Python calculate_quantum_flux",
            callerModuleId = LocalIntelligenceModule.ID
        )
        assertTrue(
            queryReply.content.contains("calculate_quantum_flux") ||
                (queryReply.codeBlock?.contains("calculate_quantum_flux") == true)
        )

        // Rollback cleanly removes learned data from newer versions
        val (removedChunks, removedSkills) = engine.selfLearningEngine.rollbackToVersion(
            targetVersion = baseVersion,
            callerModuleId = SelfLearningModule.ID
        )
        assertTrue(removedChunks >= 1)
        assertTrue(removedSkills >= 1)
    }

    @Test
    fun `permission controller blocks unauthorized bus publish and immutable module disable`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = CoreEngineManager(context)
        engine.bootEngine()

        val unauthorizedSent = engine.internalBus.publish(
            BusMessage(
                topic = BusTopic.LOOPBACK_PING,
                sourceModuleId = "rogue.unregistered.module"
            )
        )
        assertFalse(unauthorizedSent)
        assertTrue(engine.permissionController.deniedAttemptCount.value >= 1)

        val disableCritical = engine.moduleRegistry.setModuleEnabled(
            callerModuleId = CoreEngineManager.MOTHER_ENGINE_ID,
            targetModuleId = DiagnosticsModule.ID,
            enabled = false,
            runtimeContext = engine.runtimeContext
        )
        assertTrue(disableCritical.isFailure)

        val disableResource = engine.moduleRegistry.setModuleEnabled(
            callerModuleId = CoreEngineManager.MOTHER_ENGINE_ID,
            targetModuleId = ResourceMonitorModule.ID,
            enabled = false,
            runtimeContext = engine.runtimeContext
        )
        assertTrue(disableResource.isSuccess)
        assertEquals(ModuleStatus.DISABLED, disableResource.getOrThrow().status)

        val enableResource = engine.moduleRegistry.setModuleEnabled(
            callerModuleId = CoreEngineManager.MOTHER_ENGINE_ID,
            targetModuleId = ResourceMonitorModule.ID,
            enabled = true,
            runtimeContext = engine.runtimeContext
        )
        assertTrue(enableResource.isSuccess)
        assertEquals(ModuleStatus.ACTIVE, enableResource.getOrThrow().status)
    }

    @Test
    fun `configuration manager persists validated entries and protects immutable security config`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = CoreEngineManager(context)
        engine.bootEngine()

        val updateLocale = engine.configurationManager.updateConfig(
            callerModuleId = CoreEngineManager.MOTHER_ENGINE_ID,
            key = ConfigurationManager.KEY_LOCALE,
            newValue = "bn"
        )
        assertTrue(updateLocale.isSuccess)
        assertEquals(AppLanguage.BENGALI, engine.contextManager.context.value.language)

        val invalidTasks = engine.configurationManager.updateConfig(
            callerModuleId = CoreEngineManager.MOTHER_ENGINE_ID,
            key = ConfigurationManager.KEY_MAX_CONCURRENT_TASKS,
            newValue = "999"
        )
        assertTrue(invalidTasks.isFailure)

        val mutateStrict = engine.configurationManager.updateConfig(
            callerModuleId = CoreEngineManager.MOTHER_ENGINE_ID,
            key = ConfigurationManager.KEY_STRICT_PERMISSIONS,
            newValue = "false"
        )
        assertTrue(mutateStrict.isFailure)

        assertTrue(engine.configurationManager.resetDefaults(CoreEngineManager.MOTHER_ENGINE_ID))
        assertEquals(AppLanguage.ENGLISH, engine.contextManager.context.value.language)

        val logs = engine.auditRepository.observeRecent(50).first()
        assertTrue(logs.isNotEmpty())
        assertTrue(engine.permissionController.hasPermission(CoreEngineManager.MOTHER_ENGINE_ID, Sa4cPermission.MANAGE_MODULES))
    }
}
