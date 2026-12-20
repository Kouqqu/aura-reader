package com.aura.reader.data.repository

import com.aura.reader.data.model.BlockType
import com.aura.reader.ui.theme.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleBookProviderTest {

    @Test
    fun buildRussian_containsUpToDateFeaturesAndInteractiveBlocks() {
        val book = SampleBookProvider.build(AppLanguage.RU)

        assertEquals(SampleBookProvider.SAMPLE_BOOK_ID, book.id)
        assertEquals(SampleBookProvider.SAMPLE_BOOK_URI, book.uriString)
        assertTrue(SampleBookProvider.isSampleBook(book))
        assertEquals(6, book.chapters.size)
        assertTrue(book.charCount > 0L)
        assertTrue(book.wordCount > 0)

        val allBlocks = book.chapters.flatMap { it.blocks }
        assertTrue(allBlocks.any { it.type == BlockType.TITLE })
        assertTrue(allBlocks.any { it.type == BlockType.EPIGRAPH })
        assertTrue(allBlocks.any { it.type == BlockType.SUBTITLE })
        assertTrue(allBlocks.any { it.type == BlockType.VERSE })
        assertTrue(allBlocks.any { it.type == BlockType.DIVIDER })

        val fullText = book.chapters.joinToString("\n") { it.content }
        listOf("FB2", "EPUB", "PDF", "TXT", "MOBI", "AZW3", "CBZ", "Liquid Glass", "Paper Curl", "E-Ink", "TTS", "OPDS", "палимпсест").forEach { token ->
            assertTrue("Expected '$token' in Russian sample book", fullText.contains(token, ignoreCase = true))
        }
        assertEquals(setOf("1", "2", "3"), book.footnotes.keys)
        assertTrue(fullText.contains("[1]") && fullText.contains("[2]") && fullText.contains("[3]"))
    }

    @Test
    fun buildEnglish_usesEnglishContentAndInteractiveFootnotes() {
        val book = SampleBookProvider.build(AppLanguage.EN)

        assertEquals("Aura Reader Guide", book.title)
        assertEquals(6, book.chapters.size)
        assertEquals(setOf("1", "2", "3"), book.footnotes.keys)
        val fullText = book.chapters.joinToString("\n") { it.content }
        assertTrue(fullText.contains("palimpsest"))
        assertTrue(fullText.contains("Liquid Glass"))
        assertTrue(fullText.contains("Paper Curl"))
        assertTrue(fullText.contains("[1]") && fullText.contains("[2]") && fullText.contains("[3]"))
    }
}
