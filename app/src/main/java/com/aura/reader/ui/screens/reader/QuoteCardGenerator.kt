package com.aura.reader.ui.screens.reader

import com.aura.reader.ui.theme.shareImageButton

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.aura.reader.R
import com.aura.reader.data.model.Quote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class QuoteCardTheme(
    val label: String,
    val bgStart: Int,
    val bgEnd: Int,
    val textColor: Int,
    val metaColor: Int,
    val accentColor: Int,
    val swatchColor: Color
) {
    WARM_PAPER(
        label = "Бумага",
        bgStart = 0xFFFAF4E8.toInt(),
        bgEnd = 0xFFEDE0C8.toInt(),
        textColor = 0xFF2B2118.toInt(),
        metaColor = 0xFF6B5847.toInt(),
        accentColor = 0xFFB8860B.toInt(),
        swatchColor = Color(0xFFF3E6CE)
    ),
    OBSIDIAN(
        label = "Обсидиан",
        bgStart = 0xFF171820.toInt(),
        bgEnd = 0xFF0C0D12.toInt(),
        textColor = 0xFFF3F4F6.toInt(),
        metaColor = 0xFFA1A1AA.toInt(),
        accentColor = 0xFFC4B5FD.toInt(),
        swatchColor = Color(0xFF171820)
    ),
    AURORA(
        label = "Сумерки",
        bgStart = 0xFF1E1B3A.toInt(),
        bgEnd = 0xFF3E2448.toInt(),
        textColor = 0xFFFFFBF5.toInt(),
        metaColor = 0xFFD8C6E8.toInt(),
        accentColor = 0xFFFFB74D.toInt(),
        swatchColor = Color(0xFF2E2042)
    ),
    BOTANICAL(
        label = "Шалфей",
        bgStart = 0xFFEDF4EE.toInt(),
        bgEnd = 0xFFD3E3D6.toInt(),
        textColor = 0xFF1B2B20.toInt(),
        metaColor = 0xFF4A6352.toInt(),
        accentColor = 0xFF2E7D32.toInt(),
        swatchColor = Color(0xFFDAE8DC)
    )
}

enum class QuoteCardFormat(val label: String, val width: Int, val height: Int, val previewAspect: Float) {
    SQUARE("Квадрат 1:1", 1080, 1080, 1f),
    STORY("Сторис 9:16", 1080, 1920, 9f / 16f)
}

object QuoteCardGenerator {

    fun renderBitmap(
        context: Context,
        quoteText: String,
        bookTitle: String,
        bookAuthor: String,
        coverBase64: String?,
        theme: QuoteCardTheme,
        format: QuoteCardFormat
    ): Bitmap {
        val w = format.width
        val h = format.height
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Background gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                theme.bgStart, theme.bgEnd,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Subtle decorative inner border frame
        val frameMargin = 48f
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = theme.accentColor
            alpha = 65
        }
        canvas.drawRoundRect(
            RectF(frameMargin, frameMargin, w - frameMargin, h - frameMargin),
            36f, 36f, framePaint
        )

        val padX = 112f
        val contentWidth = (w - padX * 2).toInt()
        val isStory = format == QuoteCardFormat.STORY

        // 2. Decorative opening quote mark
        val quoteMarkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentColor
            alpha = 180
            textSize = if (isStory) 140f else 110f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }

        // 3. Auto-fit quote text size
        val cleanQuote = quoteText.trim()
        var quoteTextSize = when {
            cleanQuote.length < 90 -> if (isStory) 62f else 56f
            cleanQuote.length < 220 -> if (isStory) 50f else 44f
            cleanQuote.length < 420 -> if (isStory) 42f else 36f
            else -> if (isStory) 35f else 30f
        }

        val maxQuoteHeight = if (isStory) h * 0.56f else h * 0.52f
        val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textColor
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }

        var quoteLayout: StaticLayout
        while (true) {
            quotePaint.textSize = quoteTextSize
            quoteLayout = StaticLayout.Builder
                .obtain(cleanQuote, 0, cleanQuote.length, quotePaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(quoteTextSize * 0.28f, 1f)
                .setIncludePad(false)
                .build()
            if (quoteLayout.height <= maxQuoteHeight || quoteTextSize <= 22f) break
            quoteTextSize -= 2f
        }

        // Vertical centering of quote + footer block
        val coverBitmap = decodeCover(coverBase64)
        val coverW = if (isStory) 168f else 150f
        val coverH = if (isStory) 250f else 224f
        val footerHeight = if (coverBitmap != null) coverH else 120f
        val markHeight = if (isStory) 95f else 75f
        val dividerGap = 64f
        val totalBlockHeight = markHeight + quoteLayout.height + dividerGap + footerHeight
        val startY = ((h - totalBlockHeight) / 2f).coerceAtLeast(100f)

        // Draw opening quote mark
        canvas.drawText("«", padX - 8f, startY + markHeight * 0.72f, quoteMarkPaint)

        // Draw quote body
        val quoteTop = startY + markHeight
        canvas.save()
        canvas.translate(padX, quoteTop)
        quoteLayout.draw(canvas)
        canvas.restore()

        // 4. Accent divider line
        val dividerY = quoteTop + quoteLayout.height + dividerGap * 0.48f
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentColor
            alpha = 165
            strokeWidth = 4.5f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(padX, dividerY, padX + 120f, dividerY, dividerPaint)

        // 5. Book cover + Title + Author footer
        val footerTop = dividerY + 38f
        var textStartX = padX
        if (coverBitmap != null) {
            val dstRect = RectF(padX, footerTop, padX + coverW, footerTop + coverH)
            // Subtle cover elevation shadow
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x40000000
                setShadowLayer(18f, 0f, 8f, 0x55000000)
            }
            canvas.drawRoundRect(dstRect, 20f, 20f, shadowPaint)

            val saveCount = canvas.save()
            val clipPath = android.graphics.Path().apply {
                addRoundRect(dstRect, 20f, 20f, android.graphics.Path.Direction.CW)
            }
            canvas.clipPath(clipPath)
            val srcRect = centerCropRect(coverBitmap.width, coverBitmap.height, coverW / coverH)
            canvas.drawBitmap(coverBitmap, srcRect, dstRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restoreToCount(saveCount)
            coverBitmap.recycle()
            textStartX = padX + coverW + 38f
        }

        val googleSansBase = runCatching {
            ResourcesCompat.getFont(context, R.font.google_sans_regular)
        }.getOrNull() ?: Typeface.SANS_SERIF
        val googleSansBold = Typeface.create(googleSansBase, Typeface.BOLD)

        val metaWidth = (w - padX - textStartX).toInt().coerceAtLeast(220)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textColor
            textSize = if (isStory) 46f else 42f
            typeface = googleSansBold
        }
        val titleLayout = StaticLayout.Builder
            .obtain(bookTitle.ifBlank { "Aura Reader" }, 0, bookTitle.ifBlank { "Aura Reader" }.length, titlePaint, metaWidth)
            .setMaxLines(2)
            .setLineSpacing(6f, 1f)
            .setEllipsize(android.text.TextUtils.TruncateAt.END)
            .build()

        val authorClean = bookAuthor.trim()
        val authorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.metaColor
            textSize = if (isStory) 36f else 33f
            typeface = googleSansBase
        }

        val authorLayout = if (authorClean.isNotEmpty()) {
            StaticLayout.Builder
                .obtain(authorClean, 0, authorClean.length, authorPaint, metaWidth)
                .setMaxLines(2)
                .setEllipsize(android.text.TextUtils.TruncateAt.END)
                .build()
        } else null

        val metaCenterY = if (textStartX > padX) footerTop + coverH / 2f else footerTop + 48f
        val totalMetaH = titleLayout.height + (if (authorLayout != null) authorLayout.height + 14 else 0)
        val titleY = metaCenterY - totalMetaH / 2f

        canvas.save()
        canvas.translate(textStartX, titleY)
        titleLayout.draw(canvas)
        canvas.restore()

        if (authorLayout != null) {
            canvas.save()
            canvas.translate(textStartX, titleY + titleLayout.height + 14f)
            authorLayout.draw(canvas)
            canvas.restore()
        }

        // 6. Subtle bottom brand mark
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.metaColor
            alpha = 145
            textSize = 26f
            letterSpacing = 0.14f
            textAlign = Paint.Align.CENTER
            typeface = googleSansBase
        }
        canvas.drawText("AURA READER", w / 2f, h - 76f, brandPaint)

        return bitmap
    }

    private fun decodeCover(coverBase64: String?): Bitmap? {
        if (coverBase64.isNullOrBlank()) return null
        return runCatching {
            val clean = coverBase64.substringAfter("base64,", coverBase64)
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    private fun centerCropRect(srcW: Int, srcH: Int, targetAspect: Float): Rect {
        val srcAspect = srcW.toFloat() / srcH.coerceAtLeast(1)
        return if (srcAspect > targetAspect) {
            val newW = (srcH * targetAspect).toInt()
            val left = (srcW - newW) / 2
            Rect(left, 0, left + newW, srcH)
        } else {
            val newH = (srcW / targetAspect).toInt()
            val top = (srcH - newH) / 2
            Rect(0, top, srcW, top + newH)
        }
    }

    suspend fun shareQuoteCard(
        context: Context,
        quoteId: String,
        bitmap: Bitmap
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "shared_quotes").apply { mkdirs() }
            val outFile = File(dir, "aura_quote_${quoteId.take(12)}.png")
            outFile.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(Intent.createChooser(intent, "Поделиться цитатой"))
            }
            true
        }.getOrDefault(false)
    }
}

@Composable
fun ShareQuoteCardDialog(
    quote: Quote,
    bookAuthor: String,
    coverBase64: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = com.aura.reader.ui.theme.LocalAppStrings.current
    val scope = rememberCoroutineScope()
    var selectedTheme by remember { mutableStateOf(QuoteCardTheme.WARM_PAPER) }
    var selectedFormat by remember { mutableStateOf(QuoteCardFormat.SQUARE) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(quote.id, selectedTheme, selectedFormat) {
        previewBitmap = withContext(Dispatchers.Default) {
            QuoteCardGenerator.renderBitmap(
                context = context,
                quoteText = quote.text,
                bookTitle = quote.bookTitle,
                bookAuthor = bookAuthor,
                coverBase64 = coverBase64,
                theme = selectedTheme,
                format = selectedFormat
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Карточка цитаты",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = null)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = previewBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .aspectRatio(selectedFormat.previewAspect)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Format selector
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QuoteCardFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = selectedFormat == fmt,
                            onClick = { selectedFormat = fmt },
                            label = { Text(fmt.label, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Theme swatches
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QuoteCardTheme.entries.forEach { theme ->
                        val isSelected = selectedTheme == theme
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedTheme = theme }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = theme.swatchColor,
                                border = BorderStroke(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.size(34.dp)
                            ) {}
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = theme.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        val bmp = previewBitmap ?: return@Button
                        scope.launch {
                            val ok = QuoteCardGenerator.shareQuoteCard(context, quote.id, bmp)
                            if (!ok) {
                                Toast.makeText(context, "Не удалось подготовить карточку", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.shareImageButton)
                }
            }
        }
    }
}
