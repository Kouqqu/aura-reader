package com.aura.reader.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.aura.reader.data.model.HolidaySeason
import com.aura.reader.data.model.LocalHolidaySeason
import com.aura.reader.ui.theme.LocalEInkMode
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Pure helper computing remaining snow accumulation after a horizontal brush swipe.
 */
internal fun brushSnowAmount(currentAmount: Float, dragDeltaPx: Float): Float =
    (currentAmount - abs(dragDeltaPx) / 140f).coerceIn(0f, 1f)

/**
 * Soft snow cap resting on the floating bottom dock during winter holidays
 * (inspired by Mornye 5.6.0's holiday_snow.dart): swipe horizontally along
 * the dock to brush the snow off; it slowly settles back over time.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DockSnowCap(
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val season = LocalHolidaySeason.current
    val isEInk = LocalEInkMode.current
    val motionTier = LocalDeviceMotionTier.current
    val isWinter = season == HolidaySeason.NEW_YEAR
    if (!isWinter || isEInk || !motionTier.atLeast(DeviceMotionTier.MID)) return

    var snowAmount by remember { mutableFloatStateOf(1f) }
    val haptic = LocalHapticFeedback.current
    val animatedSnow by animateFloatAsState(
        targetValue = snowAmount,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "dockSnowAmount"
    )

    // Gently regrow brushed-off snow after a short pause
    LaunchedEffect(snowAmount) {
        if (snowAmount < 1f) {
            delay(12_000L)
            snowAmount = (snowAmount + 0.35f).coerceAtMost(1f)
        }
    }

    if (animatedSnow <= 0.02f) return

    val snowColor = if (isDark) Color(0xFFEFF6FF).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.96f)
    val shadowColor = Color(0xFF93C5FD).copy(alpha = if (isDark) 0.25f else 0.35f)

    Canvas(
        modifier = modifier
            .width(196.dp)
            .height(14.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures { _, dragAmount ->
                    val next = brushSnowAmount(snowAmount, dragAmount)
                    if (next == 0f && snowAmount > 0f) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    snowAmount = next
                }
            }
    ) {
        val w = size.width
        val h = size.height * animatedSnow
        val base = size.height
        val path = Path().apply {
            moveTo(10.dp.toPx(), base)
            cubicTo(w * 0.16f, base - h * 0.95f, w * 0.28f, base - h * 0.35f, w * 0.42f, base - h * 0.85f)
            cubicTo(w * 0.56f, base - h * 1.10f, w * 0.70f, base - h * 0.45f, w * 0.84f, base - h * 0.78f)
            quadraticTo(w * 0.92f, base - h * 0.55f, w - 10.dp.toPx(), base)
            close()
        }
        drawPath(path = path, color = shadowColor)
        drawPath(path = path, color = snowColor)
    }
}
