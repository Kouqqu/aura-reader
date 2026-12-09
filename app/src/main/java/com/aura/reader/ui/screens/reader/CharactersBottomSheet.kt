package com.aura.reader.ui.screens.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aura.reader.data.model.BookCharacter
import com.aura.reader.data.model.Chapter
import com.aura.reader.data.parser.CharacterAutoDiscovery
import com.aura.reader.data.parser.DiscoveredCharacter
import com.aura.reader.ui.components.SyncBottomSheetSystemBars
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharactersBottomSheet(
    characters: List<BookCharacter>,
    bookTitle: String,
    bookAuthor: String = "",
    bookSeries: String? = null,
    chapters: List<Chapter> = emptyList(),
    isDark: Boolean,
    initialNamePrefill: String = "",
    onSaveCharacter: (name: String, role: String, notes: String, existingId: String?) -> Unit,
    onDeleteCharacter: (id: String) -> Unit,
    onSearchInBook: (name: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    SyncBottomSheetSystemBars(isThemeDark = isDark)
    val scope = rememberCoroutineScope()

    var editingCharacter by remember { mutableStateOf<BookCharacter?>(null) }
    var showEditorDialog by remember { mutableStateOf(initialNamePrefill.isNotBlank()) }
    var nameInput by remember(initialNamePrefill) { mutableStateOf(initialNamePrefill) }
    var roleInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }

    var discoveredCandidates by remember { mutableStateOf<List<DiscoveredCharacter>>(emptyList()) }
    var isDiscoveringWiki by remember { mutableStateOf(false) }
    var isDiscoveringLocal by remember { mutableStateOf(false) }
    var discoveryStatus by remember { mutableStateOf<String?>(null) }

    val existingNamesLower = remember(characters) {
        characters.map { it.name.trim().lowercase() }.toSet()
    }
    val visibleCandidates = remember(discoveredCandidates, existingNamesLower) {
        discoveredCandidates.filter { it.name.trim().lowercase() !in existingNamesLower }
    }

    if (showEditorDialog) {
        AlertDialog(
            onDismissRequest = {
                showEditorDialog = false
                editingCharacter = null
            },
            title = {
                Text(
                    text = if (editingCharacter == null) "Новый персонаж" else "Редактировать персонажа",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Имя") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = roleInput,
                        onValueChange = { roleInput = it },
                        label = { Text("Роль / кто это") },
                        placeholder = { Text("Напр. главный герой, наставник…") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notesInput,
                        onValueChange = { notesInput = it },
                        label = { Text("Заметка") },
                        placeholder = { Text("Связи, детали сюжета, характер…") },
                        minLines = 2,
                        maxLines = 5,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = nameInput.isNotBlank(),
                    onClick = {
                        onSaveCharacter(
                            nameInput.trim(),
                            roleInput.trim(),
                            notesInput.trim(),
                            editingCharacter?.id
                        )
                        showEditorDialog = false
                        editingCharacter = null
                        nameInput = ""
                        roleInput = ""
                        notesInput = ""
                    }
                ) {
                    Text("Сохранить")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showEditorDialog = false
                    editingCharacter = null
                }) {
                    Text("Отмена")
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Персонажи книги",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (bookTitle.isNotBlank()) {
                        Text(
                            text = bookTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                FilledTonalButton(
                    onClick = {
                        editingCharacter = null
                        nameInput = ""
                        roleInput = ""
                        notesInput = ""
                        showEditorDialog = true
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Вручную")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Auto-discovery buttons (Wikipedia + Offline text analyzer)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (isDiscoveringWiki || isDiscoveringLocal) return@OutlinedButton
                        isDiscoveringWiki = true
                        discoveryStatus = null
                        scope.launch {
                            val res = CharacterAutoDiscovery.discoverFromWikipedia(
                                bookTitle = bookTitle,
                                bookAuthor = bookAuthor,
                                bookSeries = bookSeries
                            )
                            isDiscoveringWiki = false
                            val list = res.getOrDefault(emptyList())
                            if (list.isNotEmpty()) {
                                discoveredCandidates = list
                                discoveryStatus = "Найдено в Википедии: ${list.size}"
                            } else {
                                discoveryStatus = "В Википедии список героев не найден — попробуйте «Из текста»"
                            }
                        }
                    },
                    enabled = !isDiscoveringWiki && !isDiscoveringLocal,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isDiscoveringWiki) {
                        CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Из Википедии", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = {
                        if (isDiscoveringWiki || isDiscoveringLocal) return@OutlinedButton
                        isDiscoveringLocal = true
                        discoveryStatus = null
                        scope.launch {
                            val list = CharacterAutoDiscovery.discoverFromBookText(chapters)
                            isDiscoveringLocal = false
                            if (list.isNotEmpty()) {
                                discoveredCandidates = list
                                discoveryStatus = "Найдено в тексте книги: ${list.size}"
                            } else {
                                discoveryStatus = "Частые имена в тексте не обнаружены"
                            }
                        }
                    },
                    enabled = !isDiscoveringWiki && !isDiscoveringLocal && chapters.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isDiscoveringLocal) {
                        CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Из текста", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            discoveryStatus?.let { status ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (characters.isEmpty() && visibleCandidates.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Список персонажей пока пуст",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Нажмите «Из Википедии» или «Из текста», чтобы найти героев автоматически, или добавьте вручную.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (visibleCandidates.isNotEmpty()) {
                        item(key = "candidates_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Найденные герои (${visibleCandidates.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(
                                        onClick = {
                                            visibleCandidates.forEach { c ->
                                                onSaveCharacter(c.name, c.role, c.notes, null)
                                            }
                                            discoveredCandidates = emptyList()
                                            discoveryStatus = null
                                        }
                                    ) {
                                        Text("Добавить всех")
                                    }
                                    IconButton(
                                        onClick = {
                                            discoveredCandidates = emptyList()
                                            discoveryStatus = null
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }

                        items(visibleCandidates, key = { "cand_${it.name}" }) { cand ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cand.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (cand.role.isNotBlank()) {
                                            Text(
                                                text = cand.role,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        if (cand.notes.isNotBlank()) {
                                            Text(
                                                text = cand.notes,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            onSaveCharacter(cand.name, cand.role, cand.notes, null)
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    items(characters, key = { it.id }) { character ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = character.name.firstOrNull()?.uppercase() ?: "?",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = character.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (character.role.isNotBlank()) {
                                        Text(
                                            text = character.role,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (character.notes.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = character.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Row {
                                        IconButton(
                                            onClick = {
                                                onDismiss()
                                                onSearchInBook(character.name)
                                            },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Search,
                                                contentDescription = "Найти упоминания",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                editingCharacter = character
                                                nameInput = character.name
                                                roleInput = character.role
                                                notesInput = character.notes
                                                showEditorDialog = true
                                            },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Edit,
                                                contentDescription = "Редактировать",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteCharacter(character.id) },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "Удалить",
                                                tint = MaterialTheme.colorScheme.outline,
                                                modifier = Modifier.size(18.dp)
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
    }
}
