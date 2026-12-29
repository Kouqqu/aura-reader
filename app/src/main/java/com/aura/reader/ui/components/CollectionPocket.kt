package com.aura.reader.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aura.reader.data.model.Book
import com.aura.reader.ui.theme.LocalAppStrings
import com.aura.reader.ui.theme.LocalEInkMode
import com.aura.reader.ui.theme.inFavorites
import com.aura.reader.ui.theme.userCollectionsLabel

/**
 * Pure helper returning up to [maxCovers] distinct cover strings for a collection pocket,
 * placing [activeBook] first when it belongs to the collection so it visibly peeks out.
 */
internal fun pocketPreviewCovers(
    collectionName: String,
    allBooks: List<Book>,
    activeBook: Book? = null,
    maxCovers: Int = 3
): List<String?> {
    val members = allBooks.filter { collectionName in it.collections }
    val ordered = if (activeBook != null && collectionName in activeBook.collections) {
        listOf(activeBook) + members.filter { it.id != activeBook.id }
    } else {
        members
    }
    return ordered.take(maxCovers).map { it.coverBase64 }
}

/**
 * Tactile collection "pocket" (inspired by Mornye 5.6.1's PlaylistPocket):
 * book covers peek out over a dipped pocket front; tapping toggles membership
 * immediately with a spring drop-in animation — no Done button required.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CollectionPocketCard(
    name: String,
    bookCount: Int,
    previewCovers: List<String?>,
    isSelected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isEInk = LocalEInkMode.current
    val motion = MaterialTheme.motionScheme

    val peekLift by animateDpAsState(
        targetValue = if (isSelected) 12.dp else 4.dp,
        animationSpec = motion.defaultSpatialSpec(),
        label = "pocketPeekLift"
    )
    val pocketColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = motion.defaultEffectsSpec(),
        label = "pocketColor"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        },
        animationSpec = motion.defaultEffectsSpec(),
        label = "pocketBorder"
    )
    val badgeScale by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = motion.fastSpatialSpec(),
        label = "pocketBadge"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .expressiveClickable(enabled = true) {
                if (!isEInk) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggle()
            }
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(98.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Peeking book covers behind the pocket lip
            val coversToDraw = previewCovers.take(3)
            coversToDraw.forEachIndexed { idx, coverBase64 ->
                val spreadOffset = when (coversToDraw.size) {
                    1 -> 0.dp
                    2 -> if (idx == 0) (-12).dp else 12.dp
                    else -> when (idx) {
                        0 -> (-18).dp
                        1 -> 0.dp
                        else -> 18.dp
                    }
                }
                val tiltDeg = when (coversToDraw.size) {
                    1 -> 0f
                    2 -> if (idx == 0) -6f else 6f
                    else -> when (idx) {
                        0 -> -9f
                        1 -> 0f
                        else -> 9f
                    }
                }
                val dropOffset = if (idx == 0 && isSelected) -peekLift else -4.dp

                PocketMiniCover(
                    coverBase64 = coverBase64,
                    modifier = Modifier
                        .offset(x = spreadOffset, y = dropOffset - 16.dp)
                        .size(width = 44.dp, height = 62.dp)
                        .graphicsLayer {
                            rotationZ = if (isEInk) 0f else tiltDeg
                        }
                )
            }

            // Pocket front with curved top dip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val r = 16.dp.toPx()
                    val dip = 10.dp.toPx()
                    val path = Path().apply {
                        moveTo(0f, r)
                        quadraticTo(0f, 0f, r, 0f)
                        lineTo(w * 0.28f, 0f)
                        cubicTo(w * 0.38f, 0f, w * 0.40f, dip, w * 0.50f, dip)
                        cubicTo(w * 0.60f, dip, w * 0.62f, 0f, w * 0.72f, 0f)
                        lineTo(w - r, 0f)
                        quadraticTo(w, 0f, w, r)
                        lineTo(w, h - r)
                        quadraticTo(w, h, w - r, h)
                        lineTo(r, h)
                        quadraticTo(0f, h, 0f, h - r)
                        close()
                    }
                    drawPath(path = path, color = pocketColor)
                }

                // Subtle border outline + count label inside pocket
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                        .border(
                            width = if (isSelected) 1.5.dp else 0.75.dp,
                            color = borderColor,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        RollingCountText(
                            text = bookCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        if (badgeScale > 0.05f) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer {
                                        scaleX = badgeScale
                                        scaleY = badgeScale
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PocketMiniCover(
    coverBase64: String?,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(coverBase64) {
        if (coverBase64.isNullOrBlank()) null
        else runCatching {
            val bytes = Base64.decode(coverBase64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        shadowElevation = 3.dp,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Instant-toggle Collection Pocket bottom sheet replacing the legacy AlertDialog.
 * Tapping any pocket or shelf immediately persists the change with spring feedback.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CollectionPocketSheet(
    book: Book,
    allBooks: List<Book>,
    userCollections: List<String>,
    onDismiss: () -> Unit,
    onSavePlacement: (bookId: String, collections: List<String>, manualShelf: String?, isFavorite: Boolean) -> Unit,
    onNewCollectionRequested: () -> Unit
) {
    val strings = LocalAppStrings.current
    val currentCollections = remember(book.id, book.collections) { book.collections }
    val currentShelf = book.manualShelf
    val currentFav = book.isFavorite

    ExpressiveModalBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 4.dp)
        ) {
            Text(
                text = strings.addToCollection,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = book.title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp, bottom = 14.dp)
            )

            // Quick shelf + favorite chips (instant apply)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = currentFav,
                    onClick = {
                        onSavePlacement(book.id, currentCollections, currentShelf, !currentFav)
                    },
                    label = { Text(strings.inFavorites) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (currentFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
                val shelves: List<Pair<String?, String>> = listOf(
                    null to "Авто",
                    "READING" to "Читаю",
                    "UNREAD" to "Непрочитанные",
                    "FINISHED" to "Прочитано"
                )
                shelves.forEach { (shelfKey, label) ->
                    FilterChip(
                        selected = currentShelf == shelfKey,
                        onClick = {
                            onSavePlacement(book.id, currentCollections, shelfKey, currentFav)
                        },
                        label = { Text(label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = strings.userCollectionsLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(10.dp))

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            ) {
                items(userCollections, key = { it }) { col ->
                    val isMember = col in currentCollections
                    val count = allBooks.count { col in it.collections }
                    val covers = pocketPreviewCovers(
                        collectionName = col,
                        allBooks = allBooks,
                        activeBook = book
                    )
                    CollectionPocketCard(
                        name = col,
                        bookCount = count,
                        previewCovers = covers,
                        isSelected = isMember,
                        onToggle = {
                            val updated = if (isMember) {
                                currentCollections - col
                            } else {
                                currentCollections + col
                            }
                            onSavePlacement(book.id, updated, currentShelf, currentFav)
                        }
                    )
                }
                item(key = "__new_pocket__") {
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onNewCollectionRequested() }
                            .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(98.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = strings.newCollection,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = strings.newCollection,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
