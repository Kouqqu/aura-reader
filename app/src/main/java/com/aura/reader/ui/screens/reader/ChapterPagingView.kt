package com.aura.reader.ui.screens.reader

import androidx.compose.runtime.mutableStateOf

import androidx.compose.foundation.BorderStroke
import com.aura.reader.data.model.Quote
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.rememberSelectionState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.aura.reader.ui.components.rememberPageTurnHaptics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.runtime.snapshotFlow
import com.aura.reader.ui.theme.LocalAppStrings
import com.aura.reader.ui.theme.LocalEInkMode
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SkipNext
import kotlin.math.roundToInt
import com.aura.reader.data.model.PageTurnAnimation
import com.aura.reader.data.model.TwoColumnMode
import kotlin.math.absoluteValue
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.reader.data.model.BlockType
import com.aura.reader.data.model.Chapter
import com.aura.reader.data.model.FormattedBlock
import com.aura.reader.data.model.ReaderSettings
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

// ------------------------------------------------------------------------------------------------
// PAGING MODE VIEW
// ------------------------------------------------------------------------------------------------

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ChapterPagingView(
    chapter: Chapter,
    chapterIndex: Int,
    initialBlockIndex: Int = 0,
    initialTextOffset: Int = 0,
    overallProgress: Int? = null,
    totalChapters: Int,
    prevChapter: Chapter? = null,
    nextChapter: Chapter? = null,
    settings: ReaderSettings,
    resolvedFontFamily: FontFamily,
    searchQuery: String,
    footnotes: Map<String, String>,
    quotes: List<Quote> = emptyList(),
    userWpm: Float = 200f,
    selectionResetKey: Int = 0,
    onPageTurn: (Int) -> Unit = {},
    targetBlockIndex: Int?,
    targetTextOffset: Int = 0,
    targetPage: Int?,
    onConsumeTargetBlock: () -> Unit,
    onConsumeTargetPage: () -> Unit,
    onToggleControls: () -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onFootnoteClick: (ref: String, content: String) -> Unit,
    onSaveQuote: (String) -> Unit,
    onPageChange: (Int, Int) -> Unit,
    onUpdateProgress: (Int, Int, Int, Int, Boolean) -> Unit,
    onBookFinished: () -> Unit = {},
    ttsState: com.aura.reader.service.TtsState = com.aura.reader.service.TtsState(),
    isTtsHighlightActive: Boolean = false,
    onSelectionTextChange: (String) -> Unit = {},
    onBottomProgressModeChange: (Int) -> Unit = {}
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenWidthDp = maxWidth.value
        val maxRootWidthPx = constraints.maxWidth
        val maxRootHeightPx = constraints.maxHeight

        val statusBarTopInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val cutoutTopInset = WindowInsets.displayCutout.asPaddingValues().calculateTopPadding()
        val topPaddingDp = maxOf(statusBarTopInset, cutoutTopInset, 42.dp) + 6.dp
        val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        val pillClearanceDp = 42.dp
        val bottomPaddingDp = bottomNavInset + pillClearanceDp

        val isTwoColumn = when (settings.twoColumnMode) {
            TwoColumnMode.ALWAYS -> true
            TwoColumnMode.OFF -> false
            TwoColumnMode.AUTO -> screenWidthDp >= 600f
        }

        val blocks = remember(chapter) {
            if (chapter.blocks.isNotEmpty()) {
                chapter.blocks
            } else {
                chapter.content.split("\n\n")
                    .filter { it.isNotBlank() }
                    .map { FormattedBlock(BlockType.PARAGRAPH, it.trim()) }
            }
        }

        val textMeasurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val baseTextStyle = LocalTextStyle.current

        val (columnWidthPx, contentHeightPx) = remember(
            maxRootWidthPx,
            maxRootHeightPx,
            topPaddingDp,
            bottomPaddingDp,
            isTwoColumn,
            settings.horizontalMarginDp,
            density
        ) {
            with(density) {
                val topPx = topPaddingDp.roundToPx()
                val bottomPx = bottomPaddingDp.roundToPx()
                val usableHeightPx = (maxRootHeightPx - topPx - bottomPx).coerceAtLeast(100)
                val horizontalPadPx = settings.horizontalMarginDp.dp.roundToPx()
                val colWidthPx = if (isTwoColumn) {
                    val gapPx = 24.dp.roundToPx()
                    val dividerPx = 1.dp.roundToPx()
                    ((maxRootWidthPx - horizontalPadPx * 2 - gapPx * 2 - dividerPx) / 2).coerceAtLeast(100)
                } else {
                    (maxRootWidthPx - horizontalPadPx * 2).coerceAtLeast(100)
                }
                colWidthPx to usableHeightPx
            }
        }

        val pages = remember(
            blocks,
            settings.fontSizeSp,
            settings.lineHeightMultiplier,
            settings.fontFamily,
            settings.fontName,
            settings.autoHyphenation,
            settings.twoColumnMode,
            settings.paragraphSpacingDp,
            settings.horizontalMarginDp,
            settings.textAlign,
            resolvedFontFamily,
            baseTextStyle,
            contentHeightPx,
            columnWidthPx,
            footnotes
        ) {
            paginateBlocks(
                blocks = blocks,
                settings = settings,
                resolvedFontFamily = resolvedFontFamily,
                textMeasurer = textMeasurer,
                density = density,
                contentHeightPx = contentHeightPx,
                columnWidthPx = columnWidthPx,
                baseTextStyle = baseTextStyle,
                footnotes = footnotes
            )
        }

        val strings = LocalAppStrings.current

        val hasPrev = chapterIndex > 0 && prevChapter != null
        val hasNext = chapterIndex < totalChapters - 1 && nextChapter != null

        val contentSpreadsCount = remember(pages.size, isTwoColumn) {
            if (isTwoColumn) ((pages.size + 1) / 2).coerceAtLeast(1) else pages.size.coerceAtLeast(1)
        }

        val prevPageOffset = if (hasPrev) 1 else 0
        val nextPageOffset = if (hasNext) 1 else 0
        val totalPagerSpreads = prevPageOffset + contentSpreadsCount + nextPageOffset

        val reflowAnchor = remember(pages) { initialBlockIndex to initialTextOffset }
        val calculatedInitialPage = remember(pages, isTwoColumn) {
            val page = com.aura.reader.data.model.ReadingPosition.pageForAnchor(pages, reflowAnchor.first, reflowAnchor.second)
            if (isTwoColumn) page / 2 else page
        }

        val initialPagerSpread = prevPageOffset + calculatedInitialPage
        val clampedInitialSpread = initialPagerSpread.coerceIn(prevPageOffset, (totalPagerSpreads - 1).coerceAtLeast(prevPageOffset))
        val pagerState = rememberPagerState(
            initialPage = clampedInitialSpread,
            pageCount = { totalPagerSpreads.coerceAtLeast(1) }
        )
        val coroutineScope = rememberCoroutineScope()
        val isEInk = LocalEInkMode.current
        val useRealisticCurl = !isEInk && settings.pageAnimation == PageTurnAnimation.REALISTIC_CURL
        val realisticCurlController = rememberRealisticCurlController()
        var curlCurrentSpread by remember { mutableIntStateOf(clampedInitialSpread) }
        val effectiveCurrentSpread = if (useRealisticCurl) curlCurrentSpread else pagerState.currentPage

        LaunchedEffect(useRealisticCurl) {
            if (useRealisticCurl) {
                curlCurrentSpread = pagerState.currentPage.coerceIn(0, (totalPagerSpreads - 1).coerceAtLeast(0))
            } else {
                val safeTarget = curlCurrentSpread.coerceIn(0, (totalPagerSpreads - 1).coerceAtLeast(0))
                if (pagerState.currentPage != safeTarget) {
                    pagerState.scrollToPage(safeTarget)
                }
            }
        }

        LaunchedEffect(ttsState.currentOriginalBlockIndex, isTtsHighlightActive) {
            if (isTtsHighlightActive && ttsState.currentOriginalBlockIndex >= 0) {
                val targetBlock = ttsState.currentOriginalBlockIndex
                val targetPageIdx = pages.indexOfFirst { pageList ->
                    pageList.any { it.first == targetBlock }
                }
                if (targetPageIdx != -1) {
                    val targetSpread = if (isTwoColumn) targetPageIdx / 2 else targetPageIdx
                    val targetPagerSpread = targetSpread + prevPageOffset
                    if (effectiveCurrentSpread != targetPagerSpread && targetPagerSpread in 0 until totalPagerSpreads) {
                        if (useRealisticCurl) {
                            if (targetPagerSpread == curlCurrentSpread + 1) {
                                realisticCurlController.animateForward()
                            } else {
                                curlCurrentSpread = targetPagerSpread
                            }
                        } else {
                            pagerState.animateScrollToPage(targetPagerSpread)
                        }
                    }
                }
            }
        }
        val pageHaptics = rememberPageTurnHaptics()
        var lastHapticSpread by remember { mutableIntStateOf(-1) }
        var lastHapticOffset by remember { mutableFloatStateOf(pagerState.currentPage.toFloat()) }
        var hadDragRustle by remember { mutableStateOf(false) }
        var hasNotifiedBookEnd by remember { mutableStateOf(false) }

        // Smoothly rising paper-rustle haptics while dragging a page in HorizontalPager modes
        LaunchedEffect(pagerState.isScrollInProgress, pagerState.currentPageOffsetFraction, isEInk, useRealisticCurl) {
            if (!useRealisticCurl && !isEInk && settings.hapticFeedbackEnabled && pagerState.isScrollInProgress) {
                val currentOffset = pagerState.currentPage + pagerState.currentPageOffsetFraction
                val delta = kotlin.math.abs(currentOffset - lastHapticOffset)
                if (delta >= 0.11f) {
                    val progress = kotlin.math.abs(pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                    pageHaptics.performPaperRustle(progress)
                    hadDragRustle = true
                    lastHapticOffset = currentOffset
                }
            } else {
                lastHapticOffset = pagerState.currentPage.toFloat()
            }
        }

        LaunchedEffect(pagerState, totalPagerSpreads, hasPrev, hasNext, useRealisticCurl) {
            if (useRealisticCurl) return@LaunchedEffect
            snapshotFlow { pagerState.settledPage }.collect { settled ->
                if (hasPrev && settled == 0) {
                    if (!isEInk && settings.hapticFeedbackEnabled) {
                        pageHaptics.performChapterTurn()
                    }
                    hadDragRustle = false
                    onPrevChapter()
                } else if (hasNext && settled == totalPagerSpreads - 1) {
                    if (!isEInk && settings.hapticFeedbackEnabled) {
                        pageHaptics.performChapterTurn()
                    }
                    hadDragRustle = false
                    onNextChapter()
                }
            }
        }

        LaunchedEffect(effectiveCurrentSpread, prevPageOffset, contentSpreadsCount, isTwoColumn, pages) {
            val currentSpread = effectiveCurrentSpread - prevPageOffset
            if (currentSpread in 0 until contentSpreadsCount) {
                val userFlipped = lastHapticSpread != -1
                val atBookEnd = currentSpread >= contentSpreadsCount - 1 && chapterIndex >= totalChapters - 1
                val isNewBookEnd = userFlipped && atBookEnd && !hasNotifiedBookEnd
                if (currentSpread != lastHapticSpread) {
                    if (userFlipped && !isEInk && settings.hapticFeedbackEnabled && !isNewBookEnd) {
                        pageHaptics.performPaperFlip(fromTap = !hadDragRustle)
                    }
                    hadDragRustle = false
                    lastHapticSpread = currentSpread
                }

                val activePageIdx = if (isTwoColumn) (currentSpread * 2).coerceIn(0, (pages.size - 1).coerceAtLeast(0)) else currentSpread
                onPageChange(activePageIdx, pages.size.coerceAtLeast(1))

                val currentBlock = pages.getOrNull(activePageIdx)?.firstOrNull()?.first ?: 0
                val textOffset = pages.getOrNull(activePageIdx)?.firstOrNull()?.second?.sourceTextOffset ?: 0
                onUpdateProgress(currentBlock, blocks.size.coerceAtLeast(1), textOffset, 0, atBookEnd)
                if (isNewBookEnd) {
                    hasNotifiedBookEnd = true
                    if (!isEInk && settings.hapticFeedbackEnabled) {
                        pageHaptics.performBookEnd()
                    }
                    onBookFinished()
                }
            }
        }

        LaunchedEffect(pages, isTwoColumn) {
            val targetPagerSpread = prevPageOffset + calculatedInitialPage
            if (targetPagerSpread in prevPageOffset until (prevPageOffset + contentSpreadsCount)) {
                if (useRealisticCurl) {
                    curlCurrentSpread = targetPagerSpread
                } else if (targetPagerSpread != pagerState.currentPage) {
                    pagerState.scrollToPage(targetPagerSpread)
                }
            }
        }

        // React to requested page from page slider
        LaunchedEffect(targetPage) {
            if (targetPage != null) {
                val targetSpread = if (isTwoColumn) targetPage / 2 else targetPage
                val targetPagerSpread = prevPageOffset + targetSpread
                if (targetPagerSpread in prevPageOffset until (prevPageOffset + contentSpreadsCount) && targetPagerSpread != effectiveCurrentSpread) {
                    lastHapticSpread = targetSpread
                    lastHapticOffset = targetPagerSpread.toFloat()
                    if (useRealisticCurl) {
                        curlCurrentSpread = targetPagerSpread
                    } else {
                        pagerState.scrollToPage(targetPagerSpread)
                    }
                }
                onConsumeTargetPage()
            }
        }

        // Jump to search match / return anchor page if target is given
        LaunchedEffect(targetBlockIndex, targetTextOffset) {
            if (targetBlockIndex != null) {
                val foundPage = com.aura.reader.data.model.ReadingPosition.pageForAnchor(
                    pages = pages,
                    block = targetBlockIndex,
                    textOffset = targetTextOffset
                )
                if (foundPage in pages.indices) {
                    val targetSpread = if (isTwoColumn) foundPage / 2 else foundPage
                    val targetPagerSpread = prevPageOffset + targetSpread
                    if (useRealisticCurl) {
                        curlCurrentSpread = targetPagerSpread
                    } else if (settings.pageAnimation == PageTurnAnimation.INSTANT) {
                        pagerState.scrollToPage(targetPagerSpread)
                    } else {
                        pagerState.animateScrollToPage(targetPagerSpread)
                    }
                }
                onConsumeTargetBlock()
            }
        }

        // Auto-turn page as TTS voice narration progresses.
        // Key LaunchedEffect ONLY on the resolved targetPagerSpread (not every currentWordStart),
        // otherwise every new spoken word (~250ms) cancels animateScrollToPage mid-flight.
        val ttsTargetPagerSpread = remember(
            pages,
            ttsState.currentOriginalBlockIndex,
            ttsState.currentWordStart,
            isTtsHighlightActive,
            isTwoColumn,
            prevPageOffset,
            contentSpreadsCount
        ) {
            if (!isTtsHighlightActive || ttsState.currentOriginalBlockIndex < 0) {
                -1
            } else {
                val wordStart = ttsState.currentWordStart
                val targetPageIdx = if (wordStart >= 0) {
                    val exactIdx = pages.indexOfFirst { page ->
                        page.any { (origIdx, blk) ->
                            origIdx == ttsState.currentOriginalBlockIndex &&
                                wordStart in blk.sourceTextOffset until (blk.sourceTextOffset + blk.text.length)
                        }
                    }
                    if (exactIdx >= 0) exactIdx else pages.indexOfLast { page ->
                        page.any { (origIdx, blk) ->
                            origIdx == ttsState.currentOriginalBlockIndex && wordStart >= blk.sourceTextOffset
                        }
                    }
                } else {
                    pages.indexOfFirst { page ->
                        page.any { (origIdx, _) -> origIdx == ttsState.currentOriginalBlockIndex }
                    }
                }
                if (targetPageIdx >= 0) {
                    val targetSpread = if (isTwoColumn) targetPageIdx / 2 else targetPageIdx
                    val spread = prevPageOffset + targetSpread
                    if (spread in prevPageOffset until (prevPageOffset + contentSpreadsCount)) spread else -1
                } else -1
            }
        }

        LaunchedEffect(ttsTargetPagerSpread, isTtsHighlightActive) {
            if (isTtsHighlightActive && ttsTargetPagerSpread >= 0 && ttsTargetPagerSpread != effectiveCurrentSpread) {
                if (useRealisticCurl) {
                    if (ttsTargetPagerSpread == curlCurrentSpread + 1) {
                        realisticCurlController.animateForward()
                    } else {
                        curlCurrentSpread = ttsTargetPagerSpread
                    }
                } else if (settings.pageAnimation == PageTurnAnimation.INSTANT) {
                    pagerState.scrollToPage(ttsTargetPagerSpread)
                } else {
                    pagerState.animateScrollToPage(ttsTargetPagerSpread)
                }
            }
        }

        val instantSwipeModifier = if (settings.pageAnimation == PageTurnAnimation.INSTANT || isEInk) {
            Modifier.pointerInput(pagerState.currentPage, totalPagerSpreads) {
                var totalDrag = 0f
                var triggered = false
                detectHorizontalDragGestures(
                    onDragStart = {
                        totalDrag = 0f
                        triggered = false
                    },
                    onDragEnd = {
                        if (!triggered) {
                            val threshold = 35f
                            if (totalDrag < -threshold) {
                                if (pagerState.currentPage < totalPagerSpreads - 1) {
                                    coroutineScope.launch { pagerState.scrollToPage(pagerState.currentPage + 1) }
                                }
                            } else if (totalDrag > threshold) {
                                if (pagerState.currentPage > 0) {
                                    coroutineScope.launch { pagerState.scrollToPage(pagerState.currentPage - 1) }
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        totalDrag = 0f
                        triggered = false
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        totalDrag += dragAmount
                        val immediateThreshold = 80f
                        if (!triggered) {
                            if (totalDrag < -immediateThreshold) {
                                triggered = true
                                if (pagerState.currentPage < totalPagerSpreads - 1) {
                                    coroutineScope.launch { pagerState.scrollToPage(pagerState.currentPage + 1) }
                                }
                            } else if (totalDrag > immediateThreshold) {
                                triggered = true
                                if (pagerState.currentPage > 0) {
                                    coroutineScope.launch { pagerState.scrollToPage(pagerState.currentPage - 1) }
                                }
                            }
                        }
                    }
                )
            }
        } else Modifier

        val flipPage: (Int) -> Unit = { target ->
            coroutineScope.launch {
                if (settings.pageAnimation == PageTurnAnimation.INSTANT || isEInk) {
                    pagerState.scrollToPage(target)
                } else {
                    pagerState.animateScrollToPage(target)
                }
            }
        }
        val onPrevPageAction: () -> Unit = {
            if (useRealisticCurl) {
                realisticCurlController.animateBackward()
            } else if (pagerState.currentPage > 0) {
                flipPage(pagerState.currentPage - 1)
            }
        }
        val onNextPageAction: () -> Unit = {
            if (useRealisticCurl) {
                realisticCurlController.animateForward()
            } else if (pagerState.currentPage < totalPagerSpreads - 1) {
                flipPage(pagerState.currentPage + 1)
            }
        }

        val renderSpreadContent: @Composable (Int, Modifier) -> Unit = { spreadIdx, extraModifier ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(extraModifier)
                    .background(MaterialTheme.colorScheme.background)
                    .pointerInput(effectiveCurrentSpread, totalPagerSpreads, useRealisticCurl) {
                        detectTapGestures { offset ->
                            val edgeThreshold = 72.dp.toPx()
                            if (offset.x < edgeThreshold) {
                                onPrevPageAction()
                            } else if (offset.x > size.width - edgeThreshold) {
                                onNextPageAction()
                            } else {
                                onToggleControls()
                            }
                        }
                    }
            ) {
                val isComicOrManga = remember(blocks) {
                    blocks.isNotEmpty() && blocks.all { it.type == BlockType.IMAGE }
                }

                if (hasPrev && spreadIdx == 0) {
                    if (isComicOrManga) {
                        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                    } else {
                        ChapterTransitionSpread(
                            isNext = false,
                            chapterTitle = prevChapter.title,
                            chapterNumber = chapterIndex,
                            settings = settings,
                            resolvedFontFamily = resolvedFontFamily,
                            onClick = onPrevChapter
                        )
                    }
                } else if (hasNext && spreadIdx == totalPagerSpreads - 1) {
                    if (isComicOrManga) {
                        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                    } else {
                        ChapterTransitionSpread(
                            isNext = true,
                            chapterTitle = nextChapter.title,
                            chapterNumber = chapterIndex + 2,
                            settings = settings,
                            resolvedFontFamily = resolvedFontFamily,
                            onClick = onNextChapter
                        )
                    }
                } else {
                    val contentSpreadIdx = spreadIdx - prevPageOffset
                    androidx.compose.runtime.key(selectionResetKey) {
                        // Each pager page must own its SelectionState: the pager keeps
                        // neighbouring pages composed at the same time, and one state can
                        // only be bound to one SelectionContainer (otherwise the framework
                        // throws "A SelectionState can only be bound to one SelectionContainer").
                        val pageSelectionState = rememberSelectionState()
                        LaunchedEffect(pageSelectionState.selectedTexts) {
                            onSelectionTextChange(
                                pageSelectionState.selectedTexts
                                    .joinToString("\n") { it.text }
                                    .trim()
                            )
                        }
                        SelectionContainer(state = pageSelectionState) {
                            if (isTwoColumn) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = settings.horizontalMarginDp.dp)
                                        .padding(top = topPaddingDp, bottom = bottomPaddingDp),
                                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                                ) {
                                    val leftPageBlocks = pages.getOrNull(contentSpreadIdx * 2) ?: emptyList()
                                    val rightPageBlocks = pages.getOrNull(contentSpreadIdx * 2 + 1) ?: emptyList()

                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                        verticalArrangement = Arrangement.Top
                                    ) {
                                        for ((originalIndex, block) in leftPageBlocks) {
                                            val ttsHighlightOn = isTtsHighlightActive && ttsState.isWordHighlightEnabled && ttsState.currentOriginalBlockIndex >= 0
                                            val isSpeaking = ttsHighlightOn && (originalIndex == ttsState.currentOriginalBlockIndex)
                                            val blockOffset = block.sourceTextOffset
                                            val adjustedStart = if (isSpeaking && ttsState.currentWordStart >= 0) ttsState.currentWordStart - blockOffset else -1
                                            val adjustedEnd = if (isSpeaking && ttsState.currentWordEnd >= 0) ttsState.currentWordEnd - blockOffset else -1
                                            val isWordInChunk = isSpeaking && adjustedStart in 0 until block.text.length
                                            val isUpcomingChunk = ttsHighlightOn && (
                                                originalIndex > ttsState.currentOriginalBlockIndex ||
                                                    (isSpeaking && (ttsState.currentWordStart < 0 || ttsState.currentWordStart < blockOffset))
                                                )
                                            RenderBlock(
                                                block = block,
                                                settings = settings,
                                                resolvedFontFamily = resolvedFontFamily,
                                                searchQuery = searchQuery,
                                                footnotes = footnotes,
                                                quotes = quotes,
                                                ttsWordStart = if (isWordInChunk) adjustedStart else -1,
                                                ttsWordEnd = if (isWordInChunk) adjustedEnd else -1,
                                                ttsWordProgress = if (isWordInChunk) ttsState.currentWordProgress else 0f,
                                                ttsSpokenWord = if (isWordInChunk) ttsState.currentSpokenWord else "",
                                                ttsDimWholeBlock = isUpcomingChunk,
                                                onFootnoteClick = onFootnoteClick,
                                                onNavigateToChapter = { ch, blk -> onFootnoteClick("", "nav:$ch:$blk") },
                                                onToggleControls = onToggleControls,
                                                onSaveQuote = onSaveQuote,
                                                onPrevPage = onPrevPageAction,
                                                onNextPage = onNextPageAction,
                                                isGraphicPage = false,
                                                isInScrollMode = false
                                            )
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .width(1.dp)
                                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                                    )

                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                        verticalArrangement = Arrangement.Top
                                    ) {
                                        for ((originalIndex, block) in rightPageBlocks) {
                                            val ttsHighlightOn = isTtsHighlightActive && ttsState.isWordHighlightEnabled && ttsState.currentOriginalBlockIndex >= 0
                                            val isSpeaking = ttsHighlightOn && (originalIndex == ttsState.currentOriginalBlockIndex)
                                            val blockOffset = block.sourceTextOffset
                                            val adjustedStart = if (isSpeaking && ttsState.currentWordStart >= 0) ttsState.currentWordStart - blockOffset else -1
                                            val adjustedEnd = if (isSpeaking && ttsState.currentWordEnd >= 0) ttsState.currentWordEnd - blockOffset else -1
                                            val isWordInChunk = isSpeaking && adjustedStart in 0 until block.text.length
                                            val isUpcomingChunk = ttsHighlightOn && (
                                                originalIndex > ttsState.currentOriginalBlockIndex ||
                                                    (isSpeaking && (ttsState.currentWordStart < 0 || ttsState.currentWordStart < blockOffset))
                                                )
                                            RenderBlock(
                                                block = block,
                                                settings = settings,
                                                resolvedFontFamily = resolvedFontFamily,
                                                searchQuery = searchQuery,
                                                footnotes = footnotes,
                                                quotes = quotes,
                                                ttsWordStart = if (isWordInChunk) adjustedStart else -1,
                                                ttsWordEnd = if (isWordInChunk) adjustedEnd else -1,
                                                ttsWordProgress = if (isWordInChunk) ttsState.currentWordProgress else 0f,
                                                ttsSpokenWord = if (isWordInChunk) ttsState.currentSpokenWord else "",
                                                ttsDimWholeBlock = isUpcomingChunk,
                                                onFootnoteClick = onFootnoteClick,
                                                onNavigateToChapter = { ch, blk -> onFootnoteClick("", "nav:$ch:$blk") },
                                                onToggleControls = onToggleControls,
                                                onSaveQuote = onSaveQuote,
                                                onPrevPage = onPrevPageAction,
                                                onNextPage = onNextPageAction,
                                                isGraphicPage = false,
                                                isInScrollMode = false
                                            )
                                        }
                                    }
                                }
                            } else {
                                val pageBlocks = pages.getOrNull(contentSpreadIdx) ?: emptyList()
                                val isSingleImagePage = pageBlocks.size == 1 &&
                                    pageBlocks[0].second.type == BlockType.IMAGE &&
                                    (pageBlocks[0].second.text.startsWith("aura-pdf:") ||
                                     pageBlocks[0].second.text.startsWith("aurapdf://") ||
                                     pageBlocks[0].second.text.contains("cbz_", ignoreCase = true) ||
                                     pageBlocks[0].second.text.contains("cbr_", ignoreCase = true) ||
                                     pageBlocks[0].second.text.contains("cbt_", ignoreCase = true) ||
                                     pageBlocks[0].second.subText?.contains("comic", ignoreCase = true) == true ||
                                     pageBlocks[0].second.subText?.contains("pdf", ignoreCase = true) == true ||
                                     pageBlocks[0].second.subText?.contains("image_page", ignoreCase = true) == true)
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = if (isSingleImagePage) 0.dp else settings.horizontalMarginDp.dp)
                                        .padding(
                                            top = if (isSingleImagePage) 0.dp else topPaddingDp,
                                            bottom = if (isSingleImagePage) 0.dp else bottomPaddingDp
                                        ),
                                    verticalArrangement = if (isSingleImagePage) Arrangement.Center else Arrangement.Top
                                ) {
                                    for ((originalIndex, block) in pageBlocks) {
                                        val ttsHighlightOn = isTtsHighlightActive && ttsState.isWordHighlightEnabled && ttsState.currentOriginalBlockIndex >= 0
                                        val isSpeaking = ttsHighlightOn && (originalIndex == ttsState.currentOriginalBlockIndex)
                                        val blockOffset = block.sourceTextOffset
                                        val adjustedStart = if (isSpeaking && ttsState.currentWordStart >= 0) ttsState.currentWordStart - blockOffset else -1
                                        val adjustedEnd = if (isSpeaking && ttsState.currentWordEnd >= 0) ttsState.currentWordEnd - blockOffset else -1
                                        val isWordInChunk = isSpeaking && adjustedStart in 0 until block.text.length
                                        val isUpcomingChunk = ttsHighlightOn && (
                                            originalIndex > ttsState.currentOriginalBlockIndex ||
                                                (isSpeaking && (ttsState.currentWordStart < 0 || ttsState.currentWordStart < blockOffset))
                                            )
                                        RenderBlock(
                                            block = block,
                                            settings = settings,
                                            resolvedFontFamily = resolvedFontFamily,
                                            searchQuery = searchQuery,
                                            footnotes = footnotes,
                                            quotes = quotes,
                                            ttsWordStart = if (isWordInChunk) adjustedStart else -1,
                                            ttsWordEnd = if (isWordInChunk) adjustedEnd else -1,
                                            ttsWordProgress = if (isWordInChunk) ttsState.currentWordProgress else 0f,
                                            ttsSpokenWord = if (isWordInChunk) ttsState.currentSpokenWord else "",
                                            ttsDimWholeBlock = isUpcomingChunk,
                                            onFootnoteClick = onFootnoteClick,
                                            onNavigateToChapter = { ch, blk -> onFootnoteClick("", "nav:$ch:$blk") },
                                            onToggleControls = onToggleControls,
                                            onSaveQuote = onSaveQuote,
                                            onPrevPage = onPrevPageAction,
                                            onNextPage = onNextPageAction,
                                            isGraphicPage = isSingleImagePage,
                                            isInScrollMode = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (useRealisticCurl) {
            RealisticPageCurlHost(
                currentSpread = curlCurrentSpread.coerceIn(0, (totalPagerSpreads - 1).coerceAtLeast(0)),
                totalSpreads = totalPagerSpreads.coerceAtLeast(1),
                paperColor = MaterialTheme.colorScheme.background,
                controller = realisticCurlController,
                onDragRustle = { progress ->
                    if (settings.hapticFeedbackEnabled) {
                        pageHaptics.performPaperRustle(progress)
                        hadDragRustle = true
                    }
                },
                onCommitSpreadChange = { delta ->
                    val nextSpread = (curlCurrentSpread + delta).coerceIn(0, (totalPagerSpreads - 1).coerceAtLeast(0))
                    if (hasPrev && nextSpread == 0) {
                        if (settings.hapticFeedbackEnabled) {
                            pageHaptics.performChapterTurn()
                        }
                        hadDragRustle = false
                        onPrevChapter()
                    } else if (hasNext && nextSpread == totalPagerSpreads - 1) {
                        if (settings.hapticFeedbackEnabled) {
                            pageHaptics.performChapterTurn()
                        }
                        hadDragRustle = false
                        onNextChapter()
                    } else {
                        curlCurrentSpread = nextSpread
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) { spreadIdx ->
                renderSpreadContent(spreadIdx, Modifier)
            }
        } else {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isEInk && settings.pageAnimation != PageTurnAnimation.INSTANT,
                modifier = Modifier
                    .fillMaxSize()
                    .then(instantSwipeModifier)
            ) { spreadIdx ->
                // Вычисляем, насколько страница сдвинута от центра (от -1.0 до 1.0)
                val pageOffset = ((pagerState.currentPage - spreadIdx) + pagerState.currentPageOffsetFraction)
                val animModifier = when (settings.pageAnimation) {
                    PageTurnAnimation.CURL -> {
                        Modifier
                            .graphicsLayer {
                                translationX = pageOffset * size.width
                                transformOrigin = TransformOrigin(
                                    pivotFractionX = if (pageOffset > 0) 0f else 1f,
                                    pivotFractionY = 0.5f
                                )
                                val rotation = pageOffset * -180f
                                rotationY = rotation.coerceIn(-180f, 180f)
                                cameraDistance = 12f * density.density
                            }
                            .graphicsLayer {
                                alpha = if (pageOffset.absoluteValue >= 0.5f) 0f else 1f
                            }
                            .drawWithContent {
                                drawContent()
                                if (pageOffset != 0f) {
                                    val shadowAlpha = (pageOffset.absoluteValue).coerceIn(0f, 0.6f)
                                    val brush = if (pageOffset > 0) {
                                        Brush.horizontalGradient(
                                            colors = listOf(Color.Black.copy(alpha = shadowAlpha), Color.Transparent),
                                            startX = 0f,
                                            endX = size.width
                                        )
                                    } else {
                                        Brush.horizontalGradient(
                                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = shadowAlpha)),
                                            startX = 0f,
                                            endX = size.width
                                        )
                                    }
                                    drawRect(brush = brush)
                                }
                            }
                    }
                    PageTurnAnimation.SLIDE,
                    PageTurnAnimation.INSTANT,
                    PageTurnAnimation.REALISTIC_CURL -> Modifier
                }
                renderSpreadContent(spreadIdx, animModifier)
            }
        }

        // Kindle-style Bottom Reading Progress Indicator (cycles: % -> time remaining -> page count)
        val contentSpreadForProgress = (effectiveCurrentSpread - prevPageOffset).coerceIn(0, (contentSpreadsCount - 1).coerceAtLeast(0))
        val intraChapterProgress = if (contentSpreadsCount > 1) {
            (contentSpreadForProgress.toFloat() / (contentSpreadsCount - 1)).coerceIn(0f, 1f)
        } else 0f
        val overallPercent = overallProgress ?: (((chapterIndex + intraChapterProgress) / totalChapters.coerceAtLeast(1)) * 100).toInt().coerceIn(0, 100)

        val remainingWords = remember(pages, contentSpreadForProgress, isTwoColumn) {
            val startPage = if (isTwoColumn) contentSpreadForProgress * 2 else contentSpreadForProgress
            var words = 0
            for (p in startPage until pages.size) {
                val pBlocks = pages.getOrNull(p) ?: continue
                for ((_, b) in pBlocks) {
                    words += b.text.split(Regex("\\s+")).count { it.isNotBlank() }
                }
            }
            words
        }
        val minutesLeft = (remainingWords / userWpm.coerceAtLeast(80f)).roundToInt().coerceAtLeast(1)

        LaunchedEffect(effectiveCurrentSpread) {
            val pageBlocks = if (isTwoColumn) {
                val p1 = contentSpreadForProgress * 2
                val p2 = p1 + 1
                (pages.getOrNull(p1) ?: emptyList()) + (pages.getOrNull(p2) ?: emptyList())
            } else {
                pages.getOrNull(contentSpreadForProgress) ?: emptyList()
            }
            val wordsCount = pageBlocks.sumOf { (_, b) ->
                b.text.split(Regex("\\s+")).count { it.isNotBlank() }
            }
            onPageTurn(wordsCount)
        }

        val displayPercent = if (contentSpreadForProgress >= contentSpreadsCount - 1 && chapterIndex >= totalChapters - 1) {
            100
        } else {
            overallPercent
        }
        val pageLabel = if (isTwoColumn) {
            val p1 = contentSpreadForProgress * 2 + 1
            val p2 = (contentSpreadForProgress * 2 + 2).coerceAtMost(pages.size)
            if (p1 == p2) "${strings.page} $p1/${pages.size}" else "${strings.page} $p1–$p2/${pages.size}"
        } else {
            "${strings.page} ${contentSpreadForProgress + 1}/${pages.size}"
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 18.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoStories,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "$pageLabel  •  ~$minutesLeft мин  •  $displayPercent%",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// CHAPTER TRANSITION SPREAD (NATIVE PAGE FLIP TO PREV / NEXT CHAPTER)
// ------------------------------------------------------------------------------------------------

@Composable
fun ChapterTransitionSpread(
    isNext: Boolean,
    chapterTitle: String,
    chapterNumber: Int,
    settings: ReaderSettings,
    resolvedFontFamily: FontFamily,
    onClick: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val holidaySeason = com.aura.reader.data.model.LocalHolidaySeason.current
    val isDark = settings.themeMode == com.aura.reader.data.model.ReaderThemeMode.DARK ||
        settings.themeMode == com.aura.reader.data.model.ReaderThemeMode.AMOLED ||
        (settings.themeMode == com.aura.reader.data.model.ReaderThemeMode.SYSTEM_DYNAMIC && androidx.compose.foundation.isSystemInDarkTheme())

    Box(modifier = Modifier.fillMaxSize()) {
        com.aura.reader.ui.components.ChristmasChapterTransitionOverlay(
            holidaySeason = holidaySeason,
            isDark = isDark,
            modifier = Modifier.matchParentSize()
        )
        com.aura.reader.ui.components.SeasonalHolidayChapterTransitionOverlay(
            holidaySeason = holidaySeason,
            isDark = isDark,
            modifier = Modifier.matchParentSize()
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onClick() }
                .padding(horizontal = 32.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isNext) Icons.Rounded.SkipNext else Icons.Rounded.SkipPrevious,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = if (isNext) strings.next.uppercase() else strings.previous.uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${strings.chapters} $chapterNumber",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            if (chapterTitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = chapterTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    fontFamily = resolvedFontFamily,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
