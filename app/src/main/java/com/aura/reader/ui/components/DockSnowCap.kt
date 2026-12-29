package com.aura.reader.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aura.reader.data.model.LocalHolidaySeason
import com.aura.reader.ui.theme.LocalEInkMode
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Pure heightfield model ported from Mornye v5.6.0's `holiday_snow.dart` (`_Drift`):
 * stores snow depth along the top edge of a rounded pill, naturally curving down
 * along the corner radius and tapering smoothly to zero before the rounded ends.
 */
internal class SnowDriftModel(
    val stepPx: Float,
    val deepestPx: Float,
    val cornerRadiusPx: Float,
    val widthPx: Float
) {
    private val count = max(0, (widthPx / stepPx).toInt())
    val depths = FloatArray(count)

    val length: Int get() = depths.size
    val isEmpty: Boolean get() = depths.all { it <= THIN_FRACTION * deepestPx }

    fun xAt(index: Int): Float = (index + 0.5f) * stepPx

    /** How far the rounded corner drops below the flat top edge at [x]. */
    fun fallAt(x: Float): Float {
        val edge = min(x, widthPx - x)
        if (edge >= cornerRadiusPx) return 0f
        val across = cornerRadiusPx - edge
        val under = max(0f, cornerRadiusPx * cornerRadiusPx - across * across)
        return cornerRadiusPx - sqrt(under)
    }

    /** Natural uneven snow depth ceiling at [x], smoothly tapering to 0 at rounded ends. */
    fun roomAt(x: Float, density: Float = 1f): Float {
        val edge = min(x, widthPx - x)
        val t = ((edge - cornerRadiusPx * 0.35f) / (cornerRadiusPx * 1.1f)).coerceIn(0f, 1f)
        val smooth = t * t * (3f - 2f * t)
        val xDp = x / density.coerceAtLeast(0.5f)
        val lumps = (
            0.62 +
                0.20 * sin(xDp / 23.0 + 1.3) +
                0.12 * sin(xDp / 9.5 + 4.1) +
                0.06 * sin(xDp / 41.0 + 0.4)
            ).toFloat()
        return deepestPx * lumps * smooth
    }

    /** Populates a full natural snow bank along the ledge. */
    fun fillNatural(density: Float = 1f, fraction: Float = 1f) {
        for (i in 0 until count) {
            depths[i] = roomAt(xAt(i), density) * fraction.coerceIn(0f, 1f)
        }
    }

    /** Gently regrows missing snow back toward the natural ceiling. */
    fun regrowStep(density: Float = 1f, stepFraction: Float = 0.14f): Boolean {
        var changed = false
        for (i in 0 until count) {
            val target = roomAt(xAt(i), density)
            if (depths[i] < target) {
                depths[i] = min(target, depths[i] + target * stepFraction)
                changed = true
            }
        }
        return changed
    }

    /**
     * Clears snow within [reachPx] of finger position [atX], feathering the rim,
     * and returns clump spawn origins in dock-local coordinates.
     */
    fun sweepWithClumps(atX: Float, reachPx: Float): List<Offset> {
        val clumps = ArrayList<Offset>()
        for (i in 0 until count) {
            val d = depths[i]
            if (d <= 0f) continue
            val x = xAt(i)
            val away = abs(x - atX) / reachPx.coerceAtLeast(1f)
            val keep = ((away - 0.7f) / 0.3f).coerceIn(0f, 1f)
            val taken = d * (1f - keep)
            if (taken > 0.08f) {
                depths[i] = (d - taken).let { if (it < 0.05f) 0f else it }
                val lumpCount = ((taken / (deepestPx * 0.55f)).toInt()).coerceAtLeast(1)
                for (l in 0 until lumpCount) {
                    clumps.add(Offset(x, fallAt(x) - taken * (l + 0.5f) / 2f))
                }
            }
        }
        return clumps
    }

    fun sweep(atX: Float, reachPx: Float): Boolean =
        sweepWithClumps(atX, reachPx).isNotEmpty()

    companion object {
        const val THIN_FRACTION = 0.05f
    }
}

private class SweptSnowClump(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    var age: Float = 0f
)

/** Backwards-compatible pure helper kept for unit tests. */
internal fun brushSnowAmount(currentAmount: Float, dragDeltaPx: Float): Float =
    (currentAmount - abs(dragDeltaPx) / 140f).coerceIn(0f, 1f)

/**
 * Port of Mornye v5.6.0's `SnowLedge` + `_Drift` + `_Swept` clumps.
 * - Activates for ALL winter seasons (`season.isWinterSeason`: New Year, Old New Year, both Christmases).
 * - Uses a non-consuming `PointerEventPass.Initial` listener so horizontal brushing never steals taps
 *   or Liquid Glass pill slider drags.
 * - Spawns gravity-driven falling snow clumps whenever snow is swept off the ledge.
 */
@Composable
fun SnowLedgeDockWrapper(
    cornerRadius: Dp,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val season = LocalHolidaySeason.current
    val isEInk = LocalEInkMode.current
    val motionTier = LocalDeviceMotionTier.current

    if (!season.isWinterSeason || isEInk || !motionTier.atLeast(DeviceMotionTier.MID)) {
        Box(modifier = modifier) { content() }
        return
    }

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val deepestDp = 7.dp
    val stepPx = with(density) { 3.dp.toPx() }
    val deepestPx = with(density) { deepestDp.toPx() }
    val radiusPx = with(density) { cornerRadius.toPx() }
    val reachPx = with(density) { 34.dp.toPx() }
    val restOverlapPx = with(density) { 1.2.dp.toPx() }
    val gravityPx = with(density) { 420.dp.toPx() }
    val slopPx = with(density) { 10.dp.toPx() }

    var dockWidthPx by remember { mutableIntStateOf(0) }
    var repaintTick by remember { mutableIntStateOf(0) }
    var drift by remember { mutableStateOf<SnowDriftModel?>(null) }
    val clumps = remember { mutableStateListOf<SweptSnowClump>() }

    LaunchedEffect(dockWidthPx, radiusPx) {
        if (dockWidthPx > 0) {
            val model = SnowDriftModel(
                stepPx = stepPx,
                deepestPx = deepestPx,
                cornerRadiusPx = radiusPx,
                widthPx = dockWidthPx.toFloat()
            )
            model.fillNatural(density = density.density)
            drift = model
            repaintTick++
        }
    }

    // Advance swept snow clumps while any are falling
    LaunchedEffect(clumps.isNotEmpty()) {
        if (clumps.isEmpty()) return@LaunchedEffect
        var lastNanos = 0L
        while (clumps.isNotEmpty()) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1e9f).coerceIn(0f, 0.05f)
                lastNanos = nanos
                val iter = clumps.listIterator()
                while (iter.hasNext()) {
                    val c = iter.next()
                    c.age += dt
                    c.vy += gravityPx * dt
                    c.x += c.vx * dt
                    c.y += c.vy * dt
                    if (c.age > 0.9f) {
                        iter.remove()
                    }
                }
                repaintTick++
            }
        }
    }

    // Gently regrow swept snow over time
    LaunchedEffect(drift) {
        val model = drift ?: return@LaunchedEffect
        while (true) {
            delay(8_000L)
            if (model.regrowStep(density = density.density, stepFraction = 0.22f)) {
                repaintTick++
            }
        }
    }

    val bankColor = if (isDark) {
        scheme.onSurface.copy(alpha = 0.92f)
    } else {
        scheme.surfaceContainerLowest.copy(alpha = 0.97f)
    }
    val rimColor = if (isDark) null else scheme.outline.copy(alpha = 0.28f)

    Box(
        modifier = modifier
            .onSizeChanged { dockWidthPx = it.width }
            // Non-consuming initial-pass listener mirrors Flutter's Listener so dock taps/drags stay intact
            .pointerInput(drift) {
                val model = drift ?: return@pointerInput
                awaitPointerEventScope {
                    var startX = 0f
                    var lastX = 0f
                    var movedEnough = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        if (!change.pressed) {
                            movedEnough = false
                            continue
                        }
                        if (change.previousPressed.not()) {
                            startX = change.position.x
                            lastX = startX
                            movedEnough = false
                        } else {
                            val x = change.position.x
                            val dx = x - lastX
                            lastX = x
                            if (!movedEnough && abs(x - startX) >= slopPx) {
                                movedEnough = true
                            }
                            if (movedEnough && !model.isEmpty) {
                                val spawned = model.sweepWithClumps(atX = x, reachPx = reachPx)
                                if (spawned.isNotEmpty()) {
                                    val push = (if (dx >= 0f) 1f else -1f) * with(density) { 55.dp.toPx() }
                                    for (pt in spawned.take(10)) {
                                        clumps.add(
                                            SweptSnowClump(
                                                x = pt.x,
                                                y = pt.y + deepestPx,
                                                vx = push + (Random.nextFloat() - 0.5f) * with(density) { 40.dp.toPx() },
                                                vy = -with(density) { (18f + Random.nextFloat() * 28f).dp.toPx() },
                                                radius = with(density) { (1.8f + Random.nextFloat() * 2.2f).dp.toPx() }
                                            )
                                        )
                                    }
                                    repaintTick++
                                    if (model.isEmpty) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.TopCenter
    ) {
        content()

        val activeDrift = drift
        if (activeDrift != null && dockWidthPx > 0) {
            val widthDp = with(density) { dockWidthPx.toDp() }
            Canvas(
                modifier = Modifier
                    .width(widthDp)
                    .height(deepestDp + cornerRadius + 48.dp)
                    .offset(y = -deepestDp)
            ) {
                @Suppress("UNUSED_VARIABLE")
                val tick = repaintTick
                val thin = deepestPx * SnowDriftModel.THIN_FRACTION
                var from = -1
                for (i in 0..activeDrift.length) {
                    val lying = i < activeDrift.length && activeDrift.depths[i] > thin
                    if (lying && from < 0) from = i
                    if (lying || from < 0) continue

                    val path = Path()
                    fun edgeY(idx: Int) = deepestPx + activeDrift.fallAt(activeDrift.xAt(idx))
                    var last = Offset(activeDrift.xAt(from) - stepPx / 2f, edgeY(from))
                    path.moveTo(last.x, last.y)
                    for (k in from until i) {
                        val next = Offset(activeDrift.xAt(k), edgeY(k) - activeDrift.depths[k])
                        val mid = Offset((last.x + next.x) / 2f, (last.y + next.y) / 2f)
                        path.quadraticTo(last.x, last.y, mid.x, mid.y)
                        last = next
                    }
                    val end = Offset(activeDrift.xAt(i - 1) + stepPx / 2f, edgeY(i - 1))
                    path.quadraticTo(last.x, last.y, end.x, end.y)
                    for (k in (i - 1) downTo from) {
                        val rest = min(activeDrift.depths[k] * 0.4f, restOverlapPx)
                        path.lineTo(activeDrift.xAt(k), edgeY(k) + rest)
                    }
                    path.close()

                    drawPath(path = path, color = bankColor)
                    if (rimColor != null) {
                        drawPath(path = path, color = rimColor, style = Stroke(width = 0.8.dp.toPx()))
                    }
                    from = -1
                }

                // Draw falling swept snow clumps
                for (c in clumps) {
                    val alpha = (1f - c.age / 0.9f).coerceIn(0f, 1f)
                    drawCircle(
                        color = bankColor.copy(alpha = alpha * 0.9f),
                        radius = c.radius,
                        center = Offset(c.x, c.y)
                    )
                }
            }
        }
    }
}
