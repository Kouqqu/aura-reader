package com.aura.reader.ui.screens.reader

import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.PauseCircle
import com.aura.reader.ui.components.PixelFullScreenBurst
import com.aura.reader.ui.components.triggerThemeHaptic
import androidx.compose.foundation.BorderStroke
import com.aura.reader.data.model.ReaderThemeMode
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.ExperimentalSharedTransitionApi
import com.aura.reader.data.model.Book
import com.aura.reader.data.model.Quote
import com.aura.reader.util.BookShareUtils
import androidx.compose.material.icons.rounded.Share
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import com.aura.reader.data.model.AppDesignStyle
import com.aura.reader.ui.components.LiquidGlassSurface
import com.aura.reader.ui.components.liquidGlassMenuAppearance
import androidx.compose.material3.DropdownMenuItem
import com.aura.reader.ui.components.LiquidGlassMenuContainer
import com.aura.reader.ui.components.LiquidGlassMenuItem
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import com.aura.reader.util.AmbientSoundPlayer
import com.aura.reader.util.AmbientSoundType
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.Font
import androidx.activity.compose.PredictiveBackHandler
import kotlin.coroutines.cancellation.CancellationException
import android.app.Activity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.widthIn
import com.aura.reader.R
import com.aura.reader.ui.theme.LocalAppStrings
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SkipNext
import com.aura.reader.data.services.DictionaryService
import com.aura.reader.data.services.WordDefinition
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.isActive
import com.aura.reader.ui.components.jellyOverscroll
import com.aura.reader.data.model.BlockType
import com.aura.reader.data.model.PageTurnAnimation
import com.aura.reader.ui.theme.LocalEInkMode
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.ui.zIndex
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.reader.data.model.Chapter
import com.aura.reader.data.model.ReaderFontFamily
import com.aura.reader.ui.theme.AuraReaderTheme
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.animation.ExperimentalSharedTransitionApi::class
)
@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    onNavigateBack: () -> Unit
) {
    var isScreenActive by remember { mutableStateOf(true) }
    // Active reading timer tracker
    DisposableEffect(Unit) {
        isScreenActive = true
        viewModel.onResumeReading()
        onDispose {
            isScreenActive = false
            viewModel.onPauseReading()
        }
    }

    val book by viewModel.currentBook.collectAsState()
    val rawSettings by viewModel.readerSettings.collectAsState()
    val isEInk = LocalEInkMode.current
    val settings = remember(rawSettings, isEInk) {
        if (isEInk) {
            rawSettings.copy(
                pagingMode = true,
                pageAnimation = PageTurnAnimation.INSTANT,
                themeMode = com.aura.reader.data.model.ReaderThemeMode.LIGHT,
                hapticFeedbackEnabled = false,
                appDesignStyle = com.aura.reader.data.model.AppDesignStyle.MATERIAL
            )
        } else {
            rawSettings
        }
    }
    val currentChapterIndex by viewModel.currentChapterIndex.collectAsState()
    val openError by viewModel.openError.collectAsState()
    val savedOffset by viewModel.savedScrollOffset.collectAsState()
    val tapZonesHintShown by viewModel.tapZonesHintShown.collectAsState()
    val savedTextOffset by viewModel.savedTextOffset.collectAsState()
    val savedPixelOffset by viewModel.savedPixelOffset.collectAsState()
    val materialYouEnabled by viewModel.materialYouEnabled.collectAsState()
    val colorPreset by viewModel.colorPreset.collectAsState()
    val appLanguage by viewModel.appLanguage.collectAsState()

    // Search state
    val searchQuery by viewModel.searchQuery.collectAsState()
    val highlightedWord by viewModel.highlightedWord.collectAsState()
    val effectiveSearchQuery = remember(searchQuery, highlightedWord) {
        if (!highlightedWord.isNullOrBlank()) highlightedWord!! else searchQuery
    }
    val searchResults by viewModel.searchResults.collectAsState()
    val currentSearchIndex by viewModel.currentSearchIndex.collectAsState()
    val targetScrollOffset by viewModel.targetScrollOffset.collectAsState()
    val targetTextOffset by viewModel.targetTextOffset.collectAsState()

    // Bookmarks and Quotes
    val bookmarks by viewModel.bookmarks.collectAsState()
    val quotes by viewModel.quotes.collectAsState()
    val savedWords by viewModel.savedWords.collectAsState()
    val navReturnStack by viewModel.navReturnStack.collectAsState()
    val navReturnPoint by viewModel.navReturnPoint.collectAsState()
    val userWpm by viewModel.userAverageWpm.collectAsState()
    val ttsState by com.aura.reader.service.BookTtsService.ttsState.collectAsState()
    val isGlass = if (isEInk) false else settings.appDesignStyle == AppDesignStyle.LIQUID_GLASS
    val isThemeDark = when (settings.themeMode) {
        ReaderThemeMode.LIGHT, ReaderThemeMode.SEPIA -> false
        ReaderThemeMode.DARK, ReaderThemeMode.AMOLED -> true
        ReaderThemeMode.SYSTEM_DYNAMIC -> isSystemInDarkTheme()
    }
    val isSepiaTheme = settings.themeMode == ReaderThemeMode.SEPIA
    val currentChapterQuotes = remember(quotes, book?.id, currentChapterIndex) {
        val bId = book?.id
        if (bId != null) quotes.filter { it.bookId == bId && it.chapterIndex == currentChapterIndex } else emptyList()
    }
    val isCurrentChapterBookmarked = remember(bookmarks, book?.id, currentChapterIndex) {
        book?.id?.let { bId ->
            bookmarks.any { it.bookId == bId && it.chapterIndex == currentChapterIndex }
        } ?: false
    }

    val nextBookInSeries by viewModel.nextBookInSeries.collectAsState()
    val openError by viewModel.openError.collectAsState()
    var showNextInSeriesDialog by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var showBookInfoDialog by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showTtsSheet by remember { mutableStateOf(false) }
    val isTtsHighlightActive = ttsState.isServiceRunning && !showTtsSheet && ttsState.isPlaying
    var showChaptersSheet by remember { mutableStateOf(false) }
    var showBookmarksQuotesSheet by remember { mutableStateOf(false) }
    var showCharactersSheet by remember { mutableStateOf(false) }
    val bookCharacters by viewModel.bookCharacters.collectAsState()
    var showReaderMenu by remember { mutableStateOf(false) }
    var showAmbientSoundSheet by remember { mutableStateOf(false) }
    val currentAmbientSound by AmbientSoundPlayer.currentSound.collectAsState()
    var isAutoScrolling by remember { mutableStateOf(false) }
    var autoScrollSpeedMultiplier by remember { mutableFloatStateOf(1.0f) }
    var isSearchActive by remember { mutableStateOf(false) }
    var selectedFootnote by remember { mutableStateOf<Pair<String, String>?>(null) }
    var quoteToSave by remember { mutableStateOf<String?>(null) }
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    DisposableEffect(Unit) {
        onDispose {
            viewModel.flushPendingProgress()
            AmbientSoundPlayer.stop()
            com.aura.reader.util.GraphicPageDimensionsCache.clear()
        }
    }
    val view = LocalView.current
    val window = remember(view) { (view.context as? Activity)?.window }

    DisposableEffect(view, window) {
        view.keepScreenOn = true
        window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            view.keepScreenOn = false
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    DisposableEffect(showControls, isThemeDark, window) {
        if (window != null) {
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.isAppearanceLightStatusBars = !isThemeDark
            if (showControls) {
                insetsController.show(WindowInsetsCompat.Type.statusBars())
            } else {
                insetsController.hide(WindowInsetsCompat.Type.statusBars())
            }
        }
        onDispose {
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.show(WindowInsetsCompat.Type.statusBars())
            }
        }
    }

    var currentPagingPage by remember { mutableIntStateOf(0) }
    var celebrationTriggerKey by remember { mutableLongStateOf(0L) }
    var totalPagingPages by remember { mutableIntStateOf(1) }
    var requestPagingPage by remember { mutableStateOf<Int?>(null) }
    val coroutineScope = rememberCoroutineScope()


    var dictionaryWord by remember { mutableStateOf<String?>(null) }
    var dictionaryWordContext by remember { mutableStateOf("") }
    var dictionaryLoading by remember { mutableStateOf(false) }
    var dictionaryDefinition by remember { mutableStateOf<WordDefinition?>(null) }
    var dictionaryError by remember { mutableStateOf<String?>(null) }

    var translationText by remember { mutableStateOf<String?>(null) }
    var translationTextContext by remember { mutableStateOf("") }
    var translationLoading by remember { mutableStateOf(false) }
    var translationResult by remember { mutableStateOf<String?>(null) }
    var translationError by remember { mutableStateOf<String?>(null) }
    var translationSourceLang by remember { mutableStateOf("auto") }
    var translationTargetLang by remember(appLanguage.code) { mutableStateOf(appLanguage.code) }

    val defaultToolbar = LocalTextToolbar.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    var lastCopiedText by remember { mutableStateOf<String?>(null) }
    @Suppress("DEPRECATION")
    val interceptedClipboardManager = remember(clipboardManager) {
        object : androidx.compose.ui.platform.ClipboardManager {
            override fun getText(): androidx.compose.ui.text.AnnotatedString? = clipboardManager.getText()
            override fun setText(annotatedString: androidx.compose.ui.text.AnnotatedString) {
                lastCopiedText = annotatedString.text
                clipboardManager.setText(annotatedString)
            }
            override fun hasText(): Boolean = clipboardManager.hasText()
        }
    }
    var selectedQuoteCopyAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var selectionRect by remember { mutableStateOf<Rect?>(null) }
    var selectedReaderText by remember { mutableStateOf<String?>(null) }
    var textToolbarStatus by remember { mutableStateOf(TextToolbarStatus.Hidden) }
    var selectionResetKey by remember { mutableIntStateOf(0) }

    val customTextToolbar = remember(defaultToolbar) {
        object : TextToolbar {
            override val status: TextToolbarStatus
                get() = textToolbarStatus

            override fun hide() {
                textToolbarStatus = TextToolbarStatus.Hidden
                selectedQuoteCopyAction = null
                selectionRect = null
                selectedReaderText = null
                lastCopiedText = null
            }

            override fun showMenu(
                rect: Rect,
                onCopyRequested: (() -> Unit)?,
                onPasteRequested: (() -> Unit)?,
                onCutRequested: (() -> Unit)?,
                onSelectAllRequested: (() -> Unit)?
            ) {
                textToolbarStatus = TextToolbarStatus.Shown
                selectedQuoteCopyAction = onCopyRequested
                selectionRect = rect
            }
        }
    }

    PredictiveBackHandler(enabled = selectedQuoteCopyAction != null) { progress ->
        try {
            progress.collect { }
            selectionResetKey++
            customTextToolbar.hide()
        } catch (_: CancellationException) {}
    }

    fun currentSelectionText(): String? {
        val fromState = selectedReaderText?.trim()
        if (!fromState.isNullOrBlank()) return fromState
        // Safety net: if the selection state is empty, fall back to the old
        // copy-to-read path so quote/dictionary/translation keep working.
        selectedQuoteCopyAction?.invoke()
        return clipboardManager.getText()?.text?.trim()?.takeIf { it.isNotBlank() }
    }

    fun extractSentenceContext(chapter: com.aura.reader.data.model.Chapter?, word: String): String {
        if (chapter == null || word.isBlank()) return ""
        val trimmedWord = word.trim()
        val matchingBlock = chapter.blocks.firstOrNull { block ->
            block.text.contains(trimmedWord, ignoreCase = true)
        }
        val sourceText = matchingBlock?.text ?: chapter.content
        val wordIndex = sourceText.indexOf(trimmedWord, ignoreCase = true)
        if (wordIndex == -1) return ""

        val sentenceDelimiters = charArrayOf('.', '!', '?', '…', '\n')
        val start = sourceText.lastIndexOfAny(sentenceDelimiters, wordIndex).let {
            if (it == -1) 0 else it + 1
        }
        val end = sourceText.indexOfAny(sentenceDelimiters, wordIndex + trimmedWord.length).let {
            if (it == -1) sourceText.length else it + 1
        }

        val sentence = sourceText.substring(start, end).trim()
        return if (sentence.length > 250) sentence.take(250) + "…" else sentence
    }

    fun runTranslation(text: String, sourceLang: String, targetLang: String) {
        translationText = text
        translationLoading = true
        translationResult = null
        translationError = null
        coroutineScope.launch {
            DictionaryService.translateText(
                text = text,
                sourceLang = sourceLang,
                targetLang = targetLang
            )
                .onSuccess { res ->
                    translationResult = res
                    translationLoading = false
                }
                .onFailure { err ->
                    translationError = err.message ?: strings.translationFailed
                    translationLoading = false
                }
        }
    }

    AuraReaderTheme(
        themeMode = settings.themeMode,
        materialYou = materialYouEnabled,
        colorPreset = colorPreset,
        readerMode = true,
        eInkMode = isEInk
    ) {
      @Suppress("DEPRECATION")
      CompositionLocalProvider(LocalTextToolbar provides customTextToolbar, LocalClipboardManager provides interceptedClipboardManager) {
        val resolvedFontFamily = remember(settings.fontFamily, settings.fontName) {
            val fallback = when (settings.fontFamily) {
                ReaderFontFamily.SERIF -> FontFamily.Serif
                ReaderFontFamily.SANS_SERIF -> FontFamily.SansSerif
                ReaderFontFamily.MONOSPACE -> FontFamily.Monospace
                ReaderFontFamily.SYSTEM_DEFAULT -> FontFamily.Default
            }
            when {
                settings.fontName.startsWith("CUSTOM:") -> {
                    val fileName = settings.fontName.removePrefix("CUSTOM:")
                    val file = java.io.File(context.filesDir, "custom_fonts/$fileName")
                    if (file.exists()) {
                        runCatching {
                            val tf = android.graphics.Typeface.createFromFile(file)
                            if (tf != null) FontFamily(tf) else fallback
                        }.getOrDefault(fallback)
                    } else fallback
                }
                settings.fontName == "Literata" -> FontFamily(Font(R.font.literata_regular))
                settings.fontName == "PT Serif" -> FontFamily(Font(R.font.pt_serif_regular))
                settings.fontName == "Lora" -> FontFamily(Font(R.font.lora_regular))
                settings.fontName == "Inter" -> FontFamily(Font(R.font.inter_regular))
                settings.fontName == "Google Sans" -> FontFamily(Font(R.font.google_sans_regular))
                settings.fontName == "JetBrains Mono" -> FontFamily(Font(R.font.jetbrains_mono_regular))
                else -> fallback
            }
        }

        val chapters = book?.chapters ?: emptyList()
        val currentChapter = chapters.getOrNull(currentChapterIndex)
        val footnotes = book?.footnotes ?: emptyMap()
        val readerHazeState = remember { HazeState() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Stable Book Content Container (Never shifts or resizes on controls toggle)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(readerHazeState)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                if (chapters.isNotEmpty()) {
                    val isSinglePageChapters = remember(chapters) {
                        chapters.isNotEmpty() && chapters.all { it.blocks.size == 1 && it.blocks[0].type == BlockType.IMAGE }
                    }

                    if (settings.pagingMode && currentChapter != null) {
                        if (isSinglePageChapters) {
                            // Dedicated seamless Graphic / Comic / PDF Paging Mode (0 transition spread)
                            val pagerState = rememberPagerState(
                                initialPage = currentChapterIndex.coerceIn(0, (chapters.size - 1).coerceAtLeast(0)),
                                pageCount = { chapters.size }
                            )

                            LaunchedEffect(pagerState) {
                                snapshotFlow { pagerState.settledPage }
                                    .collect { page ->
                                        if (!isScreenActive) return@collect
                                        if (page in chapters.indices && page != currentChapterIndex) {
                                            viewModel.setChapter(page)
                                            val atEnd = page >= chapters.size - 1
                                            viewModel.updateScrollProgress(page, chapters.size, 0, 0, atEnd)
                                        }
                                        currentPagingPage = page
                                        totalPagingPages = chapters.size
                                    }
                            }

                            LaunchedEffect(requestPagingPage) {
                                val req = requestPagingPage
                                if (req != null) {
                                    val target = req.coerceIn(0, chapters.size - 1)
                                    if (target != pagerState.currentPage) {
                                        pagerState.scrollToPage(target)
                                    }
                                    requestPagingPage = null
                                }
                            }

                            val haptic = LocalHapticFeedback.current
                            var lastHapticOffset by remember { mutableFloatStateOf(pagerState.currentPage.toFloat()) }
                            LaunchedEffect(pagerState.isScrollInProgress, pagerState.currentPageOffsetFraction) {
                                if (pagerState.isScrollInProgress) {
                                    val currentOffset = pagerState.currentPage + pagerState.currentPageOffsetFraction
                                    val delta = kotlin.math.abs(currentOffset - lastHapticOffset)
                                    if (delta >= 0.12f) {
                                        if (settings.hapticFeedbackEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        lastHapticOffset = currentOffset
                                    }
                                } else {
                                    lastHapticOffset = pagerState.currentPage.toFloat()
                                }
                            }

                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 1,
                                modifier = Modifier.fillMaxSize()
                            ) { pageIdx ->
                                val ch = chapters.getOrNull(pageIdx)
                                if (ch != null && ch.blocks.isNotEmpty()) {
                                    RenderBlock(
                                        block = ch.blocks[0],
                                        settings = settings,
                                        resolvedFontFamily = resolvedFontFamily,
                                        searchQuery = effectiveSearchQuery,
                                        footnotes = footnotes,
                                        quotes = emptyList(),
                                        onFootnoteClick = { _, _ -> },
                                        onToggleControls = { showControls = !showControls },
                                        onSaveQuote = { quoteToSave = it },
                                        onPrevPage = if (pageIdx > 0) {
                                            { coroutineScope.launch { pagerState.animateScrollToPage(pageIdx - 1) } }
                                        } else null,
                                        onNextPage = if (pageIdx < chapters.size - 1) {
                                            { coroutineScope.launch { pagerState.animateScrollToPage(pageIdx + 1) } }
                                        } else null,
                                        isGraphicPage = true,
                                        isInScrollMode = false
                                    )
                                }
                            }
                        } else {
                            // --- Paging Mode (Листание страниц) ---
                            androidx.compose.runtime.key(book?.id, currentChapterIndex) {
                                ChapterPagingView(
                                    chapter = currentChapter,
                                    chapterIndex = currentChapterIndex,
                                    initialBlockIndex = savedOffset,
                                    initialTextOffset = savedTextOffset,
                                    overallProgress = book?.progressPercent,
                                    totalChapters = chapters.size,
                                    prevChapter = chapters.getOrNull(currentChapterIndex - 1),
                                    nextChapter = chapters.getOrNull(currentChapterIndex + 1),
                                    settings = settings,
                                    resolvedFontFamily = resolvedFontFamily,
                                    searchQuery = effectiveSearchQuery,
                                    footnotes = footnotes,
                                    quotes = currentChapterQuotes,
                                    userWpm = userWpm,
                                    selectionResetKey = selectionResetKey,
                                    onPageTurn = { words -> viewModel.onPageOrSectionTurn(words) },
                                    targetBlockIndex = targetScrollOffset,
                                    targetTextOffset = targetTextOffset,
                                    targetPage = requestPagingPage,
                                    onConsumeTargetBlock = { viewModel.consumeTargetScrollOffset() },
                                    onConsumeTargetPage = { requestPagingPage = null },
                                    onToggleControls = { showControls = !showControls },
                                    onPrevChapter = { viewModel.prevChapter(startAtEnd = true) },
                                    onNextChapter = { viewModel.nextChapter() },
                                    onFootnoteClick = { ref, content ->
                                        if (content.startsWith("nav:")) {
                                            val parts = content.removePrefix("nav:").split(":")
                                            val ch = parts.getOrNull(0)?.toIntOrNull() ?: 0
                                            val blk = parts.getOrNull(1)?.toIntOrNull() ?: 0
                                            viewModel.navigateToPositionWithReturn(ch, blk)
                                        } else {
                                            selectedFootnote = ref to content
                                        }
                                    },
                                    onBottomProgressModeChange = { viewModel.updateBottomProgressMode(it) },
                                    onSaveQuote = { quoteToSave = it },
                                    onPageChange = { page, total ->
                                        currentPagingPage = page
                                        totalPagingPages = total
                                    },
                                    onUpdateProgress = { blockIdx, totalBlocks, textOffset, pixelOffset, atEnd ->
                                        if (isScreenActive) {
                                            viewModel.updateScrollProgress(blockIdx, totalBlocks, textOffset, pixelOffset, atEnd)
                                        }
                                    },
                                    onBookFinished = {
                                        celebrationTriggerKey = System.currentTimeMillis()
                                        triggerThemeHaptic(context)
                                        if (nextBookInSeries != null) {
                                            showNextInSeriesDialog = true
                                        }
                                    },
                                    ttsState = ttsState,
                                    isTtsHighlightActive = isTtsHighlightActive,
                                    onSelectionTextChange = { text ->
                                        if (text.isNotEmpty()) selectedReaderText = text
                                    }
                                )
                            }
                        }
                    } else {
                        if (isSinglePageChapters) {
                            // Dedicated seamless Graphic / Comic / PDF Continuous Ribbon (Свиток)
                            androidx.compose.runtime.key(book?.id) {
                                val initialPageIndex = currentChapterIndex.coerceIn(0, (chapters.size - 1).coerceAtLeast(0))
                                val listState = rememberLazyListState(
                                    initialFirstVisibleItemIndex = initialPageIndex
                                )

                                LaunchedEffect(targetScrollOffset) {
                                    val target = targetScrollOffset
                                    if (target != null) {
                                        val bounded = target.coerceIn(0, chapters.size - 1)
                                        listState.scrollToItem(bounded)
                                        viewModel.consumeTargetScrollOffset()
                                    }
                                }

                                LaunchedEffect(listState) {
                                    snapshotFlow {
                                        Triple(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, listState.canScrollForward)
                                    }.collect { (_, _, canScrollForward) ->
                                        if (!isScreenActive) return@collect
                                        if (chapters.isEmpty()) return@collect

                                        val layout = listState.layoutInfo
                                        val visibleItems = layout.visibleItemsInfo
                                        if (visibleItems.isEmpty()) return@collect

                                        val atEnd = !canScrollForward
                                        val activeIndex = if (atEnd) {
                                            chapters.lastIndex
                                        } else {
                                            val vHeight = layout.viewportEndOffset - layout.viewportStartOffset
                                            val vCenter = layout.viewportStartOffset + vHeight / 2
                                            val centerItem = visibleItems.firstOrNull { item ->
                                                item.offset <= vCenter && (item.offset + item.size) >= vCenter
                                            }
                                            centerItem?.index ?: listState.firstVisibleItemIndex
                                        }.coerceIn(chapters.indices)

                                        if (activeIndex != currentChapterIndex || (atEnd && !viewModel.isAtBookEnd)) {
                                            viewModel.setChapter(activeIndex)
                                            viewModel.updateScrollProgress(activeIndex, chapters.size, 0, 0, atEnd)
                                        }
                                    }
                                }

                                val statusBarTopInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                                val cutoutTopInset = WindowInsets.displayCutout.asPaddingValues().calculateTopPadding()
                                val topPaddingDp = maxOf(statusBarTopInset, cutoutTopInset, 42.dp) + 6.dp

                                val density = LocalDensity.current
                                LaunchedEffect(isAutoScrolling, autoScrollSpeedMultiplier) {
                                    if (isAutoScrolling) {
                                        val baseSpeed = 48f * autoScrollSpeedMultiplier
                                        val speedPx = with(density) { baseSpeed.dp.toPx() }
                                        var lastTime = 0L
                                        while (isActive && isAutoScrolling) {
                                            withFrameNanos { now ->
                                                if (lastTime != 0L) {
                                                    val dt = (now - lastTime) / 1_000_000_000f
                                                    val deltaPx = speedPx * dt
                                                    listState.dispatchRawDelta(deltaPx)
                                                }
                                                lastTime = now
                                            }
                                        }
                                    }
                                }

                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .jellyOverscroll()
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            showControls = !showControls
                                        },
                                    contentPadding = PaddingValues(
                                        start = 0.dp,
                                        end = 0.dp,
                                        top = topPaddingDp,
                                        bottom = 80.dp
                                    )
                                ) {
                                    itemsIndexed(chapters, key = { _, ch -> ch.id }) { index, ch ->
                                        RenderBlock(
                                            block = ch.blocks[0],
                                            settings = settings,
                                            resolvedFontFamily = resolvedFontFamily,
                                            searchQuery = effectiveSearchQuery,
                                            footnotes = footnotes,
                                            quotes = emptyList(),
                                            onFootnoteClick = { _, _ -> },
                                            onToggleControls = { showControls = !showControls },
                                            onSaveQuote = { quoteToSave = it },
                                            isGraphicPage = true,
                                            isInScrollMode = true
                                        )
                                    }
                                }
                            }
                        } else {
                            // --- Continuous Mode (Непрерывная лента со свайпом глав) ---
                            val pagerState = rememberPagerState(
                                initialPage = currentChapterIndex.coerceIn(0, chapters.size - 1),
                                pageCount = { chapters.size }
                            )

                            LaunchedEffect(pagerState) {
                                snapshotFlow { pagerState.settledPage }
                                    .collect { page ->
                                        if (!isScreenActive) return@collect
                                        if (page in chapters.indices && page != currentChapterIndex) {
                                            viewModel.setChapter(page)
                                        }
                                    }
                            }

                            LaunchedEffect(currentChapterIndex) {
                                if (!isScreenActive) return@LaunchedEffect
                                if (pagerState.currentPage != currentChapterIndex && currentChapterIndex in chapters.indices) {
                                    if (kotlin.math.abs(pagerState.currentPage - currentChapterIndex) > 1) {
                                        pagerState.scrollToPage(currentChapterIndex)
                                    } else {
                                        pagerState.animateScrollToPage(currentChapterIndex)
                                    }
                                }
                            }

                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize()
                            ) { pageIndex ->
                                val chapter = chapters.getOrNull(pageIndex)
                                if (chapter != null) {
                                    ChapterContentView(
                                        chapter = chapter,
                                        isCurrentChapter = pageIndex == currentChapterIndex,
                                        initialScrollOffset = if (pageIndex == currentChapterIndex) savedOffset else 0,
                                        initialPixelOffset = if (pageIndex == currentChapterIndex) savedPixelOffset else 0,
                                        targetScrollOffset = if (pageIndex == currentChapterIndex) targetScrollOffset else null,
                                        onConsumeTargetScrollOffset = { viewModel.consumeTargetScrollOffset() },
                                        settings = settings,
                                        resolvedFontFamily = resolvedFontFamily,
                                        pageIndex = pageIndex,
                                        chaptersCount = chapters.size,
                                        searchQuery = effectiveSearchQuery,
                                        footnotes = footnotes,
                                        selectionResetKey = selectionResetKey,
                                        onToggleControls = { showControls = !showControls },
                                        onFootnoteClick = { ref, content ->
                                        if (content.startsWith("nav:")) {
                                            val parts = content.removePrefix("nav:").split(":")
                                            val ch = parts.getOrNull(0)?.toIntOrNull() ?: 0
                                            val blk = parts.getOrNull(1)?.toIntOrNull() ?: 0
                                            viewModel.navigateToPositionWithReturn(ch, blk)
                                        } else {
                                            selectedFootnote = ref to content
                                        }
                                    },
                                        onSaveQuote = { quoteToSave = it },
                                        onPrevChapter = {
                                            if (pageIndex > 0) {
                                                coroutineScope.launch { pagerState.animateScrollToPage(pageIndex - 1) }
                                            }
                                        },
                                        onNextChapter = {
                                            if (pageIndex < chapters.size - 1) {
                                                coroutineScope.launch { pagerState.animateScrollToPage(pageIndex + 1) }
                                            }
                                        },
                                        onBookFinished = {
                                            celebrationTriggerKey = System.currentTimeMillis()
                                            triggerThemeHaptic(context)
                                            if (nextBookInSeries != null) {
                                                showNextInSeriesDialog = true
                                            }
                                        },
                                        onUpdateProgress = { firstVisible, totalItems, textOffset, pixelOffset, atEnd ->
                                            if (isScreenActive && pageIndex == currentChapterIndex) {
                                                viewModel.updateScrollProgress(firstVisible, totalItems, textOffset, pixelOffset, atEnd)
                                            }
                                        },
                                        nextBookInSeries = nextBookInSeries,
                                        onOpenNextBook = { viewModel.openNextBookInSeries(it) },
                                        ttsState = ttsState,
                                        isTtsHighlightActive = isTtsHighlightActive,
                                        isAutoScrolling = isAutoScrolling && !settings.pagingMode,
                                        autoScrollSpeedMultiplier = autoScrollSpeedMultiplier,
                                        overallProgress = book?.progressPercent,
                                        userWpm = userWpm,
                                        onSelectionTextChange = { text ->
                                            if (text.isNotEmpty()) selectedReaderText = text
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (openError != null) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(horizontal = 32.dp)
                            ) {
                                Text(
                                    text = openError ?: "",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                                Button(onClick = onNavigateBack) {
                                    Text(strings.back)
                                }
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                                LoadingIndicator(
                                    modifier = Modifier.size(44.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = strings.loadingBook,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                }
            }

        ReaderTopBar(
            visible = showControls,
            book = book,
            currentChapter = currentChapter,
            searchQuery = searchQuery,
            searchResults = searchResults,
            currentSearchIndex = currentSearchIndex,
            isCurrentChapterBookmarked = isCurrentChapterBookmarked,
            ttsState = ttsState,
            isGlass = isGlass,
            isThemeDark = isThemeDark,
            isSepiaTheme = isSepiaTheme,
            viewModel = viewModel,
            onNavigateBack = onNavigateBack,
            onOpenBookInfo = { showBookInfoDialog = true },
            onOpenTtsSheet = { showTtsSheet = true },
            onOpenBookmarks = { showBookmarksQuotesSheet = true },
            onOpenSettings = { showSettingsSheet = true },
            hazeState = readerHazeState,
            isSearchActive = isSearchActive,
            onSearchActiveChange = { isSearchActive = it },
            onOpenReaderMenu = { showReaderMenu = true }
        )


        ReaderBottomBar(
            visible = showControls,
            chapters = chapters,
            currentChapter = currentChapter,
            currentChapterIndex = currentChapterIndex,
            currentPagingPage = currentPagingPage,
            totalPagingPages = totalPagingPages,
            bookProgressPercent = book?.progressPercent ?: 0,
            onRequestPage = { requestPagingPage = it },
            onOpenChapters = { showChaptersSheet = true },
            settings = settings,
            isGlass = isGlass,
            isThemeDark = isThemeDark,
            isSepiaTheme = isSepiaTheme,
            viewModel = viewModel,
            hazeState = readerHazeState
        )

        // In-window overflow menu with real Haze blur sampling readerHazeState
        AnimatedVisibility(
            visible = showReaderMenu,
            enter = fadeIn(tween(220, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(180, easing = FastOutSlowInEasing))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showReaderMenu = false }
            ) {
                BackHandler { showReaderMenu = false }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    AnimatedVisibility(
                        visible = showReaderMenu,
                        enter = fadeIn(tween(240, easing = FastOutSlowInEasing)) + scaleIn(
                            initialScale = 0.80f,
                            transformOrigin = TransformOrigin(0.95f, 0f),
                            animationSpec = tween(240, easing = FastOutSlowInEasing)
                        ),
                        exit = fadeOut(tween(180, easing = FastOutSlowInEasing)) + scaleOut(
                            targetScale = 0.82f,
                            transformOrigin = TransformOrigin(0.95f, 0f),
                            animationSpec = tween(180, easing = FastOutSlowInEasing)
                        ),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 58.dp, end = 2.dp)
                            .width(250.dp)
                    ) {
                        LiquidGlassMenuContainer(
                            isGlass = isGlass,
                            isDark = isThemeDark,
                            isSepia = isSepiaTheme,
                            hazeState = readerHazeState
                        ) {
                            LiquidGlassMenuItem(
                                text = strings.ambientSoundsTitle,
                                leadingIcon = {
                                    Icon(
                                        if (currentAmbientSound != AmbientSoundType.OFF) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                trailingText = if (currentAmbientSound != AmbientSoundType.OFF) currentAmbientSound.getTitle(strings) else null,
                                onClick = {
                                    showReaderMenu = false
                                    showAmbientSoundSheet = true
                                }
                            )
                            LiquidGlassMenuItem(
                                text = strings.ttsListenAction,
                                leadingIcon = {
                                    Icon(Icons.Rounded.Headphones, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                onClick = {
                                    showReaderMenu = false
                                    if (!ttsState.isServiceRunning) {
                                        viewModel.startTts(context)
                                    }
                                    showTtsSheet = true
                                }
                            )
                            LiquidGlassMenuItem(
                                text = strings.searchInBook,
                                leadingIcon = {
                                    Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                onClick = {
                                    showReaderMenu = false
                                    isSearchActive = true
                                }
                            )
                            LiquidGlassMenuItem(
                                text = strings.bookmarksAndQuotes,
                                leadingIcon = {
                                    Icon(Icons.Rounded.CollectionsBookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                onClick = {
                                    showReaderMenu = false
                                    showBookmarksQuotesSheet = true
                                }
                            )
                            LiquidGlassMenuItem(
                                text = "Персонажи книги",
                                leadingIcon = {
                                    Icon(androidx.compose.material.icons.Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                onClick = {
                                    showReaderMenu = false
                                    showCharactersSheet = true
                                }
                            )
                            LiquidGlassMenuItem(
                                text = strings.fontAndTheme,
                                leadingIcon = {
                                    Icon(Icons.Rounded.FormatSize, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                onClick = {
                                    showReaderMenu = false
                                    showSettingsSheet = true
                                }
                            )
                            if (!settings.pagingMode) {
                                LiquidGlassMenuItem(
                                    text = if (isAutoScrolling) strings.autoScrollStop else strings.autoScrollTitle,
                                    leadingIcon = {
                                        Icon(
                                            if (isAutoScrolling) Icons.Rounded.PauseCircle else Icons.Rounded.SlowMotionVideo,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    onClick = {
                                        showReaderMenu = false
                                        isAutoScrolling = !isAutoScrolling
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }


            if (celebrationTriggerKey != 0L) {
                val holidaySeason = com.aura.reader.data.model.LocalHolidaySeason.current
                val burstColors = if (holidaySeason != com.aura.reader.data.model.HolidaySeason.NONE) {
                    holidaySeason.burstColors
                } else {
                    listOf(
                        Color(0xFFFFD700),
                        Color(0xFFFF69B4),
                        Color(0xFF00E5FF),
                        Color(0xFF76FF03),
                        Color(0xFFFF9100),
                        Color(0xFFE040FB)
                    )
                }
                val burstSymbols = if (holidaySeason != com.aura.reader.data.model.HolidaySeason.NONE) {
                    holidaySeason.burstSymbols
                } else {
                    listOf("✨", "⭐", "🎉", "✦", "★")
                }
                PixelFullScreenBurst(
                    triggerKey = celebrationTriggerKey,
                    origin = Offset(
                        x = context.resources.displayMetrics.widthPixels / 2f,
                        y = context.resources.displayMetrics.heightPixels / 2.8f
                    ),
                    colors = burstColors,
                    symbols = burstSymbols,
                    durationMillis = 2800
                )
            }

            // Floating Return to Reading Position pill when user navigated to quote/bookmark/footnote
            androidx.compose.animation.AnimatedVisibility(
                visible = navReturnPoint != null,
                enter = androidx.compose.animation.slideInVertically(initialOffsetY = { it }) + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { it }) + androidx.compose.animation.fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp)
                    .padding(
                        bottom = (if (showControls) 185.dp else 48.dp) +
                                (if (ttsState.isServiceRunning && !showTtsSheet) 60.dp else 0.dp) +
                                WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    )
            ) {
                navReturnPoint?.let { returnPoint ->
                    val returnTitle = returnPoint.chapterTitle.ifBlank { "Глава ${returnPoint.chapterIndex + 1}" }
                    Surface(
                        onClick = { viewModel.returnToPreviousPosition() },
                        shape = RoundedCornerShape(20.dp),
                        color = if (isGlass) {
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        tonalElevation = 6.dp,
                        shadowElevation = 8.dp,
                        border = BorderStroke(
                            1.dp,
                            if (isGlass) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.padding(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            val returnLabel = if (navReturnStack.size > 1) {
                                "Вернуться (${navReturnStack.size}): $returnTitle"
                            } else {
                                "Вернуться: $returnTitle"
                            }
                            Text(
                                text = returnLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (isGlass) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.widthIn(max = 220.dp)
                            )
                            IconButton(
                                onClick = { viewModel.clearNavReturnPoint() },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = strings.close,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Floating TTS Player Bar when active
                androidx.compose.animation.AnimatedVisibility(
                    visible = ttsState.isServiceRunning && !showTtsSheet,
                    enter = androidx.compose.animation.slideInVertically(initialOffsetY = { it }) + androidx.compose.animation.fadeIn(),
                    exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { it }) + androidx.compose.animation.fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp)
                        .padding(bottom = if (showControls) 175.dp else (44.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()))
                ) {
                    TtsControlBar(
                        ttsState = ttsState,
                        strings = strings,
                        onPlayPause = { com.aura.reader.service.BookTtsService.playPause(context) },
                        onPrev = { com.aura.reader.service.BookTtsService.prev(context) },
                        onNext = { com.aura.reader.service.BookTtsService.next(context) },
                        onStop = { com.aura.reader.service.BookTtsService.stop(context) },
                        onSpeedChange = { spd -> com.aura.reader.service.BookTtsService.setSpeed(context, spd) },
                        onClick = { showTtsSheet = true },
                        isGlass = isGlass,
                        isDark = isThemeDark
                    )
                }

            // Floating Auto-Scroll Control Bar when active
            androidx.compose.animation.AnimatedVisibility(
                visible = isAutoScrolling && !settings.pagingMode,
                enter = androidx.compose.animation.slideInVertically(initialOffsetY = { it }) + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { it }) + androidx.compose.animation.fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = if (showControls) 185.dp else (44.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()))
            ) {
                val autoScrollContent: @Composable () -> Unit = {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SlowMotionVideo,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = strings.autoScrollTitle,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(
                            onClick = {
                                autoScrollSpeedMultiplier = (autoScrollSpeedMultiplier - 0.25f).coerceAtLeast(0.25f)
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "-",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = String.format(java.util.Locale.US, "%.1fx", autoScrollSpeedMultiplier),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(
                            onClick = {
                                autoScrollSpeedMultiplier = (autoScrollSpeedMultiplier + 0.25f).coerceAtMost(5.0f)
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "+",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = { isAutoScrolling = false },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = strings.close,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                if (isGlass && !isEInk) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        isDark = isThemeDark,
                        hazeState = readerHazeState,
                        modifier = Modifier.padding(vertical = 4.dp),
                        content = autoScrollContent
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = if (isEInk) Color.White else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            width = if (isEInk) 1.dp else 0.8.dp,
                            color = if (isEInk) Color.Black else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        ),
                        shadowElevation = if (isEInk) 0.dp else 6.dp,
                        modifier = Modifier.padding(vertical = 4.dp),
                        content = autoScrollContent
                    )
                }
            }

            // Bottom Sheets
            if (showTtsSheet) {
                TtsBottomSheet(
                    ttsState = ttsState,
                    coverBase64 = book?.coverBase64,
                    onDismiss = { showTtsSheet = false },
                    onPlayPause = { com.aura.reader.service.BookTtsService.playPause(context) },
                    onPrev = { com.aura.reader.service.BookTtsService.prev(context) },
                    onNext = { com.aura.reader.service.BookTtsService.next(context) },
                    onStop = {
                        com.aura.reader.service.BookTtsService.stop(context)
                        showTtsSheet = false
                    },
                    onSpeedChange = { spd -> com.aura.reader.service.BookTtsService.setSpeed(context, spd) },
                    onPitchChange = { pitch -> com.aura.reader.service.BookTtsService.setPitch(context, pitch) },
                    onVoiceChange = { voice -> com.aura.reader.service.BookTtsService.setVoice(context, voice) },
                    onPreviewVoice = { voice -> com.aura.reader.service.BookTtsService.previewVoice(context, voice) },
                    onSeekParagraph = { idx -> com.aura.reader.service.BookTtsService.seekParagraph(context, idx) },
                    onHighlightDelayChange = { delay -> com.aura.reader.service.BookTtsService.setHighlightDelay(context, delay) },
                    onToggleWordHighlight = { enabled -> com.aura.reader.service.BookTtsService.setWordHighlightEnabled(context, enabled) },
                    isGlass = isGlass
                )
            }

            if (showSettingsSheet) {
                ReaderSettingsBottomSheet(
                    settings = settings,
                    materialYouEnabled = materialYouEnabled,
                    onMaterialYouChange = { viewModel.setMaterialYouEnabled(it) },
                    onDismiss = { showSettingsSheet = false },
                    onFontSizeChange = { viewModel.setFontSize(it) },
                    onLineHeightChange = { viewModel.setLineHeight(it) },
                    onThemeModeChange = { viewModel.setThemeMode(it) },
                    onFontFamilyChange = { viewModel.setFontFamily(it) },
                    onLightImageBackgroundChange = { viewModel.setLightImageBackground(it) },
                    onPagingModeChange = { viewModel.setPagingMode(it) },
                    onAutoHyphenationChange = { viewModel.setAutoHyphenation(it) },
                    onTwoColumnModeChange = { viewModel.setTwoColumnMode(it) },
                    onPageAnimationChange = { viewModel.setPageAnimation(it) },
                    onHapticFeedbackChange = { viewModel.setHapticFeedbackEnabled(it) },
                    onFontNameChange = { viewModel.setFontName(it) },
                    onResetReadingSpeed = { viewModel.resetReadingSpeed() },
                    onMangaModeRtlChange = { viewModel.setMangaModeRtl(it) },
                    onParagraphSpacingChange = { viewModel.setParagraphSpacing(it) },
                    onHorizontalMarginChange = { viewModel.setHorizontalMargin(it) },
                    onTextAlignChange = { viewModel.setTextAlign(it) },
                    onImportCustomFont = { uri ->
                        viewModel.importCustomReaderFont(uri) { res ->
                            val msg = if (res.isSuccess) "Шрифт добавлен" else "Не удалось загрузить шрифт (.ttf/.otf)"
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }

            if (showAmbientSoundSheet) {
                AmbientSoundBottomSheet(
                    onDismiss = { showAmbientSoundSheet = false },
                    isGlass = isGlass,
                    isDark = isThemeDark,
                    isSepia = isSepiaTheme
                )
            }

            if (showChaptersSheet) {
                val isGraphicChapters = remember(chapters) {
                    chapters.isNotEmpty() && chapters.all { it.blocks.size == 1 && it.blocks[0].type == BlockType.IMAGE }
                }
                ChaptersBottomSheet(
                    chapters = chapters,
                    currentChapterIndex = currentChapterIndex,
                    onChapterSelected = { selected ->
                        viewModel.setChapter(selected)
                        if (isGraphicChapters) {
                            requestPagingPage = selected
                            viewModel.requestScrollToBlock(selected)
                        } else {
                            requestPagingPage = if (settings.pagingMode) 0 else null
                            viewModel.requestScrollToBlock(0)
                        }
                    },
                    onDismiss = { showChaptersSheet = false }
                )
            }

            val currentBook = book
            if (showBookmarksQuotesSheet && currentBook != null) {
                BookmarksAndQuotesBottomSheet(
                    bookmarks = bookmarks,
                    quotes = quotes,
                    currentBookId = currentBook.id,
                    onDismiss = { showBookmarksQuotesSheet = false },
                    onBookmarkClick = { chIdx, offset ->
                        viewModel.navigateToBookmark(chIdx, offset)
                    },
                    onQuoteClick = { quote ->
                        viewModel.navigateToQuote(quote)
                    },
                    onDeleteBookmark = { viewModel.removeBookmark(it) },
                    onAddQuote = { viewModel.addQuote(it, 0xFFFFF59DL) },
                    onDeleteQuote = { viewModel.removeQuote(it) },
                    savedWords = savedWords,
                    onDeleteSavedWord = { viewModel.removeSavedWord(it) },
                    onWordClick = { word -> viewModel.navigateToSavedWord(word) },
                    bookAuthor = currentBook.author,
                    bookCoverBase64 = currentBook.coverBase64
                )
            }

            if (showCharactersSheet && currentBook != null) {
                CharactersBottomSheet(
                    characters = bookCharacters,
                    bookTitle = currentBook.title,
                    bookAuthor = currentBook.author,
                    bookSeries = currentBook.series,
                    chapters = chapters,
                    isDark = isThemeDark,
                    onSaveCharacter = { name, role, notes, existingId ->
                        viewModel.saveBookCharacter(name, role, notes, existingId)
                    },
                    onDeleteCharacter = { id ->
                        viewModel.removeBookCharacter(id)
                    },
                    onSearchInBook = { name ->
                        showControls = true
                        isSearchActive = true
                        viewModel.performSearch(name)
                    },
                    onDismiss = { showCharactersSheet = false }
                )
            }

            if (showBookInfoDialog && currentBook != null) {
                BookInfoDialog(
                    book = currentBook,
                    currentChapter = currentChapter,
                    currentChapterIndex = currentChapterIndex,
                    totalChapters = chapters.size,
                    currentPage = currentPagingPage,
                    totalPages = totalPagingPages,
                    progressPercent = currentBook.progressPercent,
                    onDismiss = { showBookInfoDialog = false }
                )
            }

            val nextBook = nextBookInSeries
            if (showNextInSeriesDialog && nextBook != null) {
                AlertDialog(
                    onDismissRequest = { showNextInSeriesDialog = false },
                    title = {
                        Text(
                            text = if (!currentBook?.series.isNullOrBlank()) "${strings.seriesLabel}: ${currentBook.series}" else strings.nextInSeriesAction,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Text(
                            text = strings.nextInSeriesPrompt(nextBook.title),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showNextInSeriesDialog = false
                                viewModel.openNextBookInSeries(nextBook)
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(strings.nextInSeriesAction)
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { showNextInSeriesDialog = false }
                        ) {
                            Text(strings.close)
                        }
                    },
                    shape = RoundedCornerShape(20.dp)
                )
            }

            selectedFootnote?.let { (ref, content) ->
                FootnoteDialog(
                    refLabel = ref,
                    content = content,
                    onDismiss = { selectedFootnote = null }
                )
            }

            // Selection toolbar popup (no full-screen scrim so selection handles can be freely dragged)
            val currentSelectionRect = selectionRect
            if (selectedQuoteCopyAction != null && currentSelectionRect != null) {
                ReaderSelectionToolbar(
                    anchorRect = currentSelectionRect,
                    onDismissRequest = {
                        selectionResetKey++
                        customTextToolbar.hide()
                    },
                    onCopy = {
                        selectedQuoteCopyAction?.invoke()
                        selectionResetKey++
                        customTextToolbar.hide()
                    },
                    onQuote = {
                        val selection = currentSelectionText()
                        if (!selection.isNullOrBlank()) {
                            quoteToSave = selection.trim()
                        }
                        selectionResetKey++
                        customTextToolbar.hide()
                    },
                    onDictionary = {
                        val clip = currentSelectionText()
                        selectionResetKey++
                        customTextToolbar.hide()
                        if (!clip.isNullOrBlank()) {
                            val word = clip.take(60)
                            dictionaryWord = word
                            dictionaryWordContext = extractSentenceContext(currentChapter, word)
                            dictionaryLoading = true
                            dictionaryDefinition = null
                            dictionaryError = null
                            coroutineScope.launch {
                                 DictionaryService.lookupDefinition(word)
                                    .onSuccess { def ->
                                        dictionaryDefinition = def
                                        dictionaryLoading = false
                                    }
                                    .onFailure { err ->
                                        dictionaryError = err.message ?: strings.dictionaryNotFound
                                        dictionaryLoading = false
                                    }
                            }
                        }
                    },
                    onTranslate = {
                        val clip = currentSelectionText()
                        selectionResetKey++
                        customTextToolbar.hide()
                        if (!clip.isNullOrBlank()) {
                            translationTextContext = if (clip.length > 30) clip else extractSentenceContext(currentChapter, clip)
                            runTranslation(clip, translationSourceLang, translationTargetLang)
                        }
                    },
                    onReadFromHere = {
                        val clip = currentSelectionText()
                        selectionResetKey++
                        customTextToolbar.hide()
                        if (!clip.isNullOrBlank()) {
                            viewModel.startTts(context, selectedText = clip)
                        } else {
                            viewModel.startTts(context)
                        }
                        showTtsSheet = true
                    }
                )
            }

            quoteToSave?.let { quoteText ->
                SaveQuoteBottomSheet(
                    initialText = quoteText,
                    bookTitle = book?.title ?: "",
                    chapterTitle = currentChapter?.title ?: "",
                    onDismiss = { quoteToSave = null },
                    onSaveQuote = { text, color ->
                        viewModel.addQuote(text, color)
                        quoteToSave = null
                    }
                )
            }

            dictionaryWord?.let { word ->
                DictionaryDialog(
                    word = word,
                    isLoading = dictionaryLoading,
                    definition = dictionaryDefinition,
                    errorMessage = dictionaryError,
                    onDismiss = { dictionaryWord = null },
                    onSaveWord = { w, def ->
                        viewModel.saveWord(w, def, dictionaryWordContext)
                    }
                )
            }

            translationText?.let { text ->
                TranslationDialog(
                    originalText = text,
                    isLoading = translationLoading,
                    translatedText = translationResult,
                    errorMessage = translationError,
                    sourceLanguage = translationSourceLang,
                    targetLanguage = translationTargetLang,
                    onSourceLanguageChange = { code ->
                        translationSourceLang = code
                        runTranslation(text, code, translationTargetLang)
                    },
                    onTargetLanguageChange = { code ->
                        translationTargetLang = code
                        runTranslation(text, translationSourceLang, code)
                    },
                    onDismiss = { translationText = null },
                    onSaveWord = { w, def ->
                        viewModel.saveWord(w, def, translationTextContext)
                    }
                )
            }

            if (!tapZonesHintShown && book != null) {
                ReaderTapZonesHintOverlay(
                    onDismiss = { viewModel.dismissTapZonesHint() }
                )
            }
        }
      }
    }
}

@Composable
private fun ReaderTapZonesHintOverlay(
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(200f)
            .background(Color.Black.copy(alpha = 0.82f))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(72.dp))
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.15f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
            ) {
                Text(
                    text = strings.tapZonesHintTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5f.sp
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }

            // 3 Zones
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Left Zone: Prev Page
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1.2f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.size(54.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronLeft,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = strings.tapZonesHintPrev,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            ),
                            color = Color.White,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }

                // Center Zone: Menu & Settings
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.12f),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(1.8f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                            modifier = Modifier.size(58.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = strings.tapZonesHintMenu,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            ),
                            color = Color.White,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }

                // Right Zone: Next Page
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1.2f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.size(54.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = strings.tapZonesHintNext,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            ),
                            color = Color.White,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }

            // Bottom "Got It" Button
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 32.dp, vertical = 14.dp),
                modifier = Modifier.padding(bottom = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.tapZonesGotIt,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}
