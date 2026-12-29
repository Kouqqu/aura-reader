package com.aura.reader.ui.screens.reader
import com.aura.reader.ui.components.sheetTopClearance
import androidx.compose.foundation.layout.displayCutoutPadding

import androidx.compose.foundation.layout.statusBarsPadding
import com.aura.reader.ui.components.SyncBottomSheetSystemBars
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Share
import android.content.ClipData
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import android.widget.Toast
import com.aura.reader.ui.theme.LocalAppStrings
import com.aura.reader.ui.theme.saveQuoteOrNotePlaceholder
import com.aura.reader.ui.theme.thisBookLabel
import com.aura.reader.ui.theme.vocabAllBooksCount
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aura.reader.ui.components.jellyOverscroll
import androidx.compose.ui.unit.sp
import com.aura.reader.data.model.Bookmark
import com.aura.reader.data.model.Quote

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksAndQuotesBottomSheet(
    bookmarks: List<Bookmark>,
    quotes: List<Quote>,
    currentBookId: String,
    onDismiss: () -> Unit,
    onBookmarkClick: (chapterIndex: Int, scrollOffset: Int) -> Unit,
    onDeleteBookmark: (id: String) -> Unit,
    onAddQuote: (text: String) -> Unit,
    onDeleteQuote: (id: String) -> Unit,
    onQuoteClick: (Quote) -> Unit = {},
    savedWords: List<com.aura.reader.data.model.SavedWord> = emptyList(),
    onDeleteSavedWord: (id: String) -> Unit = {},
    onWordClick: (com.aura.reader.data.model.SavedWord) -> Unit = {},
    bookAuthor: String = "",
    bookCoverBase64: String? = null
) {
    val context = LocalContext.current
    var quoteForCardShare by remember { mutableStateOf<Quote?>(null) }

    quoteForCardShare?.let { q ->
        ShareQuoteCardDialog(
            quote = q,
            bookAuthor = bookAuthor,
            coverBase64 = bookCoverBase64,
            onDismiss = { quoteForCardShare = null }
        )
    }
    val strings = LocalAppStrings.current
    val clipboard = LocalClipboard.current
    val clipboardScope = rememberCoroutineScope()
    val sheetState = rememberBottomSheetState(initialValue = androidx.compose.material3.SheetValue.Hidden)
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var newQuoteText by remember { mutableStateOf("") }

    val bookBookmarks = remember(bookmarks, currentBookId) {
        bookmarks.filter { it.bookId == currentBookId }
    }
    val bookQuotes = remember(quotes, currentBookId) {
        quotes.filter { it.bookId == currentBookId }
    }
    var showAllBooksWords by remember { mutableStateOf(false) }
    val bookSavedWords = remember(savedWords, currentBookId, showAllBooksWords) {
        if (showAllBooksWords) {
            savedWords.sortedByDescending { it.timestamp }
        } else {
            savedWords.filter { it.bookId.isEmpty() || it.bookId == currentBookId }
                .sortedByDescending { it.timestamp }
        }
    }

    val stackMod = com.aura.reader.ui.components.rememberSheetStackModifier()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { com.aura.reader.ui.components.BendingDragHandle() },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier
            .sheetTopClearance()
            .then(stackMod),
        contentWindowInsets = { androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0) }
    ) {
        SyncBottomSheetSystemBars()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            // Unified 3-tab segmented switcher with sliding pill indicator
            val tabItems = listOf(
                Triple(Icons.Rounded.Bookmark, "Закладки", bookBookmarks.size),
                Triple(Icons.Rounded.FormatQuote, "Цитаты", bookQuotes.size),
                Triple(Icons.Rounded.AutoStories, strings.savedWordsTabTitle, bookSavedWords.size)
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp)
                        .height(38.dp)
                ) {
                    val tabWidth = maxWidth / tabItems.size
                    val indicatorOffset by animateDpAsState(
                        targetValue = tabWidth * selectedTabIndex,
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 520f),
                        label = "bookmarksTabIndicator"
                    )
                    Box(
                        modifier = Modifier
                            .offset(x = indicatorOffset)
                            .width(tabWidth)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    )
                    Row(modifier = Modifier.fillMaxSize()) {
                        tabItems.forEachIndexed { idx, (icon, label, count) ->
                            val isSelected = selectedTabIndex == idx
                            val contentColor by animateColorAsState(
                                targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = tween(180),
                                label = "bookmarksTabColor"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        selectedTabIndex = idx
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = contentColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (count > 0) "$label ($count)" else label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = contentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            AnimatedContent(
                targetState = selectedTabIndex,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (fadeIn(tween(200)) + slideInHorizontally(tween(240)) { it / 12 * dir }) togetherWith
                        (fadeOut(tween(150)) + slideOutHorizontally(tween(200)) { -it / 12 * dir })
                },
                label = "bookmarksTabContent"
            ) { activeTab ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    when (activeTab) {
                0 -> {
                    // Bookmarks Tab
                    if (bookBookmarks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Нет сохранённых закладок.\nНажмите значок закладки вверху для сохранения момента.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(380.dp)
                                .jellyOverscroll(allowTopBounce = false),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(bookBookmarks, key = { it.id }) { bm ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onBookmarkClick(bm.chapterIndex, bm.scrollOffset)
                                            onDismiss()
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = bm.chapterTitle,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (bm.previewText.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = bm.previewText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "Удалить закладку",
                                                tint = MaterialTheme.colorScheme.outline
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    // Quotes Tab
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newQuoteText,
                                onValueChange = { newQuoteText = it },
                                placeholder = { Text(strings.saveQuoteOrNotePlaceholder) },
                                maxLines = 2,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = {
                                    if (newQuoteText.isNotBlank()) {
                                        onAddQuote(newQuoteText)
                                        newQuoteText = ""
                                    }
                                },
                                enabled = newQuoteText.isNotBlank(),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Добавить")
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (bookQuotes.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Нет сохранённых цитат.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .jellyOverscroll(allowTopBounce = false),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(bookQuotes, key = { it.id }) { quote ->
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onQuoteClick(quote)
                                                onDismiss()
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(4.dp)
                                                    .height(36.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(Color(quote.color))
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "«${quote.text}»",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontStyle = FontStyle.Italic,
                                                    lineHeight = 20.sp
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = "Глава ${quote.chapterIndex + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.outline
                                                )
                                            }

                                            IconButton(onClick = { quoteForCardShare = quote }) {
                                                Icon(
                                                    androidx.compose.material.icons.Icons.Rounded.Share,
                                                    contentDescription = "Карточка цитаты",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(onClick = { onDeleteQuote(quote.id) }) {
                                                Icon(
                                                    Icons.Rounded.Delete,
                                                    contentDescription = "Удалить цитату",
                                                    tint = MaterialTheme.colorScheme.outline
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    // Saved Words Tab
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        androidx.compose.material3.FilterChip(
                            selected = !showAllBooksWords,
                            onClick = { showAllBooksWords = false },
                            label = { Text(strings.thisBookLabel) }
                        )
                        androidx.compose.material3.FilterChip(
                            selected = showAllBooksWords,
                            onClick = { showAllBooksWords = true },
                            label = { Text(strings.vocabAllBooksCount(savedWords.size)) }
                        )
                    }
                    if (bookSavedWords.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(text = "📖", fontSize = 32.sp)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = strings.savedWordsEmpty,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .jellyOverscroll(allowTopBounce = false),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(bookSavedWords, key = { it.id }) { item ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onWordClick(item)
                                            onDismiss()
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = item.word,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = {
                                                        clipboardScope.launch {
                                                            clipboard.setClipEntry(
                                                                ClipEntry(ClipData.newPlainText("word", "${item.word}: ${item.definition}"))
                                                            )
                                                        }
                                                        Toast.makeText(context, strings.wordCopied, Toast.LENGTH_SHORT).show()
                                                    },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.ContentCopy,
                                                        contentDescription = strings.copyWordDefinition,
                                                        tint = MaterialTheme.colorScheme.outline,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(4.dp))
                                                IconButton(
                                                    onClick = {
                                                        onDeleteSavedWord(item.id)
                                                        Toast.makeText(context, strings.savedWordDeleted, Toast.LENGTH_SHORT).show()
                                                    },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.Delete,
                                                        contentDescription = strings.deleteWord,
                                                        tint = MaterialTheme.colorScheme.outline,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = item.definition,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            lineHeight = 20.sp
                                        )

                                        if (item.contextText.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = "«${item.contextText.trim()}»",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontStyle = FontStyle.Italic,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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
        }
    }
}
