package com.example.sa4c.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.sa4c.database.ConfigEntryEntity
import com.example.sa4c.database.DatabaseMetrics

@Composable
fun ConfigScreen(
    strings: Sa4cStrings,
    configs: List<ConfigEntryEntity>,
    dbMetrics: DatabaseMetrics?,
    lastIntegrityResult: Pair<Boolean, String>?,
    exportedAuditJson: String?,
    onUpdateConfig: (String, String) -> Unit,
    onResetDefaults: () -> Unit,
    onVerifyDatabase: () -> Unit,
    onExportAuditJson: () -> Unit,
    onDismissExportDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingConfig by remember { mutableStateOf<ConfigEntryEntity?>(null) }
    var draftValue by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("config_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Local SQLite Database Card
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
                            imageVector = Icons.Filled.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = strings.localDatabase,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    if (lastIntegrityResult != null) {
                        StatusPill(
                            label = if (lastIntegrityResult.first) "INTEGRITY: OK" else "FAULT",
                            color = if (lastIntegrityResult.first) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (dbMetrics != null) {
                    Text(
                        text = "${dbMetrics.dbName} (Schema v${dbMetrics.schemaVersion}) • ${formatBytesReadable(dbMetrics.dbFileSizeBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Modules: ${dbMetrics.moduleRows}  •  Configs: ${dbMetrics.configRows}  •  Audit: ${dbMetrics.auditLogRows}  •  Knowledge: ${dbMetrics.knowledgeRows}  •  Skills: ${dbMetrics.skillRows}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onVerifyDatabase,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("verify_db_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(text = strings.verifyDbIntegrity)
                    }
                    OutlinedButton(
                        onClick = onExportAuditJson,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("export_audit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(text = strings.exportAuditJson)
                    }
                }
            }
        }

        // Configuration Header + Reset Defaults
        item {
            Row(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.configManager,
                    style = MaterialTheme.typography.titleLarge
                )
                OutlinedButton(
                    onClick = onResetDefaults,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reset_defaults_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Restore,
                        contentDescription = strings.resetDefaults,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(text = strings.resetDefaults)
                }
            }
        }

        items(configs, key = { it.key }) { entry ->
            Sa4cPanelCard(modifier = Modifier.widthIn(max = 760.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.key,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${entry.category} • ${entry.valueType}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(
                            label = entry.value,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (entry.isMutable) {
                            IconButton(
                                onClick = {
                                    editingConfig = entry
                                    draftValue = entry.value
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("edit_config_${entry.key}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Edit ${entry.key}",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = strings.criticalLocked,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = entry.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    editingConfig?.let { target ->
        AlertDialog(
            onDismissRequest = { editingConfig = null },
            title = { Text(text = strings.editConfigTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${target.key} (${target.valueType})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = target.description,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = draftValue,
                        onValueChange = { draftValue = it },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("config_edit_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateConfig(target.key, draftValue)
                        editingConfig = null
                    },
                    modifier = Modifier.testTag("config_save_button")
                ) {
                    Text(text = strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingConfig = null }) {
                    Text(text = strings.cancel)
                }
            }
        )
    }

    if (exportedAuditJson != null) {
        AlertDialog(
            onDismissRequest = onDismissExportDialog,
            title = { Text(text = strings.exportAuditJson) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = exportedAuditJson,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissExportDialog) {
                    Text(text = strings.close)
                }
            }
        )
    }
}
