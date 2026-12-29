package com.aura.reader.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import com.aura.reader.ui.theme.LocalEInkMode

/**
 * Pure helper computing whether a numeric label increased or decreased so
 * [RollingCountText] rolls digits upward on increase and downward on decrease.
 */
internal fun rollingDirection(previousText: String, nextText: String): Int {
    val prevNum = previousText.filter { it.isDigit() || it == '-' }.toLongOrNull()
    val nextNum = nextText.filter { it.isDigit() || it == '-' }.toLongOrNull()
    return when {
        prevNum == null || nextNum == null -> 1
        nextNum >= prevNum -> 1
        else -> -1
    }
}

/**
 * Digit-by-digit vertically rolling numeric text (inspired by Mornye's rolling_count_text).
 * Uses tabular figures so width stays steady during transitions and snaps immediately on E-Ink
 * or low-tier motion profiles.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RollingCountText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    style: TextStyle = LocalTextStyle.current
) {
    val isEInk = LocalEInkMode.current
    val motionTier = LocalDeviceMotionTier.current
    val mergedStyle = style.copy(
        fontFeatureSettings = "tnum",
        fontSize = if (fontSize != TextUnit.Unspecified) fontSize else style.fontSize,
        fontWeight = fontWeight ?: style.fontWeight,
        color = if (color != Color.Unspecified) color else style.color
    )

    if (isEInk || !motionTier.atLeast(DeviceMotionTier.MID)) {
        Text(text = text, modifier = modifier, style = mergedStyle, maxLines = 1)
        return
    }

    var previousText by remember { mutableStateOf(text) }
    val direction = remember(text) { rollingDirection(previousText, text) }
    SideEffect { previousText = text }

    val motion = MaterialTheme.motionScheme

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        text.forEachIndexed { index, char ->
            // Key by index from right so tens/ones keep their slot when digit count changes
            val slotKey = text.length - index
            AnimatedContent(
                targetState = char,
                transitionSpec = {
                    if (targetState == initialState) {
                        ContentTransform(fadeIn(), fadeOut())
                    } else {
                        val enter = slideInVertically(
                            animationSpec = motion.fastSpatialSpec()
                        ) { fullHeight -> if (direction >= 0) fullHeight else -fullHeight } +
                            fadeIn(animationSpec = motion.fastEffectsSpec())
                        val exit = slideOutVertically(
                            animationSpec = motion.fastSpatialSpec()
                        ) { fullHeight -> if (direction >= 0) -fullHeight else fullHeight } +
                            fadeOut(animationSpec = motion.fastEffectsSpec())
                        (enter togetherWith exit).using(SizeTransform(clip = false))
                    }
                },
                label = "rollingDigit_$slotKey"
            ) { targetChar ->
                Text(
                    text = targetChar.toString(),
                    style = mergedStyle,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
