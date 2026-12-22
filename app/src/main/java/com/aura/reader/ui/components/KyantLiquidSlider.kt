package com.aura.reader.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberBackdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.roundToInt

/**
 * Direct port of Kyant0/AndroidLiquidGlass `LiquidSlider` (Apache 2.0), powered by the real
 * `io.github.kyant0:backdrop` engine (`drawBackdrop`, `lens` with chromatic aberration,
 * `Highlight.Ambient`, `InnerShadow`, `Shadow`).
 */
@Composable
internal fun KyantLiquidSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color? = null,
    surfaceBackdropColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    backdrop: Backdrop? = null
) {
    val isLightTheme = MaterialTheme.colorScheme.background.luminance() >= 0.5f
    val resolvedTrackColor = trackColor ?: if (isLightTheme) {
        Color(0xFF787878).copy(0.2f)
    } else {
        Color(0xFF787880).copy(0.36f)
    }

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val visibilityThreshold = (span / 200f).coerceIn(0.0005f, 0.05f)
    val coercedValue = value.coerceIn(valueRange)

    val resolvedBackdrop = backdrop ?: rememberCanvasBackdrop {
        drawRect(surfaceBackdropColor)
    }
    val trackBackdrop = rememberLayerBackdrop()
    val haptic = LocalHapticFeedback.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()

    val latestValue by rememberUpdatedState(coercedValue)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val latestEnabled by rememberUpdatedState(enabled)
    val latestSteps by rememberUpdatedState(steps)
    val latestValueRange by rememberUpdatedState(valueRange)

    fun snapValue(raw: Float): Float {
        val range = latestValueRange
        val clamped = raw.coerceIn(range)
        val s = latestSteps
        if (s <= 0) return clamped
        val rangeSpan = range.endInclusive - range.start
        if (rangeSpan <= 0f) return range.start
        val segments = s + 1
        val stepIndex = (((clamped - range.start) / rangeSpan) * segments).roundToInt()
            .coerceIn(0, segments)
        return range.start + (rangeSpan * stepIndex / segments)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(coercedValue, valueRange, steps)
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val trackWidth = constraints.maxWidth.coerceAtLeast(1)
        val latestTrackWidth by rememberUpdatedState(trackWidth)

        var didDrag by remember { mutableStateOf(false) }
        var rawDragValue by remember { mutableFloatStateOf(coercedValue) }
        var lastHapticStep by remember { mutableIntStateOf(-1) }
        var lastEdgeHaptic by remember { mutableIntStateOf(0) } // -1 start, 1 end, 0 middle

        val dampedDragAnimation = remember(animationScope, valueRange.start, valueRange.endInclusive) {
            KyantDampedDragAnimation(
                animationScope = animationScope,
                initialValue = latestValue,
                valueRange = valueRange,
                visibilityThreshold = visibilityThreshold,
                initialScale = 1f,
                pressedScale = 1.5f,
                onDragStarted = {
                    didDrag = false
                    rawDragValue = latestValue
                    lastEdgeHaptic = when (latestValue) {
                        valueRange.start -> -1
                        valueRange.endInclusive -> 1
                        else -> 0
                    }
                    lastHapticStep = if (latestSteps > 0) {
                        val s = latestSteps + 1
                        (((latestValue - valueRange.start) / span) * s).roundToInt()
                    } else -1
                },
                onDragStopped = {
                    if (latestEnabled) {
                        if (didDrag) {
                            val finalVal = snapValue(rawDragValue)
                            latestOnValueChange(finalVal)
                        }
                        latestOnValueChangeFinished?.invoke()
                    }
                    didDrag = false
                },
                onDrag = { _, dragAmount ->
                    if (!latestEnabled) return@KyantDampedDragAnimation
                    if (!didDrag) {
                        didDrag = dragAmount.x != 0f
                    }
                    if (!didDrag) return@KyantDampedDragAnimation
                    val w = latestTrackWidth.coerceAtLeast(1)
                    val delta = (valueRange.endInclusive - valueRange.start) * (dragAmount.x / w)
                    val nextRaw = if (isLtr) {
                        (rawDragValue + delta).coerceIn(valueRange)
                    } else {
                        (rawDragValue - delta).coerceIn(valueRange)
                    }
                    rawDragValue = nextRaw
                    val nextVal = snapValue(nextRaw)
                    if (latestSteps > 0) {
                        val segments = latestSteps + 1
                        val idx = (((nextVal - valueRange.start) / span) * segments).roundToInt()
                        if (idx != lastHapticStep) {
                            lastHapticStep = idx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnValueChange(nextVal)
                        }
                    } else {
                        val edge = when {
                            nextRaw <= valueRange.start -> -1
                            nextRaw >= valueRange.endInclusive -> 1
                            else -> 0
                        }
                        if (edge != 0 && edge != lastEdgeHaptic) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        lastEdgeHaptic = edge
                        latestOnValueChange(nextVal)
                    }
                }
            )
        }

        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { latestValue }
                .collectLatest { current ->
                    if (dampedDragAnimation.targetValue != current) {
                        dampedDragAnimation.updateValue(current)
                    }
                }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .layerBackdrop(trackBackdrop)
                .pointerInput(animationScope, enabled, valueRange, isLtr) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { position ->
                        val w = latestTrackWidth.coerceAtLeast(1)
                        val fraction = (position.x / w).fastCoerceIn(0f, 1f)
                        val rawTarget = if (isLtr) {
                            valueRange.start + span * fraction
                        } else {
                            valueRange.endInclusive - span * fraction
                        }
                        val targetValue = snapValue(rawTarget)
                        dampedDragAnimation.animateToValue(targetValue)
                        latestOnValueChange(targetValue)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestOnValueChangeFinished?.invoke()
                    }
                }
        ) {
            Box(
                Modifier
                    .clip(Capsule())
                    .background(resolvedTrackColor)
                    .height(6f.dp)
                    .fillMaxWidth()
            )

            Box(
                Modifier
                    .clip(Capsule())
                    .background(accentColor)
                    .height(6f.dp)
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val width = (constraints.maxWidth * dampedDragAnimation.progress)
                            .fastRoundToInt()
                            .coerceIn(0, constraints.maxWidth)
                        layout(width, placeable.height) {
                            placeable.place(0, 0)
                        }
                    }
            )
        }

        Box(
            Modifier
                .graphicsLayer {
                    translationX =
                        (-size.width / 2f + trackWidth * dampedDragAnimation.progress)
                            .fastCoerceIn(-size.width / 4f, trackWidth - size.width * 3f / 4f) *
                            if (isLtr) 1f else -1f
                }
                .then(if (enabled) dampedDragAnimation.modifier else Modifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(
                        resolvedBackdrop,
                        rememberBackdrop(trackBackdrop) { drawBackdrop ->
                            val progress = dampedDragAnimation.pressProgress
                            val scaleX = lerp(2f / 3f, 1f, progress)
                            val scaleY = lerp(0f, 1f, progress)
                            scale(scaleX, scaleY) {
                                drawBackdrop()
                            }
                        }
                    ),
                    shape = { Capsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        blur(8f.dp.toPx() * (1f - progress))
                        lens(
                            10f.dp.toPx() * progress,
                            14f.dp.toPx() * progress,
                            chromaticAberration = true
                        )
                    },
                    highlight = {
                        val progress = dampedDragAnimation.pressProgress
                        Highlight.Ambient.copy(
                            width = Highlight.Ambient.width / 1.5f,
                            blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                            alpha = progress
                        )
                    },
                    shadow = {
                        Shadow(
                            radius = 4f.dp,
                            color = Color.Black.copy(alpha = 0.05f)
                        )
                    },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(
                            radius = 4f.dp * progress,
                            alpha = progress
                        )
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 10f
                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val progress = dampedDragAnimation.pressProgress
                        drawRect(Color.White.copy(alpha = 1f - progress))
                    }
                )
                .size(40f.dp, 24f.dp)
        )
    }
}

/**
 * State-based Material 3 1.5.0 Slider wrapper that eliminates the deprecated
 * `Slider(value, onValueChange)` overload while staying behavior-identical.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MaterialStateSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors()
) {
    val coerced = value.coerceIn(valueRange)
    val sliderState = remember(valueRange.start, valueRange.endInclusive, steps) {
        SliderState(
            value = coerced,
            steps = steps,
            trackRange = valueRange
        )
    }
    LaunchedEffect(sliderState, coerced) {
        if (sliderState.value != coerced) {
            sliderState.value = coerced
        }
    }
    Slider(
        state = sliderState,
        onValueChange = { newVal ->
            sliderState.value = newVal
            onValueChange(newVal)
        },
        modifier = modifier,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors
    )
}
