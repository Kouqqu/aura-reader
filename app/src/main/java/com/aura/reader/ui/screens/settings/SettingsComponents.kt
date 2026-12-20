package com.aura.reader.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aura.reader.R
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.sp
import com.aura.reader.data.model.AppDesignStyle
import com.aura.reader.data.model.AppSettings
import com.aura.reader.data.model.ReaderSettings
import com.aura.reader.ui.components.LiquidGlassSurface
import com.aura.reader.ui.components.LiquidGlassSwitch
import com.aura.reader.ui.components.LiquidGlassFilterChip
import com.aura.reader.data.model.ReaderThemeMode
import com.aura.reader.data.opds.OpdsService
import com.aura.reader.ui.components.PixelFullScreenBurst
import com.aura.reader.ui.screens.library.UpdateCheckState
import com.aura.reader.ui.components.expressiveBounce
import com.aura.reader.ui.components.expressiveClickable
import com.aura.reader.ui.components.jellyOverscroll
import com.aura.reader.ui.components.sheetScrollIsolation
import com.aura.reader.ui.theme.AmoledBackground
import com.aura.reader.ui.theme.AmoledText
import com.aura.reader.ui.theme.AppLanguage
import androidx.compose.foundation.layout.navigationBarsPadding
import com.aura.reader.ui.theme.LocalAppStrings
import com.aura.reader.ui.theme.SepiaBackground
import com.aura.reader.ui.theme.SepiaText

internal val LocalIsLiquidGlass = compositionLocalOf { false }
internal val LocalIsThemeDark = compositionLocalOf { true }
internal val LocalIsSepia = compositionLocalOf { false }
internal val LocalIsAmoled = compositionLocalOf { false }


@Composable
internal fun ExpressiveThemePill(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    previewBgColor: Color,
    previewTextColor: Color,
    getSheetCoordinates: () -> LayoutCoordinates?,
    onClick: (Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    var pillCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isGlass = LocalIsLiquidGlass.current
    val isDark = LocalIsThemeDark.current

    val containerColor = if (isSelected) {
        previewBgColor
    } else {
        if (isGlass) {
            if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
        }
    }
    val contentColor = if (isSelected) previewTextColor else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        if (isGlass) {
            if (isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
        }
    }
    val borderWidth = if (isSelected) 2.dp else 0.85.dp

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val sheet = getSheetCoordinates()
            val btn = pillCoordinates
            val centerOffset = if (sheet != null && sheet.isAttached && btn != null && btn.isAttached) {
                sheet.localPositionOf(btn, Offset(btn.size.width / 2f, btn.size.height / 2f))
            } else {
                Offset(btn?.size?.width?.div(2f) ?: 100f, 100f)
            }
            onClick(centerOffset)
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(borderWidth, borderColor),
        modifier = modifier
            .height(48.dp)
            .expressiveBounce(interactionSource)
            .onGloballyPositioned { pillCoordinates = it }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = contentColor,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun SettingsIconBox(
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
    contentDescription: String? = null
) {
    val isGlass = LocalIsLiquidGlass.current
    if (isGlass) {
        val isDark = LocalIsThemeDark.current
        val isMatYou = com.aura.reader.ui.components.LocalMaterialYouEnabled.current
        val bg = if (isDark) {
            if (isMatYou) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.50f)
            else MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            if (isMatYou) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            else Color(0x10000000)
        }
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = bg,
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    } else {
        Surface(
            shape = CircleShape,
            color = containerColor,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun SettingsPainterIconBox(
    painter: Painter,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    contentDescription: String? = null
) {
    val isGlass = LocalIsLiquidGlass.current
    if (isGlass) {
        val isDark = LocalIsThemeDark.current
        val isMatYou = com.aura.reader.ui.components.LocalMaterialYouEnabled.current
        val bg = if (isDark) {
            if (isMatYou) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.50f)
            else MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            if (isMatYou) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            else Color(0x10000000)
        }
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = bg,
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painter,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    } else {
        Surface(
            shape = CircleShape,
            color = containerColor,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painter,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}


@Composable
internal fun ExpressiveSettingsGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val isGlass = LocalIsLiquidGlass.current
    val isMatYou = com.aura.reader.ui.components.LocalMaterialYouEnabled.current
    if (isGlass) {
        val isDark = LocalIsThemeDark.current
        val isSepia = LocalIsSepia.current
        val isAmoled = LocalIsAmoled.current
        val cardColor = if (isDark) {
            if (isAmoled) Color(0xFF0F0F0F)
            else MaterialTheme.colorScheme.surfaceContainer
        } else if (isSepia) {
            Color(0xFFFAF2E7)
        } else {
            if (isMatYou) MaterialTheme.colorScheme.surfaceContainerLow else Color(0xFFFFFFFF)
        }
        LiquidGlassSurface(
            shape = RoundedCornerShape(22.dp),
            isDark = isDark,
            shadowElevation = if (isDark) 0.dp else 3.dp,
            tintColor = cardColor,
            modifier = modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    } else {
        // Material 3 Expressive: segmented linked-corner cards (24.dp outer, 6.dp inner, 3.dp gap)
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp)),
            content = content
        )
    }
}

@Composable
internal fun Modifier.settingsSegmentSurface(isGlass: Boolean): Modifier =
    if (isGlass) {
        this.fillMaxWidth()
    } else {
        this
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    }

@Composable
internal fun ExpressiveDivider() {
    val isGlass = LocalIsLiquidGlass.current
    if (isGlass) {
        HorizontalDivider(
            thickness = 0.5.dp,
            modifier = Modifier.padding(start = 62.dp, end = 16.dp),
            color = if (LocalIsThemeDark.current) {
                Color.White.copy(alpha = 0.08f)
            } else {
                Color.Black.copy(alpha = 0.08f)
            }
        )
    } else {
        Spacer(modifier = Modifier.height(3.dp))
    }
}

@Composable
internal fun ExpressiveSettingsRow(
    title: String,
    subtitle: String? = null,
    icon: @Composable () -> Unit,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit
) {
    val isGlass = LocalIsLiquidGlass.current
    val hPad = if (isGlass) 16.dp else 18.dp
    val vPad = if (isGlass) 13.dp else 16.dp

    val baseModifier = Modifier.settingsSegmentSurface(isGlass)
    val rowModifier = if (onClick != null) {
        baseModifier
            .then(if (isGlass) Modifier.clip(RoundedCornerShape(14.dp)) else Modifier)
            .expressiveClickable(
                scaleDown = if (isGlass) 0.98f else 0.988f,
                hasRipple = !isGlass,
                onClick = onClick
            )
            .padding(horizontal = hPad, vertical = vPad)
    } else {
        baseModifier.padding(horizontal = hPad, vertical = vPad)
    }

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        ) {
            icon()
            Spacer(modifier = Modifier.width(if (isGlass) 12.dp else 16.dp))
            Column {
                Text(
                    text = title,
                    style = if (isGlass) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleMedium,
                    fontWeight = if (isGlass) FontWeight.SemiBold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f)
                    )
                }
            }
        }
        trailing()
    }
}
