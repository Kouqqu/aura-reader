package com.aura.reader.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.aura.reader.ui.theme.LocalEInkMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max

/**
 * Captures the current screen into a bitmap and punches an expanding circular hole
 * from the tapped theme button so the new theme radiates outward smoothly
 * (inspired by Mornye 5.6.1's sun/moon theme transition).
 */
class CircularRevealController(
    private val scope: CoroutineScope,
    private val graphicsLayer: GraphicsLayer,
    private val isDisabled: () -> Boolean
) {
    var snapshot by mutableStateOf<ImageBitmap?>(null)
        private set
    var origin by mutableStateOf(Offset.Zero)
        private set
    val radiusFraction = Animatable(0f)

    fun trigger(tapOrigin: Offset, onApplyThemeChange: () -> Unit) {
        if (isDisabled()) {
            onApplyThemeChange()
            return
        }
        scope.launch {
            val captured = runCatching { graphicsLayer.toImageBitmap() }.getOrNull()
            if (captured == null) {
                onApplyThemeChange()
                return@launch
            }
            origin = tapOrigin
            snapshot = captured
            radiusFraction.snapTo(0f)
            onApplyThemeChange()
            radiusFraction.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
            )
            snapshot = null
        }
    }
}

val LocalCircularRevealController = compositionLocalOf<CircularRevealController?> { null }

@Composable
fun CircularRevealHost(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()
    val isEInk = LocalEInkMode.current
    val motionTier = LocalDeviceMotionTier.current
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val controller = remember(scope, graphicsLayer, isEInk, motionTier) {
        CircularRevealController(
            scope = scope,
            graphicsLayer = graphicsLayer,
            isDisabled = { isEInk || !motionTier.atLeast(DeviceMotionTier.MID) }
        )
    }

    CompositionLocalProvider(LocalCircularRevealController provides controller) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .onSizeChanged { containerSize = it }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        graphicsLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(graphicsLayer)
                    }
            ) {
                content()
            }

            val bmp = controller.snapshot
            if (bmp != null && containerSize.width > 0 && containerSize.height > 0) {
                val progress = controller.radiusFraction.value
                val center = if (controller.origin == Offset.Zero) {
                    Offset(containerSize.width / 2f, containerSize.height / 2f)
                } else {
                    controller.origin
                }
                val maxRadius = max(
                    max(
                        hypot(center.x, center.y),
                        hypot(containerSize.width - center.x, center.y)
                    ),
                    max(
                        hypot(center.x, containerSize.height - center.y),
                        hypot(containerSize.width - center.x, containerSize.height - center.y)
                    )
                )
                val currentRadius = maxRadius * progress

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val holePath = Path().apply {
                        addOval(
                            Rect(
                                left = center.x - currentRadius,
                                top = center.y - currentRadius,
                                right = center.x + currentRadius,
                                bottom = center.y + currentRadius
                            )
                        )
                    }
                    clipPath(path = holePath, clipOp = ClipOp.Difference) {
                        drawImage(bmp)
                    }
                }
            }
        }
    }
}
