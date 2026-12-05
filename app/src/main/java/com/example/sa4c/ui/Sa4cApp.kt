package com.example.sa4c.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch

const val ROUTE_CHAT = "chat"
const val ROUTE_LEARN = "learn"
const val ROUTE_CORE = "core"
const val ROUTE_MODULES = "modules"
const val ROUTE_SYSTEM = "system"

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sa4cApp(
    viewModel: Sa4cViewModel,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val bootState by viewModel.bootState.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val operationalContext by viewModel.operationalContext.collectAsStateWithLifecycle()
    val modules by viewModel.modules.collectAsStateWithLifecycle()
    val recentBusMessages by viewModel.recentBusMessages.collectAsStateWithLifecycle()
    val busMetrics by viewModel.busMetrics.collectAsStateWithLifecycle()
    val configs by viewModel.configs.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val recentTasks by viewModel.recentTasks.collectAsStateWithLifecycle()
    val dbMetrics by viewModel.dbMetrics.collectAsStateWithLifecycle()
    val lastOrchestration by viewModel.lastOrchestration.collectAsStateWithLifecycle()
    val lastIntegrityResult by viewModel.lastIntegrityResult.collectAsStateWithLifecycle()
    val errors by viewModel.errors.collectAsStateWithLifecycle()
    val activeTaskCount by viewModel.activeTaskCount.collectAsStateWithLifecycle()
    val deniedAttemptCount by viewModel.deniedAttemptCount.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val exportedAuditJson by viewModel.exportedAuditJson.collectAsStateWithLifecycle()

    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val knowledgeChunks by viewModel.knowledgeChunks.collectAsStateWithLifecycle()
    val proceduralSkills by viewModel.proceduralSkills.collectAsStateWithLifecycle()
    val learningSnapshots by viewModel.learningSnapshots.collectAsStateWithLifecycle()
    val searchQuery by viewModel.knowledgeSearchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()

    val strings = stringsFor(operationalContext.language)
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_CHAT
    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()

    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    val destinations = listOf(
        NavDestination(ROUTE_CHAT, strings.navChat, Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat),
        NavDestination(ROUTE_LEARN, strings.navLearn, Icons.Filled.School, Icons.Outlined.School),
        NavDestination(ROUTE_CORE, strings.navCore, Icons.Filled.Memory, Icons.Outlined.Memory),
        NavDestination(ROUTE_MODULES, strings.navModules, Icons.Filled.Extension, Icons.Outlined.Extension),
        NavDestination(ROUTE_SYSTEM, strings.navSystem, Icons.Filled.Settings, Icons.Outlined.Settings)
    )

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = strings.appTitle,
                                style = MaterialTheme.typography.titleLarge
                            )
                            StatusPill(
                                label = strings.phaseBadge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { viewModel.toggleLanguage() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("toggle_language_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Translate,
                                contentDescription = "Switch Language (EN / বাংলা)"
                            )
                        }
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("toggle_theme_button")
                        ) {
                            Icon(
                                imageVector = if (darkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                contentDescription = "Toggle Dark or Light Theme"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(text = dest.label) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(text = dest.label) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_CHAT,
                        enterTransition = { EnterTransition.None },
                        exitTransition = { ExitTransition.None },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(ROUTE_CHAT) {
                            ChatScreen(
                                strings = strings,
                                messages = chatMessages,
                                isThinking = isThinking,
                                skillCount = proceduralSkills.size,
                                chunkCount = knowledgeChunks.size,
                                onSendMessage = viewModel::sendChatMessage,
                                onImportFile = viewModel::importAndTrainFromUri,
                                onClearChat = viewModel::clearChatHistory,
                                onCopyFeedback = { msg ->
                                    uiScope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }
                        composable(ROUTE_LEARN) {
                            LearnScreen(
                                strings = strings,
                                searchQuery = searchQuery,
                                searchResults = searchResults,
                                skills = proceduralSkills,
                                snapshots = learningSnapshots,
                                onSearchQueryChange = viewModel::updateKnowledgeSearchQuery,
                                onImportFile = viewModel::importAndTrainFromUri,
                                onTrainDirectText = viewModel::trainFromDirectInput,
                                onRollbackVersion = viewModel::rollbackLearningToVersion
                            )
                        }
                        composable(ROUTE_CORE) {
                            CoreScreen(
                                strings = strings,
                                bootState = bootState,
                                telemetry = telemetry,
                                context = operationalContext,
                                modules = modules,
                                recentTasks = recentTasks,
                                lastOrchestration = lastOrchestration,
                                activeTaskCount = activeTaskCount,
                                onRunDiagnostic = viewModel::runFullDiagnostic,
                                onRefreshTelemetry = viewModel::refreshHardwareTelemetry
                            )
                        }
                        composable(ROUTE_MODULES) {
                            ModulesScreen(
                                strings = strings,
                                modules = modules,
                                busMessages = recentBusMessages,
                                busMetrics = busMetrics,
                                onToggleModule = viewModel::setModuleEnabled,
                                onRestartModule = viewModel::restartModule,
                                onSendBusPing = viewModel::sendBusPing
                            )
                        }
                        composable(ROUTE_SYSTEM) {
                            var systemTab by remember { mutableIntStateOf(0) }
                            Column(modifier = Modifier.fillMaxSize()) {
                                SecondaryTabRow(
                                    selectedTabIndex = systemTab,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Tab(
                                        selected = systemTab == 0,
                                        onClick = { systemTab = 0 },
                                        text = { Text(text = strings.configManager) },
                                        modifier = Modifier.testTag("system_tab_config")
                                    )
                                    Tab(
                                        selected = systemTab == 1,
                                        onClick = { systemTab = 1 },
                                        text = { Text(text = strings.auditLogs) },
                                        modifier = Modifier.testTag("system_tab_audit")
                                    )
                                }
                                if (systemTab == 0) {
                                    ConfigScreen(
                                        strings = strings,
                                        configs = configs,
                                        dbMetrics = dbMetrics,
                                        lastIntegrityResult = lastIntegrityResult,
                                        exportedAuditJson = exportedAuditJson,
                                        onUpdateConfig = viewModel::updateConfig,
                                        onResetDefaults = viewModel::resetConfigsToDefaults,
                                        onVerifyDatabase = viewModel::verifyDatabaseIntegrity,
                                        onExportAuditJson = viewModel::exportAuditJson,
                                        onDismissExportDialog = viewModel::dismissExportDialog
                                    )
                                } else {
                                    AuditScreen(
                                        strings = strings,
                                        auditLogs = auditLogs,
                                        errors = errors,
                                        deniedAttemptCount = deniedAttemptCount,
                                        onResolveError = viewModel::resolveError
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
