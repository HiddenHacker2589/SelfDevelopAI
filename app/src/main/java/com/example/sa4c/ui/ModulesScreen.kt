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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.sa4c.core.BusMessage
import com.example.sa4c.core.BusMetrics
import com.example.sa4c.core.ModuleStatus
import com.example.sa4c.core.RegisteredModuleInfo

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModulesScreen(
    strings: Sa4cStrings,
    modules: List<RegisteredModuleInfo>,
    busMessages: List<BusMessage>,
    busMetrics: BusMetrics,
    onToggleModule: (String, Boolean) -> Unit,
    onRestartModule: (String) -> Unit,
    onSendBusPing: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("modules_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Text(
                text = strings.moduleRegistry,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
            )
        }

        items(modules, key = { it.descriptor.id }) { mod ->
            val statusColor = when (mod.status) {
                ModuleStatus.ACTIVE -> MaterialTheme.colorScheme.secondary
                ModuleStatus.DISABLED, ModuleStatus.PAUSED -> MaterialTheme.colorScheme.tertiary
                ModuleStatus.ERROR -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
            }

            Sa4cPanelCard(modifier = Modifier.widthIn(max = 760.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = mod.descriptor.name,
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (mod.descriptor.isCritical) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = strings.criticalLocked,
                                    modifier = Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Text(
                            text = "${mod.descriptor.id} • v${mod.descriptor.version} • ${mod.descriptor.category.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Switch(
                        checked = mod.enabled,
                        onCheckedChange = { checked -> onToggleModule(mod.descriptor.id, checked) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("module_switch_${mod.descriptor.id}")
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = mod.descriptor.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(label = "${mod.status.name}: ${mod.healthMessage}", color = statusColor)

                    OutlinedButton(
                        onClick = { onRestartModule(mod.descriptor.id) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("restart_module_${mod.descriptor.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = strings.restartModule,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(text = strings.restartModule)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = strings.permissionsLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    mod.descriptor.requiredPermissions.forEach { perm ->
                        AssistChip(
                            onClick = {},
                            label = {
                                Text(
                                    text = perm.name,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }
        }

        // Internal Communication Bus Panel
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
                            imageVector = Icons.Filled.Hub,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = strings.internalBus,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    Button(
                        onClick = onSendBusPing,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dispatch_bus_ping_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(text = strings.dispatchPing)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Published: ${busMetrics.totalPublished}  •  Rejected: ${busMetrics.totalRejected}  •  Last Dispatch: ${busMetrics.lastLatencyMs} ms",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(10.dp))

                busMessages.take(8).forEach { msg ->
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(
                            text = "[${formatTimeShort(msg.timestamp)}] ${msg.topic.name} (${msg.sourceModuleId})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (msg.payload.isNotEmpty()) {
                            Text(
                                text = msg.payload.entries.joinToString(" | ") { "${it.key}=${it.value}" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
