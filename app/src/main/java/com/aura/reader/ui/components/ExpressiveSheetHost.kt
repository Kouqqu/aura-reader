package com.aura.reader.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.aura.reader.ui.theme.LocalEInkMode

/**
 * Tracks stacked modal bottom sheets so an underlying sheet smoothly scales down
 * and steps back when a second sheet opens on top of it (Mornye 5.6.0 sheet stack).
 */
class SheetStackController {
    private val stack = mutableStateListOf<Long>()
    private var nextId = 1L

    fun push(): Long {
        val id = nextId++
        stack.add(id)
        return id
    }

    fun pop(id: Long) {
        stack.remove(id)
    }

    /** 0 when this sheet is on top, 1+ when covered by newer sheets. */
    fun depthBehindTop(id: Long): Int {
        val idx = stack.indexOf(id)
        if (idx < 0) return 0
        return (stack.lastIndex - idx).coerceAtLeast(0)
    }
}

val LocalSheetStackController = compositionLocalOf { SheetStackController() }

/**
 * Drag handle pill that subtly bends in the direction of vertical drag,
 * mirroring Mornye 5.6.0's tactile bottom-sheet handle.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BendingDragHandle(
    dragDeltaY: Float = 0f,
    isGlass: Boolean = false,
    isDark: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isEInk = LocalEInkMode.current
    val targetBend = if (isEInk) 0f else (dragDeltaY / 42f).coerceIn(-1f, 1f)
    val bend by animateFloatAsState(
        targetValue = targetBend,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "bendingHandle"
    )
    val handleColor = when {
        isGlass && isDark -> Color.White.copy(alpha = 0.28f)
        isGlass -> Color.Black.copy(alpha = 0.18f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .width(44.dp)
                .height(10.dp)
        ) {
            val midY = size.height / 2f
            val bendPx = bend * 4.2f
            val startX = 4.dp.toPx()
            val endX = size.width - 4.dp.toPx()
            val path = Path().apply {
                moveTo(startX, midY - bendPx * 0.35f)
                quadraticTo(
                    size.width / 2f,
                    midY + bendPx,
                    endX,
                    midY - bendPx * 0.35f
                )
            }
            drawPath(
                path = path,
                color = handleColor,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

/**
 * Applies smooth scale-down and dim when another sheet opens above this one.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun rememberSheetStackModifier(): Modifier {
    val controller = LocalSheetStackController.current
    val isEInk = LocalEInkMode.current
    val sheetId = remember { controller.push() }
    DisposableEffect(sheetId) {
        onDispose { controller.pop(sheetId) }
    }
    val depth = controller.depthBehindTop(sheetId)
    if (isEInk) return Modifier

    val scale by animateFloatAsState(
        targetValue = (1f - depth * 0.045f).coerceAtLeast(0.88f),
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "sheetStackScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (depth > 0) 0.84f else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "sheetStackAlpha"
    )
    val liftPx by animateFloatAsState(
        targetValue = if (depth > 0) -18f * depth else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "sheetStackLift"
    )
    return Modifier.graphicsLayer {
        scaleX = scale
        scaleY = scale
        this.alpha = alpha
        translationY = liftPx
    }
}

/**
 * Drop-in Material 3 Expressive bottom sheet with bending drag handle and sheet stacking.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpressiveModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    isGlass: Boolean = false,
    isDark: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val stackMod = rememberSheetStackModifier()
    var dragDeltaY by remember { mutableFloatStateOf(0f) }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = containerColor,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = modifier.then(stackMod),
        dragHandle = {
            BendingDragHandle(
                dragDeltaY = dragDeltaY,
                isGlass = isGlass,
                isDark = isDark,
                modifier = Modifier.pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = { dragDeltaY = 0f },
                        onDragCancel = { dragDeltaY = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            dragDeltaY = (dragDeltaY + dragAmount).coerceIn(-60f, 60f)
                        }
                    )
                }
            )
        },
        content = content
    )
}
