package com.aura.reader.ui.screens.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Controller allowing external triggers (edge taps, volume keys) to run
 * the same curved paper-turn animation as a manual corner drag.
 */
@Stable
class RealisticCurlController(
    private val scope: CoroutineScope
) {
    internal var activeDirection by mutableIntStateOf(0) // 0 = idle, +1 = forward, -1 = backward
    internal val progress = Animatable(0f)
    internal var fingerYFraction by mutableFloatStateOf(0.72f)
    internal var isAnimating by mutableStateOf(false)

    internal var canGoNext: Boolean = false
    internal var canGoPrev: Boolean = false
    internal var onTurnFinished: ((Int) -> Unit)? = null

    val isCurling: Boolean
        get() = activeDirection != 0

    fun animateForward() {
        if (!canGoNext || isAnimating || activeDirection != 0) return
        scope.launch {
            isAnimating = true
            activeDirection = 1
            fingerYFraction = 0.72f
            progress.snapTo(0f)
            try {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                )
                onTurnFinished?.invoke(1)
            } finally {
                activeDirection = 0
                progress.snapTo(0f)
                isAnimating = false
            }
        }
    }

    fun animateBackward() {
        if (!canGoPrev || isAnimating || activeDirection != 0) return
        scope.launch {
            isAnimating = true
            activeDirection = -1
            fingerYFraction = 0.72f
            progress.snapTo(1f)
            try {
                progress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                )
                onTurnFinished?.invoke(-1)
            } finally {
                activeDirection = 0
                progress.snapTo(0f)
                isAnimating = false
            }
        }
    }
}

@Composable
fun rememberRealisticCurlController(): RealisticCurlController {
    val scope = rememberCoroutineScope()
    return remember(scope) { RealisticCurlController(scope) }
}

/**
 * GPU-accelerated realistic paper page curl host.
 *
 * At rest (`activeDirection == 0`), renders [pageContent] directly with zero extra layers
 * so text selection, long-press dictionary, links, and tap zones work untouched.
 * While dragging or animating, captures the curling page into a [GraphicsLayer], clips
 * the unpeeled front along the dynamic `(x, y)` fold line, renders the mirrored translucent
 * paper back with a 3D cylindrical specular highlight along the crease, and casts a soft
 * directional shadow onto the revealed page underneath.
 */
@Composable
fun RealisticPageCurlHost(
    currentSpread: Int,
    totalSpreads: Int,
    paperColor: Color,
    controller: RealisticCurlController,
    onDragRustle: (progress: Float) -> Unit,
    onCommitSpreadChange: (delta: Int) -> Unit,
    modifier: Modifier = Modifier,
    pageContent: @Composable (spreadIdx: Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    val curlingLayer = rememberGraphicsLayer()
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    val canGoNext = currentSpread < totalSpreads - 1
    val canGoPrev = currentSpread > 0
    controller.canGoNext = canGoNext
    controller.canGoPrev = canGoPrev
    controller.onTurnFinished = onCommitSpreadChange

    val isDarkPaper = paperColor.luminance() < 0.35f
    val backPaperColor = remember(paperColor, isDarkPaper) {
        if (isDarkPaper) {
            // Subtle lighter paper underside on dark/AMOLED so the curled leaf stays legible
            Color(
                red = (paperColor.red + 0.06f).coerceAtMost(1f),
                green = (paperColor.green + 0.06f).coerceAtMost(1f),
                blue = (paperColor.blue + 0.07f).coerceAtMost(1f),
                alpha = 1f
            )
        } else {
            // Subtle warm-shaded paper underside on light/sepia
            Color(
                red = (paperColor.red * 0.95f).coerceIn(0f, 1f),
                green = (paperColor.green * 0.945f).coerceIn(0f, 1f),
                blue = (paperColor.blue * 0.93f).coerceIn(0f, 1f),
                alpha = 1f
            )
        }
    }

    val direction = controller.activeDirection
    val curlProgress = controller.progress.value
    val fingerY = controller.fingerYFraction

    // Determine which spread is underneath and which spread is the curling sheet
    val underneathSpread: Int? = when {
        direction == 1 && canGoNext -> currentSpread + 1
        direction == -1 && canGoPrev -> currentSpread
        else -> null
    }
    val curlingSpread: Int = when {
        direction == -1 && canGoPrev -> currentSpread - 1
        else -> currentSpread
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { viewportSize = it }
            .pointerInput(currentSpread, totalSpreads) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (controller.isAnimating) return@awaitEachGesture

                    val pointerId = down.id
                    val startX = down.position.x
                    val startY = down.position.y
                    var dragDirection = 0
                    var lastRustleProgress = -1f
                    val velocityTracker = VelocityTracker().apply {
                        addPosition(down.uptimeMillis, down.position)
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            velocityTracker.addPosition(change.uptimeMillis, change.position)

                            if (!change.pressed) {
                                if (dragDirection != 0) change.consume()
                                break
                            }

                            val dx = change.position.x - startX
                            val dy = change.position.y - startY

                            if (dragDirection == 0) {
                                if (abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.15f) {
                                    if (dx < 0f && currentSpread < totalSpreads - 1) {
                                        dragDirection = 1
                                        controller.activeDirection = 1
                                        controller.fingerYFraction = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0.08f, 0.92f)
                                        scope.launch { controller.progress.snapTo(0f) }
                                        lastRustleProgress = 0f
                                    } else if (dx > 0f && currentSpread > 0) {
                                        dragDirection = -1
                                        controller.activeDirection = -1
                                        controller.fingerYFraction = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0.08f, 0.92f)
                                        scope.launch { controller.progress.snapTo(1f) }
                                        lastRustleProgress = 1f
                                    } else {
                                        // At book edge with no page in that direction
                                        break
                                    }
                                } else if (abs(dy) > touchSlop * 1.5f) {
                                    // Vertical gesture — leave it untouched
                                    break
                                }
                            }

                            if (dragDirection != 0) {
                                change.consume()
                                val w = size.width.coerceAtLeast(1).toFloat()
                                val h = size.height.coerceAtLeast(1).toFloat()
                                val dragSpan = w * 0.85f
                                val nextProgress = if (dragDirection == 1) {
                                    (-dx / dragSpan).coerceIn(0f, 1f)
                                } else {
                                    (1f - dx / dragSpan).coerceIn(0f, 1f)
                                }
                                // Gently follow vertical finger motion without harsh jumps
                                val targetY = (change.position.y / h).coerceIn(0.08f, 0.92f)
                                controller.fingerYFraction = controller.fingerYFraction * 0.72f + targetY * 0.28f
                                scope.launch { controller.progress.snapTo(nextProgress) }

                                if (abs(nextProgress - lastRustleProgress) >= 0.09f) {
                                    onDragRustle(nextProgress)
                                    lastRustleProgress = nextProgress
                                }
                            }
                        }
                    } finally {
                        if (dragDirection != 0) {
                            val vx = velocityTracker.calculateVelocity().x
                            val curP = controller.progress.value
                            val shouldComplete = if (dragDirection == 1) {
                                curP > 0.28f || vx < -520f
                            } else {
                                curP < 0.72f || vx > 520f
                            }
                            val targetP = when {
                                dragDirection == 1 && shouldComplete -> 1f
                                dragDirection == 1 -> 0f
                                shouldComplete -> 0f
                                else -> 1f
                            }
                            val remaining = abs(targetP - curP)
                            val durationMs = (160 + (remaining * 210f).roundToInt()).coerceIn(140, 360)
                            val committedDelta = if (shouldComplete) dragDirection else 0

                            scope.launch {
                                controller.isAnimating = true
                                try {
                                    controller.progress.animateTo(
                                        targetValue = targetP,
                                        animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
                                    )
                                    if (committedDelta != 0) {
                                        onCommitSpreadChange(committedDelta)
                                    }
                                } finally {
                                    controller.activeDirection = 0
                                    controller.progress.snapTo(0f)
                                    controller.isAnimating = false
                                }
                            }
                        }
                    }
                }
            }
    ) {
        // 1. Revealed page underneath (only composed while curling)
        if (underneathSpread != null && direction != 0) {
            Box(modifier = Modifier.fillMaxSize()) {
                pageContent(underneathSpread)
            }
        }

        // 2. Curling page (at rest, renders directly with zero curl overhead)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (direction == 0 || size.width <= 1f || size.height <= 1f) {
                        drawContent()
                        return@drawWithContent
                    }

                    // Capture the curling page into the GPU GraphicsLayer
                    curlingLayer.record {
                        this@drawWithContent.drawContent()
                    }

                    val w = size.width
                    val h = size.height
                    val p = curlProgress.coerceIn(0f, 1f)
                    val curveEnvelope = sin(p * PI).toFloat().coerceIn(0f, 1f)

                    // Fold line A(topX, 0) -> B(bottomX, h)
                    val foldCenterX = w * (1f - p)
                    val tilt = (fingerY - 0.5f) * w * 0.54f * curveEnvelope
                    val topX = foldCenterX + tilt
                    val bottomX = foldCenterX - tilt

                    val ax = topX
                    val ay = 0f
                    val dx = bottomX - topX
                    val dy = h
                    val len = hypot(dx, dy).coerceAtLeast(1f)
                    // Unit normal pointing RIGHT (toward the peeled-off side)
                    val nx = dy / len
                    val ny = -dx / len

                    val screenRect = listOf(
                        Offset(0f, 0f),
                        Offset(w, 0f),
                        Offset(w, h),
                        Offset(0f, h)
                    )

                    val frontPoly = clipPolygonHalfPlane(screenRect, ax, ay, nx, ny, keepPositive = false)
                    val peeledPoly = clipPolygonHalfPlane(screenRect, ax, ay, nx, ny, keepPositive = true)

                    // A. Cast shadow onto the revealed page to the right of the fold line
                    if (peeledPoly.size >= 3 && curveEnvelope > 0.01f) {
                        val castWidth = 46.dp.toPx() * (0.45f + 0.55f * curveEnvelope)
                        val castAlpha = (if (isDarkPaper) 0.44f else 0.28f) * curveEnvelope
                        val midX = (topX + bottomX) * 0.5f
                        val midY = h * 0.5f
                        val peeledPath = polygonToPath(peeledPoly)
                        clipPath(peeledPath) {
                            drawRect(
                                brush = Brush.linearGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Black.copy(alpha = castAlpha),
                                        0.38f to Color.Black.copy(alpha = castAlpha * 0.35f),
                                        1.0f to Color.Transparent
                                    ),
                                    start = Offset(midX, midY),
                                    end = Offset(midX + nx * castWidth, midY + ny * castWidth)
                                )
                            )
                        }
                    }

                    // B. Unpeeled front of the curling page (left of fold line)
                    if (frontPoly.size >= 3) {
                        val frontPath = polygonToPath(frontPoly)
                        clipPath(frontPath) {
                            drawLayer(curlingLayer)
                            // Subtle inward shading near the crease
                            if (curveEnvelope > 0.01f) {
                                val innerWidth = 22.dp.toPx()
                                val midX = (topX + bottomX) * 0.5f
                                val midY = h * 0.5f
                                val creaseAlpha = (if (isDarkPaper) 0.20f else 0.08f) * curveEnvelope
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = creaseAlpha),
                                            Color.Transparent
                                        ),
                                        start = Offset(midX, midY),
                                        end = Offset(midX - nx * innerWidth, midY - ny * innerWidth)
                                    )
                                )
                            }
                        }
                    }

                    // C. Curled-over back flap (reflected across fold line A->B)
                    if (peeledPoly.size >= 3) {
                        val backPoly = peeledPoly.map { pt ->
                            val sd = (pt.x - ax) * nx + (pt.y - ay) * ny
                            Offset(pt.x - 2f * sd * nx, pt.y - 2f * sd * ny)
                        }
                        val backPath = polygonToPath(backPoly)

                        // Soft outer drop shadow of the flap onto the front page
                        if (curveEnvelope > 0.02f) {
                            val shadowShift = 5.dp.toPx() * curveEnvelope
                            val shadowPath = polygonToPath(
                                backPoly.map { Offset(it.x - nx * shadowShift, it.y - ny * shadowShift) }
                            )
                            drawPath(
                                path = shadowPath,
                                color = Color.Black.copy(alpha = (if (isDarkPaper) 0.26f else 0.11f) * curveEnvelope)
                            )
                        }

                        clipPath(backPath) {
                            // 1. Opaque paper underside
                            drawRect(color = backPaperColor)

                            // 2. Mirrored faint bleed-through of the front page text
                            val reflectMatrix = buildReflectionMatrix(ax, ay, nx, ny)
                            val prevAlpha = curlingLayer.alpha
                            curlingLayer.alpha = if (isDarkPaper) 0.16f else 0.20f
                            withTransform({ transform(reflectMatrix) }) {
                                drawLayer(curlingLayer)
                            }
                            curlingLayer.alpha = prevAlpha

                            // 3. 3D cylindrical roll highlight & shading along the spine of the fold
                            val cylinderWidth = 58.dp.toPx().coerceAtMost(w * 0.45f)
                            val midX = (topX + bottomX) * 0.5f
                            val midY = h * 0.5f
                            val highlightAlpha = (if (isDarkPaper) 0.15f else 0.46f) * (0.4f + 0.6f * curveEnvelope)
                            val creaseDark = (if (isDarkPaper) 0.34f else 0.18f) * (0.4f + 0.6f * curveEnvelope)
                            drawRect(
                                brush = Brush.linearGradient(
                                    colorStops = arrayOf(
                                        0.00f to Color.Black.copy(alpha = creaseDark),
                                        0.20f to Color.White.copy(alpha = highlightAlpha),
                                        0.55f to Color.Black.copy(alpha = creaseDark * 0.55f),
                                        1.00f to Color.Black.copy(alpha = creaseDark * 0.12f)
                                    ),
                                    start = Offset(midX, midY),
                                    end = Offset(midX - nx * cylinderWidth, midY - ny * cylinderWidth)
                                )
                            )
                        }
                    }
                }
        ) {
            pageContent(curlingSpread)
        }
    }
}

/**
 * Sutherland-Hodgman polygon clipping against the half-plane defined by point `(ax, ay)`
 * and outward normal `(nx, ny)`.
 */
private fun clipPolygonHalfPlane(
    poly: List<Offset>,
    ax: Float,
    ay: Float,
    nx: Float,
    ny: Float,
    keepPositive: Boolean
): List<Offset> {
    if (poly.isEmpty()) return emptyList()
    val output = ArrayList<Offset>(poly.size + 2)
    fun dist(p: Offset): Float = (p.x - ax) * nx + (p.y - ay) * ny
    fun isInside(d: Float): Boolean = if (keepPositive) d >= 0f else d <= 0f

    var prev = poly.last()
    var prevDist = dist(prev)
    var prevInside = isInside(prevDist)

    for (curr in poly) {
        val currDist = dist(curr)
        val currInside = isInside(currDist)

        if (currInside != prevInside) {
            val denom = (prevDist - currDist)
            if (abs(denom) > 1e-5f) {
                val t = (prevDist / denom).coerceIn(0f, 1f)
                output.add(
                    Offset(
                        x = prev.x + t * (curr.x - prev.x),
                        y = prev.y + t * (curr.y - prev.y)
                    )
                )
            }
        }
        if (currInside) {
            output.add(curr)
        }
        prev = curr
        prevDist = currDist
        prevInside = currInside
    }
    return output
}

private fun polygonToPath(poly: List<Offset>): Path = Path().apply {
    if (poly.isNotEmpty()) {
        moveTo(poly[0].x, poly[0].y)
        for (i in 1 until poly.size) {
            lineTo(poly[i].x, poly[i].y)
        }
        close()
    }
}

/**
 * Exact 2D Householder reflection matrix across the line through `(ax, ay)` with unit normal `(nx, ny)`.
 */
private fun buildReflectionMatrix(ax: Float, ay: Float, nx: Float, ny: Float): Matrix {
    val dot = ax * nx + ay * ny
    val m = Matrix()
    // Compose Matrix is column-major (values[col * 4 + row])
    m.values[0] = 1f - 2f * nx * nx
    m.values[1] = -2f * nx * ny
    m.values[4] = -2f * nx * ny
    m.values[5] = 1f - 2f * ny * ny
    m.values[12] = 2f * dot * nx
    m.values[13] = 2f * dot * ny
    return m
}
