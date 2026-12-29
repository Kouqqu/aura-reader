package com.aura.reader.ui.screens.library
import com.aura.reader.ui.components.sheetTopClearance
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.statusBarsPadding

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aura.reader.ui.components.jellyOverscroll
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.aura.reader.data.model.Book
import com.aura.reader.data.service.BookEnricher
import com.aura.reader.data.service.OnlineCover
import com.aura.reader.ui.theme.LocalAppStrings
import com.aura.reader.ui.theme.coverSearchAuthorOnly
import com.aura.reader.ui.theme.coverSearchTitleAndAuthor
import com.aura.reader.ui.theme.coverSearchTitleOnly
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoverSearchBottomSheet(
    book: Book,
    onDismiss: () -> Unit,
    onCoverSelected: (String?) -> Unit
) {
    val sheetState = rememberBottomSheetState(initialValue = androidx.compose.material3.SheetValue.Hidden)
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    val cleanTitle = remember(book.title) { BookEnricher.cleanTitle(book.title) }
    val cleanAuthor = remember(book.author) { BookEnricher.cleanAuthor(book.author) }

    var searchQuery by remember {
        val initial = if (cleanAuthor.isNotBlank()) "$cleanTitle $cleanAuthor" else cleanTitle
        mutableStateOf(initial.trim())
    }

    var isSearching by remember { mutableStateOf(false) }
    var covers by remember { mutableStateOf<List<OnlineCover>>(emptyList()) }
    var selectedCover by remember { mutableStateOf<OnlineCover?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    fun doSearch(query: String) {
        if (query.isBlank()) return
        scope.launch {
            isSearching = true
            selectedCover = null
            covers = BookEnricher.searchCovers(query, fallbackTitle = cleanTitle)
            isSearching = false
        }
    }

    LaunchedEffect(Unit) {
        doSearch(searchQuery)
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isSaving = true
                val base64 = BookEnricher.processUriAsBase64(context, uri)
                isSaving = false
                if (base64 != null) {
                    onCoverSelected(base64)
                    Toast.makeText(context, strings.coverUpdated, Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Не удалось обработать выбранное изображение", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val stackMod = com.aura.reader.ui.components.rememberSheetStackModifier()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { com.aura.reader.ui.components.BendingDragHandle() },
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp,
        modifier = Modifier
            .sheetTopClearance()
            .then(stackMod),
        contentWindowInsets = { androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.searchCoverTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = cleanTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchCoverOnline) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = strings.clear)
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        keyboardController?.hide()
                        doSearch(searchQuery)
                    }
                ),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Quick suggestion chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (cleanAuthor.isNotBlank()) {
                    val both = "$cleanTitle $cleanAuthor"
                    FilterChip(
                        selected = searchQuery.equals(both, ignoreCase = true),
                        onClick = {
                            searchQuery = both
                            keyboardController?.hide()
                            doSearch(both)
                        },
                        label = { Text(strings.coverSearchTitleAndAuthor, style = MaterialTheme.typography.labelSmall) }
                    )
                }

                FilterChip(
                    selected = searchQuery.equals(cleanTitle, ignoreCase = true),
                    onClick = {
                        searchQuery = cleanTitle
                        keyboardController?.hide()
                        doSearch(cleanTitle)
                    },
                    label = { Text(strings.coverSearchTitleOnly, style = MaterialTheme.typography.labelSmall) }
                )

                if (cleanAuthor.isNotBlank()) {
                    FilterChip(
                        selected = searchQuery.equals(cleanAuthor, ignoreCase = true),
                        onClick = {
                            searchQuery = cleanAuthor
                            keyboardController?.hide()
                            doSearch(cleanAuthor)
                        },
                        label = { Text(strings.coverSearchAuthorOnly, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Action buttons: Pick from gallery / Reset cover
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { galleryLauncher.launch("image/*") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.pickFromGallery,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }

                if (!book.coverBase64.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = {
                            onCoverSelected(null)
                            Toast.makeText(context, strings.coverUpdated, Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = strings.removeCover,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Search Results Grid
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp, max = 360.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isSearching) {
                    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                    LoadingIndicator(modifier = Modifier.size(44.dp))
                } else if (covers.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = strings.noCoversFoundOnline,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .jellyOverscroll(allowTopBounce = false)
                    ) {
                        items(covers, key = { it.highResUrl }) { cover ->
                            val isSelected = selectedCover?.highResUrl == cover.highResUrl
                            val shape = RoundedCornerShape(12.dp)

                            Column(
                                modifier = Modifier
                                    .clip(shape)
                                    .clickable { selectedCover = cover }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.68f)
                                        .clip(shape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(cover.thumbnailUrl)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = cover.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )

                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .padding(6.dp)
                                                .size(24.dp)
                                                .align(Alignment.TopEnd)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (cover.source.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomStart = 0.dp, bottomEnd = 6.dp),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                                            modifier = Modifier.align(Alignment.TopStart)
                                        ) {
                                            Text(
                                                text = cover.source,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                if (cover.title.isNotBlank()) {
                                    Text(
                                        text = cover.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isSaving
                ) {
                    Text(strings.cancel)
                }

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = {
                        val target = selectedCover ?: return@Button
                        scope.launch {
                            isSaving = true
                            val base64 = BookEnricher.downloadCoverAsBase64(target.highResUrl)
                            isSaving = false
                            if (base64 != null) {
                                onCoverSelected(base64)
                                Toast.makeText(context, strings.coverUpdated, Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Не удалось загрузить обложку", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    enabled = selectedCover != null && !isSaving,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(strings.applyCover)
                }
            }
        }
    }
}
