package com.aura.reader.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.reader.ui.theme.LocalEInkMode
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

const val SLEEP_FLOWER_MAX_MINUTES = 120
private const val PETALS_PER_RING = 12
private const val MINUTES_PER_PETAL = 5

/**
 * Pure helper mapping a touch offset relative to the flower center into snapped
 * 5-minute steps (0..120). Dragging further from the center selects the second
 * ring (65..120 min); near the center taps toggle off.
 */
internal fun sleepFlowerMinutesForTouch(
    dx: Float,
    dy: Float,
    radius: Float,
    currentMinutes: Int
): Int {
    val dist = hypot(dx, dy)
    if (dist < radius * 0.28f) return 0
    // 0 deg at 12 o'clock, clockwise 0..360
    val angleRad = atan2(dx.toDouble(), -dy.toDouble())
    val norm = ((angleRad / (2.0 * PI)) + 1.0) % 1.0
    val step = ((norm * PETALS_PER_RING).roundToInt() % PETALS_PER_RING)
    val baseRingMinutes = if (step == 0) 60 else step * MINUTES_PER_PETAL
    val useOuterRing = dist > radius * 0.82f || (currentMinutes > 60 && dist > radius * 0.62f)
    val mins = if (useOuterRing) {
        (60 + baseRingMinutes).coerceAtMost(SLEEP_FLOWER_MAX_MINUTES)
    } else {
        baseRingMinutes
    }
    return mins.coerceIn(0, SLEEP_FLOWER_MAX_MINUTES)
}

/**
 * Smooth volume fade multiplier over the last 60 seconds of a sleep timer
 * (quadratic ease-out so the tail drops gently to silence).
 */
fun sleepFadeVolumeMultiplier(remainingSec: Int, fadeWindowSec: Int = 60): Float {
    if (remainingSec <= 0) return 0f
    if (remainingSec >= fadeWindowSec) return 1f
    val t = remainingSec.toFloat() / fadeWindowSec.toFloat()
    return (t * t).coerceIn(0f, 1f)
}

/**
 * Interactive Sleep Timer Flower (inspired by Mornye 5.6.1's sleep_flower.dart):
 * two rings of 12 petals (5 minutes each, up to 2 hours). Turn it with a finger
 * or tap quick presets below; the warm center shows the rolling minute count.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SleepTimerFlower(
    selectedMinutes: Int,
    remainingSec: Int,
    offLabel: String,
    unitLabel: String = "min",
    onSelectMinutes: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isEInk = LocalEInkMode.current
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme

    var lastSnapped by remember(selectedMinutes) { mutableIntStateOf(selectedMinutes) }
    val animatedMinutes by animateFloatAsState(
        targetValue = selectedMinutes.toFloat(),
        animationSpec = motion.defaultSpatialSpec(),
        label = "sleepFlowerMinutes"
    )

    val closedColor = lerp(scheme.primaryContainer, scheme.primary, 0.14f)
    val openColor = scheme.primary
    val openAltColor = lerp(scheme.primary, scheme.primaryContainer, 0.30f)
    val outerColor = scheme.tertiary
    val centerGold = Color(0xFFFFCF5C)
    val centerInk = Color(0xFF2B1F4A)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(196.dp)
                .pointerInput(selectedMinutes) {
                    detectTapGestures { offset ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val r = minOf(cx, cy)
                        val mins = sleepFlowerMinutesForTouch(
                            dx = offset.x - cx,
                            dy = offset.y - cy,
                            radius = r,
                            currentMinutes = selectedMinutes
                        )
                        if (mins != lastSnapped) {
                            lastSnapped = mins
                            if (!isEInk) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectMinutes(mins)
                        }
                    }
                }
                .pointerInput(selectedMinutes) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val r = minOf(cx, cy)
                        val mins = sleepFlowerMinutesForTouch(
                            dx = change.position.x - cx,
                            dy = change.position.y - cy,
                            radius = r,
                            currentMinutes = lastSnapped
                        )
                        if (mins != lastSnapped) {
                            lastSnapped = mins
                            if (!isEInk) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectMinutes(mins)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(196.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f
                val activePetals = animatedMinutes / MINUTES_PER_PETAL.toFloat()

                // Outer ring (65..120 min) drawn behind inner ring
                for (i in 0 until PETALS_PER_RING) {
                    val outerFill = (activePetals - PETALS_PER_RING - i).coerceIn(0f, 1f)
                    if (outerFill > 0.02f) {
                        val angleDeg = i * (360f / PETALS_PER_RING) + 15f
                        rotate(degrees = angleDeg, pivot = center) {
                            val petalLen = radius * (0.56f + 0.40f * outerFill)
                            val petalW = radius * 0.21f
                            val path = Path().apply {
                                moveTo(center.x, center.y)
                                cubicTo(
                                    center.x - petalW, center.y - petalLen * 0.48f,
                                    center.x - petalW * 0.72f, center.y - petalLen,
                                    center.x, center.y - petalLen
                                )
                                cubicTo(
                                    center.x + petalW * 0.72f, center.y - petalLen,
                                    center.x + petalW, center.y - petalLen * 0.48f,
                                    center.x, center.y
                                )
                                close()
                            }
                            drawPath(path = path, color = outerColor.copy(alpha = 0.85f * outerFill))
                        }
                    }
                }

                // Inner ring (5..60 min)
                for (i in 0 until PETALS_PER_RING) {
                    val fill = (activePetals - i).coerceIn(0f, 1f)
                    val angleDeg = i * (360f / PETALS_PER_RING)
                    val targetColor = if (i % 2 == 0) openColor else openAltColor
                    val color = lerp(closedColor, targetColor, fill)
                    rotate(degrees = angleDeg, pivot = center) {
                        val petalLen = radius * (0.62f + 0.26f * fill)
                        val petalW = radius * 0.22f
                        val path = Path().apply {
                            moveTo(center.x, center.y)
                            cubicTo(
                                center.x - petalW, center.y - petalLen * 0.50f,
                                center.x - petalW * 0.70f, center.y - petalLen,
                                center.x, center.y - petalLen
                            )
                            cubicTo(
                                center.x + petalW * 0.70f, center.y - petalLen,
                                center.x + petalW, center.y - petalLen * 0.50f,
                                center.x, center.y
                            )
                            close()
                        }
                        drawPath(path = path, color = color)
                    }
                }

                // Rim ring & warm center circle
                drawCircle(
                    color = scheme.surfaceContainerHigh,
                    radius = radius * 0.36f,
                    center = center
                )
                drawCircle(
                    color = if (selectedMinutes > 0) centerGold else scheme.surfaceContainerHighest,
                    radius = radius * 0.31f,
                    center = center
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (selectedMinutes > 0) {
                    RollingCountText(
                        text = selectedMinutes.toString(),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = centerInk
                    )
                    Text(
                        text = if (remainingSec > 0) {
                            String.format(java.util.Locale.ROOT, "%02d:%02d", remainingSec / 60, remainingSec % 60)
                        } else unitLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = centerInk.copy(alpha = 0.8f)
                    )
                } else {
                    Text(
                        text = offLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Quick preset pills + "+10m" extension when active
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val presets = listOf(0 to offLabel, 15 to "15m", 30 to "30m", 60 to "60m", 90 to "90m")
            presets.forEach { (mins, label) ->
                val isSelected = selectedMinutes == mins
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) scheme.primaryContainer else scheme.surfaceContainerHighest.copy(alpha = 0.6f),
                    onClick = { onSelectMinutes(mins) },
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) scheme.onPrimaryContainer else scheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
