package com.aura.reader.ui.screens.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.height
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.painterResource
import com.aura.reader.R
import com.aura.reader.data.model.Book
import com.aura.reader.data.updater.UpdateInfo
import com.aura.reader.ui.theme.LocalAppStrings
import com.aura.reader.ui.theme.inFavorites
import com.aura.reader.ui.theme.userCollectionsLabel

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun LibraryDialogs(
    updateInfo: UpdateInfo?,
    updateInstallState: UpdateInstallState = UpdateInstallState.Idle,
    showNewCollectionDialog: Boolean,
    collectionToDelete: String?,
    bookForCollections: Book?,
    userCollections: List<String>,
    allBooks: List<Book> = emptyList(),
    onDismissUpdate: () -> Unit,
    onDownloadAndInstall: () -> Unit = {},
    onInstallDownloaded: () -> Unit = {},
    onOpenUpdatePage: (String) -> Unit,
    onSkipVersion: (String) -> Unit,
    onDismissNewCollection: () -> Unit,
    onCreateCollection: (String) -> Unit,
    onDismissDeleteCollection: () -> Unit,
    onRemoveCollection: (String) -> Unit,
    onDismissBookCollections: () -> Unit,
    onSaveBookCollections: (String, List<String>) -> Unit,
    onSaveBookPlacement: (bookId: String, collections: List<String>, manualShelf: String?, isFavorite: Boolean) -> Unit = { _, _, _, _ -> },
    onNewCollectionRequested: () -> Unit
) {
    val strings = LocalAppStrings.current

    // Update Bottom Sheet (Mornye 5.6.0 / 5.6.1 unified update prompt with inline progress)
    updateInfo?.let { info ->
        com.aura.reader.ui.components.ExpressiveModalBottomSheet(
            onDismissRequest = { onDismissUpdate() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.updateAvailableTitle(info.latestVersion),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (updateInstallState is UpdateInstallState.Downloading) {
                            val pct = ((updateInstallState.progress ?: 0f) * 100f).toInt().coerceIn(0, 100)
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (updateInstallState is UpdateInstallState.Downloading) {
                    val p = updateInstallState.progress
                    if (p != null) {
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { p.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .height(6.dp)
                        )
                    } else {
                        androidx.compose.material3.LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .height(6.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 14.dp)
                ) {
                    com.aura.reader.ui.components.MarkdownReleaseNotes(
                        markdown = info.changelog
                    )
                }

                Button(
                    onClick = {
                        when (updateInstallState) {
                            is UpdateInstallState.Ready -> onInstallDownloaded()
                            is UpdateInstallState.Downloading -> {}
                            else -> onDownloadAndInstall()
                        }
                    },
                    enabled = updateInstallState !is UpdateInstallState.Downloading,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        when (updateInstallState) {
                            is UpdateInstallState.Downloading -> {
                                val pct = ((updateInstallState.progress ?: 0f) * 100f).toInt().coerceIn(0, 100)
                                "$pct%"
                            }
                            is UpdateInstallState.Ready -> strings.updateAction
                            else -> strings.updateAction
                        }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onOpenUpdatePage(info.releaseUrl) },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_github),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("GitHub")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { onSkipVersion(info.latestVersion) }) {
                            Text(strings.skipVersion, color = MaterialTheme.colorScheme.outline)
                        }
                        TextButton(onClick = { onDismissUpdate() }) {
                            Text(strings.later)
                        }
                    }
                }
            }
        }
    }

    // Dialog: Create New Collection
    if (showNewCollectionDialog) {
        var newColName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { onDismissNewCollection() },
            title = { Text(strings.createCollectionDialogTitle, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newColName,
                    onValueChange = { newColName = it },
                    placeholder = { Text(strings.collectionNamePlaceholder) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newColName.isNotBlank()) {
                            onCreateCollection(newColName.trim())
                        }
                        onDismissNewCollection()
                    },
                    enabled = newColName.isNotBlank()
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { onDismissNewCollection() }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // Dialog: Delete Custom Collection
    collectionToDelete?.let { colName ->
        AlertDialog(
            onDismissRequest = { onDismissDeleteCollection() },
            title = { Text(strings.delete, fontWeight = FontWeight.Bold) },
            text = { Text(strings.deleteCollectionConfirm(colName)) },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveCollection(colName)
                        onDismissDeleteCollection()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(strings.delete)
                }
            },
            dismissButton = {
                TextButton(onClick = { onDismissDeleteCollection() }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // Collection Pocket Sheet (Mornye 5.6.1 instant-toggle pockets with peeking book covers)
    bookForCollections?.let { b ->
        val liveBook = allBooks.find { it.id == b.id } ?: b
        com.aura.reader.ui.components.CollectionPocketSheet(
            book = liveBook,
            allBooks = allBooks,
            userCollections = userCollections,
            onDismiss = onDismissBookCollections,
            onSavePlacement = { id, cols, shelf, fav ->
                onSaveBookPlacement(id, cols, shelf, fav)
                onSaveBookCollections(id, cols)
            },
            onNewCollectionRequested = onNewCollectionRequested
        )
    }
}
