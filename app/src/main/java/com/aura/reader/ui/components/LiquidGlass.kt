package com.aura.reader.ui.components
import com.aura.reader.ui.theme.SepiaBackground
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.LocalIndication
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.ui.unit.IntSize
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.automirrored.rounded.MenuBook

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons

import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Context
import android.os.Build
import android.view.WindowManager
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import com.aura.reader.data.model.AppDesignStyle
import com.aura.reader.ui.theme.LocalAppStrings
import androidx.compose.foundation.MutatorMutex
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import android.os.SystemClock
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * CompositionLocal for ambient Haze backdrop blur across Liquid Glass surfaces.
 */
val LocalHazeState = compositionLocalOf<HazeState?> { null }
val LocalMaterialYouEnabled = compositionLocalOf { false }

/**
 * Shared appearance for dropdown menus.
 *
 * In Liquid Glass mode, the menu uses a translucent frosted fill and delicate specular rim,
 * paired with [PopupBlurBehind] which blurs the window behind the popup on Android 12+.
 */
data class LiquidGlassMenuAppearance(
    val containerColor: Color,
    val border: BorderStroke?,
    val shadowElevation: Dp
)

@Composable
fun liquidGlassMenuAppearance(
    isGlass: Boolean,
    isDark: Boolean,
    isSepia: Boolean = MaterialTheme.colorScheme.background == SepiaBackground
): LiquidGlassMenuAppearance {
    if (!isGlass) {
        return LiquidGlassMenuAppearance(
            containerColor = if (isSepia) Color(0xFFE6DDCF) else MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            shadowElevation = 6.dp
        )
    }

    val container = if (isDark) {
        Color(0xF418181C)
    } else if (isSepia) {
        Color(0xF6EDE5D6)
    } else {
        Color(0xF7F8FAFC)
    }
    val rim = if (isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.28f),
                Color.White.copy(alpha = 0.08f)
            )
        )
    } else if (isSepia) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.65f),
                Color(0xFFD4C8B5).copy(alpha = 0.45f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.85f),
                Color.Black.copy(alpha = 0.06f)
            )
        )
    }
    return LiquidGlassMenuAppearance(
        containerColor = container,
        border = BorderStroke(0.85.dp, rim),
        shadowElevation = 16.dp
    )
}

/**
 * Enables hardware window background blur behind Compose DropdownMenus / Popups
 * on Android 12+ (API 31+). In Liquid Glass mode, this renders real frosted glass blur
 * through the translucent menu surface.
 */
@Composable
fun PopupBlurBehind(
    isGlass: Boolean = true,
    blurRadius: Int = 36
) {
    if (!isGlass || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val view = LocalView.current
    LaunchedEffect(view) {
        try {
            val rootView = view.rootView
            val params = rootView.layoutParams as? WindowManager.LayoutParams
            if (params != null) {
                params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                params.blurBehindRadius = blurRadius
                val wm = view.context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                wm?.updateViewLayout(rootView, params)
            }
        } catch (_: Throwable) {}
    }
}

/**
 * Subtle top-light vertical gradient border for cards in dark/AMOLED and light modes:
 * catches a soft highlight along the top edge and fades out cleanly toward the bottom.
 */
fun topLightCardBorder(isDark: Boolean): BorderStroke = BorderStroke(
    width = 0.75.dp,
    brush = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(
                Color.White.copy(alpha = 0.17f),
                Color.White.copy(alpha = 0.03f)
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.75f),
                Color.Black.copy(alpha = 0.06f)
            )
        }
    )
)

/**
 * Extracts a soft vibrant/dominant accent color from a base64 book cover using Palette,
 * falling back cleanly to [fallback] when the book has no cover or extraction fails.
 */
@Composable
fun rememberCoverAccentColor(
    coverBase64: String?,
    fallback: Color
): Color {
    val colorState = androidx.compose.runtime.produceState(initialValue = fallback, key1 = coverBase64, key2 = fallback) {
        if (coverBase64.isNullOrBlank()) {
            value = fallback
            return@produceState
        }
        val extracted = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            try {
                val bytes = android.util.Base64.decode(coverBase64, android.util.Base64.DEFAULT)
                val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = 4 }
                val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    ?: return@withContext null
                val palette = androidx.palette.graphics.Palette.from(bmp).maximumColorCount(12).generate()
                bmp.recycle()
                val rgb = palette.dominantSwatch?.rgb
                    ?: palette.mutedSwatch?.rgb
                    ?: palette.vibrantSwatch?.rgb
                    ?: palette.lightVibrantSwatch?.rgb
                rgb?.let { Color(it) }
            } catch (_: Throwable) {
                null
            }
        }
        value = extracted ?: fallback
    }
    return colorState.value
}

/**
 * Guarantees that every ModalBottomSheet stops cleanly below the status bar and camera cutout
 * when expanded, even when the M3 Dialog window reports 0dp for WindowInsets.statusBars.
 */
@Composable
fun Modifier.sheetTopClearance(): Modifier {
    val statusTop = androidx.compose.foundation.layout.WindowInsets.statusBars
        .asPaddingValues()
        .calculateTopPadding()
    val cutoutTop = androidx.compose.foundation.layout.WindowInsets.displayCutout
        .asPaddingValues()
        .calculateTopPadding()
    val clearance = maxOf(statusTop, cutoutTop, 40.dp) + 12.dp
    return this.padding(top = clearance)
}

/**
 * Unified Liquid Glass material tokens shared by docks, action bars, and floating glass panels
 * so blur strength and translucency look consistent across the entire app.
 */
internal val LIQUID_GLASS_BLUR_RADIUS: Dp = 18.dp
internal const val LIQUID_GLASS_NOISE_FACTOR: Float = 0.01f

internal fun liquidGlassContainerFill(
    isDark: Boolean,
    isAmoled: Boolean,
    hasHaze: Boolean
): Color = if (hasHaze) {
    if (isDark) {
        if (isAmoled) Color(0xA60A0A0C) else Color(0xA8141416)
    } else {
        Color(0xB8F7F8FA)
    }
} else {
    if (isDark) {
        if (isAmoled) Color(0xF20A0A0C) else Color(0xEE141416)
    } else {
        Color(0xF4F7F8FA)
    }
}

/**
 * Authentic Apple iOS-inspired Liquid Glass Surface.
 * Balanced translucent frosted glass with delicate specular rim highlights and optional Haze blur.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = ContinuousRoundedCornerShape(28.dp),
    clarity: Float = 0.85f,
    isDark: Boolean = isSystemInDarkTheme(),
    highlightIntensity: Float = 1.0f,
    tintColor: Color? = null,
    shadowElevation: Dp = 16.dp,
    hazeState: HazeState? = null,
    content: @Composable () -> Unit
) {
    val isAmoled = isDark && MaterialTheme.colorScheme.background == Color.Black

    val hazeModifier = if (hazeState != null) {
        Modifier.clip(shape).hazeBlur(
            input = HazeInput.Sources(hazeState),
            style = HazeBlurStyle {
                blurRadius(LIQUID_GLASS_BLUR_RADIUS)
                noiseFactor(LIQUID_GLASS_NOISE_FACTOR)
            }
        )
    } else Modifier

    val baseFill = tintColor ?: liquidGlassContainerFill(
        isDark = isDark,
        isAmoled = isAmoled,
        hasHaze = hazeState != null
    )

    val borderBrush = if (isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.16f * highlightIntensity),
                Color.White.copy(alpha = 0.04f * highlightIntensity)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.40f * highlightIntensity),
                Color.Black.copy(alpha = 0.05f * highlightIntensity)
            )
        )
    }

    val effectiveElevation = if (isDark) 0.dp else shadowElevation.coerceAtMost(8.dp)

    Box(
        modifier = modifier
            .then(
                if (effectiveElevation > 0.dp) {
                    Modifier.shadow(
                        elevation = effectiveElevation,
                        shape = shape,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.06f),
                        spotColor = Color.Black.copy(alpha = 0.08f)
                    )
                } else Modifier
            )
            .clip(shape)
            .then(hazeModifier)
            .background(baseFill)
            .border(
                width = 0.6.dp,
                brush = borderBrush,
                shape = shape
            )
    ) {
        val defaultContentColor = if (isDark) Color(0xFFF6F7F9) else Color(0xFF191B1F)
        CompositionLocalProvider(LocalContentColor provides defaultContentColor) {
            content()
        }
    }
}

/**
 * Floating Navigation Island dock.
 * In [AppDesignStyle.LIQUID_GLASS]:
 * Authentic visionOS / Mornye optical liquid dock with:
 *  - Real-time spatial color masking (dual-layer slice).
 *  - Dynamic liquid droplet swelling on drag / slide.
 *  - Snell's convex bevel refraction shader.
 * In [AppDesignStyle.MATERIAL]:
 * Material 3 Expressive pill container.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingNavigationIsland(
    designStyle: AppDesignStyle,
    selectedTab: Int, // 0 = Books, 1 = Search, 2 = Settings
    onMyBooksClick: () -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    isDark: Boolean = false,
    clarity: Float = 0.85f,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isGlass = designStyle == AppDesignStyle.LIQUID_GLASS

    if (isGlass) {
        // LIQUID GLASS (Apple iOS / Mornye) STYLE
        val density = LocalDensity.current
        val haptic = LocalHapticFeedback.current
        val isAmoled = isDark && MaterialTheme.colorScheme.background == Color.Black

        val dockShape = ContinuousRoundedCornerShape(30.dp)
        val hazeState = LocalHazeState.current
        val dockBgColor = liquidGlassContainerFill(
            isDark = isDark,
            isAmoled = isAmoled,
            hasHaze = hazeState != null
        )
        val dockBorderColor = if (isDark) {
            Color.White.copy(alpha = 0.08f)
        } else {
            Color.Black.copy(alpha = 0.06f)
        }
        val hazeModifier = if (hazeState != null) {
            Modifier.hazeGlass(
                input = HazeInput.Sources(hazeState),
                style = GlassStyle {
                    shape(dockShape)
                    tint(dockBgColor)
                    fallbackColor(dockBgColor)
                    rimHighlight(
                        intensity = if (isDark) 0.55f else 0.7f,
                        width = 1.dp,
                        sides = 0.35f
                    )
                    edgeOutline(
                        color = dockBorderColor,
                        width = 0.6.dp
                    )
                }
            )
        } else {
            Modifier
                .clip(dockShape)
                .background(dockBgColor)
                .border(
                    width = 0.6.dp,
                    color = dockBorderColor,
                    shape = dockShape
                )
        }

        Box(
            modifier = modifier
                .then(
                    if (!isDark) {
                        Modifier.shadow(
                            elevation = 8.dp,
                            shape = dockShape,
                            clip = false,
                            ambientColor = Color.Black.copy(alpha = 0.06f),
                            spotColor = Color.Black.copy(alpha = 0.08f)
                        )
                    } else Modifier
                )
                .height(60.dp)
                .width(294.dp)
                .then(hazeModifier)
                .clip(dockShape)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 3.dp)
            ) {
                val tabWidth = maxWidth / 3
                val tabWidthPx = with(density) { tabWidth.toPx() }
                val maxDragXPx = tabWidthPx * 2f

                var isPressed by remember { mutableStateOf(false) }
                var isDragging by remember { mutableStateOf(false) }
                var tapTargetSlot by remember { mutableStateOf(selectedTab) }
                var dragOffsetPx by remember { mutableFloatStateOf(0f) }

                // The resting target offset according to selectedTab
                val activeSlot = selectedTab.coerceIn(0, 2)
                val restingOffsetPx = tabWidthPx * activeSlot

                // Target position:
                // - While dragging: follow finger coordinate
                // - On tap/press (not dragging): target the exact center of the tapped button slot
                // - At rest: target current selected tab slot
                val targetOffsetPx = if (isDragging) {
                    dragOffsetPx
                } else if (isPressed) {
                    tabWidthPx * tapTargetSlot
                } else {
                    restingOffsetPx
                }

                val animatedLensOffsetPx by animateFloatAsState(
                    targetValue = targetOffsetPx,
                    animationSpec = if (isDragging) {
                        spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = 500f
                        )
                    } else {
                        spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = 380f
                        )
                    },
                    label = "liquidLensSlide"
                )

                // Tactile pill expansion:
                // - Full hold (1.0f) while dragging
                // - Snappy, critically damped response on tap: smooth swell and clean return without edge bounce
                val isHolding = isDragging || isPressed
                val targetExpansion = if (isDragging) 1.0f else if (isPressed) 0.85f else 0.0f
                val expansionProgress by animateFloatAsState(
                    targetValue = targetExpansion,
                    animationSpec = if (isHolding) {
                        spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = 900f
                        )
                    } else {
                        spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = 700f
                        )
                    },
                    label = "pillExpansion"
                )

                // Refraction optics:
                // - Active strictly while dragging (1.0f) where it scans smoothly across icons
                // - Completely off during tap (0.0f) so symbols NEVER jump or warp on click!
                val targetInteraction = if (isDragging) 1.0f else 0.0f
                val interactionStrength by animateFloatAsState(
                    targetValue = targetInteraction,
                    animationSpec = tween(durationMillis = 150),
                    label = "interactionStrength"
                )

                // Physical Pill dimensions:
                // Expanded generously for comfortable symbol area (no "symbols on the edge")
                val basePillWidthPx = tabWidthPx - with(density) { 2.dp.toPx() }
                val currentPillWidthPx = basePillWidthPx * (1.0f + 0.10f * expansionProgress)

                // Vertically: at rest 46dp, on press expands to fill the entire 54dp container height (zero gap!)
                val containerHeightPx = with(density) { 54.dp.toPx() }
                val restingPillHeightPx = with(density) { 46.dp.toPx() }
                val currentPillHeightPx = restingPillHeightPx + (containerHeightPx - restingPillHeightPx) * expansionProgress

                val pillCenterXPx = animatedLensOffsetPx + tabWidthPx / 2f
                val pillCenterYPx = containerHeightPx / 2f

                val pillLeftPx = pillCenterXPx - currentPillWidthPx / 2f
                val pillRightPx = pillCenterXPx + currentPillWidthPx / 2f
                val pillTopPx = pillCenterYPx - currentPillHeightPx / 2f
                val pillBottomPx = pillCenterYPx + currentPillHeightPx / 2f
                val pillRadiusPx = currentPillHeightPx / 2f
                val pillRadiusDp = with(density) { pillRadiusPx.toDp() }

                val activeColor = MaterialTheme.colorScheme.primary
                val inactiveColor = if (isDark) Color.White.copy(alpha = 0.45f) else Color(0x8A1C1D24)

                // Seamless Fluid Kinematics:
                // - Quick tap: pill glides directly to the exact button center (no off-center finger offset)
                // - Press & Hold / Drag: follows finger across the dock without vibration during motion
                // - Haptics: on press down, and on release strictly if dragged
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(tabWidthPx, maxDragXPx) {
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val startX = down.position.x
                                val downSlot = (startX / tabWidthPx).toInt().coerceIn(0, 2)
                                val buttonCenterXPx = (downSlot + 0.5f) * tabWidthPx
                                val distToCenterPx = kotlin.math.abs(startX - buttonCenterXPx)
                                val buttonHitThresholdPx = with(density) { 26.dp.toPx() }
                                val isTouchingButton = distToCenterPx < buttonHitThresholdPx

                                tapTargetSlot = downSlot
                                isPressed = true
                                dragOffsetPx = (startX - tabWidthPx / 2f).coerceIn(0f, maxDragXPx)

                                var hasDragged = false

                                if (isTouchingButton) {
                                    // User tapped directly on a button: target that button center
                                    isDragging = false
                                    // Haptic feedback strictly on button press:
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } else {
                                    // User touched between buttons / in dock space:
                                    // Immediately track finger directly under touch - zero detour to a button!
                                    isDragging = true
                                    hasDragged = true
                                }

                                val pointerId = down.id
                                var isSuccessRelease = false

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                    if (change.isConsumed) break
                                    if (!change.pressed) {
                                        change.consume()
                                        isSuccessRelease = true
                                        break
                                    }
                                    val currentX = change.position.x
                                    val dx = kotlin.math.abs(currentX - startX)
                                    val holdDuration = change.uptimeMillis - down.uptimeMillis
                                    if (!hasDragged && (dx > touchSlop || holdDuration > 250)) {
                                        hasDragged = true
                                        isDragging = true
                                    }
                                    if (hasDragged) {
                                        dragOffsetPx = (currentX - tabWidthPx / 2f).coerceIn(0f, maxDragXPx)
                                    }
                                    change.consume()
                                }

                                val wasDragging = hasDragged
                                isPressed = false
                                isDragging = false

                                if (isSuccessRelease) {
                                    if (wasDragging) {
                                        // Release after dragging/holding: haptic on release, switch to nearest slot
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val nearestSlot = ((dragOffsetPx + tabWidthPx / 2f) / tabWidthPx).toInt().coerceIn(0, 2)
                                        when (nearestSlot) {
                                            0 -> onMyBooksClick()
                                            1 -> onSearchClick()
                                            2 -> onSettingsClick()
                                        }
                                    } else {
                                        // Quick tap on button: already vibrated on touch down, land cleanly on button
                                        when (downSlot) {
                                            0 -> onMyBooksClick()
                                            1 -> onSearchClick()
                                            2 -> onSettingsClick()
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    // --- LAYER 1: Base Inactive Tab Row (rendered ONLY outside the pill, zero double-layer bleed) ---
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithContent {
                                val fullPath = Path().apply {
                                    addRect(Rect(0f, 0f, size.width, size.height))
                                }
                                val pillPath = Path().apply {
                                    addRoundRect(
                                        RoundRect(
                                            rect = Rect(pillLeftPx, pillTopPx, pillRightPx, pillBottomPx),
                                            cornerRadius = CornerRadius(pillRadiusPx, pillRadiusPx)
                                        )
                                    )
                                }
                                val outsidePillPath = Path.combine(
                                    operation = PathOperation.Difference,
                                    path1 = fullPath,
                                    path2 = pillPath
                                )
                                clipPath(outsidePillPath) {
                                    this@drawWithContent.drawContent()
                                }
                            }
                    ) {
                        TabDockRow(
                            strings = strings,
                            textColor = inactiveColor,
                            iconColor = inactiveColor,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // --- LAYER 2: Mornye Translucent Grey Capsule Pill ---
                    // Deeply transparent, neutral, calm glass without milky glow:
                    val pillBgColor = if (isDark) {
                        if (isAmoled) Color(0x10FFFFFF)
                        else Color(0x0EFFFFFF)
                    } else {
                        Color(0x08000000)
                    }

                    val borderAlpha = if (isDark) {
                        0.05f + 0.22f * expansionProgress
                    } else {
                        0.04f + 0.16f * expansionProgress
                    }
                    val pillBorderColor = if (isDark) {
                        Color.White.copy(alpha = borderAlpha)
                    } else {
                        Color.Black.copy(alpha = borderAlpha)
                    }
                    val borderWidthDp = (0.5f + 0.4f * expansionProgress).dp

                    Box(
                        modifier = Modifier
                            .offset(
                                x = with(density) { pillLeftPx.toDp() },
                                y = with(density) { pillTopPx.toDp() }
                            )
                            .size(
                                width = with(density) { currentPillWidthPx.toDp() },
                                height = with(density) { currentPillHeightPx.toDp() }
                            )
                            .clip(RoundedCornerShape(pillRadiusDp))
                            .background(pillBgColor)
                            .border(
                                width = borderWidthDp,
                                color = pillBorderColor,
                                shape = RoundedCornerShape(pillRadiusDp)
                            )
                    )

                    // --- LAYER 3: Active Accent Row with SPATIAL COLOR MASK & OPTICS ---
                    // Rendered strictly INSIDE the pill capsule: zero underlying gray text bleed-through!
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            // 1. SPATIAL COLOR MASK: Slice & color strictly inside moving capsule
                            .drawWithContent {
                                val pillPath = Path().apply {
                                    addRoundRect(
                                        RoundRect(
                                            rect = Rect(pillLeftPx, pillTopPx, pillRightPx, pillBottomPx),
                                            cornerRadius = CornerRadius(pillRadiusPx, pillRadiusPx)
                                        )
                                    )
                                }
                                clipPath(pillPath) {
                                    this@drawWithContent.drawContent()
                                }
                            }
                            // 2. OPTICAL CONVEX REFRACTION SHADER (Snell's bevel rim deflection)
                            .liquidRefraction(
                                centerPx = Offset(pillCenterXPx, pillCenterYPx),
                                sizePx = Size(currentPillWidthPx, currentPillHeightPx),
                                radiusPx = pillRadiusPx,
                                refractiveIndex = 1.018f,
                                refractionWidthPx = with(density) { 18.dp.toPx() },
                                intensity = interactionStrength
                            )
                    ) {
                        TabDockRow(
                            strings = strings,
                            textColor = activeColor,
                            iconColor = activeColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    } else {
        // MATERIAL 3 EXPRESSIVE STYLE (Authentic Chumpy-style Pill Dock)
        val density = LocalDensity.current
        val haptic = LocalHapticFeedback.current
        val dockShape = ContinuousRoundedCornerShape(30.dp)
        val isAmoled = isDark && MaterialTheme.colorScheme.background == Color.Black

        val m3DockBgColor = if (isDark) {
            if (isAmoled) Color(0xF40A0A0C) else Color(0xF4141416)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.96f)
        }

        val m3DockBorder = BorderStroke(
            1.dp,
            if (isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )

        Surface(
            shape = dockShape,
            color = m3DockBgColor,
            border = m3DockBorder,
            shadowElevation = if (isDark) 0.dp else 8.dp,
            modifier = modifier
                .height(60.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val tabs = listOf(
                    Triple(Icons.AutoMirrored.Rounded.MenuBook, strings.navMyBooks, onMyBooksClick),
                    Triple(Icons.Rounded.Search, strings.search, onSearchClick),
                    Triple(Icons.Rounded.Settings, strings.settingsTitle, onSettingsClick)
                )

                tabs.forEachIndexed { index, (icon, label, onClick) ->
                    val isTabActive = selectedTab == index
                    val itemShape = RoundedCornerShape(25.dp)

                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClick()
                        },
                        shape = itemShape,
                        color = if (isTabActive) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else Color.Transparent,
                        modifier = Modifier
                            .fillMaxHeight()
                            .animateContentSize(
                                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(horizontal = if (isTabActive) 14.dp else 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (isTabActive) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    if (isDark) Color.White.copy(alpha = 0.55f) else MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            AnimatedVisibility(
                                visible = isTabActive,
                                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) + expandHorizontally(
                                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()
                                ),
                                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + shrinkHorizontally(
                                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()
                                )
                            ) {
                                Row {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Clip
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

@Composable
private fun TabDockRow(
    strings: com.aura.reader.ui.theme.Strings,
    textColor: Color,
    iconColor: Color,
    fontWeight: FontWeight
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (slotIndex in 0..2) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val icon = when (slotIndex) {
                        0 -> Icons.AutoMirrored.Rounded.MenuBook
                        1 -> Icons.Rounded.Search
                        else -> Icons.Rounded.Settings
                    }
                    val label = when (slotIndex) {
                        0 -> strings.navMyBooks
                        1 -> strings.search
                        else -> strings.settingsTitle
                    }

                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = iconColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        fontWeight = fontWeight,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Circular Liquid Glass action button (+ icon) positioned next to the navigation island.
 */
/**
 * Circular Liquid Glass action button (+ icon) positioned next to the navigation island.
 * Styled with identical glass material DNA as the navigation dock and capsule pill.
 * A centered, bounded press response keeps the plus inside its glass circle.
 */
@Composable
fun FloatingAddGlassButton(
    onClick: () -> Unit,
    isDark: Boolean = false,
    isGlass: Boolean = true,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val shape = CircleShape
    val hazeState = LocalHazeState.current

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val containerScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 650f),
        label = "addButtonScale"
    )
    val expansionProgress by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 650f),
        label = "addButtonPress"
    )

    if (isGlass) {
        val isAmoled = isDark && MaterialTheme.colorScheme.background == Color.Black
        // Exact same dock glass styling as FloatingNavigationIsland (Haze 2.3 hazeGlass + rim/edge)
        val dockBgColor = liquidGlassContainerFill(
            isDark = isDark,
            isAmoled = isAmoled,
            hasHaze = hazeState != null
        )
        val dockBorderColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
        val glassModifier = if (hazeState != null) {
            Modifier.hazeGlass(
                input = HazeInput.Sources(hazeState),
                style = GlassStyle {
                    shape(ContinuousRoundedCornerShape(30.dp))
                    tint(dockBgColor)
                    fallbackColor(dockBgColor)
                    rimHighlight(
                        intensity = if (isDark) 0.55f else 0.7f,
                        width = 1.dp,
                        sides = 0.35f
                    )
                    edgeOutline(
                        color = dockBorderColor,
                        width = 0.6.dp
                    )
                }
            )
        } else {
            Modifier
                .clip(shape)
                .background(dockBgColor)
                .border(
                    width = 0.6.dp,
                    color = dockBorderColor,
                    shape = shape
                )
        }

        // Exact same inner pill styling as the sliding tablet in the dock
        val pillBgColor = if (isDark) {
            if (isAmoled) Color(0x10FFFFFF) else Color(0x0EFFFFFF)
        } else {
            Color(0x08000000)
        }
        val borderAlpha = if (isDark) {
            0.05f + 0.22f * expansionProgress
        } else {
            0.04f + 0.16f * expansionProgress
        }
        val pillBorderColor = if (isDark) {
            Color.White.copy(alpha = borderAlpha)
        } else {
            Color.Black.copy(alpha = borderAlpha)
        }
        val borderWidthDp = (0.5f + 0.4f * expansionProgress).dp

        // Outer anchored glass vessel (matches 60dp height of FloatingNavigationIsland)
        Box(
            modifier = modifier
                .then(
                    if (!isDark) {
                        Modifier.shadow(
                            elevation = 8.dp,
                            shape = shape,
                            clip = false,
                            ambientColor = Color.Black.copy(alpha = 0.06f),
                            spotColor = Color.Black.copy(alpha = 0.08f)
                        )
                    } else Modifier
                )
                .size(60.dp)
                .graphicsLayer {
                    scaleX = containerScale
                    scaleY = containerScale
                }
                .then(glassModifier)
                .clip(shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            // A centered press response always fits inside the 60dp glass circle.
            val pillSize = (46 + 6 * expansionProgress).dp
            Box(
                modifier = Modifier
                    .size(pillSize)
                    .clip(CircleShape)
                    .background(pillBgColor)
                    .border(
                        width = borderWidthDp,
                        color = pillBorderColor,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = LocalAppStrings.current.addBooks,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    } else {
        // MATERIAL 3 EXPRESSIVE STYLE
        val m3AddBorder = BorderStroke(
            1.dp,
            if (isDark) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.50f)
        )
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            border = m3AddBorder,
            shadowElevation = if (isDark) 0.dp else 6.dp,
            interactionSource = interactionSource,
            modifier = modifier
                .size(60.dp)
                .graphicsLayer {
                    scaleX = containerScale
                    scaleY = containerScale
                }
                .clip(CircleShape)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = LocalAppStrings.current.addBooks,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

/**
 * Frosted Glass Filter Chip matching iOS Liquid Glass or Material 3 Expressive Filter Chip.
 *
 * Follows Material 3 Expressive specifications (https://m3.material.io/components/chips/overview):
 * - 36.dp height with 16.dp squircle corner radius.
 * - Dynamic selected state container (secondaryContainer) vs unselected (surfaceContainerLow + outlineVariant).
 * - Smooth animated checkmark on selection.
 * - Strict corner clipping so ripple/indication never bleeds out as a rectangle.
 */
@Composable
fun LiquidGlassFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    isGlass: Boolean = true,
    isDark: Boolean = isSystemInDarkTheme(),
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    if (isGlass) {
        val primaryColor = MaterialTheme.colorScheme.primary
        val bg = if (selected) {
            primaryColor.copy(alpha = if (isDark) 0.28f else 0.18f)
        } else {
            if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f)
        }
        val borderColor = if (selected) {
            primaryColor.copy(alpha = 0.75f)
        } else {
            if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
        }
        val shape = ContinuousRoundedCornerShape(14.dp)

        Box(
            modifier = modifier
                .height(36.dp)
                .clip(shape)
                .background(bg)
                .border(
                    width = 0.5.dp,
                    color = borderColor,
                    shape = shape
                )
                .clip(shape)
                .expressiveClickable(scaleDown = 0.94f, onClick = onClick)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (leadingIcon != null) {
                    leadingIcon()
                }
                CompositionLocalProvider(
                    LocalTextStyle provides MaterialTheme.typography.labelLarge
                ) {
                    label()
                }
                if (trailingIcon != null) {
                    trailingIcon()
                }
            }
        }
    } else {
        val chipShape = RoundedCornerShape(16.dp)
        val containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
        val labelColor = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
        val border = if (!selected) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)) else null

        Surface(
            onClick = onClick,
            shape = chipShape,
            color = containerColor,
            border = border,
            modifier = modifier
                .height(36.dp)
                .clip(chipShape)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (leadingIcon != null) {
                    leadingIcon()
                } else {
                    AnimatedVisibility(
                        visible = selected,
                        enter = expandHorizontally() + fadeIn(),
                        exit = shrinkHorizontally() + fadeOut()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = labelColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                CompositionLocalProvider(
                    LocalContentColor provides labelColor,
                    LocalTextStyle provides MaterialTheme.typography.labelLarge
                ) {
                    label()
                }
                if (trailingIcon != null) {
                    trailingIcon()
                }
            }
        }
    }
}


/**
 * Liquid Glass toggle switch adapted from Kyant0/AndroidLiquidGlass's `LiquidToggle`:
 * - Exact 64×28dp capsule track and 40×24dp resting pill thumb (20dp travel).
 * - Immediate damped press lift (`scale` up to `1.5×` with asymmetric `scaleX`/`scaleY` springs)
 *   that stays lifted until the thumb reaches its destination — even on quick taps or row toggles.
 * - Velocity-driven horizontal stretch / vertical squash during slides.
 * - Continuous track color interpolation (`lerp` with thumb fraction).
 * - Crystal-clear AGSL Snell lens refraction (API 33+) with ambient specular rim and inner shadow.
 */
@Composable
fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    useDynamicColor: Boolean = LocalMaterialYouEnabled.current
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val latestChecked by rememberUpdatedState(checked)
    val latestOnCheckedChange by rememberUpdatedState(onCheckedChange)
    val latestEnabled by rememberUpdatedState(enabled)

    val outerWidth = 76.dp
    val outerHeight = 44.dp
    val trackWidth = 64.dp
    val trackHeight = 28.dp
    val thumbWidth = 40.dp
    val thumbHeight = 24.dp
    val dragWidthDp = 20.dp // 64 - 4 - 40
    val dragWidthPx = with(density) { dragWidthDp.toPx() }
    val outerWidthPx = with(density) { outerWidth.toPx() }
    val outerHeightPx = with(density) { outerHeight.toPx() }
    val thumbWidthPx = with(density) { thumbWidth.toPx() }
    val thumbHeightPx = with(density) { thumbHeight.toPx() }
    val trackShape = RoundedCornerShape(percent = 50)
    val thumbShape = RoundedCornerShape(percent = 50)

    var didDrag by remember { mutableStateOf(false) }
    var fraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }
    var lastHapticOn by remember { mutableStateOf(checked) }

    val dampedDrag = remember(animationScope) {
        SwitchDampedDragAnimation(
            animationScope = animationScope,
            initialValue = if (checked) 1f else 0f,
            valueRange = 0f..1f,
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.5f,
            onDragStarted = {
                didDrag = false
                lastHapticOn = fraction >= 0.5f
            },
            onDragStopped = {
                if (!latestEnabled) return@SwitchDampedDragAnimation
                if (didDrag) {
                    val next = targetValue >= 0.5f
                    fraction = if (next) 1f else 0f
                    if (next != latestChecked) {
                        latestOnCheckedChange(next)
                    }
                    didDrag = false
                } else {
                    val next = !latestChecked
                    fraction = if (next) 1f else 0f
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestOnCheckedChange(next)
                }
            },
            onDrag = { dragAmount ->
                if (!latestEnabled) return@SwitchDampedDragAnimation
                if (!didDrag && abs(dragAmount.x) > 0f) {
                    didDrag = true
                }
                val delta = dragAmount.x / dragWidthPx
                fraction = if (isLtr) {
                    (fraction + delta).coerceIn(0f, 1f)
                } else {
                    (fraction - delta).coerceIn(0f, 1f)
                }
                val nowOn = fraction >= 0.5f
                if (nowOn != lastHapticOn) {
                    lastHapticOn = nowOn
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
        )
    }

    LaunchedEffect(dampedDrag) {
        snapshotFlow { fraction }
            .collectLatest { value ->
                dampedDrag.updateValue(value)
            }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { latestChecked }
            .collectLatest { isSelected ->
                val target = if (isSelected) 1f else 0f
                if (target != fraction) {
                    fraction = target
                    dampedDrag.animateToValue(target)
                }
            }
    }

    val offTrackColor = if (isDark) Color(0x5C787880) else Color(0x33787878)
    val onTrackColor = if (useDynamicColor) {
        if (isDark) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary
    } else {
        if (isDark) Color(0xFF30D158) else Color(0xFF34C759)
    }

    val pos = dampedDrag.value.coerceIn(0f, 1f)
    val press = dampedDrag.pressProgress.coerceIn(0f, 1f)
    val velocityFactor = dampedDrag.velocity / 50f
    val thumbScaleX = dampedDrag.scaleX / (1f - (velocityFactor * 0.75f).coerceIn(-0.2f, 0.2f))
    val thumbScaleY = dampedDrag.scaleY * (1f - (velocityFactor * 0.25f).coerceIn(-0.2f, 0.2f))
    val thumbOffsetX = if (isLtr) (pos - 0.5f) * dragWidthPx else (0.5f - pos) * dragWidthPx

    Box(
        modifier = modifier
            .size(width = outerWidth, height = outerHeight)
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
            .semantics { role = Role.Switch }
            .then(if (enabled) dampedDrag.modifier else Modifier),
        contentAlignment = Alignment.Center
    ) {
        // 1. Track: continuous color lerp + Snell refraction synced directly to the live lens scale & offset
        Box(
            modifier = Modifier
                .fillMaxSize()
                .liquidRefraction(
                    centerPx = Offset(outerWidthPx * 0.5f + thumbOffsetX, outerHeightPx * 0.5f),
                    sizePx = Size(thumbWidthPx * thumbScaleX, thumbHeightPx * thumbScaleY),
                    radiusPx = thumbHeightPx * thumbScaleY * 0.5f,
                    refractiveIndex = 1f + 0.42f * press,
                    refractionWidthPx = thumbHeightPx * thumbScaleY * 0.46f,
                    intensity = press,
                    blurRadiusPx = 0f
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(width = trackWidth, height = trackHeight)
                    .clip(trackShape)
                    .drawBehind {
                        drawRect(lerp(offTrackColor, onTrackColor, pos))
                    }
            )
        }

        // 2. Thumb: Kyant0-style liquid droplet — instant lift, squash/stretch, clear refracted lens
        Box(
            modifier = Modifier
                .size(width = thumbWidth, height = thumbHeight)
                .graphicsLayer {
                    translationX = thumbOffsetX
                    scaleX = thumbScaleX
                    scaleY = thumbScaleY
                    shadowElevation = with(density) { (4.dp * (1f + press * 0.6f)).toPx() }
                    shape = thumbShape
                    clip = false
                    ambientShadowColor = Color.Black.copy(alpha = 0.08f + 0.14f * press)
                    spotShadowColor = Color.Black.copy(alpha = 0.10f + 0.18f * press)
                }
                .clip(thumbShape)
        ) {
            // Solid white core fading smoothly out as the pill turns into a clear glass lens
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(Color.White.copy(alpha = (1f - press).coerceIn(0f, 1f)))
                    }
            )

            // Frosted edge blur fading down to 0 as press progresses so refraction turns razor-sharp
            if (press > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = press }
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.White.copy(alpha = 0.24f),
                                    0.35f to Color.White.copy(alpha = 0.02f),
                                    0.72f to Color.Black.copy(alpha = 0.05f),
                                    1.0f to Color.White.copy(alpha = 0.18f)
                                )
                            )
                        )
                        // Subtle inner shadow + ambient specular rim highlight (matching Highlight.Ambient + InnerShadow)
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.85f),
                                    Color.White.copy(alpha = 0.20f),
                                    Color.Black.copy(alpha = 0.10f),
                                    Color.White.copy(alpha = 0.55f)
                                )
                            ),
                            shape = thumbShape
                        )
                )
            }
        }
    }
}

private class SwitchDampedDragAnimation(
    private val animationScope: kotlinx.coroutines.CoroutineScope,
    initialValue: Float,
    private val valueRange: ClosedFloatingPointRange<Float>,
    visibilityThreshold: Float,
    private val initialScale: Float,
    private val pressedScale: Float,
    private val onDragStarted: SwitchDampedDragAnimation.(Offset) -> Unit,
    private val onDragStopped: SwitchDampedDragAnimation.() -> Unit,
    private val onDrag: SwitchDampedDragAnimation.(Offset) -> Unit
) {
    private val valueAnimationSpec = spring(dampingRatio = 1f, stiffness = 1000f, visibilityThreshold = visibilityThreshold)
    private val velocityAnimationSpec = spring(dampingRatio = 0.5f, stiffness = 300f, visibilityThreshold = visibilityThreshold * 10f)
    private val pressProgressAnimationSpec = spring(dampingRatio = 1f, stiffness = 1000f, visibilityThreshold = 0.001f)
    private val scaleXAnimationSpec = spring(dampingRatio = 0.6f, stiffness = 250f, visibilityThreshold = 0.001f)
    private val scaleYAnimationSpec = spring(dampingRatio = 0.7f, stiffness = 250f, visibilityThreshold = 0.001f)

    private val valueAnimation = Animatable(initialValue, visibilityThreshold)
    private val velocityAnimation = Animatable(0f, 5f)
    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val scaleXAnimation = Animatable(initialScale, 0.001f)
    private val scaleYAnimation = Animatable(initialScale, 0.001f)

    private val mutatorMutex = MutatorMutex()
    private val velocityTracker = VelocityTracker()

    val value: Float get() = valueAnimation.value
    val targetValue: Float get() = valueAnimation.targetValue
    val pressProgress: Float get() = pressProgressAnimation.value
    val scaleX: Float get() = scaleXAnimation.value
    val scaleY: Float get() = scaleYAnimation.value
    val velocity: Float get() = velocityAnimation.value

    val modifier: Modifier = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val pointerId = down.id
            var lastPosition = down.position
            onDragStarted(down.position)
            press()

            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                    if (change.isConsumed) break
                    if (!change.pressed) {
                        change.consume()
                        break
                    }
                    val dragAmount = change.position - lastPosition
                    lastPosition = change.position
                    onDrag(dragAmount)
                    change.consume()
                }
            } finally {
                onDragStopped()
                release()
            }
        }
    }

    fun press() {
        velocityTracker.resetTracking()
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
            launch { scaleXAnimation.animateTo(pressedScale, scaleXAnimationSpec) }
            launch { scaleYAnimation.animateTo(pressedScale, scaleYAnimationSpec) }
        }
    }

    fun release() {
        animationScope.launch {
            withFrameNanos { }
            if (value != targetValue) {
                val threshold = (valueRange.endInclusive - valueRange.start) * 0.025f
                snapshotFlow { valueAnimation.value }
                    .filter { abs(it - valueAnimation.targetValue) < threshold }
                    .first()
            }
            launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
            launch { scaleXAnimation.animateTo(initialScale, scaleXAnimationSpec) }
            launch { scaleYAnimation.animateTo(initialScale, scaleYAnimationSpec) }
        }
    }

    fun updateValue(newValue: Float) {
        val target = newValue.coerceIn(valueRange)
        animationScope.launch {
            valueAnimation.animateTo(target, valueAnimationSpec) {
                updateVelocity()
            }
        }
    }

    fun animateToValue(newValue: Float) {
        animationScope.launch {
            mutatorMutex.mutate {
                press()
                val target = newValue.coerceIn(valueRange)
                launch { valueAnimation.animateTo(target, valueAnimationSpec) }
                if (velocity != 0f) {
                    launch { velocityAnimation.animateTo(0f, velocityAnimationSpec) }
                }
                release()
            }
        }
    }

    private fun updateVelocity() {
        velocityTracker.addPosition(SystemClock.uptimeMillis(), Offset(value, 0f))
        val targetVelocity = velocityTracker.calculateVelocity().x /
            (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
        animationScope.launch {
            velocityAnimation.animateTo(targetVelocity, velocityAnimationSpec)
        }
    }
}
/**
 * Card surface that adapts between Material 3 container and iOS Liquid Glass.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    isGlass: Boolean = false,
    isDark: Boolean = isSystemInDarkTheme(),
    clarity: Float = 0.85f,
    shape: Shape = ContinuousRoundedCornerShape(24.dp),
    content: @Composable () -> Unit
) {
    if (isGlass) {
        LiquidGlassSurface(
            modifier = modifier,
            shape = shape,
            clarity = clarity,
            isDark = isDark,
            content = content
        )
    } else {
        Card(
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            )
        ) {
            content()
        }
    }
}

/**
 * Authentic Liquid Glass Menu Container.
 * Renders in-window directly on top of hazeSource, applying genuine 24.dp Haze blur
 * identical to ReaderTopBar and ReaderBottomBar.
 */
@Composable
fun LiquidGlassMenuContainer(
    isGlass: Boolean,
    isDark: Boolean,
    isSepia: Boolean = MaterialTheme.colorScheme.background == SepiaBackground,
    hazeState: HazeState? = LocalHazeState.current,
    modifier: Modifier = Modifier,
    shape: Shape = ContinuousRoundedCornerShape(22.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    if (isGlass) {
        val isAmoled = isDark && MaterialTheme.colorScheme.background == Color.Black

        // Elevated frosted glass:
        // Translucent obsidian in dark/amoled so 24dp Haze blur provides a luscious authentic frosted glass look,
        // free of any matte bluish tint or opacity blockage.
        val menuFill = if (hazeState != null) {
            if (isDark) {
                if (isAmoled) Color(0x600A0A0C) else Color(0x52141416)
            } else if (isSepia) {
                Color(0x70EDE5D6)
            } else {
                Color(0x72F8FAFC)
            }
        } else {
            if (isDark) {
                if (isAmoled) Color(0xFA0C0C0C) else Color(0xF5141416)
            } else if (isSepia) {
                Color(0xF5EDE5D6)
            } else {
                Color(0xF5F8FAFC)
            }
        }

        val rimBrush = if (isDark) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.22f),
                    Color.White.copy(alpha = 0.05f)
                )
            )
        } else if (isSepia) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.65f),
                    Color(0xFFD4C8B5).copy(alpha = 0.45f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.85f),
                    Color.Black.copy(alpha = 0.07f)
                )
            )
        }

        val hazeBackdropBg = if (isDark) {
            if (isAmoled) Color.Black else Color(0xFF101114)
        } else if (isSepia) {
            SepiaBackground
        } else {
            Color(0xFFF6F7FA)
        }

        val hazeModifier = if (hazeState != null) {
            Modifier.clip(shape).hazeBlur(
                input = HazeInput.Sources(hazeState),
                style = HazeBlurStyle {
                    blurRadius(24.dp)
                    noiseFactor(0.015f)
                    backgroundColor(hazeBackdropBg)
                }
            )
        } else Modifier

        Box(
            modifier = modifier
                .shadow(
                    elevation = 20.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.40f else 0.10f),
                    spotColor = Color.Black.copy(alpha = if (isDark) 0.60f else 0.18f)
                )
                .clip(shape)
                .then(hazeModifier)
                .background(menuFill)
                .border(
                    width = 0.85.dp,
                    brush = rimBrush,
                    shape = shape
                )
        ) {
            val defaultContentColor = if (isDark) Color(0xFFF6F7F9) else Color(0xFF191B1F)
            CompositionLocalProvider(LocalContentColor provides defaultContentColor) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    content()
                }
            }
        }
    } else {
        Card(
            shape = shape,
            colors = CardDefaults.cardColors(
                containerColor = if (isSepia) {
                    Color(0xFFE6DDCF)
                } else if (isDark) {
                    Color(0xFF1E1E1E)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
            modifier = modifier
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            ) {
                content()
            }
        }
    }
}

/**
 * Liquid Glass Menu Item with crisp typography and tactile ripple.
 */
@Composable
fun LiquidGlassMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    trailingText: String? = null,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    fontWeight: FontWeight = FontWeight.Normal
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Box(modifier = Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                    leadingIcon()
                }
                Spacer(modifier = Modifier.width(14.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = fontWeight,
                color = textColor,
                modifier = Modifier.weight(1f)
            )
            if (trailingIcon != null) {
                Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                    trailingIcon()
                }
            } else if (trailingText != null) {
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
