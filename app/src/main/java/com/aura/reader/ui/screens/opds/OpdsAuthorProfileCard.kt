package com.aura.reader.ui.screens.opds

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.aura.reader.data.model.AppDesignStyle
import com.aura.reader.data.model.FlibustaAuthorProfile
import com.aura.reader.ui.components.KyantLiquidButton
import com.aura.reader.ui.theme.LocalAppDesignStyle
import com.aura.reader.ui.theme.LocalAppStrings
import com.aura.reader.ui.theme.LocalEInkMode
import com.aura.reader.ui.theme.authorBioCollapse
import com.aura.reader.ui.theme.authorBioReadMore
import com.aura.reader.ui.theme.authorBooksCountLabel
import com.aura.reader.ui.theme.authorSeriesCountLabel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OpdsAuthorProfileCard(
    profile: FlibustaAuthorProfile?,
    fallbackName: String,
    isLoading: Boolean,
    booksCount: Int,
    seriesCount: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isEInk = LocalEInkMode.current
    val isGlass = !isEInk && LocalAppDesignStyle.current == AppDesignStyle.LIQUID_GLASS
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    var bioExpanded by remember(profile?.authorId) { mutableStateOf(false) }
    var bioHasOverflow by remember(profile?.authorId) { mutableStateOf(false) }
    var showFullPhoto by remember(profile?.authorId) { mutableStateOf(false) }

    val displayName = profile?.name?.takeIf { it.isNotBlank() } ?: fallbackName
    val photoUrl = profile?.photoUrl?.takeIf { it.isNotBlank() }

    if (showFullPhoto && photoUrl != null) {
        AuthorPhotoViewerDialog(
            photoUrl = photoUrl,
            authorName = displayName,
            onDismiss = { showFullPhoto = false }
        )
    }

    val cardShape = RoundedCornerShape(
        when {
            isEInk -> 16.dp
            isGlass -> 24.dp
            else -> 28.dp
        }
    )
    val cardColor = when {
        isEInk -> Color.White
        isGlass -> if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.72f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val cardBorder = when {
        isEInk -> BorderStroke(1.dp, Color.Black)
        isGlass -> BorderStroke(
            width = 0.6.dp,
            color = if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.10f)
        )
        else -> null
    }
    val portraitShape = RoundedCornerShape(if (isGlass) 18.dp else 22.dp)
    val portraitBorder = when {
        isEInk -> BorderStroke(1.dp, Color.Black)
        isGlass -> BorderStroke(
            width = 0.6.dp,
            color = if (isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.10f)
        )
        else -> null
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
        shape = cardShape,
        color = cardColor,
        border = cardBorder,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (isGlass) 16.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(if (isGlass) 12.dp else 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Portrait photo or styled avatar
                Surface(
                    modifier = Modifier
                        .size(width = 76.dp, height = 96.dp)
                        .clip(portraitShape)
                        .then(
                            if (photoUrl != null) Modifier.clickable { showFullPhoto = true } else Modifier
                        ),
                    shape = portraitShape,
                    color = if (isGlass) {
                        if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    border = portraitBorder
                ) {
                    if (photoUrl != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(photoUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    if (isGlass || isEInk) {
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isEInk) 0.4f else 0.55f),
                                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (isEInk) 0.2f else 0.35f)
                                            )
                                        )
                                    } else {
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                MaterialTheme.colorScheme.primaryContainer,
                                                MaterialTheme.colorScheme.secondaryContainer
                                            )
                                        )
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                val initials = remember(displayName) {
                                    displayName.split(" ")
                                        .filter { it.isNotBlank() }
                                        .take(2)
                                        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                                        .joinToString("")
                                }
                                if (initials.isNotBlank()) {
                                    Text(
                                        text = initials,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Name, life dates, and catalog stats
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = displayName,
                        style = if (isGlass) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    val lifeDates = profile?.lifeDates?.takeIf { it.isNotBlank() }
                    if (lifeDates != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HistoryEdu,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = lifeDates,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val statsParts = buildList {
                        if (booksCount > 0) add(strings.authorBooksCountLabel(booksCount))
                        if (seriesCount > 0) add(strings.authorSeriesCountLabel(seriesCount))
                    }
                    if (statsParts.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            statsParts.forEachIndexed { idx, stat ->
                                Surface(
                                    shape = if (isGlass) RoundedCornerShape(8.dp) else CircleShape,
                                    color = when {
                                        isEInk -> Color.Transparent
                                        isGlass -> if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
                                        idx == 0 -> MaterialTheme.colorScheme.primaryContainer
                                        else -> MaterialTheme.colorScheme.secondaryContainer
                                    },
                                    border = when {
                                        isEInk -> BorderStroke(0.8.dp, Color.Black)
                                        isGlass -> BorderStroke(
                                            0.5.dp,
                                            if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
                                        )
                                        else -> null
                                    }
                                ) {
                                    Text(
                                        text = stat,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isGlass) FontWeight.Medium else FontWeight.SemiBold,
                                        color = when {
                                            isEInk -> Color.Black
                                            isGlass -> MaterialTheme.colorScheme.onSurfaceVariant
                                            idx == 0 -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Genres
            if (profile != null && profile.genres.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    profile.genres.forEach { genre ->
                        Surface(
                            shape = if (isGlass) RoundedCornerShape(10.dp) else CircleShape,
                            color = when {
                                isEInk -> Color.Transparent
                                isGlass -> if (isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f)
                                else -> MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            border = if (isEInk) {
                                BorderStroke(0.8.dp, Color.Black)
                            } else if (isGlass) {
                                BorderStroke(
                                    0.5.dp,
                                    if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.07f)
                                )
                            } else null
                        ) {
                            Text(
                                text = genre,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = if (isGlass) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Biography (collapsible)
            if (profile != null && profile.bio.isNotBlank()) {
                val bioContent: @Composable () -> Unit = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = profile.bio,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (bioExpanded) Int.MAX_VALUE else 4,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { layoutResult ->
                                if (!bioExpanded) {
                                    bioHasOverflow = layoutResult.hasVisualOverflow
                                }
                            }
                        )
                        if (bioHasOverflow || bioExpanded) {
                            if (isGlass) {
                                KyantLiquidButton(
                                    onClick = { bioExpanded = !bioExpanded },
                                    height = 32.dp,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    surfaceBackdropColor = if (isDark) Color(0xFF1F2128) else Color(0xFFF3F4F8)
                                ) {
                                    Text(
                                        text = if (bioExpanded) strings.authorBioCollapse else strings.authorBioReadMore,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Icon(
                                        imageVector = if (bioExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            } else {
                                Surface(
                                    onClick = { bioExpanded = !bioExpanded },
                                    shape = CircleShape,
                                    color = if (isEInk) Color.Transparent else MaterialTheme.colorScheme.primaryContainer,
                                    border = if (isEInk) BorderStroke(0.8.dp, Color.Black) else null
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (bioExpanded) strings.authorBioCollapse else strings.authorBioReadMore,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isEInk) Color.Black else MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Icon(
                                            imageVector = if (bioExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = if (isEInk) Color.Black else MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isGlass || isEInk) {
                    HorizontalDivider(
                        thickness = if (isEInk) 0.8.dp else 0.5.dp,
                        color = if (isEInk) {
                            Color.Black.copy(alpha = 0.25f)
                        } else if (isDark) {
                            Color.White.copy(alpha = 0.10f)
                        } else {
                            Color.Black.copy(alpha = 0.08f)
                        }
                    )
                    bioContent()
                } else {
                    // Material 3 Expressive: nested tonal container instead of horizontal divider
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.padding(14.dp)) {
                            bioContent()
                        }
                    }
                }
            }

            // External links from #divabio (Wikipedia, official site, etc.)
            if (profile != null && profile.externalLinks.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    profile.externalLinks.forEach { link ->
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    try {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url)))
                                    } catch (_: Throwable) {
                                    }
                                },
                            shape = CircleShape,
                            color = when {
                                isEInk -> Color.Transparent
                                isGlass -> if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
                                else -> MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            border = when {
                                isEInk -> BorderStroke(0.8.dp, Color.Black)
                                isGlass -> BorderStroke(
                                    0.5.dp,
                                    if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.10f)
                                )
                                else -> null
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                    tint = if (isEInk) Color.Black else MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = link.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isEInk) Color.Black else if (isGlass) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthorPhotoViewerDialog(
    photoUrl: String,
    authorName: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.88f))
                .clickable(onClick = onDismiss)
                .padding(24.dp)
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 16.dp)
                    .background(Color.White.copy(alpha = 0.14f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = Color.White
                )
            }

            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(photoUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = authorName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                        .clip(RoundedCornerShape(20.dp))
                )
                if (authorName.isNotBlank()) {
                    Text(
                        text = authorName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }
        }
    }
}
