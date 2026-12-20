package com.aura.reader.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.roundToInt

/**
 * Tactile "Paper Flip" haptic engine for modern linear resonant actuators (LRA).
 *
 * Uses Android 11/12+ [VibrationEffect.Composition] primitives (`PRIMITIVE_LOW_TICK`,
 * `PRIMITIVE_QUICK_RISE`, `PRIMITIVE_THUD`, `PRIMITIVE_SLOW_RISE`) with smooth amplitude
 * curves to emulate paper rustle during drag, a soft page landing on flip, and distinct
 * chords for chapter boundaries and book completion.
 *
 * Gracefully degrades to amplitude-modulated waveforms (API 26–29) or standard
 * [HapticFeedback] when primitives are unsupported.
 */
class PageTurnHaptics(
    context: Context,
    private val fallbackHaptic: HapticFeedback
) {
    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()?.takeIf { runCatching { it.hasVibrator() }.getOrDefault(false) }

    private val supportsAmplitude: Boolean = vibrator?.let { v ->
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            runCatching { v.hasAmplitudeControl() }.getOrDefault(false)
    } ?: false

    private val hasLowTick: Boolean = checkPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, Build.VERSION_CODES.S)
    private val hasThud: Boolean = checkPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, Build.VERSION_CODES.S)
    private val hasQuickRise: Boolean = checkPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, Build.VERSION_CODES.R)
    private val hasSlowRise: Boolean = checkPrimitive(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE, Build.VERSION_CODES.R)
    private val hasTick: Boolean = checkPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, Build.VERSION_CODES.R)
    private val hasClick: Boolean = checkPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, Build.VERSION_CODES.R)

    private var lastRustleMs: Long = 0L

    private fun checkPrimitive(primitiveId: Int, minSdk: Int): Boolean {
        val v = vibrator ?: return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Build.VERSION.SDK_INT < minSdk) return false
        return runCatching { v.areAllPrimitivesSupported(primitiveId) }.getOrDefault(false)
    }

    private fun playEffect(effect: VibrationEffect) {
        val v = vibrator ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_TOUCH)
                    .build()
                v.vibrate(effect, attrs)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(effect)
            }
        } catch (_: Throwable) {
        }
    }

    /**
     * Subtle rising paper-grain micro-tick while the user drags a page across the screen.
     * [progress] in `0f..1f` represents how far into the turn the page has moved:
     * amplitude rises gently toward the fold apex (~0.55) and softens slightly after.
     */
    fun performPaperRustle(progress: Float) {
        val now = System.currentTimeMillis()
        if (now - lastRustleMs < 28L) return
        lastRustleMs = now

        val p = progress.coerceIn(0f, 1f)
        // Smooth rise up to the fold crest (~0.55), then gentle taper as the leaf falls over
        val curve = if (p <= 0.55f) {
            (p / 0.55f)
        } else {
            1f - ((p - 0.55f) / 0.45f) * 0.35f
        }.coerceIn(0f, 1f)
        val scale = (0.34f + 0.34f * curve).coerceIn(0.32f, 0.70f)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && vibrator != null) {
            when {
                hasLowTick -> {
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scale)
                        .compose()
                    playEffect(effect)
                    return
                }
                hasTick -> {
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, (scale * 0.85f).coerceIn(0.28f, 0.62f))
                        .compose()
                    playEffect(effect)
                    return
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && supportsAmplitude) {
            val amp = (55 + (85 * curve)).roundToInt().coerceIn(1, 255)
            playEffect(VibrationEffect.createOneShot(8L, amp))
        } else {
            fallbackHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    /**
     * Soft paper-leaf landing when a page flips.
     * - [fromTap] = true: includes a delicate rising swish before the landing thud.
     * - [fromTap] = false: user already felt the rising drag rustle, so plays a warm paper settle.
     */
    fun performPaperFlip(fromTap: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && vibrator != null) {
            val comp = VibrationEffect.startComposition()
            var added = false
            if (fromTap && hasQuickRise) {
                comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.28f)
                added = true
            } else if (hasLowTick) {
                comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.24f)
                added = true
            }

            val delayMs = if (fromTap) 14 else 10
            when {
                hasThud -> {
                    comp.addPrimitive(
                        VibrationEffect.Composition.PRIMITIVE_THUD,
                        if (fromTap) 0.32f else 0.34f,
                        if (added) delayMs else 0
                    )
                    added = true
                }
                hasLowTick -> {
                    comp.addPrimitive(
                        VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                        0.34f,
                        if (added) delayMs else 0
                    )
                    added = true
                }
                hasClick -> {
                    comp.addPrimitive(
                        VibrationEffect.Composition.PRIMITIVE_CLICK,
                        0.30f,
                        if (added) delayMs else 0
                    )
                    added = true
                }
            }

            if (added) {
                playEffect(comp.compose())
                return
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && supportsAmplitude) {
            val timings = if (fromTap) longArrayOf(0, 7, 12, 12) else longArrayOf(0, 6, 10, 12)
            val amps = if (fromTap) intArrayOf(0, 45, 0, 78) else intArrayOf(0, 38, 0, 82)
            playEffect(VibrationEffect.createWaveform(timings, amps, -1))
        } else {
            fallbackHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    /**
     * Deeper two-stage tactile chord when crossing a chapter boundary.
     */
    fun performChapterTurn() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && vibrator != null) {
            val comp = VibrationEffect.startComposition()
            var added = false
            if (hasQuickRise) {
                comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.48f)
                added = true
            }
            if (hasThud) {
                comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.80f, if (added) 18 else 0)
                added = true
            } else if (hasClick) {
                comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.72f, if (added) 16 else 0)
                added = true
            }
            if (hasLowTick) {
                comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.42f, if (added) 20 else 0)
                added = true
            }
            if (added) {
                playEffect(comp.compose())
                return
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && supportsAmplitude) {
            playEffect(
                VibrationEffect.createWaveform(
                    longArrayOf(0, 12, 18, 20),
                    intArrayOf(0, 95, 0, 175),
                    -1
                )
            )
        } else {
            fallbackHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    /**
     * Distinct warm closing cadence when reaching the final page of the book.
     */
    fun performBookEnd() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && vibrator != null) {
            val comp = VibrationEffect.startComposition()
            var added = false
            if (hasSlowRise) {
                comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE, 0.64f)
                added = true
            } else if (hasQuickRise) {
                comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.58f)
                added = true
            }
            if (hasThud) {
                comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.88f, if (added) 26 else 0)
                comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.56f, 34)
                added = true
            } else if (hasClick) {
                comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.78f, if (added) 24 else 0)
                added = true
            }
            if (added) {
                playEffect(comp.compose())
                return
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && supportsAmplitude) {
            playEffect(
                VibrationEffect.createWaveform(
                    longArrayOf(0, 18, 24, 22, 30, 16),
                    intArrayOf(0, 90, 0, 185, 0, 115),
                    -1
                )
            )
        } else {
            fallbackHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
}

@Composable
fun rememberPageTurnHaptics(): PageTurnHaptics {
    val context = LocalContext.current
    val fallback = LocalHapticFeedback.current
    return remember(context, fallback) {
        PageTurnHaptics(context.applicationContext, fallback)
    }
}
