package com.aura.reader.ui.screens.reader

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aura.reader.data.model.Book
import com.aura.reader.data.model.Bookmark
import com.aura.reader.data.model.Quote
import com.aura.reader.data.model.ReaderFontFamily
import com.aura.reader.data.model.ReaderSettings
import com.aura.reader.data.model.ReaderThemeMode
import com.aura.reader.data.preferences.PreferencesManager
import com.aura.reader.data.repository.BookRepository
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ReaderViewModel(
    private val bookRepository: BookRepository,
    private val preferencesManager: PreferencesManager,
    private val applicationContext: Context? = null
) : ViewModel() {

    val currentBook: StateFlow<Book?> = bookRepository.currentBook
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val readerSettings: StateFlow<ReaderSettings> = combine(
        preferencesManager.readerSettings,
        bookRepository.currentBook,
        preferencesManager.bookPagingModesJson
    ) { baseSettings, book, modesJson ->
        if (book != null) {
            val bookMode = if (!modesJson.isNullOrBlank()) {
                try {
                    val obj = org.json.JSONObject(modesJson)
                    if (obj.has(book.id)) obj.getBoolean(book.id) else null
                } catch (_: Exception) {
                    null
                }
            } else null

            val effectivePagingMode = bookMode ?: when (book.format) {
                com.aura.reader.data.model.BookFormat.PDF,
                com.aura.reader.data.model.BookFormat.CBZ -> false
                else -> baseSettings.pagingMode
            }
            baseSettings.copy(pagingMode = effectivePagingMode)
        } else {
            baseSettings
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReaderSettings())

    val materialYouEnabled: StateFlow<Boolean> = preferencesManager.materialYouEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val colorPreset: StateFlow<String> = preferencesManager.colorPreset
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "INDIGO")

    val appLanguage: StateFlow<com.aura.reader.ui.theme.AppLanguage> = preferencesManager.appLanguage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.aura.reader.ui.theme.AppLanguage.RU)

    val bookCharacters: StateFlow<List<com.aura.reader.data.model.BookCharacter>> = combine(
        preferencesManager.bookCharacters,
        bookRepository.currentBook
    ) { all, book ->
        val id = book?.id ?: return@combine emptyList()
        all.filter { it.bookId == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun saveBookCharacter(name: String, role: String, notes: String, existingId: String? = null) {
        val book = currentBook.value ?: return
        val chapterIdx = _currentChapterIndex.value
        viewModelScope.launch {
            preferencesManager.saveBookCharacter(
                com.aura.reader.data.model.BookCharacter(
                    id = existingId ?: java.util.UUID.randomUUID().toString(),
                    bookId = book.id,
                    name = name,
                    role = role,
                    notes = notes,
                    firstChapterIndex = chapterIdx
                )
            )
        }
    }

    fun removeBookCharacter(id: String) {
        viewModelScope.launch {
            preferencesManager.removeBookCharacter(id)
        }
    }

    val tapZonesHintShown: StateFlow<Boolean> = preferencesManager.readerTapZonesHintShown
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    fun dismissTapZonesHint() {
        viewModelScope.launch {
            preferencesManager.setReaderTapZonesHintShown(true)
        }
    }

    val nextBookInSeries: StateFlow<Book?> = combine(
        bookRepository.currentBook,
        bookRepository.recentBooks
    ) { current, recents ->
        if (current == null || current.series.isNullOrBlank()) null
        else {
            val currentNum = current.seriesNumber
            if (currentNum != null) {
                recents.find {
                    it.id != current.id &&
                    it.series.equals(current.series, ignoreCase = true) &&
                    it.seriesNumber == currentNum + 1
                }
            } else {
                null
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun openNextBookInSeries(nextBook: Book) {
        isAtBookEnd = false
        viewModelScope.launch {
            val result = bookRepository.openBook(nextBook)
            result.onSuccess { opened ->
                _currentChapterIndex.value = opened.currentChapterIndex
                _savedScrollOffset.value = opened.currentScrollOffset
                _savedTextOffset.value = opened.currentBlockTextOffset
                _savedPixelOffset.value = opened.currentScrollPixelOffset
            }
        }
    }

    private val _currentChapterIndex = MutableStateFlow(0)
    val currentChapterIndex: StateFlow<Int> = _currentChapterIndex.asStateFlow()

    private val _savedScrollOffset = MutableStateFlow(0)
    val savedScrollOffset: StateFlow<Int> = _savedScrollOffset.asStateFlow()

    private val _savedTextOffset = MutableStateFlow(0)
    val savedTextOffset = _savedTextOffset.asStateFlow()
    private val _savedPixelOffset = MutableStateFlow(0)
    val savedPixelOffset = _savedPixelOffset.asStateFlow()

    init {
        currentBook.value?.let {
            _currentChapterIndex.value = it.currentChapterIndex
            _savedScrollOffset.value = it.currentScrollOffset
            _savedTextOffset.value = it.currentBlockTextOffset
            _savedPixelOffset.value = it.currentScrollPixelOffset
        }
        viewModelScope.launch {
            var lastChapterFinishedEvent = 0L
            com.aura.reader.service.BookTtsService.ttsState.collect { state ->
                if (state.chapterFinishedEvent > 0L && state.chapterFinishedEvent != lastChapterFinishedEvent) {
                    lastChapterFinishedEvent = state.chapterFinishedEvent
                    val book = currentBook.value
                    if (book != null && _currentChapterIndex.value < book.chapters.size - 1) {
                        nextChapter()
                        applicationContext?.let { ctx ->
                            startTts(ctx, startIndex = 0)
                        }
                    }
                }
                if (state.isServiceRunning && state.totalParagraphs > 0) {
                    val book = currentBook.value
                    val chapter = book?.chapters?.getOrNull(_currentChapterIndex.value)
                    if (chapter != null) {
                        val validBlocks = chapter.blocks.mapIndexedNotNull { originalIndex, block ->
                            if (block.type != com.aura.reader.data.model.BlockType.IMAGE &&
                                block.type != com.aura.reader.data.model.BlockType.DIVIDER &&
                                block.text.isNotBlank()
                            ) {
                                originalIndex
                            } else null
                        }
                        val originalBlockIndex = validBlocks.getOrNull(state.currentParagraphIndex) ?: state.currentParagraphIndex
                        if (originalBlockIndex != _savedScrollOffset.value) {
                            _savedScrollOffset.value = originalBlockIndex
                            saveCurrentProgress()
                        }
                    } else {
                        if (state.currentParagraphIndex != _savedScrollOffset.value) {
                            _savedScrollOffset.value = state.currentParagraphIndex
                            saveCurrentProgress()
                        }
                    }
                }
            }
        }
    }

    private val _openError = MutableStateFlow<String?>(null)
    val openError: StateFlow<String?> = _openError.asStateFlow()

    fun openBook(book: Book) {
        isAtBookEnd = false
        _openError.value = null
        _currentChapterIndex.value = book.currentChapterIndex
        _savedScrollOffset.value = book.currentScrollOffset
        _savedTextOffset.value = book.currentBlockTextOffset
        _savedPixelOffset.value = book.currentScrollPixelOffset
        bookRepository.prepareBook(book)
        viewModelScope.launch {
            val result = bookRepository.openBook(book)
            result.onSuccess { opened ->
                _currentChapterIndex.value = opened.currentChapterIndex
                _savedScrollOffset.value = opened.currentScrollOffset
                _savedTextOffset.value = opened.currentBlockTextOffset
                _savedPixelOffset.value = opened.currentScrollPixelOffset
            }.onFailure { err ->
                _openError.value = err.localizedMessage ?: "Не удалось открыть книгу"
            }
        }
    }

    fun openBookAtWord(book: Book, savedWord: com.aura.reader.data.model.SavedWord) {
        isAtBookEnd = false
        _openError.value = null
        val initialChapter = savedWord.chapterIndex.coerceAtLeast(0)
        _currentChapterIndex.value = initialChapter
        _savedScrollOffset.value = 0
        _savedTextOffset.value = 0
        _savedPixelOffset.value = 0
        bookRepository.prepareBook(book)
        viewModelScope.launch {
            val result = bookRepository.openBook(book)
            result.onSuccess { opened ->
                val targetChapter = savedWord.chapterIndex.coerceIn(0, (opened.chapters.size - 1).coerceAtLeast(0))
                val chapter = opened.chapters.getOrNull(targetChapter)
                val word = savedWord.word.trim()
                val context = savedWord.contextText.trim()
                val targetBlock = if (chapter != null) {
                    val foundContext = if (context.isNotBlank()) {
                        chapter.blocks.indexOfFirst {
                            it.text.contains(context) || (context.length > 20 && it.text.contains(context.take(30)))
                        }
                    } else -1
                    if (foundContext >= 0) {
                        foundContext
                    } else if (word.isNotBlank()) {
                        val foundWord = chapter.blocks.indexOfFirst { it.text.contains(word, ignoreCase = true) }
                        if (foundWord >= 0) foundWord else 0
                    } else 0
                } else 0
                _currentChapterIndex.value = targetChapter
                _savedScrollOffset.value = targetBlock
                _savedTextOffset.value = 0
                _savedPixelOffset.value = 0
                _targetTextOffset.value = 0
                _targetScrollOffset.value = targetBlock
                saveCurrentProgress()
                if (word.isNotBlank()) {
                    _highlightedWord.value = word
                    kotlinx.coroutines.delay(2500)
                    if (_highlightedWord.value == word) {
                        _highlightedWord.value = null
                    }
                }
            }.onFailure { err ->
                _openError.value = err.localizedMessage ?: "Не удалось открыть книгу"
            }
        }
    }

    fun setChapter(index: Int, offset: Int = 0, textOffset: Int = 0) {
        val book = currentBook.value ?: return
        if (index in book.chapters.indices) {
            pendingProgressSave?.cancel()
            val chapterChanged = _currentChapterIndex.value != index
            isAtBookEnd = (index >= book.chapters.size - 1) && (offset == Int.MAX_VALUE)
            _currentChapterIndex.value = index
            _savedScrollOffset.value = offset
            _savedTextOffset.value = textOffset
            _savedPixelOffset.value = 0
            saveCurrentProgress()

            if (chapterChanged && com.aura.reader.service.BookTtsService.ttsState.value.isServiceRunning) {
                val wasPlaying = com.aura.reader.service.BookTtsService.ttsState.value.isPlaying
                startTts(startIndex = offset)
                if (!wasPlaying) {
                    applicationContext?.let { ctx ->
                        com.aura.reader.service.BookTtsService.pause(ctx)
                    }
                }
            }
        }
    }

    fun navigateToLink(target: String): Boolean {
        val book = currentBook.value ?: return false
        if (target.startsWith("nav:")) {
            val parts = target.removePrefix("nav:").split(":")
            val ch = parts.getOrNull(0)?.toIntOrNull() ?: 0
            val blk = parts.getOrNull(1)?.toIntOrNull() ?: 0
            setChapter(ch, blk)
            return true
        }
        val noteVal = book.footnotes[target] ?: book.footnotes[target.removePrefix("#")]
        if (noteVal != null && noteVal.startsWith("nav:")) {
            val parts = noteVal.removePrefix("nav:").split(":")
            val ch = parts.getOrNull(0)?.toIntOrNull() ?: 0
            val blk = parts.getOrNull(1)?.toIntOrNull() ?: 0
            setChapter(ch, blk)
            return true
        }
        val clean = target.substringAfterLast("/").substringBefore("#").lowercase().trim()
        val chIdx = book.chapters.indexOfFirst {
            it.title.equals(target, ignoreCase = true) ||
            (clean.isNotBlank() && it.id.equals(clean, ignoreCase = true))
        }
        if (chIdx >= 0) {
            setChapter(chIdx, 0)
            return true
        }
        return false
    }

    fun nextChapter() {
        val book = currentBook.value ?: return
        val next = _currentChapterIndex.value + 1
        if (next < book.chapters.size) {
            setChapter(next, 0)
        }
    }

    fun prevChapter(startAtEnd: Boolean = false) {
        val book = currentBook.value ?: return
        val prev = _currentChapterIndex.value - 1
        if (prev >= 0) {
            val offset = if (startAtEnd) Int.MAX_VALUE else 0
            val textOffset = if (startAtEnd) Int.MAX_VALUE else 0
            setChapter(prev, offset, textOffset)
        }
    }

    var isAtBookEnd: Boolean = false
        internal set
    private var pendingProgressSave: kotlinx.coroutines.Job? = null

    fun updateScrollProgress(scrollItemIndex: Int, totalItems: Int, textOffset: Int = 0, pixelOffset: Int = 0, atEnd: Boolean = false) {
        val reachedEnd = atEnd || (totalItems > 0 && scrollItemIndex >= totalItems - 1)
        isAtBookEnd = reachedEnd
        _savedScrollOffset.value = scrollItemIndex
        _savedTextOffset.value = textOffset
        _savedPixelOffset.value = pixelOffset
        pendingProgressSave?.cancel()
        pendingProgressSave = viewModelScope.launch {
            kotlinx.coroutines.delay(200)
            saveCurrentProgress()
        }
    }

    fun requestScrollToBlock(blockIndex: Int) {
        _targetScrollOffset.value = blockIndex
    }

    fun flushPendingProgress() {
        pendingProgressSave?.cancel()
        pendingProgressSave = null
        saveCurrentProgress()
    }

    private val persistScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO
    )

    fun saveCurrentProgress() {
        val book = currentBook.value ?: return
        val chapterIdx = _currentChapterIndex.value
        val block = _savedScrollOffset.value
        val text = _savedTextOffset.value
        val pixel = _savedPixelOffset.value
        val isActuallyAtEnd = isAtBookEnd && (chapterIdx >= book.chapters.size - 1 || book.chapters.size <= 1)
        val percent = if (isActuallyAtEnd) 100
            else com.aura.reader.data.model.ReadingPosition.percent(book, chapterIdx, block, text)
        persistScope.launch {
            // Do not persist a position captured for a different book after navigation.
            if (bookRepository.currentBook.value?.id == book.id) {
                bookRepository.updateReadingProgress(chapterIdx, block, percent, text, pixel, expectedBookId = book.id)
            }
        }
    }

    fun setFontSize(sizeSp: Float) {
        viewModelScope.launch {
            preferencesManager.updateFontSize(sizeSp)
        }
    }

    fun setLineHeight(multiplier: Float) {
        viewModelScope.launch {
            preferencesManager.updateLineHeight(multiplier)
        }
    }

    fun setThemeMode(mode: ReaderThemeMode) {
        viewModelScope.launch {
            preferencesManager.updateThemeMode(mode)
        }
    }

    fun setMaterialYouEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setMaterialYouEnabled(enabled)
        }
    }

    fun setColorPreset(preset: String) {
        viewModelScope.launch {
            preferencesManager.setColorPreset(preset)
        }
    }

    fun setFontFamily(family: ReaderFontFamily) {
        viewModelScope.launch {
            preferencesManager.updateFontFamily(family)
        }
    }

    fun setFontName(name: String) {
        viewModelScope.launch {
            preferencesManager.updateFontName(name)
        }
    }

    fun setParagraphSpacing(dp: Float) {
        viewModelScope.launch {
            preferencesManager.updateParagraphSpacingDp(dp)
        }
    }

    fun setHorizontalMargin(dp: Float) {
        viewModelScope.launch {
            preferencesManager.updateHorizontalMarginDp(dp)
        }
    }

    fun setTextAlign(align: com.aura.reader.data.model.ReaderTextAlign) {
        viewModelScope.launch {
            preferencesManager.updateTextAlign(align)
        }
    }

    fun importCustomReaderFont(uri: android.net.Uri, onResult: (Result<String>) -> Unit = {}) {
        viewModelScope.launch {
            val res = preferencesManager.importCustomFont(uri)
            res.onSuccess { fileName ->
                preferencesManager.updateFontName("CUSTOM:$fileName")
            }
            onResult(res)
        }
    }

    fun setLightImageBackground(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.updateLightImageBackground(enabled)
        }
    }

    fun setPagingMode(enabled: Boolean) {
        val book = currentBook.value
        viewModelScope.launch {
            if (book != null) {
                preferencesManager.setPagingModeForBook(book.id, enabled)
            }
            preferencesManager.updatePagingMode(enabled)
        }
    }

    fun setMangaModeRtl(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.updateMangaModeRtl(enabled)
        }
    }

    fun setAutoHyphenation(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.updateAutoHyphenation(enabled)
        }
    }

    fun setTwoColumnMode(mode: com.aura.reader.data.model.TwoColumnMode) {
        viewModelScope.launch {
            preferencesManager.updateTwoColumnMode(mode)
        }
    }

    fun setPageAnimation(animation: com.aura.reader.data.model.PageTurnAnimation) {
        viewModelScope.launch {
            preferencesManager.updatePageAnimation(animation)
        }
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.updateHapticFeedbackEnabled(enabled)
        }
    }

    // --- Active Reading Timer ---
    private var readingStartTime: Long = 0L

    fun onResumeReading() {
        readingStartTime = System.currentTimeMillis()
    }

    fun onPauseReading() {
        if (readingStartTime > 0L) {
            val elapsedSeconds = (System.currentTimeMillis() - readingStartTime) / 1000
            if (elapsedSeconds in 1..7200) {
                viewModelScope.launch {
                    bookRepository.addReadingSeconds(elapsedSeconds)
                }
            }
            readingStartTime = 0L
        }
        saveCurrentProgress()
        com.aura.reader.data.parser.PdfPageCache.closeRenderer()
    }

    // --- In-Book Search ---
    data class SearchMatch(
        val chapterIndex: Int,
        val chapterTitle: String,
        val blockIndex: Int,
        val snippet: String
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<SearchMatch>>(emptyList())
    val searchResults: StateFlow<List<SearchMatch>> = _searchResults.asStateFlow()

    private val _currentSearchIndex = MutableStateFlow(0)
    val currentSearchIndex: StateFlow<Int> = _currentSearchIndex.asStateFlow()

    private val _targetScrollOffset = MutableStateFlow<Int?>(null)
    val targetScrollOffset: StateFlow<Int?> = _targetScrollOffset.asStateFlow()

    fun performSearch(query: String) {
        _searchQuery.value = query
        val q = query.trim()
        if (q.length < 2) {
            _searchResults.value = emptyList()
            _currentSearchIndex.value = 0
            return
        }

        val book = currentBook.value ?: return
        val results = mutableListOf<SearchMatch>()
        for ((chIdx, chapter) in book.chapters.withIndex()) {
            for ((bIdx, block) in chapter.blocks.withIndex()) {
                if (block.text.contains(q, ignoreCase = true)) {
                    val idx = block.text.indexOf(q, ignoreCase = true)
                    val start = (idx - 25).coerceAtLeast(0)
                    val end = (idx + q.length + 35).coerceAtMost(block.text.length)
                    val snippet = "…" + block.text.substring(start, end).replace("\n", " ") + "…"
                    results.add(SearchMatch(chIdx, chapter.title, bIdx, snippet))
                }
            }
        }
        _searchResults.value = results
        _currentSearchIndex.value = 0
        if (results.isNotEmpty()) {
            // Save original reading position once so user can jump back after searching
            val first = results[0]
            val curCh = _currentChapterIndex.value
            val curBlk = _savedScrollOffset.value
            if (_navReturnStack.value.isEmpty() && (curCh != first.chapterIndex || kotlin.math.abs(curBlk - first.blockIndex) > 1)) {
                val curTitle = book.chapters.getOrNull(curCh)?.title ?: "Глава ${curCh + 1}"
                _navReturnStack.value = listOf(
                    NavReturnPoint(
                        chapterIndex = curCh,
                        blockIndex = curBlk,
                        textOffset = _savedTextOffset.value,
                        pixelOffset = _savedPixelOffset.value,
                        chapterTitle = curTitle
                    )
                )
            }
            jumpToMatch(first)
        }
    }

    fun nextSearchResult() {
        val list = _searchResults.value
        if (list.isEmpty()) return
        val next = (_currentSearchIndex.value + 1) % list.size
        _currentSearchIndex.value = next
        jumpToMatch(list[next])
    }

    fun prevSearchResult() {
        val list = _searchResults.value
        if (list.isEmpty()) return
        val prev = if (_currentSearchIndex.value - 1 < 0) list.size - 1 else _currentSearchIndex.value - 1
        _currentSearchIndex.value = prev
        jumpToMatch(list[prev])
    }

    fun clearSearch() {
        _searchQuery.value = ""
        _searchResults.value = emptyList()
        _currentSearchIndex.value = 0
        _targetScrollOffset.value = null
    }

    private fun jumpToMatch(match: SearchMatch) {
        if (match.chapterIndex != _currentChapterIndex.value) {
            setChapter(match.chapterIndex)
        }
        _targetScrollOffset.value = match.blockIndex
    }

    fun consumeTargetScrollOffset() {
        _targetScrollOffset.value = null
    }

    // --- Bookmarks and Quotes ---
    val bookmarks = bookRepository.bookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val quotes = bookRepository.quotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedWords = bookRepository.savedWords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggleBookmark(previewText: String) {
        val book = currentBook.value ?: return
        val chapterIdx = _currentChapterIndex.value
        val existing = bookmarks.value.find { it.bookId == book.id && it.chapterIndex == chapterIdx }
        viewModelScope.launch {
            if (existing != null) {
                bookRepository.removeBookmark(existing.id)
            } else {
                val chapter = book.chapters.getOrNull(chapterIdx)
                bookRepository.addBookmark(
                    com.aura.reader.data.model.Bookmark(
                        bookId = book.id,
                        chapterIndex = chapterIdx,
                        scrollOffset = _savedScrollOffset.value,
                        chapterTitle = chapter?.title ?: "Глава ${chapterIdx + 1}",
                        previewText = previewText.take(120)
                    )
                )
            }
        }
    }

    fun removeBookmark(id: String) {
        viewModelScope.launch {
            bookRepository.removeBookmark(id)
        }
    }

    private val _targetTextOffset = MutableStateFlow(0)
    val targetTextOffset: StateFlow<Int> = _targetTextOffset.asStateFlow()

    private val _navReturnStack = MutableStateFlow<List<NavReturnPoint>>(emptyList())
    val navReturnStack: StateFlow<List<NavReturnPoint>> = _navReturnStack.asStateFlow()
    val navReturnPoint: StateFlow<NavReturnPoint?> = _navReturnStack
        .map { it.lastOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun navigateToPositionWithReturn(targetChapter: Int, targetBlock: Int, title: String = "") {
        val curCh = _currentChapterIndex.value
        val curBlk = _savedScrollOffset.value
        val curTextOffset = _savedTextOffset.value
        val curPixelOffset = _savedPixelOffset.value
        val curTitle = currentBook.value?.chapters?.getOrNull(curCh)?.title ?: "Глава ${curCh + 1}"
        if (curCh != targetChapter || kotlin.math.abs(curBlk - targetBlock) > 1) {
            _navReturnStack.value = _navReturnStack.value + NavReturnPoint(
                chapterIndex = curCh,
                blockIndex = curBlk,
                textOffset = curTextOffset,
                pixelOffset = curPixelOffset,
                chapterTitle = curTitle
            )
        }
        jumpToPosition(targetChapter, targetBlock)
    }

    fun jumpToPosition(chapterIndex: Int, blockIndex: Int, textOffset: Int = 0, pixelOffset: Int = 0) {
        val book = currentBook.value ?: return
        if (chapterIndex in book.chapters.indices) {
            val safeBlock = blockIndex.coerceAtLeast(0)
            val safeText = textOffset.coerceAtLeast(0)
            val safePixel = pixelOffset.coerceAtLeast(0)
            if (chapterIndex != _currentChapterIndex.value) {
                setChapter(chapterIndex, safeBlock, safeText)
                _savedPixelOffset.value = safePixel
            } else {
                _savedScrollOffset.value = safeBlock
                _savedTextOffset.value = safeText
                _savedPixelOffset.value = safePixel
                saveCurrentProgress()
            }
            _targetTextOffset.value = safeText
            _targetScrollOffset.value = safeBlock
        }
    }

    fun navigateToBookmark(chapterIndex: Int, scrollOffset: Int) {
        val book = currentBook.value
        val title = book?.chapters?.getOrNull(chapterIndex)?.title ?: "Глава ${chapterIndex + 1}"
        navigateToPositionWithReturn(
            targetChapter = chapterIndex,
            targetBlock = scrollOffset,
            title = title
        )
    }

    fun navigateToQuote(quote: Quote) {
        val book = currentBook.value ?: return
        val targetBlock = if (quote.blockIndex >= 0) {
            quote.blockIndex
        } else {
            val chapter = book.chapters.getOrNull(quote.chapterIndex)
            val trimmed = quote.text.trim()
            val found = chapter?.blocks?.indexOfFirst {
                it.text.contains(trimmed) || (trimmed.length > 20 && it.text.contains(trimmed.take(30)))
            } ?: -1
            if (found >= 0) found else 0
        }
        val curCh = _currentChapterIndex.value
        val curBlk = _savedScrollOffset.value
        val curTitle = book.chapters.getOrNull(curCh)?.title ?: "Глава ${curCh + 1}"
        _navReturnStack.value = _navReturnStack.value + NavReturnPoint(
            chapterIndex = curCh,
            blockIndex = curBlk,
            textOffset = _savedTextOffset.value,
            pixelOffset = _savedPixelOffset.value,
            chapterTitle = curTitle
        )
        jumpToPosition(quote.chapterIndex, targetBlock)
    }

    fun returnToPreviousPosition() {
        val stack = _navReturnStack.value
        val point = stack.lastOrNull() ?: return
        _navReturnStack.value = stack.dropLast(1)
        jumpToPosition(point.chapterIndex, point.blockIndex, point.textOffset, point.pixelOffset)
    }

    fun clearNavReturnPoint() {
        _navReturnStack.value = emptyList()
    }

    fun updateBottomProgressMode(mode: Int) {
        viewModelScope.launch {
            preferencesManager.updateBottomProgressMode(mode)
        }
    }

    fun addQuote(text: String, color: Long = 0xFFFFF59DL, blockIndex: Int? = null) {
        val book = currentBook.value ?: return
        val currentChIdx = _currentChapterIndex.value
        val resolvedBlockIdx = blockIndex ?: run {
            val chapter = book.chapters.getOrNull(currentChIdx)
            val trimmed = text.trim()
            val found = chapter?.blocks?.indexOfFirst {
                it.text.contains(trimmed) || (trimmed.length > 20 && it.text.contains(trimmed.take(30)))
            } ?: -1
            if (found >= 0) found else _savedScrollOffset.value
        }
        viewModelScope.launch {
            bookRepository.addQuote(
                com.aura.reader.data.model.Quote(
                    bookId = book.id,
                    bookTitle = book.title,
                    chapterIndex = currentChIdx,
                    text = text.trim(),
                    color = color,
                    blockIndex = resolvedBlockIdx
                )
            )
        }
    }

    fun removeQuote(id: String) {
        viewModelScope.launch {
            bookRepository.removeQuote(id)
        }
    }

    fun saveWord(word: String, definition: String, contextText: String = "") {
        val book = currentBook.value
        val currentChIdx = _currentChapterIndex.value
        viewModelScope.launch {
            bookRepository.addSavedWord(
                com.aura.reader.data.model.SavedWord(
                    bookId = book?.id ?: "",
                    bookTitle = book?.title ?: "",
                    word = word.trim(),
                    definition = definition.trim(),
                    contextText = contextText.trim(),
                    chapterIndex = currentChIdx
                )
            )
        }
    }

    private val _highlightedWord = MutableStateFlow<String?>(null)
    val highlightedWord: StateFlow<String?> = _highlightedWord.asStateFlow()

    fun navigateToSavedWord(savedWord: com.aura.reader.data.model.SavedWord) {
        val book = currentBook.value ?: return
        val targetChapter = savedWord.chapterIndex.coerceIn(0, (book.chapters.size - 1).coerceAtLeast(0))
        val chapter = book.chapters.getOrNull(targetChapter)
        val word = savedWord.word.trim()
        val context = savedWord.contextText.trim()
        val targetBlock = if (chapter != null) {
            val foundContext = if (context.isNotBlank()) {
                chapter.blocks.indexOfFirst {
                    it.text.contains(context) || (context.length > 20 && it.text.contains(context.take(30)))
                }
            } else -1
            if (foundContext >= 0) {
                foundContext
            } else {
                val foundWord = chapter.blocks.indexOfFirst { it.text.contains(word, ignoreCase = true) }
                if (foundWord >= 0) foundWord else 0
            }
        } else 0
        val curCh = _currentChapterIndex.value
        val curBlk = _savedScrollOffset.value
        val curTitle = book.chapters.getOrNull(curCh)?.title ?: "Глава ${curCh + 1}"
        _navReturnStack.value = _navReturnStack.value + NavReturnPoint(
            chapterIndex = curCh,
            blockIndex = curBlk,
            textOffset = _savedTextOffset.value,
            pixelOffset = _savedPixelOffset.value,
            chapterTitle = curTitle
        )
        jumpToPosition(targetChapter, targetBlock)
        _highlightedWord.value = word
        viewModelScope.launch {
            kotlinx.coroutines.delay(2500)
            if (_highlightedWord.value == word) {
                _highlightedWord.value = null
            }
        }
    }

    fun removeSavedWord(id: String) {
        viewModelScope.launch {
            bookRepository.removeSavedWord(id)
        }
    }

    // --- Dynamic Adaptive Reading Speed ---
    val userAverageWpm: StateFlow<Float> = preferencesManager.userAverageWpm
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 200f)

    private var pageEnterTimestamp: Long = System.currentTimeMillis()
    private var lastRecordedWordsCount: Int = 0

    fun onPageOrSectionTurn(wordsCount: Int) {
        val now = System.currentTimeMillis()
        val elapsedSecs = (now - pageEnterTimestamp) / 1000f
        if (elapsedSecs in 4f..240f && lastRecordedWordsCount > 15) {
            val sampleWpm = (lastRecordedWordsCount / elapsedSecs) * 60f
            if (sampleWpm in 70f..650f) {
                val currentAvg = userAverageWpm.value
                val newAvg = (currentAvg * 0.82f + sampleWpm * 0.18f).coerceIn(80f, 600f)
                viewModelScope.launch {
                    preferencesManager.updateAverageWpm(newAvg)
                }
            }
        }
        pageEnterTimestamp = now
        lastRecordedWordsCount = wordsCount
    }

    // --- TTS Narration ---
    fun startTts(context: Context? = null, startIndex: Int? = null, selectedText: String? = null) {
        val targetContext = context ?: applicationContext ?: return
        val book = currentBook.value ?: return
        val chapter = book.chapters.getOrNull(_currentChapterIndex.value) ?: return

        val validBlocksWithIndex = chapter.blocks.mapIndexedNotNull { originalIndex, block ->
            if (block.type != com.aura.reader.data.model.BlockType.IMAGE &&
                block.type != com.aura.reader.data.model.BlockType.DIVIDER &&
                block.text.isNotBlank()
            ) {
                originalIndex to formatTypography(block.text.trim())
            } else null
        }

        if (validBlocksWithIndex.isEmpty()) return

        val paragraphs = ArrayList(validBlocksWithIndex.map { it.second })
        val refIndex = startIndex ?: _savedScrollOffset.value

        var targetTtsIndex = 0
        var customFirstText: String? = null
        var customFirstCharOffset = 0

        if (!selectedText.isNullOrBlank()) {
            val clean = selectedText.trim()
            val cleanPunct = clean.trim { it <= ' ' || it in "\"'«»“”„“.,!?:;()[]{}–—-" }

            // Search for matches in valid blocks
            val matches = validBlocksWithIndex.mapIndexedNotNull { ttsIdx, (origIdx, text) ->
                var pos = text.indexOf(clean, ignoreCase = true)
                if (pos == -1 && cleanPunct.isNotBlank()) {
                    pos = text.indexOf(cleanPunct, ignoreCase = true)
                }
                if (pos != -1) {
                    Triple(ttsIdx, origIdx, pos)
                } else null
            }

            if (matches.isNotEmpty()) {
                // Find candidate closest to reference scroll position
                val best = matches.minByOrNull { (_, origIdx, _) -> kotlin.math.abs(origIdx - refIndex) }!!
                targetTtsIndex = best.first
                val wordOffset = best.third
                val fullText = validBlocksWithIndex[targetTtsIndex].second
                val startFromWord = fullText.substring(wordOffset).trim()
                if (startFromWord.isNotBlank()) {
                    val leadingTrimmed = fullText.substring(wordOffset).indexOf(startFromWord)
                    val exactOffset = wordOffset + (if (leadingTrimmed > 0) leadingTrimmed else 0)
                    customFirstText = startFromWord
                    customFirstCharOffset = exactOffset
                }
            } else {
                val found = validBlocksWithIndex.indexOfFirst { (origIdx, _) -> origIdx >= refIndex }
                targetTtsIndex = if (found != -1) found else 0
            }
        } else if (startIndex != null) {
            val found = validBlocksWithIndex.indexOfFirst { (origIdx, _) -> origIdx >= startIndex }
            targetTtsIndex = if (found != -1) found else startIndex.coerceIn(0, paragraphs.size - 1)
        } else {
            val savedBlock = _savedScrollOffset.value
            val found = validBlocksWithIndex.indexOfFirst { (origIdx, _) -> origIdx >= savedBlock }
            targetTtsIndex = if (found != -1) found else 0
        }

        targetTtsIndex = targetTtsIndex.coerceIn(0, paragraphs.size - 1)

        viewModelScope.launch {
            val speed = preferencesManager.ttsSpeed.first()
            val pitch = preferencesManager.ttsPitch.first()
            val savedVoice = preferencesManager.ttsSelectedVoiceName.first()

            com.aura.reader.service.BookTtsService.start(
                context = targetContext,
                bookTitle = book.title,
                chapterTitle = chapter.title.ifBlank { "Глава ${_currentChapterIndex.value + 1}" },
                paragraphs = paragraphs,
                startIndex = targetTtsIndex,
                speed = speed,
                pitch = pitch,
                initialVoice = savedVoice,
                startText = customFirstText,
                startCharOffset = customFirstCharOffset,
                originalBlockIndices = ArrayList(validBlocksWithIndex.map { it.first })
            )
        }
    }

    fun resetReadingSpeed() {
        viewModelScope.launch {
            preferencesManager.resetAverageWpm()
        }
    }

    override fun onCleared() {
        super.onCleared()
        com.aura.reader.data.parser.PdfPageCache.closeRenderer()
    }
}

data class NavReturnPoint(
    val chapterIndex: Int,
    val blockIndex: Int,
    val textOffset: Int = 0,
    val pixelOffset: Int = 0,
    val chapterTitle: String = ""
)

