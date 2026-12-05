package com.example.sa4c.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.sa4c.core.DeviceTelemetry
import com.example.sa4c.core.EngineBootState
import com.example.sa4c.core.OperationalContext
import com.example.sa4c.core.OrchestrationReport
import com.example.sa4c.core.RegisteredModuleInfo
import com.example.sa4c.core.ModuleStatus
import com.example.sa4c.database.SystemTaskEntity

@Composable
fun CoreScreen(
    strings: Sa4cStrings,
    bootState: EngineBootState,
    telemetry: DeviceTelemetry,
    context: OperationalContext,
    modules: List<RegisteredModuleInfo>,
    recentTasks: List<SystemTaskEntity>,
    lastOrchestration: OrchestrationReport?,
    activeTaskCount: Int,
    onRunDiagnostic: () -> Unit,
    onRefreshTelemetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeModuleCount = modules.count { it.status == ModuleStatus.ACTIVE }
    val bootColor = when (bootState) {
        EngineBootState.RUNNING -> MaterialTheme.colorScheme.secondary
        EngineBootState.BOOTING -> MaterialTheme.colorScheme.primary
        EngineBootState.DEGRADED -> MaterialTheme.colorScheme.tertiary
        EngineBootState.ERROR, EngineBootState.OFFLINE -> MaterialTheme.colorScheme.error
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("core_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Box(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_sa4c_core_banner_1796459525844),
                    contentDescription = stringResource(id = R.string.cd_core_banner),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.25f),
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.92f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            label = "CORE: ${bootState.name}",
                            color = bootColor,
                            modifier = Modifier.testTag("engine_boot_status_pill")
                        )
                        StatusPill(
                            label = "$activeModuleCount/${modules.size} MODULES",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = strings.motherEngineTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${strings.motherEngineSubtitle} • Session ${context.sessionId}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onRunDiagnostic,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("run_diagnostic_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(text = strings.runSelfDiagnostic)
                    }

                    OutlinedButton(
                        onClick = onRefreshTelemetry,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("refresh_telemetry_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = strings.refreshTelemetry,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(text = strings.refreshTelemetry)
                    }
                }

                // Connectivity & Offline Readiness Banner
                Sa4cPanelCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (telemetry.isNetworkConnected) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                                contentDescription = null,
                                tint = if (telemetry.isNetworkConnected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                }
                            )
                            Column {
                                Text(
                                    text = if (telemetry.isNetworkConnected) strings.onlineConnected else strings.offlineReady,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${telemetry.deviceModel} • Android SDK ${telemetry.androidSdk}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (activeTaskCount > 0) {
                            StatusPill(
                                label = "$activeTaskCount RUNNING",
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Last Orchestration Verified Report
        if (lastOrchestration != null) {
            item {
                Sa4cPanelCard(
                    modifier = Modifier.widthIn(max = 760.dp),
                    accentBorder = if (lastOrchestration.success) {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (lastOrchestration.success) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = if (lastOrchestration.success) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = lastOrchestration.objective,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "${lastOrchestration.durationMs} ms",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = lastOrchestration.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Live Hardware Telemetry Card
        item {
            Sa4cPanelCard(modifier = Modifier.widthIn(max = 760.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Memory,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = strings.hardwareTelemetry,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = formatTimeShort(telemetry.capturedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                val ramProgress = if (telemetry.totalRamMb > 0) {
                    telemetry.usedRamMb.toFloat() / telemetry.totalRamMb.toFloat()
                } else 0f
                TelemetryMeterRow(
                    title = strings.ramUsage,
                    valueText = "${telemetry.usedRamMb} / ${telemetry.totalRamMb} MB (${telemetry.availableRamMb} MB free)",
                    progress = ramProgress,
                    accentColor = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(12.dp))

                val usedStorageMb = (telemetry.totalStorageMb - telemetry.availableStorageMb).coerceAtLeast(0L)
                val storageProgress = if (telemetry.totalStorageMb > 0) {
                    usedStorageMb.toFloat() / telemetry.totalStorageMb.toFloat()
                } else 0f
                TelemetryMeterRow(
                    title = strings.internalStorage,
                    valueText = "${telemetry.availableStorageMb} MB free / ${telemetry.totalStorageMb} MB",
                    progress = storageProgress,
                    accentColor = MaterialTheme.colorScheme.secondary
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.cpuAndAbi,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${telemetry.cpuCores} Cores • ${telemetry.deviceAbi}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (telemetry.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Column {
                            Text(
                                text = strings.batteryAndPower,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (telemetry.batteryPercent >= 0) {
                                    "${telemetry.batteryPercent}% ${if (telemetry.isCharging) "(Charging)" else "(Discharging)"}"
                                } else "N/A",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "${strings.recommendedModelTier}: ${telemetry.hardwareTier.label} → ${telemetry.hardwareTier.recommendedQuantization}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Recent Mother Engine Tasks
        item {
            Text(
                text = strings.recentTasks,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
            )
        }

        if (recentTasks.isEmpty()) {
            item {
                Sa4cPanelCard(modifier = Modifier.widthIn(max = 760.dp)) {
                    Text(
                        text = strings.noTasksYet,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(recentTasks.take(8), key = { it.taskId }) { task ->
                val statusColor = when (task.status) {
                    "COMPLETED" -> MaterialTheme.colorScheme.secondary
                    "RUNNING" -> MaterialTheme.colorScheme.primary
                    "FAILED" -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.tertiary
                }
                Sa4cPanelCard(modifier = Modifier.widthIn(max = 760.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.weight(1f)
                        )
                        StatusPill(label = "${task.status} (${task.durationMs}ms)", color = statusColor)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${task.targetModuleId} • ${task.resultSummary}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
