package com.example.sa4c.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.sa4c.database.LearningSnapshotEntity
import com.example.sa4c.database.ProceduralSkillEntity
import com.example.sa4c.intelligence.ScoredChunk

@Composable
fun LearnScreen(
    strings: Sa4cStrings,
    searchQuery: String,
    searchResults: List<ScoredChunk>,
    skills: List<ProceduralSkillEntity>,
    snapshots: List<LearningSnapshotEntity>,
    onSearchQueryChange: (String) -> Unit,
    onImportFile: (android.content.ContentResolver, android.net.Uri) -> Unit,
    onTrainDirectText: (String, String) -> Unit,
    onRollbackVersion: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var directSourceName by remember { mutableStateOf("custom_python.py") }
    var directContent by remember { mutableStateOf("") }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { onImportFile(context.contentResolver, it) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("learn_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.learnTitle,
                    style = MaterialTheme.typography.titleLarge
                )

                Button(
                    onClick = { filePicker.launch(arrayOf("text/*", "application/json", "*/*")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("import_train_file_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(text = strings.importFileTrain)
                }
            }
        }

        // Direct Paste / Self-Train Card
        item {
            Sa4cPanelCard(modifier = Modifier.widthIn(max = 760.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.teachDirectTitle,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = directSourceName,
                    onValueChange = { directSourceName = it },
                    label = { Text("Source / Filename (e.g. my_algo.py)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = directContent,
                    onValueChange = { directContent = it },
                    placeholder = { Text(text = strings.teachDirectHint) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("direct_train_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        onTrainDirectText(directSourceName, directContent)
                        directContent = ""
                    },
                    enabled = directContent.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("direct_train_submit_button")
                ) {
                    Text(text = strings.teachButton)
                }
            }
        }

        // BM25 Knowledge Search
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                leadingIcon = {
                    Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                },
                placeholder = { Text(text = strings.searchKnowledgeHint) },
                singleLine = true,
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .testTag("knowledge_search_input"),
                shape = RoundedCornerShape(14.dp)
            )
        }

        items(searchResults, key = { it.chunk.chunkId }) { scored ->
            Sa4cPanelCard(modifier = Modifier.widthIn(max = 760.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = scored.chunk.title,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill(
                        label = "v${scored.chunk.version} • ${scored.chunk.sourceType}",
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = scored.chunk.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4
                )
            }
        }

        // Learned Python Skills Summary
        item {
            Row(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Code,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "${strings.learnedSkillsTitle} (${skills.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        items(skills.take(8), key = { it.skillId }) { skill ->
            Sa4cPanelCard(modifier = Modifier.widthIn(max = 760.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = skill.name,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill(
                        label = "${skill.domain} • used ${skill.usageCount}x",
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = skill.explanationEn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Training Version Snapshots + Rollback
        item {
            Row(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = strings.trainingHistoryTitle,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        items(snapshots, key = { it.version }) { snap ->
            Sa4cPanelCard(modifier = Modifier.widthIn(max = 760.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Version v${snap.version} • ${snap.triggerSource}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = snap.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Vocab: ${snap.vocabularySize} • ${formatTimeShort(snap.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (snap.version >= 1 && !snap.rolledBack) {
                        OutlinedButton(
                            onClick = { onRollbackVersion(snap.version) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(text = strings.rollbackToHere)
                        }
                    } else if (snap.rolledBack) {
                        StatusPill(label = "ROLLED BACK", color = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }
    }
}
