package com.example.sa4c.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.sa4c.core.EngineErrorRecord
import com.example.sa4c.database.AuditLogEntity

private data class RoadmapPhaseStatus(
    val phase: String,
    val title: String,
    val status: String,
    val implemented: Boolean
)

private val ECOSYSTEM_PHASES = listOf(
    RoadmapPhaseStatus("Phase 1", "Foundation: Mother Engine, Registry, Bus, Config, Security, SQLite", "IMPLEMENTED", true),
    RoadmapPhaseStatus("Phase 2A", "Zero-Config Offline Core: Bilingual Chat, Python Expert & Analyzer", "IMPLEMENTED", true),
    RoadmapPhaseStatus("Phase 2B", "Heavy Neural Runtime: External GGUF/ONNX Weight Loader", "PLANNED", false),
    RoadmapPhaseStatus("Phase 3", "Memory & Knowledge: BM25 Index, File Ingestion & Deduplication", "IMPLEMENTED", true),
    RoadmapPhaseStatus("Phase 4", "Autonomous Agents: Multi-Agent Decomposition & Execution", "PLANNED", false),
    RoadmapPhaseStatus("Phase 5", "Incremental Self-Training: Skill Extraction, Versioning & Rollback", "IMPLEMENTED", true),
    RoadmapPhaseStatus("Phase 6", "Self-Improvement: Sandbox Benchmarks & Neural Weight Tuning", "PLANNED", false),
    RoadmapPhaseStatus("Phase 7", "Advanced Ecosystem: Optional Providers, Voice, Cross-Platform", "PLANNED", false)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuditScreen(
    strings: Sa4cStrings,
    auditLogs: List<AuditLogEntity>,
    errors: List<EngineErrorRecord>,
    deniedAttemptCount: Int,
    onResolveError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf("ALL") }
    val filters = listOf("ALL", "INFO", "SECURITY", "WARN", "ERROR")
    val filteredLogs = remember(auditLogs, selectedFilter) {
        if (selectedFilter == "ALL") auditLogs
        else auditLogs.filter { it.severity == selectedFilter }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("audit_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Phase Readiness Matrix (Transparent Implemented vs Planned)
        item {
            Sa4cPanelCard(modifier = Modifier.widthIn(max = 760.dp)) {
                Text(
                    text = strings.roadmapStatus,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(10.dp))
                ECOSYSTEM_PHASES.forEach { phase ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${phase.phase}: ${phase.title}",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                            maxLines = 1
                        )
                        StatusPill(
                            label = phase.status,
                            color = if (phase.implemented) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Error Management & Recovery Section
        if (errors.isNotEmpty()) {
            item {
                Text(
                    text = strings.errorManagement,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxWidth()
                )
            }
            items(errors, key = { it.id }) { err ->
                Sa4cPanelCard(
                    modifier = Modifier.widthIn(max = 760.dp),
                    accentBorder = if (err.resolved) {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                    } else {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${err.category.name} (${err.sourceModuleId})",
                            style = MaterialTheme.typography.labelLarge
                        )
                        StatusPill(
                            label = if (err.resolved) "RESOLVED" else err.recoveryRisk.name,
                            color = if (err.resolved) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = err.message, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Proposal: ${err.recoveryProposal}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (!err.resolved) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onResolveError(err.id) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(text = strings.resolveAction)
                        }
                    }
                }
            }
        }

        // Verifiable Audit Logs Header + Filter Chips
        item {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.auditLogs,
                        style = MaterialTheme.typography.titleLarge
                    )
                    StatusPill(
                        label = "DENIED: $deniedAttemptCount",
                        color = if (deniedAttemptCount > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    filters.forEach { severity ->
                        FilterChip(
                            selected = selectedFilter == severity,
                            onClick = { selectedFilter = severity },
                            label = { Text(text = severity) },
                            modifier = Modifier.testTag("audit_filter_$severity")
                        )
                    }
                }
            }
        }

        items(filteredLogs.take(100), key = { it.id }) { log ->
            val sevColor = when (log.severity) {
                "ERROR" -> MaterialTheme.colorScheme.error
                "SECURITY" -> MaterialTheme.colorScheme.tertiary
                "WARN" -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.primary
            }
            Sa4cPanelCard(modifier = Modifier.widthIn(max = 760.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${log.action} • ${log.sourceModule}",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill(label = log.severity, color = sevColor)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = log.details,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "#${log.id} • ${formatTimeShort(log.timestamp)} • Verified=${log.verified}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
