package com.aura.reader.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.aura.reader.data.model.HolidaySeason
import com.aura.reader.ui.theme.LocalEInkMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

internal fun HolidaySeason.hasSeasonalCanvasEffects(): Boolean =
    this == HolidaySeason.HALLOWEEN || this == HolidaySeason.VALENTINE || this == HolidaySeason.EASTER

internal fun HolidaySeason.hasAnyCanvasEffects(): Boolean =
    this.isWinterSeason || this.hasSeasonalCanvasEffects()

private data class FloatingMotif(
    val xFraction: Float,
    val yOffset: Float,
    val sizeDp: Float,
    val speed: Float,
    val swayAmplitudeDp: Float,
    val swayPhase: Float,
    val rotationSpeed: Float,
    val initialRotation: Float,
    val alpha: Float,
    val colorIndex: Int,
    val variant: Int
)

private data class GlidingBat(
    val startXFraction: Float,
    val baseYFraction: Float,
    val spanDp: Float,
    val speed: Float,
    val waveAmplitudeDp: Float,
    val flapSpeed: Float,
    val phase: Float,
    val alpha: Float
)

private data class SeasonalBurstParticle(
    val angle: Float,
    val initialSpeed: Float,
    val swirlDir: Float,
    val driftX: Float,
    val gravity: Float,
    val sizeDp: Float,
    val color: Color,
    val secondaryColor: Color,
    val kind: Int,
    val phase: Float,
    val spinSpeed: Float
)

/**
 * Ambient Canvas visual layer for the Library Top Bar for non-winter holidays:
 * - HALLOWEEN: delicate silk corner spiderweb + glowing pumpkin/amethyst embers + gliding bat silhouettes.
 * - VALENTINE: soft rose-gold bokeh glow + drifting rose petals & translucent floating hearts.
 * - EASTER: warm spring morning sunbeams + drifting pastel blossom petals + delicate spring buds.
 */
@Composable
fun SeasonalHolidayTopBarOverlay(
    holidaySeason: HolidaySeason,
    scrollAlpha: Float,
    isThemeDark: Boolean,
    modifier: Modifier = Modifier
) {
    val isEInk = LocalEInkMode.current
    if (isEInk || !holidaySeason.hasSeasonalCanvasEffects() || scrollAlpha <= 0.005f) return

    val infiniteTransition = rememberInfiniteTransition(label = "seasonalTopBar")
    val driftProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 15000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "seasonalDrift"
    )
    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "seasonalPulse"
    )

    val motifs = remember(holidaySeason) {
        val rng = Random(holidaySeason.ordinal * 313 + 77)
        val count = when (holidaySeason) {
            HolidaySeason.HALLOWEEN -> 14
            HolidaySeason.VALENTINE -> 16
            HolidaySeason.EASTER -> 16
            else -> 12
        }
        List(count) { idx ->
            FloatingMotif(
                xFraction = 0.04f + rng.nextFloat() * 0.92f,
                yOffset = rng.nextFloat(),
                sizeDp = when (holidaySeason) {
                    HolidaySeason.HALLOWEEN -> 1.8f + rng.nextFloat() * 2.2f
                    HolidaySeason.VALENTINE -> 3.0f + rng.nextFloat() * 3.6f
                    else -> 3.2f + rng.nextFloat() * 3.4f
                },
                speed = if (idx % 3 == 0) 2f else 1f,
                swayAmplitudeDp = 6f + rng.nextFloat() * 10f,
                swayPhase = rng.nextFloat() * (2f * PI.toFloat()),
                rotationSpeed = (if (rng.nextBoolean()) 1f else -1f) * (40f + rng.nextFloat() * 80f),
                initialRotation = rng.nextFloat() * 360f,
                alpha = 0.24f + rng.nextFloat() * 0.34f,
                colorIndex = idx % 4,
                variant = idx % 3
            )
        }
    }

    val bats = remember(holidaySeason) {
        if (holidaySeason != HolidaySeason.HALLOWEEN) emptyList() else {
            listOf(
                GlidingBat(0.10f, 0.28f, 11f, 1f, 5f, 4f, 0.4f, 0.42f),
                GlidingBat(0.58f, 0.44f, 8.5f, 1f, 4f, 5f, 2.3f, 0.34f),
                GlidingBat(0.82f, 0.22f, 9.5f, 1f, 4.5f, 4f, 4.1f, 0.38f)
            )
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        when (holidaySeason) {
            HolidaySeason.HALLOWEEN -> {
                // Soft mystic violet-amber top-right autumn moon glow
                val moonCenter = Offset(w * 0.87f, h * 0.30f)
                val moonGlowR = 44.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color(0xFFFF8F00).copy(alpha = (if (isThemeDark) 0.16f else 0.11f) * scrollAlpha),
                        0.55f to Color(0xFF9C27B0).copy(alpha = (if (isThemeDark) 0.08f else 0.05f) * scrollAlpha),
                        1.0f to Color.Transparent,
                        center = moonCenter,
                        radius = moonGlowR
                    ),
                    radius = moonGlowR,
                    center = moonCenter
                )

                // Delicate silk spiderweb in top-right corner
                drawCornerSpiderweb(
                    origin = Offset(w, 0f),
                    maxRadius = minOf(w * 0.26f, 92.dp.toPx()),
                    color = (if (isThemeDark) Color(0xFFD1C4E9) else Color(0xFF6A4C93))
                        .copy(alpha = (if (isThemeDark) 0.22f else 0.16f) * scrollAlpha)
                )

                // Gliding tiny bat silhouettes
                val batColor = if (isThemeDark) Color(0xFFCE93D8) else Color(0xFF3E2723)
                for (bat in bats) {
                    val xFrac = (bat.startXFraction + driftProgress * bat.speed) % 1.16f - 0.08f
                    val bx = xFrac * w
                    val by = bat.baseYFraction * h +
                        sin(driftProgress * 2f * PI.toFloat() * 2f + bat.phase) * bat.waveAmplitudeDp.dp.toPx()
                    val flap = sin(pulsePhase * bat.flapSpeed + bat.phase)
                    val edgeFade = (1f - (kotlin.math.abs(xFrac - 0.5f) / 0.58f).coerceIn(0f, 1f)).coerceIn(0.15f, 1f)
                    drawBatSilhouette(
                        center = Offset(bx, by),
                        wingSpan = bat.spanDp.dp.toPx(),
                        wingLift = flap * 0.38f,
                        color = batColor.copy(alpha = bat.alpha * edgeFade * scrollAlpha)
                    )
                }

                // Rising warm pumpkin & violet firefly embers
                val emberPalette = listOf(
                    Color(0xFFFF6D00),
                    Color(0xFFFFAB40),
                    Color(0xFFBA68C8),
                    Color(0xFFFFD54F)
                )
                for (m in motifs) {
                    val yFrac = 1f - ((m.yOffset + driftProgress * m.speed) % 1f)
                    val x = m.xFraction * w +
                        sin(driftProgress * 2f * PI.toFloat() + m.swayPhase) * m.swayAmplitudeDp.dp.toPx()
                    val y = yFrac * h
                    val edgeFade = (sin(yFrac * PI.toFloat())).coerceIn(0f, 1f)
                    val flicker = 0.65f + 0.35f * sin(pulsePhase * 2f + m.swayPhase)
                    val a = m.alpha * edgeFade * flicker * scrollAlpha
                    if (a > 0.01f) {
                        val c = emberPalette[m.colorIndex]
                        val r = m.sizeDp.dp.toPx()
                        drawCircle(
                            brush = Brush.radialGradient(
                                0.0f to c.copy(alpha = a * 0.75f),
                                1.0f to Color.Transparent,
                                center = Offset(x, y),
                                radius = r * 2.8f
                            ),
                            radius = r * 2.8f,
                            center = Offset(x, y)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = a * 0.85f),
                            radius = r * 0.55f,
                            center = Offset(x, y)
                        )
                    }
                }
            }

            HolidaySeason.VALENTINE -> {
                // Soft rose-gold ambient halo in the upper right
                val haloCenter = Offset(w * 0.82f, h * 0.32f)
                val haloR = 56.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color(0xFFFF4081).copy(alpha = (if (isThemeDark) 0.14f else 0.10f) * scrollAlpha),
                        0.60f to Color(0xFFFFD54F).copy(alpha = (if (isThemeDark) 0.06f else 0.04f) * scrollAlpha),
                        1.0f to Color.Transparent,
                        center = haloCenter,
                        radius = haloR
                    ),
                    radius = haloR,
                    center = haloCenter
                )

                val heartPalette = if (isThemeDark) {
                    listOf(Color(0xFFFF4081), Color(0xFFFF80AB), Color(0xFFF48FB1), Color(0xFFFFD54F))
                } else {
                    listOf(Color(0xFFE91E63), Color(0xFFFF4081), Color(0xFFF06292), Color(0xFFFFB74D))
                }

                for (m in motifs) {
                    val isHeart = m.variant == 0
                    val yFrac = if (isHeart) {
                        1f - ((m.yOffset + driftProgress * m.speed) % 1f)
                    } else {
                        (m.yOffset + driftProgress * m.speed) % 1f
                    }
                    val x = m.xFraction * w +
                        sin(driftProgress * 2f * PI.toFloat() + m.swayPhase) * m.swayAmplitudeDp.dp.toPx()
                    val y = yFrac * h
                    val edgeFade = sin(yFrac * PI.toFloat()).coerceIn(0f, 1f)
                    val shimmer = 0.72f + 0.28f * sin(pulsePhase + m.swayPhase)
                    val a = m.alpha * edgeFade * shimmer * scrollAlpha
                    if (a > 0.01f) {
                        val color = heartPalette[m.colorIndex].copy(alpha = a)
                        val sz = m.sizeDp.dp.toPx()
                        val rot = m.initialRotation + driftProgress * m.rotationSpeed
                        when (m.variant) {
                            0 -> drawHeartShape(Offset(x, y), sz * 0.95f, color, tiltDegrees = sin(pulsePhase + m.swayPhase) * 14f)
                            1 -> drawPetalShape(Offset(x, y), sz * 1.15f, color, rotationDegrees = rot)
                            else -> drawSeasonalSparkle(Offset(x, y), sz * 0.75f, color)
                        }
                    }
                }
            }

            HolidaySeason.EASTER -> {
                // Warm morning sunbeams radiating softly from top-right
                val sunOrigin = Offset(w * 0.92f, -4.dp.toPx())
                val pulse = 0.88f + 0.12f * sin(pulsePhase)
                val sunRadius = 86.dp.toPx() * pulse
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color(0xFFFFD54F).copy(alpha = (if (isThemeDark) 0.16f else 0.22f) * scrollAlpha),
                        0.55f to Color(0xFFAED581).copy(alpha = (if (isThemeDark) 0.07f else 0.09f) * scrollAlpha),
                        1.0f to Color.Transparent,
                        center = sunOrigin,
                        radius = sunRadius
                    ),
                    radius = sunRadius,
                    center = sunOrigin
                )

                // Drifting cherry/apple blossom petals & tiny spring buds
                val springPalette = if (isThemeDark) {
                    listOf(Color(0xFFF8BBD0), Color(0xFFC5E1A5), Color(0xFFFFE082), Color(0xFFE1BEE7))
                } else {
                    listOf(Color(0xFFF48FB1), Color(0xFF8BC34A), Color(0xFFFFCA28), Color(0xFFCE93D8))
                }

                for (m in motifs) {
                    val yFrac = (m.yOffset + driftProgress * m.speed) % 1f
                    val x = (m.xFraction * w +
                        sin(driftProgress * 2f * PI.toFloat() + m.swayPhase) * m.swayAmplitudeDp.dp.toPx() +
                        driftProgress * 18.dp.toPx()) % (w + 16.dp.toPx()) - 8.dp.toPx()
                    val y = yFrac * h
                    val edgeFade = sin(yFrac * PI.toFloat()).coerceIn(0f, 1f)
                    val a = m.alpha * edgeFade * scrollAlpha
                    if (a > 0.01f) {
                        val color = springPalette[m.colorIndex].copy(alpha = a)
                        val sz = m.sizeDp.dp.toPx()
                        val rot = m.initialRotation + driftProgress * m.rotationSpeed
                        when (m.variant) {
                            0 -> drawBlossomFlower(Offset(x, y), sz * 0.9f, color, Color(0xFFFFD54F).copy(alpha = a), rot)
                            1 -> drawPetalShape(Offset(x, y), sz * 1.1f, color, rot)
                            else -> drawSeasonalSparkle(Offset(x, y), sz * 0.72f, color)
                        }
                    }
                }
            }

            else -> {}
        }
    }
}

/**
 * Tiny handcrafted vector ornament on the top-right corner of the Aura logo box:
 * - HALLOWEEN: jaunty tilted witch hat with pumpkin-orange ribbon and golden buckle.
 * - VALENTINE: glossy ruby-rose heart with specular highlight and tiny gold sparkle.
 * - EASTER: pastel painted Easter egg with decorative spring band and glossy highlight.
 */
@Composable
fun SeasonalHolidayLogoDecoration(
    holidaySeason: HolidaySeason,
    isSmallTitle: Boolean,
    modifier: Modifier = Modifier
) {
    if (!holidaySeason.hasSeasonalCanvasEffects()) return

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        when (holidaySeason) {
            HolidaySeason.HALLOWEEN -> {
                rotate(degrees = 22f, pivot = Offset(w * 0.50f, h * 0.58f)) {
                    // Pointed witch hat crown
                    val crownPath = Path().apply {
                        moveTo(w * 0.22f, h * 0.72f)
                        quadraticTo(w * 0.42f, h * 0.26f, w * 0.66f, h * 0.14f)
                        quadraticTo(w * 0.58f, h * 0.44f, w * 0.78f, h * 0.72f)
                        close()
                    }
                    drawPath(crownPath, color = Color(0xFF311B52))

                    // Subtle violet rim highlight on crown
                    drawPath(
                        path = crownPath,
                        color = Color(0xFF9C4DCC).copy(alpha = 0.55f),
                        style = Stroke(width = (if (isSmallTitle) 0.7f else 1.0f).dp.toPx(), join = StrokeJoin.Round)
                    )

                    // Pumpkin-orange ribbon band
                    drawLine(
                        color = Color(0xFFFF6D00),
                        start = Offset(w * 0.25f, h * 0.68f),
                        end = Offset(w * 0.75f, h * 0.68f),
                        strokeWidth = (if (isSmallTitle) 1.7f else 2.5f).dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    // Curved wide brim
                    val brimPath = Path().apply {
                        moveTo(w * 0.08f, h * 0.76f)
                        quadraticTo(w * 0.50f, h * 0.66f, w * 0.92f, h * 0.76f)
                        quadraticTo(w * 0.50f, h * 0.86f, w * 0.08f, h * 0.76f)
                        close()
                    }
                    drawPath(brimPath, color = Color(0xFF241240))

                    // Tiny golden buckle
                    val buckleW = (if (isSmallTitle) 2.2f else 3.2f).dp.toPx()
                    val buckleH = (if (isSmallTitle) 1.8f else 2.6f).dp.toPx()
                    drawRoundRect(
                        color = Color(0xFFFFD54F),
                        topLeft = Offset(w * 0.50f - buckleW / 2f, h * 0.68f - buckleH / 2f),
                        size = Size(buckleW, buckleH),
                        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
                        style = Stroke(width = (if (isSmallTitle) 0.7f else 1.0f).dp.toPx())
                    )
                }
            }

            HolidaySeason.VALENTINE -> {
                val center = Offset(w * 0.50f, h * 0.52f)
                // Soft rose glow behind heart
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color(0xFFFF4081).copy(alpha = 0.45f),
                        1.0f to Color.Transparent,
                        center = center,
                        radius = w * 0.48f
                    ),
                    radius = w * 0.48f,
                    center = center
                )
                drawHeartShape(
                    center = center,
                    sizePx = w * 0.64f,
                    color = Color(0xFFE91E63),
                    tiltDegrees = 14f
                )
                // Glossy highlight dot
                drawCircle(
                    color = Color.White.copy(alpha = 0.65f),
                    radius = w * 0.085f,
                    center = Offset(w * 0.41f, h * 0.41f)
                )
                // Tiny golden sparkle on top-right
                drawSeasonalSparkle(
                    center = Offset(w * 0.78f, h * 0.24f),
                    radius = w * 0.14f,
                    color = Color(0xFFFFD54F)
                )
            }

            HolidaySeason.EASTER -> {
                rotate(degrees = 18f, pivot = Offset(w * 0.50f, h * 0.52f)) {
                    val eggCenter = Offset(w * 0.50f, h * 0.52f)
                    val eggRx = w * 0.30f
                    val eggRy = h * 0.38f

                    // Soft spring glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to Color(0xFFFFD54F).copy(alpha = 0.38f),
                            1.0f to Color.Transparent,
                            center = eggCenter,
                            radius = w * 0.46f
                        ),
                        radius = w * 0.46f,
                        center = eggCenter
                    )

                    drawPaintedEasterEgg(
                        center = eggCenter,
                        rx = eggRx,
                        ry = eggRy,
                        baseColor = Color(0xFF81C784),
                        bandColor = Color(0xFFFFD54F),
                        accentColor = Color(0xFFF48FB1),
                        strokePx = (if (isSmallTitle) 0.9f else 1.3f).dp.toPx()
                    )
                }
            }

            else -> {}
        }
    }
}

/**
 * Refined atmospheric decoration for the "Currently Reading" hero card:
 * - HALLOWEEN: subtle top-right silk spiderweb filigree + warm pumpkin-violet candlelight border sweep.
 * - VALENTINE: delicate blush top sheen + tiny rose-gold heart accents + rose-gold border sweep.
 * - EASTER: soft spring sunlight top glow + tiny cherry blossom accents + golden-sage border sweep.
 */
@Composable
fun SeasonalHolidayHeroCardDecoration(
    holidaySeason: HolidaySeason,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val isEInk = LocalEInkMode.current
    if (isEInk || !holidaySeason.hasSeasonalCanvasEffects()) return

    val infiniteTransition = rememberInfiniteTransition(label = "heroSeasonalShimmer")
    val shimmerProgress by infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "seasonalShimmerProgress"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        when (holidaySeason) {
            HolidaySeason.HALLOWEEN -> {
                // Subtle silk web in the top-right corner of the card
                drawCornerSpiderweb(
                    origin = Offset(w, 0f),
                    maxRadius = 54.dp.toPx(),
                    color = (if (isDark) Color(0xFFD1C4E9) else Color(0xFF7B1FA2))
                        .copy(alpha = if (isDark) 0.16f else 0.11f)
                )
                // Warm candlelight corner glow
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color(0xFFFF6D00).copy(alpha = if (isDark) 0.14f else 0.09f),
                        1.0f to Color.Transparent,
                        center = Offset(w * 0.92f, h * 0.12f),
                        radius = 64.dp.toPx()
                    ),
                    radius = 64.dp.toPx(),
                    center = Offset(w * 0.92f, h * 0.12f)
                )
            }

            HolidaySeason.VALENTINE -> {
                // Soft rose-gold top aura
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFF80AB).copy(alpha = if (isDark) 0.14f else 0.16f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = 26.dp.toPx()
                    ),
                    size = Size(w, 26.dp.toPx())
                )
                val accentAlpha = if (isDark) 0.45f else 0.38f
                drawHeartShape(Offset(w * 0.89f, 13.dp.toPx()), 7.dp.toPx(), Color(0xFFFF4081).copy(alpha = accentAlpha), tiltDegrees = 14f)
                drawHeartShape(Offset(w * 0.83f, 9.dp.toPx()), 4.5.dp.toPx(), Color(0xFFFF80AB).copy(alpha = accentAlpha * 0.8f), tiltDegrees = -12f)
                drawSeasonalSparkle(Offset(w * 0.13f, 8.dp.toPx()), 3.dp.toPx(), Color(0xFFFFD54F).copy(alpha = accentAlpha))
            }

            HolidaySeason.EASTER -> {
                // Soft warm spring morning glow along top edge
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFFE082).copy(alpha = if (isDark) 0.12f else 0.18f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = 28.dp.toPx()
                    ),
                    size = Size(w, 28.dp.toPx())
                )
                val accentAlpha = if (isDark) 0.48f else 0.42f
                drawBlossomFlower(Offset(w * 0.89f, 12.dp.toPx()), 5.5.dp.toPx(), Color(0xFFF48FB1).copy(alpha = accentAlpha), Color(0xFFFFD54F).copy(alpha = accentAlpha), 15f)
                drawBlossomFlower(Offset(w * 0.12f, 10.dp.toPx()), 4.2.dp.toPx(), Color(0xFFC5E1A5).copy(alpha = accentAlpha), Color(0xFFFFE082).copy(alpha = accentAlpha), -20f)
                drawSeasonalSparkle(Offset(w * 0.52f, 6.dp.toPx()), 2.6.dp.toPx(), Color(0xFFFFD54F).copy(alpha = accentAlpha * 0.85f))
            }

            else -> {}
        }

        // Slow, refined border light sweep
        if (shimmerProgress in -0.25f..1.25f) {
            val sweepX = w * shimmerProgress
            val bandHalf = w * 0.22f
            val shimmerColors = when (holidaySeason) {
                HolidaySeason.HALLOWEEN -> listOf(
                    Color.Transparent,
                    Color(0xFFFF6D00).copy(alpha = if (isDark) 0.55f else 0.42f),
                    Color(0xFFFFAB40).copy(alpha = if (isDark) 0.58f else 0.45f),
                    Color(0xFFBA68C8).copy(alpha = if (isDark) 0.50f else 0.38f),
                    Color.Transparent
                )
                HolidaySeason.VALENTINE -> listOf(
                    Color.Transparent,
                    Color(0xFFFF4081).copy(alpha = if (isDark) 0.52f else 0.42f),
                    Color(0xFFFFD54F).copy(alpha = if (isDark) 0.55f else 0.45f),
                    Color(0xFFFF80AB).copy(alpha = if (isDark) 0.48f else 0.38f),
                    Color.Transparent
                )
                else -> listOf(
                    Color.Transparent,
                    Color(0xFFAED581).copy(alpha = if (isDark) 0.50f else 0.42f),
                    Color(0xFFFFD54F).copy(alpha = if (isDark) 0.58f else 0.48f),
                    Color(0xFFF48FB1).copy(alpha = if (isDark) 0.48f else 0.38f),
                    Color.Transparent
                )
            }
            val shimmerBrush = Brush.linearGradient(
                colors = shimmerColors,
                start = Offset(sweepX - bandHalf, 0f),
                end = Offset(sweepX + bandHalf, h * 0.65f)
            )
            val cornerPx = 24.dp.toPx()
            val strokePx = 1.5.dp.toPx()
            drawRoundRect(
                brush = shimmerBrush,
                topLeft = Offset(strokePx / 2f, strokePx / 2f),
                size = Size(w - strokePx, h - strokePx),
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                style = Stroke(width = strokePx)
            )
        }
    }
}

/**
 * Tasteful atmospheric backdrop for the chapter transition spread in the reader
 * (never touches actual book pages).
 */
@Composable
fun SeasonalHolidayChapterTransitionOverlay(
    holidaySeason: HolidaySeason,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val isEInk = LocalEInkMode.current
    if (isEInk || !holidaySeason.hasSeasonalCanvasEffects()) return

    val infiniteTransition = rememberInfiniteTransition(label = "chapterSeasonal")
    val progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "chapterSeasonalDrift"
    )
    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "chapterSeasonalPulse"
    )

    val motifs = remember(holidaySeason) {
        val rng = Random(holidaySeason.ordinal * 881 + 42)
        List(14) { idx ->
            FloatingMotif(
                xFraction = 0.08f + rng.nextFloat() * 0.84f,
                yOffset = rng.nextFloat(),
                sizeDp = 2.6f + rng.nextFloat() * 3.0f,
                speed = if (idx % 2 == 0) 1f else 2f,
                swayAmplitudeDp = 8f + rng.nextFloat() * 12f,
                swayPhase = rng.nextFloat() * (2f * PI.toFloat()),
                rotationSpeed = (if (rng.nextBoolean()) 1f else -1f) * (35f + rng.nextFloat() * 65f),
                initialRotation = rng.nextFloat() * 360f,
                alpha = 0.16f + rng.nextFloat() * 0.24f,
                colorIndex = idx % 4,
                variant = idx % 3
            )
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val center = Offset(w / 2f, h * 0.42f)
        val glowColor = when (holidaySeason) {
            HolidaySeason.HALLOWEEN -> Color(0xFFFF6D00)
            HolidaySeason.VALENTINE -> Color(0xFFFF4081)
            else -> Color(0xFFFFCA28)
        }
        val pulse = 0.86f + 0.14f * sin(pulsePhase)
        val glowRadius = 112.dp.toPx() * pulse

        drawCircle(
            brush = Brush.radialGradient(
                0.0f to glowColor.copy(alpha = if (isDark) 0.12f else 0.08f),
                0.55f to glowColor.copy(alpha = if (isDark) 0.04f else 0.025f),
                1.0f to Color.Transparent,
                center = center,
                radius = glowRadius
            ),
            radius = glowRadius,
            center = center
        )

        when (holidaySeason) {
            HolidaySeason.HALLOWEEN -> {
                // Soft crescent moon above chapter title
                val moonCenter = Offset(w / 2f, h * 0.29f)
                val moonR = 12.dp.toPx() * pulse
                drawCrescentMoon(
                    center = moonCenter,
                    radius = moonR,
                    color = Color(0xFFFFB74D).copy(alpha = if (isDark) 0.48f else 0.36f)
                )
                val palette = listOf(Color(0xFFFF6D00), Color(0xFFFFAB40), Color(0xFFBA68C8), Color(0xFFFFD54F))
                for (m in motifs) {
                    val yFrac = 1f - ((m.yOffset + progress * m.speed) % 1f)
                    val x = m.xFraction * w + sin(progress * 2f * PI.toFloat() + m.swayPhase) * m.swayAmplitudeDp.dp.toPx()
                    val y = yFrac * h
                    val fade = sin(yFrac * PI.toFloat()).coerceIn(0f, 1f)
                    val a = m.alpha * fade
                    if (m.variant == 0) {
                        drawBatSilhouette(
                            center = Offset(x, y),
                            wingSpan = (m.sizeDp * 2.4f).dp.toPx(),
                            wingLift = sin(pulsePhase * 3f + m.swayPhase) * 0.35f,
                            color = (if (isDark) Color(0xFFCE93D8) else Color(0xFF4E342E)).copy(alpha = a * 0.85f)
                        )
                    } else {
                        drawCircle(
                            color = palette[m.colorIndex].copy(alpha = a),
                            radius = (m.sizeDp * 0.55f).dp.toPx(),
                            center = Offset(x, y)
                        )
                    }
                }
            }

            HolidaySeason.VALENTINE -> {
                drawHeartShape(
                    center = Offset(w / 2f, h * 0.29f),
                    sizePx = 18.dp.toPx() * pulse,
                    color = Color(0xFFFF4081).copy(alpha = if (isDark) 0.32f else 0.24f),
                    tiltDegrees = sin(pulsePhase) * 6f
                )
                val palette = listOf(Color(0xFFFF4081), Color(0xFFFF80AB), Color(0xFFF48FB1), Color(0xFFFFD54F))
                for (m in motifs) {
                    val yFrac = 1f - ((m.yOffset + progress * m.speed) % 1f)
                    val x = m.xFraction * w + sin(progress * 2f * PI.toFloat() + m.swayPhase) * m.swayAmplitudeDp.dp.toPx()
                    val y = yFrac * h
                    val fade = sin(yFrac * PI.toFloat()).coerceIn(0f, 1f)
                    val c = palette[m.colorIndex].copy(alpha = m.alpha * fade)
                    val sz = m.sizeDp.dp.toPx()
                    if (m.variant == 0) {
                        drawHeartShape(Offset(x, y), sz, c, tiltDegrees = sin(pulsePhase + m.swayPhase) * 14f)
                    } else {
                        drawPetalShape(Offset(x, y), sz * 1.1f, c, m.initialRotation + progress * m.rotationSpeed)
                    }
                }
            }

            HolidaySeason.EASTER -> {
                drawBlossomFlower(
                    center = Offset(w / 2f, h * 0.29f),
                    radius = 11.dp.toPx() * pulse,
                    petalColor = Color(0xFFF48FB1).copy(alpha = if (isDark) 0.36f else 0.30f),
                    centerColor = Color(0xFFFFD54F).copy(alpha = if (isDark) 0.45f else 0.38f),
                    rotationDegrees = pulsePhase * 12f
                )
                val palette = listOf(Color(0xFFF48FB1), Color(0xFFAED581), Color(0xFFFFD54F), Color(0xFFCE93D8))
                for (m in motifs) {
                    val yFrac = (m.yOffset + progress * m.speed) % 1f
                    val x = m.xFraction * w + sin(progress * 2f * PI.toFloat() + m.swayPhase) * m.swayAmplitudeDp.dp.toPx()
                    val y = yFrac * h
                    val fade = sin(yFrac * PI.toFloat()).coerceIn(0f, 1f)
                    val c = palette[m.colorIndex].copy(alpha = m.alpha * fade)
                    val sz = m.sizeDp.dp.toPx()
                    val rot = m.initialRotation + progress * m.rotationSpeed
                    if (m.variant == 0) {
                        drawBlossomFlower(Offset(x, y), sz * 0.9f, c, Color(0xFFFFD54F).copy(alpha = m.alpha * fade), rot)
                    } else {
                        drawPetalShape(Offset(x, y), sz * 1.1f, c, rot)
                    }
                }
            }

            else -> {}
        }
    }
}

/**
 * Celebratory Canvas tap burst overlay for non-winter holidays:
 * - HALLOWEEN: swirling bats, glowing pumpkin-orange & amethyst embers, and golden stars.
 * - VALENTINE: buoyant floating hearts, tumbling rose petals, and warm golden sparkles.
 * - EASTER: pastel cherry blossoms, tiny painted Easter eggs, and spring sunlight sparkles.
 */
@Composable
fun SeasonalHolidayTapBurst(
    triggerKey: Long,
    origin: Offset,
    holidaySeason: HolidaySeason,
    modifier: Modifier = Modifier
) {
    val isEInk = LocalEInkMode.current
    if (isEInk || triggerKey == 0L || !holidaySeason.hasSeasonalCanvasEffects()) return

    val progress = remember(triggerKey) { Animatable(0f) }

    val particles = remember(triggerKey, holidaySeason) {
        val rng = Random(triggerKey)
        val palette = when (holidaySeason) {
            HolidaySeason.HALLOWEEN -> listOf(
                Color(0xFFFF6D00),
                Color(0xFFFFAB40),
                Color(0xFF9C27B0),
                Color(0xFFCE93D8),
                Color(0xFFFFD54F)
            )
            HolidaySeason.VALENTINE -> listOf(
                Color(0xFFE91E63),
                Color(0xFFFF4081),
                Color(0xFFFF80AB),
                Color(0xFFF8BBD0),
                Color(0xFFFFD54F)
            )
            else -> listOf(
                Color(0xFF7CB342),
                Color(0xFFAED581),
                Color(0xFFFFCA28),
                Color(0xFFF48FB1),
                Color(0xFFCE93D8)
            )
        }
        List(44) { idx ->
            val angle = rng.nextFloat() * (2f * PI.toFloat())
            SeasonalBurstParticle(
                angle = angle,
                initialSpeed = 135f + rng.nextFloat() * 340f,
                swirlDir = if (rng.nextBoolean()) 1f else -1f,
                driftX = (rng.nextFloat() - 0.5f) * 90f,
                gravity = when (holidaySeason) {
                    HolidaySeason.VALENTINE -> 65f + rng.nextFloat() * 85f // gentle buoyant float
                    HolidaySeason.HALLOWEEN -> 115f + rng.nextFloat() * 140f
                    else -> 130f + rng.nextFloat() * 150f
                },
                sizeDp = 3.2f + rng.nextFloat() * 5.2f,
                color = palette[idx % palette.size],
                secondaryColor = palette[(idx + 2) % palette.size],
                kind = idx % 3,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                spinSpeed = (if (rng.nextBoolean()) 1f else -1f) * (120f + rng.nextFloat() * 180f)
            )
        }
    }

    LaunchedEffect(triggerKey) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1950, easing = FastOutSlowInEasing)
        )
    }

    val t = progress.value
    if (t >= 1f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        // Expanding soft radial glow flash at tap origin
        if (t < 0.45f) {
            val glowT = t / 0.45f
            val flashColor = when (holidaySeason) {
                HolidaySeason.HALLOWEEN -> Color(0xFFFF6D00)
                HolidaySeason.VALENTINE -> Color(0xFFFF4081)
                else -> Color(0xFFFFCA28)
            }
            val glowRadius = (26f + glowT * 115f).dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to flashColor.copy(alpha = (1f - glowT) * 0.42f),
                    0.6f to flashColor.copy(alpha = (1f - glowT) * 0.14f),
                    1.0f to Color.Transparent,
                    center = origin,
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = origin
            )
        }

        val timeSec = t * 1.95f
        val fadeOut = (1f - ((t - 0.55f) / 0.45f).coerceIn(0f, 1f))

        for (p in particles) {
            val drag = 1f - 0.52f * t
            val radialDist = p.initialSpeed * timeSec * drag
            val swirlAngle = p.angle + p.swirlDir * t * 0.72f
            val x = origin.x + cos(swirlAngle) * radialDist +
                sin(timeSec * 3.8f + p.phase) * 14f + p.driftX * t * t
            val verticalRise = if (holidaySeason == HolidaySeason.VALENTINE) -55f * timeSec else 0f
            val y = origin.y + sin(swirlAngle) * radialDist + verticalRise + 0.5f * p.gravity * timeSec * timeSec
            val twinkle = 0.72f + 0.28f * sin(timeSec * 10f + p.phase)
            val alpha = (fadeOut * twinkle).coerceIn(0f, 1f)
            if (alpha <= 0.01f) continue

            val sz = p.sizeDp.dp.toPx() * (0.75f + 0.35f * (1f - t))
            val c = p.color.copy(alpha = alpha)

            when (holidaySeason) {
                HolidaySeason.HALLOWEEN -> {
                    when (p.kind) {
                        0 -> drawBatSilhouette(
                            center = Offset(x, y),
                            wingSpan = sz * 2.3f,
                            wingLift = sin(timeSec * 14f + p.phase) * 0.42f,
                            color = c
                        )
                        1 -> drawSeasonalSparkle(Offset(x, y), sz * 0.95f, c)
                        else -> {
                            drawCircle(c.copy(alpha = alpha * 0.35f), radius = sz * 1.15f, center = Offset(x, y))
                            drawCircle(Color.White.copy(alpha = alpha * 0.85f), radius = sz * 0.42f, center = Offset(x, y))
                        }
                    }
                }
                HolidaySeason.VALENTINE -> {
                    when (p.kind) {
                        0 -> drawHeartShape(Offset(x, y), sz * 1.65f, c, tiltDegrees = sin(timeSec * 5f + p.phase) * 20f)
                        1 -> drawPetalShape(Offset(x, y), sz * 1.45f, c, rotationDegrees = p.spinSpeed * timeSec)
                        else -> drawSeasonalSparkle(Offset(x, y), sz * 0.85f, c)
                    }
                }
                HolidaySeason.EASTER -> {
                    when (p.kind) {
                        0 -> drawBlossomFlower(Offset(x, y), sz * 1.15f, c, Color(0xFFFFD54F).copy(alpha = alpha), p.spinSpeed * timeSec)
                        1 -> rotate(degrees = p.spinSpeed * 0.4f * timeSec, pivot = Offset(x, y)) {
                            drawPaintedEasterEgg(
                                center = Offset(x, y),
                                rx = sz * 0.62f,
                                ry = sz * 0.82f,
                                baseColor = c,
                                bandColor = p.secondaryColor.copy(alpha = alpha),
                                accentColor = Color.White.copy(alpha = alpha * 0.85f),
                                strokePx = 0.8.dp.toPx()
                            )
                        }
                        else -> drawSeasonalSparkle(Offset(x, y), sz * 0.85f, c)
                    }
                }
                else -> {}
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// VECTOR SHAPE PRIMITIVES
// ------------------------------------------------------------------------------------------------

private fun DrawScope.drawCornerSpiderweb(
    origin: Offset,
    maxRadius: Float,
    color: Color
) {
    val spokeCount = 6
    val startAngleRad = (PI * 0.52).toFloat() // ~94 deg (downward along right edge)
    val endAngleRad = (PI * 0.98).toFloat()   // ~176 deg (leftward along top edge)
    val stroke = Stroke(width = 0.85.dp.toPx(), cap = StrokeCap.Round)

    val angles = List(spokeCount) { i ->
        val t = i.toFloat() / (spokeCount - 1)
        startAngleRad + (endAngleRad - startAngleRad) * t
    }

    // Radial silk spokes
    for (angle in angles) {
        val end = Offset(
            x = origin.x + cos(angle) * maxRadius,
            y = origin.y + sin(angle) * maxRadius
        )
        drawLine(color = color, start = origin, end = end, strokeWidth = 0.85.dp.toPx(), cap = StrokeCap.Round)
    }

    // Concentric sagging silk rings
    val ringFractions = listOf(0.28f, 0.54f, 0.80f)
    for (rf in ringFractions) {
        val r = maxRadius * rf
        for (i in 0 until angles.size - 1) {
            val a1 = angles[i]
            val a2 = angles[i + 1]
            val p1 = Offset(origin.x + cos(a1) * r, origin.y + sin(a1) * r)
            val p2 = Offset(origin.x + cos(a2) * r, origin.y + sin(a2) * r)
            val midAngle = (a1 + a2) * 0.5f
            val sagR = r * 0.84f
            val ctrl = Offset(origin.x + cos(midAngle) * sagR, origin.y + sin(midAngle) * sagR)
            val seg = Path().apply {
                moveTo(p1.x, p1.y)
                quadraticTo(ctrl.x, ctrl.y, p2.x, p2.y)
            }
            drawPath(path = seg, color = color, style = stroke)
        }
    }
}

private fun DrawScope.drawBatSilhouette(
    center: Offset,
    wingSpan: Float,
    wingLift: Float,
    color: Color
) {
    val half = wingSpan * 0.5f
    val liftY = -half * wingLift
    val bodyH = half * 0.28f

    val path = Path().apply {
        moveTo(center.x, center.y - bodyH * 0.45f)
        // Right wing upper arc
        quadraticTo(center.x + half * 0.48f, center.y - half * 0.42f + liftY, center.x + half, center.y + liftY)
        // Right wing scalloped lower edge
        quadraticTo(center.x + half * 0.65f, center.y + bodyH * 0.55f + liftY * 0.35f, center.x + half * 0.35f, center.y + bodyH * 0.22f)
        quadraticTo(center.x + half * 0.16f, center.y + bodyH * 0.80f, center.x, center.y + bodyH * 0.55f)
        // Left wing scalloped lower edge
        quadraticTo(center.x - half * 0.16f, center.y + bodyH * 0.80f, center.x - half * 0.35f, center.y + bodyH * 0.22f)
        quadraticTo(center.x - half * 0.65f, center.y + bodyH * 0.55f + liftY * 0.35f, center.x - half, center.y + liftY)
        // Left wing upper arc
        quadraticTo(center.x - half * 0.48f, center.y - half * 0.42f + liftY, center.x, center.y - bodyH * 0.45f)
        close()
    }
    drawPath(path = path, color = color)
}

private fun DrawScope.drawCrescentMoon(
    center: Offset,
    radius: Float,
    color: Color
) {
    val path = Path().apply {
        moveTo(center.x + radius * 0.28f, center.y - radius * 0.92f)
        cubicTo(
            center.x - radius * 0.85f, center.y - radius * 0.72f,
            center.x - radius * 0.85f, center.y + radius * 0.72f,
            center.x + radius * 0.28f, center.y + radius * 0.92f
        )
        cubicTo(
            center.x - radius * 0.26f, center.y + radius * 0.55f,
            center.x - radius * 0.26f, center.y - radius * 0.55f,
            center.x + radius * 0.28f, center.y - radius * 0.92f
        )
        close()
    }
    drawPath(path = path, color = color)
}

private fun DrawScope.drawHeartShape(
    center: Offset,
    sizePx: Float,
    color: Color,
    tiltDegrees: Float = 0f
) {
    val half = sizePx * 0.5f
    rotate(degrees = tiltDegrees, pivot = center) {
        val path = Path().apply {
            moveTo(center.x, center.y + half * 0.88f)
            cubicTo(
                center.x - half * 1.18f, center.y + half * 0.12f,
                center.x - half * 0.98f, center.y - half * 0.92f,
                center.x, center.y - half * 0.32f
            )
            cubicTo(
                center.x + half * 0.98f, center.y - half * 0.92f,
                center.x + half * 1.18f, center.y + half * 0.12f,
                center.x, center.y + half * 0.88f
            )
            close()
        }
        drawPath(path = path, color = color)
    }
}

private fun DrawScope.drawPetalShape(
    center: Offset,
    sizePx: Float,
    color: Color,
    rotationDegrees: Float
) {
    val rx = sizePx * 0.55f
    val ry = sizePx * 0.32f
    rotate(degrees = rotationDegrees, pivot = center) {
        val path = Path().apply {
            moveTo(center.x - rx, center.y)
            quadraticTo(center.x - rx * 0.1f, center.y - ry * 1.25f, center.x + rx, center.y)
            quadraticTo(center.x - rx * 0.1f, center.y + ry * 1.25f, center.x - rx, center.y)
            close()
        }
        drawPath(path = path, color = color)
    }
}

private fun DrawScope.drawBlossomFlower(
    center: Offset,
    radius: Float,
    petalColor: Color,
    centerColor: Color,
    rotationDegrees: Float
) {
    for (i in 0 until 5) {
        val angleDeg = rotationDegrees + i * 72f
        val angleRad = (angleDeg * PI / 180.0).toFloat()
        val petalCenter = Offset(
            x = center.x + cos(angleRad) * radius * 0.56f,
            y = center.y + sin(angleRad) * radius * 0.56f
        )
        drawPetalShape(
            center = petalCenter,
            sizePx = radius * 0.92f,
            color = petalColor,
            rotationDegrees = angleDeg
        )
    }
    drawCircle(color = centerColor, radius = radius * 0.24f, center = center)
}

private fun DrawScope.drawPaintedEasterEgg(
    center: Offset,
    rx: Float,
    ry: Float,
    baseColor: Color,
    bandColor: Color,
    accentColor: Color,
    strokePx: Float
) {
    // Organic egg silhouette (narrower top, rounder base)
    val eggPath = Path().apply {
        moveTo(center.x, center.y - ry)
        cubicTo(
            center.x + rx * 0.82f, center.y - ry * 0.82f,
            center.x + rx * 1.08f, center.y + ry * 0.22f,
            center.x + rx * 0.72f, center.y + ry * 0.78f
        )
        cubicTo(
            center.x + rx * 0.42f, center.y + ry * 1.06f,
            center.x - rx * 0.42f, center.y + ry * 1.06f,
            center.x - rx * 0.72f, center.y + ry * 0.78f
        )
        cubicTo(
            center.x - rx * 1.08f, center.y + ry * 0.22f,
            center.x - rx * 0.82f, center.y - ry * 0.82f,
            center.x, center.y - ry
        )
        close()
    }
    drawPath(path = eggPath, color = baseColor)

    // Decorative spring zigzag band across the middle
    val zigPath = Path().apply {
        moveTo(center.x - rx * 0.78f, center.y + ry * 0.04f)
        lineTo(center.x - rx * 0.38f, center.y - ry * 0.16f)
        lineTo(center.x, center.y + ry * 0.08f)
        lineTo(center.x + rx * 0.38f, center.y - ry * 0.16f)
        lineTo(center.x + rx * 0.78f, center.y + ry * 0.04f)
    }
    drawPath(
        path = zigPath,
        color = bandColor,
        style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Tiny decorative dots
    val dotR = (rx * 0.15f).coerceAtLeast(0.8f)
    drawCircle(color = accentColor, radius = dotR, center = Offset(center.x - rx * 0.28f, center.y + ry * 0.42f))
    drawCircle(color = accentColor, radius = dotR, center = Offset(center.x + rx * 0.28f, center.y + ry * 0.42f))
    drawCircle(color = Color.White.copy(alpha = 0.65f), radius = dotR * 0.9f, center = Offset(center.x - rx * 0.26f, center.y - ry * 0.42f))
}

private fun DrawScope.drawSeasonalSparkle(
    center: Offset,
    radius: Float,
    color: Color
) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path = path, color = color)
}
