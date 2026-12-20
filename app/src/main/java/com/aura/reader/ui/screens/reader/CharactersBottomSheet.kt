package com.aura.reader.ui.screens.reader
import com.aura.reader.ui.components.sheetTopClearance
import com.aura.reader.ui.theme.LocalAppStrings
import com.aura.reader.ui.theme.characterAddAll
import com.aura.reader.ui.theme.characterAddContentDesc
import com.aura.reader.ui.theme.characterAddManually
import com.aura.reader.ui.theme.characterEditTitle
import com.aura.reader.ui.theme.characterFindOnWikipedia
import com.aura.reader.ui.theme.characterNameLabel
import com.aura.reader.ui.theme.characterNewTitle
import com.aura.reader.ui.theme.characterNoteLabel
import com.aura.reader.ui.theme.characterNotePlaceholder
import com.aura.reader.ui.theme.characterRoleLabel
import com.aura.reader.ui.theme.characterRolePlaceholder
import com.aura.reader.ui.theme.charactersEmptySubtitle
import com.aura.reader.ui.theme.charactersEmptyTitle
import com.aura.reader.ui.theme.charactersFoundCount
import com.aura.reader.ui.theme.charactersSheetTitle
import com.aura.reader.ui.theme.manuallyShort
import com.aura.reader.ui.theme.wikipediaShort
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.statusBarsPadding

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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val strings = LocalAppStrings.current
    // Open at half-screen by default (like other reader sheets); user can drag up to expand
    val sheetState = rememberBottomSheetState(initialValue = androidx.compose.material3.SheetValue.Hidden)
    SyncBottomSheetSystemBars(isThemeDark = isDark)
    val scope = rememberCoroutineScope()

    var editingCharacter by remember { mutableStateOf<BookCharacter?>(null) }
    var showEditorDialog by remember { mutableStateOf(initialNamePrefill.isNotBlank()) }
    var showAddMenu by remember { mutableStateOf(false) }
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

    fun launchWikiDiscovery() {
        if (isDiscoveringWiki || isDiscoveringLocal) return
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
    }

    fun launchLocalDiscovery() {
        if (isDiscoveringWiki || isDiscoveringLocal || chapters.isEmpty()) return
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
    }

    if (showEditorDialog) {
        AlertDialog(
            onDismissRequest = {
                showEditorDialog = false
                editingCharacter = null
            },
            title = {
                Text(
                    text = if (editingCharacter == null) strings.characterNewTitle else strings.characterEditTitle,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text(strings.characterNameLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = roleInput,
                        onValueChange = { roleInput = it },
                        label = { Text(strings.characterRoleLabel) },
                        placeholder = { Text(strings.characterRolePlaceholder) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notesInput,
                        onValueChange = { notesInput = it },
                        label = { Text(strings.characterNoteLabel) },
                        placeholder = { Text(strings.characterNotePlaceholder) },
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
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showEditorDialog = false
                    editingCharacter = null
                }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        modifier = Modifier
            .sheetTopClearance(),
        contentWindowInsets = { androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
        ) {
            // Compact Header with single "+" button menu when characters exist
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.charactersSheetTitle,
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

                Box {
                    FilledTonalIconButton(
                        onClick = { showAddMenu = true },
                        enabled = !isDiscoveringWiki && !isDiscoveringLocal
                    ) {
                        if (isDiscoveringWiki || isDiscoveringLocal) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Add, contentDescription = strings.characterAddContentDesc)
                        }
                    }
                    DropdownMenu(
                        expanded = showAddMenu,
                        onDismissRequest = { showAddMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(strings.characterAddManually) },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                showAddMenu = false
                                editingCharacter = null
                                nameInput = ""
                                roleInput = ""
                                notesInput = ""
                                showEditorDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.characterFindOnWikipedia) },
                            leadingIcon = { Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                showAddMenu = false
                                launchWikiDiscovery()
                            }
                        )
                    }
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
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = strings.charactersEmptyTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = strings.charactersEmptySubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { launchWikiDiscovery() },
                                enabled = !isDiscoveringWiki && !isDiscoveringLocal,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.wikipediaShort, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    editingCharacter = null
                                    nameInput = ""
                                    roleInput = ""
                                    notesInput = ""
                                    showEditorDialog = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.manuallyShort, maxLines = 1)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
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
                                    text = strings.charactersFoundCount(visibleCandidates.size),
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
                                        Text(strings.characterAddAll)
                                    }
                                    IconButton(
                                        onClick = {
                                            discoveredCandidates = emptyList()
                                            discoveryStatus = null
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }

                        items(visibleCandidates, key = { "cand_${it.name}" }) { cand ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = cand.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (cand.role.isNotBlank()) {
                                                Text(
                                                    text = cand.role,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        FilledTonalButton(
                                            onClick = { onSaveCharacter(cand.name, cand.role, cand.notes, null) },
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    if (cand.notes.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = cand.notes,
                                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(characters, key = { it.id }) { character ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp)
                            ) {
                                // Top row: Name + Role on left, compact action icons on right
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top
                                ) {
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
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                onDismiss()
                                                onSearchInBook(character.name)
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Search,
                                                contentDescription = "Найти упоминания",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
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
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Edit,
                                                contentDescription = "Редактировать",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteCharacter(character.id) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "Удалить",
                                                tint = MaterialTheme.colorScheme.outline,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }

                                // Full-width description/notes underneath
                                if (character.notes.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(5.dp))
                                    Text(
                                        text = character.notes,
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
