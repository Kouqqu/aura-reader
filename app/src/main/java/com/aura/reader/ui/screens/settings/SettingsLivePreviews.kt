package com.aura.reader.ui.screens.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aura.reader.data.model.AppDesignStyle
import com.aura.reader.ui.components.expressiveClickable
import com.aura.reader.ui.theme.LocalAppLanguage
import com.aura.reader.ui.theme.AppLanguage
import com.aura.reader.util.AppIconSwitcher
import com.aura.reader.util.AppLauncherIcon

/**
 * Compact live Canvas mini-preview of the chosen interface style (Material 3 vs Liquid Glass)
 * drawn in the active theme's real colors (inspired by Mornye 5.6.0's compact settings drawings).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DesignStyleLivePreviewStrip(
    currentStyle: AppDesignStyle,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isGlass = currentStyle == AppDesignStyle.LIQUID_GLASS

    val cardColor by animateColorAsState(
        targetValue = if (isGlass) scheme.primaryContainer.copy(alpha = 0.45f) else scheme.surfaceContainerHigh,
        animationSpec = motion.defaultEffectsSpec(),
        label = "previewCardColor"
    )
    val dockColor by animateColorAsState(
        targetValue = if (isGlass) scheme.primary.copy(alpha = 0.25f) else scheme.secondaryContainer,
        animationSpec = motion.defaultEffectsSpec(),
        label = "previewDockColor"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
                .padding(12.dp)
        ) {
            val w = size.width
            val h = size.height
            // Mini hero card on left
            drawRoundRect(
                color = cardColor,
                topLeft = Offset(0f, 0f),
                size = Size(w * 0.46f, h * 0.68f),
                cornerRadius = CornerRadius(10.dp.toPx())
            )
            // Cover accent inside hero
            drawRoundRect(
                color = scheme.primary.copy(alpha = 0.8f),
                topLeft = Offset(8.dp.toPx(), 8.dp.toPx()),
                size = Size(22.dp.toPx(), h * 0.44f),
                cornerRadius = CornerRadius(5.dp.toPx())
            )
            // Mini list cards on right
            drawRoundRect(
                color = cardColor,
                topLeft = Offset(w * 0.51f, 0f),
                size = Size(w * 0.49f, h * 0.30f),
                cornerRadius = CornerRadius(8.dp.toPx())
            )
            drawRoundRect(
                color = cardColor,
                topLeft = Offset(w * 0.51f, h * 0.38f),
                size = Size(w * 0.49f, h * 0.30f),
                cornerRadius = CornerRadius(8.dp.toPx())
            )
            // Floating bottom dock
            val dockW = w * 0.56f
            val dockH = 14.dp.toPx()
            drawRoundRect(
                color = dockColor,
                topLeft = Offset((w - dockW) / 2f, h - dockH),
                size = Size(dockW, dockH),
                cornerRadius = CornerRadius(dockH / 2f)
            )
            // Active pill in dock
            drawRoundRect(
                color = scheme.primary,
                topLeft = Offset((w - dockW) / 2f + 6.dp.toPx(), h - dockH + 3.dp.toPx()),
                size = Size(dockW * 0.32f, dockH - 6.dp.toPx()),
                cornerRadius = CornerRadius(dockH / 2f)
            )
        }
    }
}

/**
 * Theme-matched dynamic App Icon selector (Mornye 5.6.0 App icon in your color).
 */
@Composable
internal fun AppIconPickerSection(
    colorPreset: String,
    isGlass: Boolean
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val isRu = lang == AppLanguage.RU || lang == AppLanguage.UK || lang == AppLanguage.BE
    var selectedIcon by remember { mutableStateOf(AppIconSwitcher.currentIcon(context)) }

    ExpressiveSettingsGroup {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRu) "Иконка приложения" else "App icon",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isRu) "Обновится на рабочем столе после выхода" else "Updates on your home screen when you leave",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val matched = AppLauncherIcon.matchForColorPreset(colorPreset)
                            selectedIcon = matched
                            AppIconSwitcher.applyIcon(context, matched)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isRu) "В тон темы" else "Match theme",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AppLauncherIcon.entries.forEach { icon ->
                    val isSelected = selectedIcon == icon
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .expressiveClickable {
                                selectedIcon = icon
                                AppIconSwitcher.applyIcon(context, icon)
                            }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(icon.swatchColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isRu) icon.labelRu else icon.labelEn,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
