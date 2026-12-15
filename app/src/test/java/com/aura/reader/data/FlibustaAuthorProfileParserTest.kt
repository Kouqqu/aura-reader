package com.aura.reader.data

import com.aura.reader.data.opds.FlibustaWebService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlibustaAuthorProfileParserTest {

    @Test
    fun extractAuthorId_parsesAllFlibustaFormats() {
        assertEquals("18499", FlibustaWebService.extractAuthorId("https://flibusta.is/opds/author/18499"))
        assertEquals("18499", FlibustaWebService.extractAuthorId("/opds/author/18499/time"))
        assertEquals("18499", FlibustaWebService.extractAuthorId("flibusta-author:https://flibusta.is/a/18499"))
        assertEquals("18499", FlibustaWebService.extractAuthorId("/a/18499?order=b"))
        assertNull(FlibustaWebService.extractAuthorId("/opds/new"))
        assertNull(FlibustaWebService.extractAuthorId("/opds/sequencebooks/136"))
    }

    @Test
    fun parseAuthorProfileHtml_extractsPhotoDatesBioGenresAndLinks() {
        val html = """
            <html><body>
            <div id="main">
              <h1 class="title">Сергей Трофимович Алексеев</h1>
              <a href="/a/18499/rss/" class="feed-icon"><img src="/misc/feed.png" /></a>
              <div id="divabio">
                <img src="/ia/46/31846/_author_5.jpg" align="left" />
                <p><span>Сергей Трофимович Алексеев</span> (р. 20.01.1952 — ум. 21.04.2025) — русский писатель.</p>
                <p>Подробности на <a href="https://ru.wikipedia.org/wiki/Алексеев">Википедии</a> и <a href="http://example.org/site">http://example.org/site</a>.</p>
              </div>
              <a href="/g/39" class="genre">Исторические приключения</a>
              <a href="/g/10" class="genre">Фэнтези</a>
              <a href="/g/39" class="genre">Исторические приключения</a>
            </div>
            </body></html>
        """.trimIndent()

        val profile = FlibustaWebService.parseAuthorProfileHtml(
            html = html,
            webRoot = "https://flibusta.is",
            authorId = "18499"
        )

        assertEquals("18499", profile.authorId)
        assertEquals("Сергей Трофимович Алексеев", profile.name)
        assertEquals("https://flibusta.is/ia/46/31846/_author_5.jpg", profile.photoUrl)
        assertEquals("р. 20.01.1952 — ум. 21.04.2025", profile.lifeDates)
        assertTrue(profile.bio.contains("русский писатель"))
        assertEquals(listOf("Исторические приключения", "Фэнтези"), profile.genres)
        assertEquals(2, profile.externalLinks.size)
        assertEquals("Википедии", profile.externalLinks[0].label)
        assertEquals("example.org", profile.externalLinks[1].label)
        assertEquals("https://flibusta.is/a/18499", profile.webUrl)
    }

    @Test
    fun parseAuthorProfileHtml_handlesMissingBioAndPhotoGracefully() {
        val html = """
            <html><body>
            <div id="main">
              <h1 class="title">Неизвестный Автор</h1>
            </div>
            </body></html>
        """.trimIndent()

        val profile = FlibustaWebService.parseAuthorProfileHtml(
            html = html,
            webRoot = "https://flibusta.is",
            authorId = "999"
        )

        assertEquals("Неизвестный Автор", profile.name)
        assertNull(profile.photoUrl)
        assertNull(profile.lifeDates)
        assertEquals("", profile.bio)
        assertTrue(profile.genres.isEmpty())
        assertTrue(profile.externalLinks.isEmpty())
    }
}
