package com.example.sa4c.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

enum class AppLanguage(val code: String, val displayLabel: String) {
    ENGLISH("en", "English"),
    BENGALI("bn", "বাংলা")
}

data class OperationalContext(
    val sessionId: String = UUID.randomUUID().toString().take(12),
    val language: AppLanguage = AppLanguage.ENGLISH,
    val preferOfflineMode: Boolean = true,
    val activeWorkspace: String = "sa4c.core.phase1",
    val sessionStartedAt: Long = System.currentTimeMillis()
)

class ContextManager {
    private val _context = MutableStateFlow(OperationalContext())
    val context: StateFlow<OperationalContext> = _context.asStateFlow()

    fun setLanguage(language: AppLanguage) {
        _context.update { it.copy(language = language) }
    }

    fun setPreferOfflineMode(preferOffline: Boolean) {
        _context.update { it.copy(preferOfflineMode = preferOffline) }
    }

    fun setActiveWorkspace(workspace: String) {
        _context.update { it.copy(activeWorkspace = workspace) }
    }
}
