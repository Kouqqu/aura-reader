package com.aura.reader.data.opds

import com.aura.reader.data.model.FlibustaAuthorLink
import com.aura.reader.data.model.FlibustaAuthorProfile
import com.aura.reader.data.model.OpdsBook
import com.aura.reader.data.model.OpdsSearchResult
import com.aura.reader.data.model.OpdsSearchType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Direct HTML parser for Flibusta web pages (/booksearch, /a/{id}, /s/{id}).
 * Gives dramatically better search accuracy (50 books/page, real series book counts,
 * zero sidebar noise) and native Flibusta-style author pages (books grouped by series
 * with order numbers, translators, file sizes, page counts, and exact available formats).
 */
object FlibustaWebService {

    const val PREFIX_AUTHOR = "flibusta-author:"
    const val PREFIX_SERIES = "flibusta-series:"
    const val PREFIX_SEARCH_PAGE = "flibusta-search-page:"

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 10; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36 AuraReader/2.4"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun isFlibustaOpdsBase(baseUrl: String): Boolean {
        val clean = baseUrl.trimEnd('/')
        return clean.endsWith("/opds", ignoreCase = true)
    }

    fun webRootFromOpds(baseUrl: String): String {
        val clean = baseUrl.trimEnd('/')
        return if (clean.endsWith("/opds", ignoreCase = true)) {
            clean.substring(0, clean.length - "/opds".length)
        } else {
            clean
        }
    }

    suspend fun search(
        webRoot: String,
        query: String,
        searchType: OpdsSearchType,
        page: Int = 0
    ): Result<OpdsSearchResult> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@runCatching OpdsSearchResult(query = "")

            val res = executeBookSearch(webRoot, trimmed, searchType, page)

            // If multi-word query (e.g. "ведьмак сапковский") returned nothing on /booksearch,
            // try finding an author matching any token and pull their series & books!
            val tokens = trimmed.split(Regex("""\s+""")).filter { it.length >= 2 }
            if (page == 0 && res.isEmpty && tokens.size >= 2) {
                var matchedAuthor: OpdsBook? = null
                for (token in tokens.sortedByDescending { it.length }) {
                    val sub = executeBookSearch(webRoot, token, OpdsSearchType.AUTHORS, 0)
                    if (sub.authors.isNotEmpty()) {
                        matchedAuthor = sub.authors.first()
                        break
                    }
                }
                if (matchedAuthor != null) {
                    val authorPath = matchedAuthor.categoryPath
                    if (authorPath != null && authorPath.startsWith(PREFIX_AUTHOR)) {
                        val authorItems = fetchAuthorPage(authorPath.removePrefix(PREFIX_AUTHOR)).getOrDefault(emptyList())
                        val authorSeries = authorItems.filter { it.isSeries }
                        val authorBooks = authorItems.filter { !it.isCategory }
                        return@runCatching OpdsSearchResult(
                            query = trimmed,
                            books = OpdsService.rankSearchItems(authorBooks, trimmed, isCategory = false),
                            series = OpdsService.rankSearchItems(authorSeries, trimmed, isCategory = true),
                            authors = listOf(matchedAuthor),
                            nextPageUrl = null
                        )
                    }
                }
            }
            res
        }
    }

    suspend fun fetchSearchNextPage(encodedDescriptor: String): Result<Pair<List<OpdsBook>, String?>> = withContext(Dispatchers.IO) {
        runCatching {
            // Descriptor format: flibusta-search-page:<fullUrl>
            val fullUrl = encodedDescriptor.removePrefix(PREFIX_SEARCH_PAGE)
            val webRoot = fullUrl.substringBefore("/booksearch")
            val html = httpGet(fullUrl) ?: error("Пустой ответ сервера")
            val parsed = parseBookSearchHtml(html, webRoot, query = "")
            val all = parsed.books + parsed.series + parsed.authors
            all to parsed.nextPageUrl
        }
    }

    private fun executeBookSearch(
        webRoot: String,
        query: String,
        searchType: OpdsSearchType,
        page: Int
    ): OpdsSearchResult {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val flags = when (searchType) {
            OpdsSearchType.ALL -> "chs=on&cha=on&chb=on"
            OpdsSearchType.BOOKS -> "chb=on"
            OpdsSearchType.SERIES -> "chs=on"
            OpdsSearchType.AUTHORS -> "cha=on"
        }
        val pageParam = if (page > 0) "&page=$page" else ""
        val url = "$webRoot/booksearch?ask=$encoded&$flags$pageParam"
        val html = httpGet(url) ?: error("Не удалось загрузить результаты поиска")
        val parsed = parseBookSearchHtml(html, webRoot, query)

        // Rank series so major canonical series (e.g. "Ведьмак Геральт" with 36 books) beat 1-book fanfics,
        // while keeping clean relevance for authors and books.
        val rankedSeries = OpdsService.rankSearchItems(parsed.series, query, isCategory = true)
        val rankedAuthors = OpdsService.rankSearchItems(parsed.authors, query, isCategory = true)
        val rankedBooks = OpdsService.rankSearchItems(parsed.books, query, isCategory = false)

        return OpdsSearchResult(
            query = query,
            books = if (searchType == OpdsSearchType.ALL || searchType == OpdsSearchType.BOOKS) rankedBooks else emptyList(),
            series = if (searchType == OpdsSearchType.ALL || searchType == OpdsSearchType.SERIES) rankedSeries else emptyList(),
            authors = if (searchType == OpdsSearchType.ALL || searchType == OpdsSearchType.AUTHORS) rankedAuthors else emptyList(),
            nextPageUrl = parsed.nextPageUrl
        )
    }

    internal fun parseBookSearchHtml(
        html: String,
        webRoot: String,
        query: String
    ): OpdsSearchResult {
        val doc = Jsoup.parse(html)
        val main = doc.selectFirst("#main") ?: return OpdsSearchResult(query = query)

        val seriesList = mutableListOf<OpdsBook>()
        val authorsList = mutableListOf<OpdsBook>()
        val booksList = mutableListOf<OpdsBook>()

        val seenSeries = HashSet<String>()
        val seenAuthors = HashSet<String>()
        val seenBooks = HashSet<String>()

        // Each section in #main is an <h3> followed by a <ul>
        for (h3 in main.select("h3")) {
            val heading = h3.text().trim().lowercase(Locale.ROOT)
            val ul = h3.nextElementSibling()?.takeIf { it.tagName().equals("ul", ignoreCase = true) } ?: continue

            when {
                heading.contains("серии") -> {
                    for (li in ul.select("> li")) {
                        val a = li.selectFirst("a[href]") ?: continue
                        val href = a.attr("href").trim()
                        val match = Regex("""^/(?:sequence|s)/(\d+)""").find(href) ?: continue
                        val sid = match.groupValues[1]
                        if (!seenSeries.add(sid)) continue
                        val title = a.text().trim()
                        val count = Regex("""\((\d+)\s*(?:книг|книги|книга)""", RegexOption.IGNORE_CASE)
                            .find(li.text())?.groupValues?.get(1)?.toIntOrNull()
                        if (title.isNotBlank()) {
                            seriesList.add(
                                OpdsBook(
                                    id = "flibusta_s_$sid",
                                    title = title,
                                    isCategory = true,
                                    isSeries = true,
                                    categoryPath = "$PREFIX_SERIES$webRoot/s/$sid",
                                    itemCount = count
                                )
                            )
                        }
                    }
                }

                heading.contains("писател") || heading.contains("автор") -> {
                    for (li in ul.select("> li")) {
                        val a = li.selectFirst("a[href]") ?: continue
                        val href = a.attr("href").trim()
                        val match = Regex("""^/a/(\d+)""").find(href) ?: continue
                        val aid = match.groupValues[1]
                        if (!seenAuthors.add(aid)) continue
                        val name = a.text().trim()
                        val count = Regex("""\((\d+)\s*(?:книг|книги|книга)""", RegexOption.IGNORE_CASE)
                            .find(li.text())?.groupValues?.get(1)?.toIntOrNull()
                        if (name.isNotBlank()) {
                            authorsList.add(
                                OpdsBook(
                                    id = "flibusta_a_$aid",
                                    title = name,
                                    isCategory = true,
                                    isAuthorCategory = true,
                                    categoryPath = "$PREFIX_AUTHOR$webRoot/a/$aid",
                                    itemCount = count
                                )
                            )
                        }
                    }
                }

                heading.contains("книг") -> {
                    for (li in ul.select("> li")) {
                        val bookLink = li.selectFirst("a[href^=/b/]") ?: continue
                        val href = bookLink.attr("href").trim()
                        val match = Regex("""^/b/(\d+)""").find(href) ?: continue
                        val bid = match.groupValues[1]
                        if (!seenBooks.add(bid)) continue
                        val title = bookLink.text().trim()
                        val authorLinks = li.select("a[href^=/a/]")
                        val authors = authorLinks.map { it.text().trim() }.filter { it.isNotBlank() }
                        val firstAuthorId = authorLinks.firstOrNull()?.attr("href")
                            ?.let { Regex("""^/a/(\d+)""").find(it)?.groupValues?.get(1) }
                        val authorStr = authors.joinToString(", ")
                        if (title.isNotBlank()) {
                            booksList.add(
                                OpdsBook(
                                    id = "flibusta_b_$bid",
                                    title = title,
                                    author = authorStr,
                                    authorId = firstAuthorId,
                                    fb2Url = "$webRoot/b/$bid/fb2",
                                    epubUrl = "$webRoot/b/$bid/epub",
                                    mobiUrl = "$webRoot/b/$bid/mobi",
                                    isCategory = false
                                )
                            )
                        }
                    }
                }
            }
        }

        // Next page link from Drupal pager
        val nextHref = main.selectFirst("ul.pager li.pager-next a[href]")?.attr("href")?.trim()
        val nextPageUrl = if (!nextHref.isNullOrBlank()) {
            val resolved = if (nextHref.startsWith("http")) nextHref else "$webRoot$nextHref"
            "$PREFIX_SEARCH_PAGE$resolved"
        } else null

        return OpdsSearchResult(
            query = query,
            books = booksList,
            series = seriesList,
            authors = authorsList,
            nextPageUrl = nextPageUrl
        )
    }

    /**
     * Fetches a Flibusta author page (/a/{id}?order=b) — returns books grouped by series
     * (clickable series headers followed by books in series order, with translators, sizes & formats),
     * matching the native Flibusta layout!
     */
    suspend fun fetchAuthorPage(authorUrl: String): Result<List<OpdsBook>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = authorUrl.substringBefore("?")
            val webRoot = cleanUrl.substringBefore("/a/")
            val urlWithSort = "$cleanUrl?order=b"
            val html = httpGet(urlWithSort) ?: error("Не удалось загрузить страницу автора")
            parseAuthorOrSeriesHtml(html, webRoot, isSeriesPage = false)
        }
    }

    /**
     * Fetches a Flibusta series page (/s/{id}) — returns all books in canonical series order
     * with order numbers, authors, translators, file sizes, page counts, and exact download links.
     */
    suspend fun fetchSeriesPage(seriesUrl: String): Result<List<OpdsBook>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = seriesUrl.substringBefore("?")
            val webRoot = cleanUrl.substringBefore("/s/").substringBefore("/sequence/")
            val html = httpGet(cleanUrl) ?: error("Не удалось загрузить страницу серии")
            parseAuthorOrSeriesHtml(html, webRoot, isSeriesPage = true)
        }
    }

    data class FlibustaBookDetails(
        val coverUrl: String? = null,
        val annotation: String = "",
        val downloadSize: String? = null,
        val year: String? = null,
        val genres: List<String> = emptyList(),
        val authorId: String? = null
    )

    private val detailsCache = ConcurrentHashMap<String, FlibustaBookDetails>()
    private val detailsSemaphore = Semaphore(4)
    private val authorProfileCache = ConcurrentHashMap<String, FlibustaAuthorProfile>()

    private val AUTHOR_ID_PATH_REGEX = Regex("""/(?:opds/author|a)/(\d+)(?:/|\?|$)""", RegexOption.IGNORE_CASE)
    private val LIFE_DATES_REGEX = Regex(
        """\(\s*(?:(?:р\.|род\.?|род\s|жизн\.?)\s*)?(\d{1,2}\.\d{1,2}\.\d{4}|\d{4})(?:\s*[—–-]\s*(?:(?:ум\.|ск\.?)\s*)?(\d{1,2}\.\d{1,2}\.\d{4}|\d{4}))?\s*\)""",
        RegexOption.IGNORE_CASE
    )

    fun extractAuthorId(pathOrUrl: String): String? {
        val clean = pathOrUrl.removePrefix(PREFIX_AUTHOR).trim()
        if (clean.isBlank()) return null
        return AUTHOR_ID_PATH_REGEX.find(clean)?.groupValues?.get(1)
    }

    fun getCachedAuthorProfile(webRoot: String, authorId: String): FlibustaAuthorProfile? {
        return authorProfileCache["${webRoot.trimEnd('/')}#$authorId"]
    }

    suspend fun fetchAuthorProfile(webRoot: String, authorId: String): Result<FlibustaAuthorProfile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanRoot = webRoot.trimEnd('/')
                val cacheKey = "$cleanRoot#$authorId"
                authorProfileCache[cacheKey]?.let { return@runCatching it }
                val url = "$cleanRoot/a/$authorId"
                val html = httpGet(url) ?: error("Не удалось загрузить профиль автора")
                val profile = parseAuthorProfileHtml(html, cleanRoot, authorId)
                authorProfileCache[cacheKey] = profile
                profile
            }
        }

    internal fun parseAuthorProfileHtml(
        html: String,
        webRoot: String,
        authorId: String
    ): FlibustaAuthorProfile {
        val cleanRoot = webRoot.trimEnd('/')
        val doc = Jsoup.parse(html)
        val main = doc.selectFirst("#main") ?: doc

        val name = main.selectFirst("h1.title, h1")?.text()?.trim().orEmpty()
        val bioContainer = main.selectFirst("#divabio")

        // 1. Author photo from #divabio img (e.g. /ia/46/31846/_author_5.jpg)
        val photoImg = bioContainer?.select("img[src]")?.firstOrNull { img ->
            val src = img.attr("src").trim()
            src.isNotBlank() &&
                !src.contains("feed.png", ignoreCase = true) &&
                !src.contains("down_circle", ignoreCase = true) &&
                !src.contains("znak", ignoreCase = true)
        }
        val rawPhotoSrc = photoImg?.attr("src")?.trim().orEmpty()
        val photoUrl = if (rawPhotoSrc.isNotBlank()) {
            when {
                rawPhotoSrc.startsWith("http://", ignoreCase = true) ||
                    rawPhotoSrc.startsWith("https://", ignoreCase = true) -> rawPhotoSrc
                rawPhotoSrc.startsWith("//") -> "https:$rawPhotoSrc"
                else -> "$cleanRoot/${rawPhotoSrc.trimStart('/')}"
            }
        } else null

        // 2. External links inside #divabio (Wikipedia, official site, FantLab, etc.)
        val externalLinks = mutableListOf<FlibustaAuthorLink>()
        val seenUrls = HashSet<String>()
        bioContainer?.select("a[href]")?.forEach { link ->
            val href = link.attr("href").trim()
            if (href.startsWith("http://", ignoreCase = true) ||
                href.startsWith("https://", ignoreCase = true)
            ) {
                if (seenUrls.add(href) && externalLinks.size < 5) {
                    val rawLabel = link.text().trim()
                    val label = if (rawLabel.isBlank() || rawLabel.startsWith("http", ignoreCase = true)) {
                        runCatching { java.net.URI(href).host?.removePrefix("www.") }.getOrNull()
                            ?.takeIf { it.isNotBlank() } ?: rawLabel.ifBlank { href }
                    } else {
                        rawLabel
                    }
                    externalLinks.add(FlibustaAuthorLink(label = label, url = href))
                }
            }
        }

        // 3. Biography paragraphs inside #divabio
        val bioParagraphs = mutableListOf<String>()
        if (bioContainer != null) {
            val pElements = bioContainer.select("p")
            if (pElements.isNotEmpty()) {
                for (p in pElements) {
                    val txt = p.text().replace('\u00A0', ' ').trim()
                    if (txt.isNotBlank()) bioParagraphs.add(txt)
                }
            } else {
                val txt = bioContainer.text().replace('\u00A0', ' ').trim()
                if (txt.isNotBlank()) bioParagraphs.add(txt)
            }
        }
        val bio = bioParagraphs.joinToString("\n\n").trim()

        // 4. Life dates from the beginning of biography (e.g. "(р. 20.01.1952 — ум. 21.04.2025)" or "(1821 — 1881)")
        val lifeDates = bio.take(180).let { head ->
            LIFE_DATES_REGEX.find(head)?.let { match ->
                val raw = match.value.trim().removePrefix("(").removeSuffix(")").trim()
                raw.replace(Regex("""\s+"""), " ")
            }
        }

        // 5. Top genres ordered by frequency on the author's page
        val genres = main.select("a.genre")
            .map { it.text().trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(8)

        return FlibustaAuthorProfile(
            authorId = authorId,
            name = name,
            photoUrl = photoUrl,
            lifeDates = lifeDates,
            bio = bio,
            genres = genres,
            externalLinks = externalLinks,
            webUrl = "$cleanRoot/a/$authorId"
        )
    }

    private fun extractNumericBookId(book: OpdsBook): String? {
        if (book.id.startsWith("flibusta_b_")) {
            return book.id.removePrefix("flibusta_b_").takeIf { it.isNotBlank() && it.all { c -> c.isDigit() } }
        }
        Regex("""tag:book:(\d+)""").find(book.id)?.let { return it.groupValues[1] }
        val url = book.fb2Url ?: book.epubUrl ?: book.mobiUrl ?: book.pdfUrl ?: return null
        return Regex("""/b/(\d+)(?:/|$)""").find(url)?.groupValues?.get(1)
    }

    fun getCachedDetails(book: OpdsBook): FlibustaBookDetails? {
        val bid = extractNumericBookId(book) ?: return null
        return detailsCache[bid]
    }

    fun getCachedDetails(bookId: String): FlibustaBookDetails? {
        val bid = bookId.removePrefix("flibusta_b_")
        if (bid.isBlank() || !bid.all { it.isDigit() }) return null
        return detailsCache[bid]
    }

    fun mergeDetails(book: OpdsBook, details: FlibustaBookDetails): OpdsBook {
        val mergedAnnotation = when {
            details.annotation.isBlank() -> book.annotation
            book.annotation.isBlank() -> details.annotation
            book.annotation.contains(details.annotation.take(30)) -> book.annotation
            book.annotation.length < 80 && (book.annotation.startsWith("Пер.:") || book.annotation == book.downloadSize) ->
                "${details.annotation}\n\n${book.annotation}"
            else -> book.annotation
        }
        return book.copy(
            coverUrl = book.coverUrl?.takeIf { it.isNotBlank() } ?: details.coverUrl,
            authorId = book.authorId?.takeIf { it.isNotBlank() } ?: details.authorId,
            annotation = mergedAnnotation,
            downloadSize = book.downloadSize?.takeIf { it.isNotBlank() } ?: details.downloadSize,
            year = book.year?.takeIf { it.isNotBlank() } ?: details.year,
            categories = if (book.categories.isNotEmpty()) book.categories else details.genres
        )
    }

    /**
     * Lazily fetches cover image, annotation, size, year, and genres from a Flibusta
     * book page (/b/{bid}) with in-memory caching and concurrency limit of 4 parallel requests.
     */
    suspend fun resolveBookDetails(book: OpdsBook): FlibustaBookDetails? = withContext(Dispatchers.IO) {
        val bid = extractNumericBookId(book) ?: return@withContext null
        detailsCache[bid]?.let { return@withContext it }

        val hintUrl = book.fb2Url ?: book.epubUrl ?: book.mobiUrl ?: book.pdfUrl ?: return@withContext null
        val webRoot = hintUrl.substringBefore("/b/").substringBefore("/opds").trimEnd('/')
        if (!webRoot.startsWith("http")) return@withContext null

        detailsSemaphore.withPermit {
            detailsCache[bid]?.let { return@withPermit it }
            val html = httpGet("$webRoot/b/$bid") ?: return@withPermit null
            val parsed = parseBookPageHtml(html, webRoot)
            detailsCache[bid] = parsed
            parsed
        }
    }

    internal fun parseBookPageHtml(html: String, webRoot: String): FlibustaBookDetails {
        val doc = Jsoup.parse(html)
        val main = doc.selectFirst("#main") ?: doc

        // 1. Cover image: any /i/ image inside #main (excluding rating icons / avatars)
        val coverImg = main.select("img[src]").firstOrNull { img ->
            val src = img.attr("src").trim()
            val alt = img.attr("alt").trim().lowercase(Locale.ROOT)
            val isCoverPath = src.contains("/i/", ignoreCase = true) || alt.contains("cover") || alt.contains("обложк")
            isCoverPath && !src.contains("znak", ignoreCase = true) && !src.contains("avatar", ignoreCase = true)
        }
        val rawSrc = coverImg?.attr("src")?.trim().orEmpty()
        val coverUrl = if (rawSrc.isNotBlank()) {
            when {
                rawSrc.startsWith("http://", ignoreCase = true) || rawSrc.startsWith("https://", ignoreCase = true) -> rawSrc
                rawSrc.startsWith("//") -> "http:$rawSrc"
                else -> "$webRoot/${rawSrc.trimStart('/')}"
            }
        } else null

        // 2. Annotation: paragraphs or direct text nodes immediately following <h2>Аннотация</h2>
        val annHeader = main.select("h2").firstOrNull {
            it.text().contains("Аннотация", ignoreCase = true)
        }
        val annParts = mutableListOf<String>()
        if (annHeader != null) {
            var sib: Node? = annHeader.nextSibling()
            while (sib != null) {
                when (sib) {
                    is TextNode -> {
                        val txt = sib.text().trim()
                        if (txt.isNotBlank()) annParts.add(txt)
                    }
                    is Element -> {
                        val tag = sib.tagName().lowercase(Locale.ROOT)
                        if (tag == "h2" || tag == "h3" || tag == "hr" || tag == "form" || tag == "div") break
                        if (tag == "p" || tag == "blockquote") {
                            val txt = sib.text().trim()
                            if (txt.isNotBlank()) annParts.add(txt)
                        }
                    }
                }
                sib = sib.nextSibling()
            }
        }
        val annotation = annParts.joinToString("\n\n").trim()

        // 3. Genres
        val genres = main.select("p.genre a.genre, a.genre")
            .map { it.text().trim() }
            .filter { it.isNotBlank() }
            .distinct()

        // 4. Size / pages
        val sizeSpan = main.select("span[style*=size]").firstOrNull()?.text()?.trim()?.ifBlank { null }

        // 5. Year
        val mainText = main.text()
        val year = Regex("""(?:Издание|Год(?:\s+издания)?)\s*:?\s*(\d{4})""", RegexOption.IGNORE_CASE)
            .find(mainText)?.groupValues?.get(1)

        // 6. Primary author link (/a/{id})
        val authorId = main.selectFirst("a[href^=/a/]")?.attr("href")?.let { href ->
            Regex("""^/a/(\d+)""").find(href)?.groupValues?.get(1)
        }

        return FlibustaBookDetails(
            coverUrl = coverUrl,
            annotation = annotation,
            downloadSize = sizeSpan,
            year = year,
            genres = genres,
            authorId = authorId
        )
    }

    suspend fun resolveCoverUrl(bookId: String, fb2OrBaseUrl: String): String? {
        val dummy = OpdsBook(id = bookId, title = "", fb2Url = fb2OrBaseUrl)
        return resolveBookDetails(dummy)?.coverUrl
    }

    /**
     * Parses Flibusta's flat inline DOM inside `#main` on `/a/{id}` or `/s/{id}`.
     * Uses the actual parent container of `input[name^=bchk]` (handles both direct children of
     * `<form>` and nested wrapper `<div>`s), plus a fallback scan of `<a href="/b/{id}">` links.
     */
    internal fun parseAuthorOrSeriesHtml(
        html: String,
        webRoot: String,
        isSeriesPage: Boolean
    ): List<OpdsBook> {
        val doc = Jsoup.parse(html)
        val main = doc.selectFirst("#main") ?: return emptyList()
        val pageAuthorName = if (!isSeriesPage) {
            main.selectFirst("h1")?.text()?.trim().orEmpty()
        } else ""

        // Locate the actual parent element containing bchk checkboxes (works whether inside <form>, <div>, or #main)
        val firstBchk = main.selectFirst("input[name^=bchk]")
        val container = firstBchk?.parent() ?: main

        val result = mutableListOf<OpdsBook>()
        val seenBookIds = HashSet<String>()
        val seenSeriesIds = HashSet<String>()

        val nodes: List<Node> = container.childNodes()
        var i = 0
        while (i < nodes.size) {
            val node = nodes[i]

            // Series header on Author page: <a href="/s/{seqId}"><span class="h8">Series Name</span></a>
            if (!isSeriesPage && node is Element && node.tagName().equals("a", ignoreCase = true)) {
                val href = node.attr("href").trim()
                val sMatch = Regex("""^/(?:s|sequence)/(\d+)""").find(href)
                val h8 = node.selectFirst("span.h8")
                if (sMatch != null && h8 != null) {
                    val sid = sMatch.groupValues[1]
                    val sName = h8.text().trim()
                    if (sName.isNotBlank() && seenSeriesIds.add(sid)) {
                        result.add(
                            OpdsBook(
                                id = "flibusta_s_hdr_$sid",
                                title = "Серия: $sName",
                                author = pageAuthorName,
                                isCategory = true,
                                isSeries = true,
                                categoryPath = "$PREFIX_SERIES$webRoot/s/$sid"
                            )
                        )
                    }
                    i++
                    continue
                }
            }

            // Book entry starts at <input type="checkbox" name="bchk{bookId}">
            if (node is Element && node.tagName().equals("input", ignoreCase = true) &&
                node.attr("name").startsWith("bchk")
            ) {
                val bid = node.attr("name").removePrefix("bchk").trim()
                val lineNodes = mutableListOf<Node>()
                var j = i + 1
                while (j < nodes.size) {
                    val next = nodes[j]
                    if (next is Element) {
                        val tag = next.tagName().lowercase(Locale.ROOT)
                        if (tag == "br" || tag == "p" || tag == "h3" || tag == "hr") {
                            j++
                            break
                        }
                        if (tag == "input" && next.attr("name").startsWith("bchk")) {
                            break
                        }
                        if (tag == "a" && next.selectFirst("span.h8") != null) {
                            break
                        }
                    }
                    lineNodes.add(next)
                    j++
                }

                if (bid.isNotBlank() && seenBookIds.add(bid)) {
                    parseBookLine(bid, lineNodes, webRoot, pageAuthorName)?.let { result.add(it) }
                }
                i = j
                continue
            }

            i++
        }

        // Fallback: if bchk structure wasn't present (e.g. mobile/alternate Flibusta layout),
        // extract direct /b/{id} links inside #main so the page is never empty!
        if (result.none { !it.isCategory }) {
            for (a in main.select("a[href^=/b/]")) {
                val href = a.attr("href").trim()
                val m = Regex("""^/b/(\d+)$""").matchEntire(href) ?: continue
                val bid = m.groupValues[1]
                val title = a.text().trim()
                if (title.isBlank() || !seenBookIds.add(bid)) continue
                result.add(
                    OpdsBook(
                        id = "flibusta_b_$bid",
                        title = title,
                        author = pageAuthorName,
                        fb2Url = "$webRoot/b/$bid/fb2",
                        epubUrl = "$webRoot/b/$bid/epub",
                        mobiUrl = "$webRoot/b/$bid/mobi",
                        isCategory = false
                    )
                )
            }
        }

        return result
    }

    private fun parseBookLine(
        bid: String,
        lineNodes: List<Node>,
        webRoot: String,
        defaultAuthor: String
    ): OpdsBook? {
        var bookTitle = ""
        var prefixNumber = ""
        var fb2Url: String? = null
        var epubUrl: String? = null
        var mobiUrl: String? = null
        var pdfUrl: String? = null
        var sizeAndPages: String? = null
        val translators = mutableListOf<String>()
        val authors = mutableListOf<String>()

        var seenBookTitle = false
        var inTranslatorParen = false

        for (n in lineNodes) {
            when (n) {
                is TextNode -> {
                    val txt = n.text()
                    if (!seenBookTitle) {
                        // Extract optional series index like " - 1. " or " 2. "
                        val numMatch = Regex("""(\d+)\.""").find(txt)
                        if (numMatch != null) {
                            prefixNumber = "${numMatch.groupValues[1]}. "
                        }
                    } else {
                        if (txt.contains("пер.", ignoreCase = true)) {
                            inTranslatorParen = true
                        }
                        if (inTranslatorParen && txt.contains(")")) {
                            inTranslatorParen = false
                        }
                        // Capture bracketed edition tags right after title like [сборник, litres]
                        val tagMatch = Regex("""\[([^\]]{2,40})]""").find(txt)
                        if (tagMatch != null && !bookTitle.contains("[") && !txt.contains("скачать", ignoreCase = true)) {
                            bookTitle = "$bookTitle [${tagMatch.groupValues[1].trim()}]"
                        }
                    }
                }

                is Element -> {
                    val tag = n.tagName().lowercase(Locale.ROOT)
                    if (tag == "a") {
                        val href = n.attr("href").trim()
                        val linkText = n.text().trim()
                        when {
                            href == "/b/$bid" -> {
                                bookTitle = linkText
                                seenBookTitle = true
                            }
                            href.equals("/b/$bid/fb2", ignoreCase = true) -> fb2Url = "$webRoot$href"
                            href.equals("/b/$bid/epub", ignoreCase = true) -> epubUrl = "$webRoot$href"
                            href.equals("/b/$bid/mobi", ignoreCase = true) -> mobiUrl = "$webRoot$href"
                            href.equals("/b/$bid/download", ignoreCase = true) -> {
                                if (linkText.contains("pdf", ignoreCase = true)) {
                                    pdfUrl = "$webRoot$href"
                                } else if (fb2Url == null && epubUrl == null) {
                                    pdfUrl = "$webRoot$href"
                                }
                            }
                            href.startsWith("/a/") -> {
                                if (inTranslatorParen) {
                                    if (linkText.isNotBlank()) translators.add(linkText)
                                } else {
                                    if (linkText.isNotBlank()) authors.add(linkText)
                                }
                            }
                        }
                    } else if (tag == "span") {
                        val st = n.attr("style").lowercase(Locale.ROOT)
                        val t = n.text().trim()
                        if (st.contains("size") || Regex("""\d+\s*[KMКМ]""", RegexOption.IGNORE_CASE).containsMatchIn(t)) {
                            if (t.isNotBlank()) sizeAndPages = t
                        }
                    }
                }
            }
        }

        if (bookTitle.isBlank()) return null

        val finalTitle = if (prefixNumber.isNotEmpty() && !bookTitle.startsWith(prefixNumber)) {
            "$prefixNumber$bookTitle"
        } else {
            bookTitle
        }

        val finalAuthor = when {
            authors.isNotEmpty() -> authors.joinToString(", ")
            defaultAuthor.isNotBlank() -> defaultAuthor
            else -> ""
        }

        val infoParts = mutableListOf<String>()
        if (translators.isNotEmpty()) infoParts.add("Пер.: ${translators.joinToString(", ")}")

        return OpdsBook(
            id = "flibusta_b_$bid",
            title = finalTitle,
            author = finalAuthor,
            annotation = infoParts.joinToString(" · "),
            fb2Url = fb2Url,
            epubUrl = epubUrl,
            mobiUrl = mobiUrl,
            pdfUrl = pdfUrl,
            downloadSize = null,
            isCategory = false
        )
    }

    private fun httpGet(url: String): String? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body?.string()
            }
        } catch (_: Exception) {
            null
        }
    }
}
