package com.aura.reader.ui.screens.reader

import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import android.os.VibratorManager
import com.aura.reader.ui.components.KyantLiquidSlider
import com.aura.reader.ui.components.LiquidGlassSurface
import com.aura.reader.ui.components.MaterialStateSlider
import com.aura.reader.ui.theme.LocalEInkMode
import androidx.compose.ui.platform.LocalHapticFeedback
import com.aura.reader.ui.theme.LocalAppStrings
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.aura.reader.data.model.BlockType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aura.reader.data.model.Chapter
import com.aura.reader.data.model.ReaderSettings
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
fun BoxScope.ReaderBottomBar(
    visible: Boolean,
    chapters: List<Chapter>,
    currentChapter: Chapter?,
    currentChapterIndex: Int,
    currentPagingPage: Int,
    totalPagingPages: Int,
    bookProgressPercent: Int,
    onRequestPage: (Int) -> Unit,
    onOpenChapters: () -> Unit,
    settings: ReaderSettings,
    isGlass: Boolean,
    isThemeDark: Boolean,
    isSepiaTheme: Boolean,
    viewModel: ReaderViewModel,
    hazeState: HazeState? = null
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isEInk = LocalEInkMode.current
    val sliderBackdropColor = if (isSepiaTheme) {
        Color(0xFFE8DFC8)
    } else if (isThemeDark) {
        Color(0xFF22242C)
    } else {
        Color(0xFFF2F3F7)
    }
    var lastPageSliderStep by remember { mutableIntStateOf(-1) }
    var lastChapterSliderStep by remember { mutableIntStateOf(-1) }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
                    val bottomBarContent: @Composable () -> Unit = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            if (chapters.isNotEmpty()) {
                                val isSinglePageChapters = remember(chapters) {
                                    chapters.isNotEmpty() && chapters.all { it.blocks.size == 1 && it.blocks[0].type == BlockType.IMAGE }
                                }
                                val effectiveCurrentPage = if (isSinglePageChapters) currentChapterIndex else currentPagingPage
                                val effectiveTotalPages = if (isSinglePageChapters) chapters.size else totalPagingPages

                                if (settings.pagingMode) {
                                    // --- Paging Mode: Chapter Switcher Header + Page Slider ---
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { viewModel.prevChapter() },
                                            enabled = currentChapterIndex > 0,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.SkipPrevious,
                                                contentDescription = strings.prevChapter,
                                                tint = if (currentChapterIndex > 0) {
                                                    if (isGlass) (if (isThemeDark) Color.White else Color(0xFF191B1F)) else MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    (if (isThemeDark) Color.White else Color.Black).copy(alpha = 0.25f)
                                                }
                                            )
                                        }

                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onOpenChapters() }
                                                .padding(horizontal = 6.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f, fill = false),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                val realChapterTitle = currentChapter?.title?.takeIf { it.isNotBlank() }
                                                    ?: "${strings.chapter} ${currentChapterIndex + 1}"
                                                Text(
                                                    text = realChapterTitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isGlass) (if (isThemeDark) Color.White else Color(0xFF191B1F)) else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (isSinglePageChapters) {
                                                        "${strings.page} ${currentChapterIndex + 1} ${strings.ofPages} ${chapters.size}"
                                                    } else {
                                                        "${strings.chapter} ${currentChapterIndex + 1} ${strings.ofChapters} ${chapters.size}"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronRight,
                                                contentDescription = strings.contents,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        IconButton(
                                            onClick = { viewModel.nextChapter() },
                                            enabled = currentChapterIndex < chapters.size - 1,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.SkipNext,
                                                contentDescription = strings.nextChapter,
                                                tint = if (currentChapterIndex < chapters.size - 1) {
                                                    if (isGlass) (if (isThemeDark) Color.White else Color(0xFF191B1F)) else MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    (if (isThemeDark) Color.White else Color.Black).copy(alpha = 0.25f)
                                                }
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    // Page Slider
                                    var localPageSliderValue by remember { mutableFloatStateOf(effectiveCurrentPage.toFloat()) }
                                    var isDraggingPageSlider by remember { mutableStateOf(false) }

                                    androidx.compose.runtime.LaunchedEffect(effectiveCurrentPage) {
                                        if (!isDraggingPageSlider) {
                                            localPageSliderValue = effectiveCurrentPage.toFloat()
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = {
                                                if (effectiveCurrentPage > 0) {
                                                    val target = effectiveCurrentPage - 1
                                                    lastPageSliderStep = target
                                                    if (settings.hapticFeedbackEnabled) {
                                                        performSliderTick(context, haptic)
                                                    }
                                                    if (isSinglePageChapters) {
                                                        viewModel.setChapter(target)
                                                    }
                                                    onRequestPage(target)
                                                }
                                            },
                                            enabled = effectiveCurrentPage > 0,
                                            modifier = Modifier.size(36.dp)
                                         ) {
                                             Icon(
                                                 Icons.Rounded.ChevronLeft,
                                                 contentDescription = strings.prevPage,
                                                 tint = if (effectiveCurrentPage > 0) {
                                                     if (isGlass) (if (isThemeDark) Color.White else Color(0xFF191B1F)) else MaterialTheme.colorScheme.onSurface
                                                 } else {
                                                     (if (isThemeDark) Color.White else Color.Black).copy(alpha = 0.25f)
                                                 }
                                             )
                                         }

                                         val pageSliderValue = if (isDraggingPageSlider) localPageSliderValue else effectiveCurrentPage.toFloat().coerceIn(0f, (effectiveTotalPages - 1).coerceAtLeast(1).toFloat())
                                         val pageSliderRange = 0f..(effectiveTotalPages - 1).coerceAtLeast(1).toFloat()
                                         val onPageSliderChange: (Float) -> Unit = { newVal ->
                                             isDraggingPageSlider = true
                                             localPageSliderValue = newVal
                                             val step = kotlin.math.round(newVal).toInt().coerceIn(0, (effectiveTotalPages - 1).coerceAtLeast(0))
                                             if (step != lastPageSliderStep) {
                                                 lastPageSliderStep = step
                                                 if (settings.hapticFeedbackEnabled) {
                                                     performSliderTick(context, haptic)
                                                 }
                                             }
                                         }
                                         val onPageSliderFinished: () -> Unit = {
                                             isDraggingPageSlider = false
                                             val finalStep = kotlin.math.round(localPageSliderValue).toInt().coerceIn(0, (effectiveTotalPages - 1).coerceAtLeast(0))
                                             if (isSinglePageChapters) {
                                                 viewModel.setChapter(finalStep)
                                             }
                                             onRequestPage(finalStep)
                                         }
                                         if (isGlass && !isEInk) {
                                             KyantLiquidSlider(
                                                 value = pageSliderValue,
                                                 onValueChange = onPageSliderChange,
                                                 onValueChangeFinished = onPageSliderFinished,
                                                 valueRange = pageSliderRange,
                                                 accentColor = MaterialTheme.colorScheme.primary,
                                                 trackColor = if (isThemeDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.14f),
                                                 surfaceBackdropColor = sliderBackdropColor,
                                                 modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                                             )
                                         } else {
                                             MaterialStateSlider(
                                                 value = pageSliderValue,
                                                 onValueChange = onPageSliderChange,
                                                 onValueChangeFinished = onPageSliderFinished,
                                                 valueRange = pageSliderRange,
                                                 steps = 0,
                                                 modifier = Modifier.weight(1f),
                                                 colors = SliderDefaults.colors(
                                                     thumbColor = MaterialTheme.colorScheme.primary,
                                                     activeTrackColor = MaterialTheme.colorScheme.primary,
                                                     inactiveTrackColor = if (isGlass) {
                                                         if (isThemeDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.12f)
                                                     } else MaterialTheme.colorScheme.surfaceContainerHighest
                                                 )
                                             )
                                         }

                                         IconButton(
                                             onClick = {
                                                 if (effectiveCurrentPage < effectiveTotalPages - 1) {
                                                     val target = effectiveCurrentPage + 1
                                                     lastPageSliderStep = target
                                                     if (settings.hapticFeedbackEnabled) {
                                                         performSliderTick(context, haptic)
                                                     }
                                                     if (isSinglePageChapters) {
                                                         viewModel.setChapter(target)
                                                     }
                                                     onRequestPage(target)
                                                 }
                                             },
                                             enabled = effectiveCurrentPage < effectiveTotalPages - 1,
                                             modifier = Modifier.size(36.dp)
                                         ) {
                                             Icon(
                                                 Icons.Rounded.ChevronRight,
                                                 contentDescription = strings.nextPage,
                                                 tint = if (effectiveCurrentPage < effectiveTotalPages - 1) {
                                                     if (isGlass) (if (isThemeDark) Color.White else Color(0xFF191B1F)) else MaterialTheme.colorScheme.onSurface
                                                 } else {
                                                     (if (isThemeDark) Color.White else Color.Black).copy(alpha = 0.25f)
                                                 }
                                             )
                                         }
                                    }

                                    val displayPage = if (isDraggingPageSlider) {
                                        kotlin.math.round(localPageSliderValue).toInt().coerceIn(0, (effectiveTotalPages - 1).coerceAtLeast(0))
                                    } else {
                                        effectiveCurrentPage
                                    }
                                    Text(
                                        text = "${strings.page} ${displayPage + 1} ${strings.ofPages} $effectiveTotalPages",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isDraggingPageSlider) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isDraggingPageSlider) {
                                            MaterialTheme.colorScheme.primary
                                        } else if (isGlass) {
                                            if (isThemeDark) Color.White.copy(alpha = 0.70f) else Color.Black.copy(alpha = 0.65f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.align(Alignment.CenterHorizontally)
                                    )
                                } else {
                                    // --- Continuous Mode: Chapter Slider ---
                                    var localChapterSliderValue by remember { mutableFloatStateOf(currentChapterIndex.toFloat()) }
                                    var isDraggingChapterSlider by remember { mutableStateOf(false) }

                                    androidx.compose.runtime.LaunchedEffect(currentChapterIndex) {
                                        if (!isDraggingChapterSlider) {
                                            localChapterSliderValue = currentChapterIndex.toFloat()
                                        }
                                    }

                                    val displayChapterIndex = if (isDraggingChapterSlider) kotlin.math.round(localChapterSliderValue).toInt().coerceIn(chapters.indices) else currentChapterIndex
                                    val displayChapter = chapters.getOrNull(displayChapterIndex)
                                    val realChapterTitle = displayChapter?.title?.takeIf { it.isNotBlank() }
                                        ?: "${strings.chapter} ${displayChapterIndex + 1}"
                                    val displayPercent = if (isDraggingChapterSlider && isSinglePageChapters && chapters.isNotEmpty()) {
                                        if (displayChapterIndex >= chapters.size - 1) 100 else ((displayChapterIndex.toDouble() / chapters.size) * 100).toInt()
                                    } else {
                                        bookProgressPercent
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onOpenChapters() }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f, fill = false)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoStories,
                                                contentDescription = strings.contents,
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = realChapterTitle,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isGlass) (if (isThemeDark) Color.White else Color(0xFF191B1F)) else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Text(
                                                text = " (${displayChapterIndex + 1}/${chapters.size})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isGlass) (if (isThemeDark) Color.White.copy(alpha = 0.60f) else Color.Black.copy(alpha = 0.55f)) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronRight,
                                                contentDescription = strings.contents,
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }

                                        Text(
                                            text = "$displayPercent%",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(start = 8.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = {
                                                if (isSinglePageChapters) {
                                                    val target = (currentChapterIndex - 1).coerceAtLeast(0)
                                                    viewModel.setChapter(target)
                                                    viewModel.requestScrollToBlock(target)
                                                } else {
                                                    viewModel.prevChapter()
                                                }
                                            },
                                            enabled = currentChapterIndex > 0,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                 Icons.Rounded.ChevronLeft,
                                                 contentDescription = strings.prevChapter,
                                                 tint = if (currentChapterIndex > 0) {
                                                     if (isGlass) (if (isThemeDark) Color.White else Color(0xFF191B1F)) else MaterialTheme.colorScheme.onSurface
                                                 } else {
                                                     (if (isThemeDark) Color.White else Color.Black).copy(alpha = 0.25f)
                                                 }
                                             )
                                        }

                                        val chapterSliderValue = if (isDraggingChapterSlider) localChapterSliderValue else currentChapterIndex.toFloat().coerceIn(0f, (chapters.size - 1).coerceAtLeast(1).toFloat())
                                        val chapterSliderRange = 0f..(chapters.size - 1).coerceAtLeast(1).toFloat()
                                        val onChapterSliderChange: (Float) -> Unit = { newVal ->
                                            isDraggingChapterSlider = true
                                            localChapterSliderValue = newVal
                                            val step = kotlin.math.round(newVal).toInt().coerceIn(chapters.indices)
                                            if (step != lastChapterSliderStep) {
                                                lastChapterSliderStep = step
                                                if (settings.hapticFeedbackEnabled) {
                                                    performSliderTick(context, haptic)
                                                }
                                            }
                                        }
                                        val onChapterSliderFinished: () -> Unit = {
                                            isDraggingChapterSlider = false
                                            val finalStep = kotlin.math.round(localChapterSliderValue).toInt().coerceIn(chapters.indices)
                                            viewModel.setChapter(finalStep)
                                            if (isSinglePageChapters) {
                                                viewModel.requestScrollToBlock(finalStep)
                                            }
                                        }
                                        if (isGlass && !isEInk) {
                                            KyantLiquidSlider(
                                                value = chapterSliderValue,
                                                onValueChange = onChapterSliderChange,
                                                onValueChangeFinished = onChapterSliderFinished,
                                                valueRange = chapterSliderRange,
                                                accentColor = MaterialTheme.colorScheme.primary,
                                                trackColor = if (isThemeDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.14f),
                                                surfaceBackdropColor = sliderBackdropColor,
                                                modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                                            )
                                        } else {
                                            MaterialStateSlider(
                                                value = chapterSliderValue,
                                                onValueChange = onChapterSliderChange,
                                                onValueChangeFinished = onChapterSliderFinished,
                                                valueRange = chapterSliderRange,
                                                steps = 0,
                                                modifier = Modifier.weight(1f),
                                                colors = SliderDefaults.colors(
                                                    thumbColor = MaterialTheme.colorScheme.primary,
                                                    activeTrackColor = MaterialTheme.colorScheme.primary
                                                )
                                            )
                                        }

                                        IconButton(
                                            onClick = {
                                                if (isSinglePageChapters) {
                                                    val target = (currentChapterIndex + 1).coerceAtMost(chapters.size - 1)
                                                    viewModel.setChapter(target)
                                                    viewModel.requestScrollToBlock(target)
                                                } else {
                                                    viewModel.nextChapter()
                                                }
                                            },
                                            enabled = currentChapterIndex < chapters.size - 1,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                 Icons.Rounded.ChevronRight,
                                                 contentDescription = strings.nextChapter,
                                                 tint = if (currentChapterIndex < chapters.size - 1) {
                                                     if (isGlass) (if (isThemeDark) Color.White else Color(0xFF191B1F)) else MaterialTheme.colorScheme.onSurface
                                                 } else {
                                                     (if (isThemeDark) Color.White else Color.Black).copy(alpha = 0.25f)
                                                 }
                                             )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isGlass) {
                        val bottomBarBg = if (isSepiaTheme) {
                            Color(0x66FAF0E6)
                        } else {
                            null
                        }
                        LiquidGlassSurface(
                            shape = RoundedCornerShape(24.dp),
                            shadowElevation = 10.dp,
                            isDark = isThemeDark,
                            tintColor = bottomBarBg,
                            hazeState = hazeState,
                            modifier = Modifier.fillMaxWidth(),
                            content = bottomBarContent
                        )
                    } else {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSepiaTheme) {
                                    Color(0xFFE8DFC8)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
                                },
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = if (isThemeDark) 2.dp else 4.dp),
                            modifier = Modifier.fillMaxWidth(),
                            content = { bottomBarContent() }
                        )
                    }
                }
}

private fun performSliderTick(context: Context, haptic: HapticFeedback) {
    try {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && vibrator?.hasVibrator() == true) {
            vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
        } else {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    } catch (_: Exception) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
}
