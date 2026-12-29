package com.aura.reader.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import com.aura.reader.ui.theme.LocalAppStrings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.reader.data.model.Book

@Composable
fun EmptyLibraryView(
    onAddBooks: () -> Unit,
    onOpenSample: () -> Unit
) {
    val strings = LocalAppStrings.current
    com.aura.reader.ui.components.ExpressiveStatusPlaceholder(
        icon = Icons.AutoMirrored.Outlined.MenuBook,
        title = strings.emptyLibraryTitle,
        reason = strings.emptyLibrarySubtitle,
        primaryActionLabel = strings.addBooks,
        primaryActionIcon = Icons.Rounded.Add,
        onPrimaryAction = onAddBooks,
        secondaryActionLabel = strings.openSampleBook,
        secondaryActionIcon = Icons.Rounded.AutoStories,
        onSecondaryAction = onOpenSample
    )
}
@Composable
fun AuraLogoIcon(
    modifier: Modifier = Modifier.size(28.dp),
    bookColor: Color = MaterialTheme.colorScheme.primary,
    lineColor: Color = MaterialTheme.colorScheme.primaryContainer
) {
    androidx.compose.foundation.Image(
        painter = painterResource(com.aura.reader.R.drawable.ic_aura_logo),
        contentDescription = "Aura Logo",
        modifier = modifier
    )
}
