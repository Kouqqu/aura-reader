package com.aura.reader.data.opds

import android.content.Context
import android.util.Xml
import com.aura.reader.data.model.BookFormat
import com.aura.reader.data.model.OpdsBook
import com.aura.reader.data.model.OpdsSearchResult
import com.aura.reader.data.model.OpdsSearchType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.InputStream
import java.net.URI
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

object OpdsService {
    val DEFAULT_BASE_URL: String = android.util.Base64.decode("aHR0cDovL2ZsaWJ1c3RhLmlzL29wZHM=", android.util.Base64.NO_WRAP).decodeToString()
    private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 10; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/119.0.0.0 Mobile Safari/537.36 AuraReader/1.1.5"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(50, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    // Short timeouts: the status light must answer quickly even on a slow VPN.
    private val statusClient = client.newBuilder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()

    private val YEAR_REGEX = Regex("""Год(?:\s+издания)?:\s*(\d{4})""", RegexOption.IGNORE_CASE)
    private val FORMAT_REGEX = Regex("""Формат:\s*([a-zA-Z0-9]+)""", RegexOption.IGNORE_CASE)
    private val LANG_REGEX = Regex("""Язык:\s*([a-zA-Zа-яА-Я]+)""", RegexOption.IGNORE_CASE)
    private val SIZE_REGEX = Regex("""Размер:\s*([\d\s]+(?:Kb|Mb|Gb|Кб|Мб|Гб|bytes|байт))""", RegexOption.IGNORE_CASE)
    private val DOWNLOADS_REGEX = Regex("""Скачиваний:\s*(\d+)""", RegexOption.IGNORE_CASE)
    private val META_CLEAN_REGEX = Regex("""(?:Год(?:\s+издания)?:\s*\d{4}|Формат:\s*[a-zA-Z0-9]+|Язык:\s*[a-zA-Zа-яА-Я]+|Размер:\s*[\d\s]+(?:Kb|Mb|Gb|Кб|Мб|Гб|bytes|байт)|Скачиваний:\s*\d+)\s*""", RegexOption.IGNORE_CASE)

    fun resolveUrl(baseUrl: String, href: String): String {
        val trimmed = href.trim()
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return trimmed
        }
        return try {
            val baseHttpUrl = baseUrl.toHttpUrlOrNull()
            val resolved = baseHttpUrl?.resolve(trimmed)
            resolved?.toString() ?: run {
                val baseUri = URI(baseUrl)
                baseUri.resolve(trimmed).toString()
            }
        } catch (e: Exception) {
            val root = baseUrl.substringBefore("/opds").trimEnd('/')
            val rel = trimmed.trimStart('/')
            "$root/$rel"
        }
    }

    fun executeFetchFeed(url: String): List<OpdsBook> = executeFetchFeedWithNext(url).first

    fun executeFetchFeedWithNext(url: String): Pair<List<OpdsBook>, String?> {
        return try {
            val httpUrl = url.toHttpUrlOrNull() ?: return emptyList<OpdsBook>() to null
            val request = Request.Builder()
                .url(httpUrl)
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList<OpdsBook>() to null
                val body = response.body ?: return emptyList<OpdsBook>() to null
                parseFeedWithNext(body.byteStream(), url)
            }
        } catch (e: Exception) {
            emptyList<OpdsBook>() to null
        }
    }

    suspend fun fetchNextPage(nextUrl: String): Result<Pair<List<OpdsBook>, String?>> = withContext(Dispatchers.IO) {
        if (nextUrl.startsWith(FlibustaWebService.PREFIX_SEARCH_PAGE)) {
            return@withContext FlibustaWebService.fetchSearchNextPage(nextUrl)
        }
        runCatching { executeFetchFeedWithNext(nextUrl) }
    }

    /**
     * Fetches up to [maxPages] consecutive OPDS pages following rel="next" so canonical
     * series/books buried on page 2-3 of Flibusta's ID-ordered OPDS search are included.
     */
    private fun executeFetchMultiPage(startUrl: String, maxPages: Int): Pair<List<OpdsBook>, String?> {
        val all = mutableListOf<OpdsBook>()
        val seenIds = HashSet<String>()
        var currentUrl: String? = startUrl
        var pagesFetched = 0
        while (currentUrl != null && pagesFetched < maxPages) {
            val (items, nextUrl) = executeFetchFeedWithNext(currentUrl)
            for (item in items) {
                if (seenIds.add(item.id)) all.add(item)
            }
            pagesFetched++
            if (items.isEmpty() || nextUrl == currentUrl) {
                currentUrl = null
                break
            }
            currentUrl = nextUrl
        }
        return all to currentUrl
    }

    /**
     * Optional Flibusta web /booksearch helper: unlike Flibusta's OPDS search (which orders by ID),
     * /booksearch orders by popularity and immediately surfaces famous series (e.g. "Ведьмак")
     * and authors (e.g. "Анджей Сапковский"). Maps /s/<id> -> /opds/sequencebooks/<id> and
     * /a/<id> -> /opds/author/<id>. Silently returns empty lists on non-Flibusta catalogs or errors.
     */
    private fun fetchFlibustaPopularityHints(
        cleanOpdsBase: String,
        encodedQuery: String
    ): Pair<List<OpdsBook>, List<OpdsBook>> {
        if (!cleanOpdsBase.endsWith("/opds", ignoreCase = true)) return emptyList<OpdsBook>() to emptyList()
        return try {
            val webRoot = cleanOpdsBase.substring(0, cleanOpdsBase.length - "/opds".length)
            val url = "$webRoot/booksearch?ask=$encodedQuery&chs=on&cha=on"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()
            val html = statusClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList<OpdsBook>() to emptyList()
                resp.body?.string() ?: return emptyList<OpdsBook>() to emptyList()
            }
            val doc = Jsoup.parse(html)
            // Strictly scope to #main search results area — never scrape sidebar/footer links!
            val mainContent = doc.selectFirst("#main") ?: return emptyList<OpdsBook>() to emptyList()
            val seriesHints = mutableListOf<OpdsBook>()
            val authorHints = mutableListOf<OpdsBook>()
            val seenSeries = HashSet<String>()
            val seenAuthors = HashSet<String>()

            for (li in mainContent.select("ul > li")) {
                val link = li.selectFirst("a[href]") ?: continue
                val href = link.attr("href").trim()
                val text = link.text().trim()
                if (text.length < 2) continue

                val sMatch = Regex("""^/s/(\d+)$""").matchEntire(href)
                if (sMatch != null) {
                    val sid = sMatch.groupValues[1]
                    if (seenSeries.add(sid) && seriesHints.size < 8) {
                        seriesHints.add(
                            OpdsBook(
                                id = "flibusta_series_$sid",
                                title = text,
                                isCategory = true,
                                isSeries = true,
                                categoryPath = "$cleanOpdsBase/sequencebooks/$sid",
                                itemCount = null
                            )
                        )
                    }
                    continue
                }

                val aMatch = Regex("""^/a/(\d+)$""").matchEntire(href)
                if (aMatch != null) {
                    val aid = aMatch.groupValues[1]
                    if (seenAuthors.add(aid) && authorHints.size < 6) {
                        authorHints.add(
                            OpdsBook(
                                id = "flibusta_author_$aid",
                                title = text,
                                isCategory = true,
                                isAuthorCategory = true,
                                categoryPath = "$cleanOpdsBase/author/$aid",
                                itemCount = null
                            )
                        )
                    }
                }
            }
            seriesHints to authorHints
        } catch (_: Exception) {
            emptyList<OpdsBook>() to emptyList()
        }
    }

    /**
     * Given an author category (e.g. /opds/author/1842), fetches their books feed
     * (/opds/author/1842/alphabet or /opds/author/1842/time) for author+title cross-search.
     */
    private fun fetchBooksForAuthorCategory(authorCat: OpdsBook): List<OpdsBook> {
        val path = authorCat.categoryPath ?: return emptyList()
        // If this is a Flibusta author root (/opds/author/<id>), jump straight to /alphabet
        val directUrl = if (Regex("""/author/\d+$""", RegexOption.IGNORE_CASE).containsMatchIn(path)) {
            "$path/alphabet"
        } else {
            path
        }
        val items = executeFetchFeed(directUrl)
        val books = items.filter { !it.isCategory }
        if (books.isNotEmpty()) return books
        // Otherwise look for a sub-category link containing "алфавит" / "все книги" / "alphabet"
        val subLink = items.firstOrNull {
            it.isCategory && it.categoryPath != null && (
                it.categoryPath.contains("alphabet", ignoreCase = true) ||
                it.title.contains("алфавит", ignoreCase = true) ||
                it.title.contains("все книги", ignoreCase = true)
            )
        }?.categoryPath
        return if (subLink != null) executeFetchFeed(subLink).filter { !it.isCategory } else emptyList()
    }

    private fun mergeUniqueByPath(items: List<OpdsBook>): List<OpdsBook> {
        val seen = HashSet<String>()
        val out = mutableListOf<OpdsBook>()
        for (item in items) {
            val key = (item.categoryPath?.trimEnd('/')?.lowercase(Locale.ROOT)) ?: item.id
            if (seen.add(key)) out.add(item)
        }
        return out
    }

    private fun mergeUniqueById(items: List<OpdsBook>): List<OpdsBook> {
        val seen = HashSet<String>()
        val out = mutableListOf<OpdsBook>()
        for (item in items) {
            if (seen.add(item.id)) out.add(item)
        }
        return out
    }

    private fun normalizeSearchText(s: String): String =
        s.trim().lowercase(Locale.ROOT).replace('ё', 'е')

    internal fun rankSearchItems(
        items: List<OpdsBook>,
        query: String,
        isCategory: Boolean
    ): List<OpdsBook> {
        if (items.size <= 1) return items
        val normQuery = normalizeSearchText(query)
        if (normQuery.isEmpty()) return items
        val tokens = normQuery.split(Regex("""\s+""")).filter { it.length >= 2 }

        fun score(item: OpdsBook): Int {
            val rawTitle = item.title
                .replace(Regex("""^(?:Серия|Автор)\s*:\s*""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\s*\(\d+\s*(?:книг|книги|книга|books?)\)\s*$""", RegexOption.IGNORE_CASE), "")
                .trim()
            val normTitle = normalizeSearchText(rawTitle)
            val normAuthor = normalizeSearchText(item.author)

            var s = 0
            // Strong title match hierarchy
            when {
                normTitle == normQuery -> s += 240
                normTitle.startsWith("$normQuery ") ||
                    normTitle.startsWith("$normQuery:") ||
                    normTitle.startsWith("$normQuery.") ||
                    normTitle.startsWith("$normQuery(") ||
                    normTitle.startsWith("$normQuery-") ||
                    normTitle.startsWith("$normQuery—") -> s += 145
                normTitle.startsWith(normQuery) -> s += 110
                normTitle.contains(normQuery) -> s += 55
            }

            // Token matches across author & title
            if (tokens.isNotEmpty()) {
                var matchedTokens = 0
                for (t in tokens) {
                    val inAuthor = normAuthor.contains(t)
                    val inTitle = normTitle.contains(t)
                    if (inAuthor) s += 42
                    if (inTitle) s += 24
                    if (inAuthor || inTitle) matchedTokens++
                }
                if (matchedTokens == tokens.size && tokens.size >= 2) {
                    s += 85
                }
            }

            // Popularity / completeness signals
            if (isCategory) {
                val count = item.itemCount ?: 0
                s += minOf(count, 80) * 2
                // Prefer concise canonical series/author names over long fanfic sub-series
                if (normTitle.length > normQuery.length + 25) s -= 15
            } else {
                if (item.downloadsCount > 0) {
                    s += (kotlin.math.ln(item.downloadsCount.toDouble() + 1.0) * 6.0).toInt().coerceAtMost(50)
                }
                if (item.coverUrl != null) s += 12
                if (item.annotation.isNotBlank()) s += 10
                if (item.fb2Url != null && item.epubUrl != null) s += 10
                if (normTitle.length > normQuery.length + 40) s -= 12
            }
            return s
        }

        return items.sortedWith(
            compareByDescending<OpdsBook> { score(it) }
                .thenByDescending { it.downloadsCount }
                .thenByDescending { it.itemCount ?: 0 }
                .thenBy { it.title.length }
        )
    }

    suspend fun searchCatalog(
        query: String,
        searchType: OpdsSearchType = OpdsSearchType.ALL,
        baseUrl: String = DEFAULT_BASE_URL
    ): Result<OpdsSearchResult> = withContext(Dispatchers.IO) {
        try {
            val cleanBase = baseUrl.trimEnd('/')
            val trimmedQuery = query.trim()
            if (trimmedQuery.isEmpty()) {
                return@withContext Result.success(OpdsSearchResult(query = ""))
            }
            val encodedQuery = URLEncoder.encode(trimmedQuery, "UTF-8")

            // For Flibusta, prefer direct /booksearch HTML parser (50 books/page, real series counts,
            // zero sidebar junk, and native grouped author/series navigation). Falls back to OPDS on error.
            if (FlibustaWebService.isFlibustaOpdsBase(cleanBase)) {
                val webRoot = FlibustaWebService.webRootFromOpds(cleanBase)
                val webRes = FlibustaWebService.search(webRoot, trimmedQuery, searchType, page = 0)
                if (webRes.isSuccess) {
                    return@withContext webRes
                }
            }

            when (searchType) {
                OpdsSearchType.BOOKS -> {
                    val (books, nextUrl) = executeFetchMultiPage("$cleanBase/search?searchTerm=$encodedQuery&searchType=books", maxPages = 2)
                    val (fallbackBooks, fallbackNext) = if (books.isEmpty()) {
                        executeFetchFeedWithNext("$cleanBase/search?searchTerm=$encodedQuery")
                    } else emptyList<OpdsBook>() to null
                    val finalBooks = if (books.isNotEmpty()) books else fallbackBooks.filter { !it.isCategory }
                    val rankedBooks = rankSearchItems(finalBooks, trimmedQuery, isCategory = false)
                    Result.success(
                        OpdsSearchResult(
                            query = trimmedQuery,
                            books = rankedBooks,
                            nextPageUrl = nextUrl ?: fallbackNext
                        )
                    )
                }
                OpdsSearchType.SERIES -> {
                    val hintsDeferred = async { fetchFlibustaPopularityHints(cleanBase, encodedQuery).first }
                    val (rawSeries, nextUrl) = executeFetchMultiPage("$cleanBase/search?searchTerm=$encodedQuery&searchType=sequences", maxPages = 3)
                    val hints = hintsDeferred.await()
                    val merged = mergeUniqueByPath(
                        hints + rawSeries.map { it.copy(isSeries = true, isCategory = true) }
                    )
                    val series = rankSearchItems(merged, trimmedQuery, isCategory = true)
                    Result.success(OpdsSearchResult(query = trimmedQuery, series = series, nextPageUrl = nextUrl))
                }
                OpdsSearchType.AUTHORS -> {
                    val hintsDeferred = async { fetchFlibustaPopularityHints(cleanBase, encodedQuery).second }
                    val (rawAuthors, nextUrl) = executeFetchMultiPage("$cleanBase/search?searchTerm=$encodedQuery&searchType=authors", maxPages = 2)
                    val hints = hintsDeferred.await()
                    val merged = mergeUniqueByPath(
                        hints + rawAuthors.map { it.copy(isAuthorCategory = true, isCategory = true) }
                    )
                    val authors = rankSearchItems(merged, trimmedQuery, isCategory = true)
                    Result.success(OpdsSearchResult(query = trimmedQuery, authors = authors, nextPageUrl = nextUrl))
                }
                OpdsSearchType.ALL -> {
                    val tokens = trimmedQuery.split(Regex("""\s+""")).filter { it.length >= 2 }

                    val booksDeferred = async {
                        executeFetchMultiPage("$cleanBase/search?searchTerm=$encodedQuery&searchType=books", maxPages = 2)
                    }
                    val seriesDeferred = async {
                        val (list, _) = executeFetchMultiPage("$cleanBase/search?searchTerm=$encodedQuery&searchType=sequences", maxPages = 3)
                        list.map { it.copy(isSeries = true, isCategory = true) }
                    }
                    val authorsDeferred = async {
                        val (list, _) = executeFetchMultiPage("$cleanBase/search?searchTerm=$encodedQuery&searchType=authors", maxPages = 2)
                        list.map { it.copy(isAuthorCategory = true, isCategory = true) }
                    }
                    val hintsDeferred = async {
                        fetchFlibustaPopularityHints(cleanBase, encodedQuery)
                    }

                    val (initialBooks, initialBooksNext) = booksDeferred.await()
                    var books = initialBooks
                    var booksNextUrl = initialBooksNext
                    val (hintSeries, hintAuthors) = hintsDeferred.await()
                    var series = mergeUniqueByPath(hintSeries + seriesDeferred.await())
                    var authors = mergeUniqueByPath(hintAuthors + authorsDeferred.await())

                    // Smart multi-word search (e.g. "ведьмак сапковский"):
                    // Flibusta OPDS does NOT match author+title in one query, so search authors & series
                    // per token and fetch books from the best matching author!
                    if (tokens.size >= 2) {
                        val tokenAuthors = mutableListOf<OpdsBook>()
                        val tokenSeries = mutableListOf<OpdsBook>()
                        for (token in tokens) {
                            val enc = URLEncoder.encode(token, "UTF-8")
                            if (authors.isEmpty()) {
                                val subA = executeFetchFeed("$cleanBase/search?searchTerm=$enc&searchType=authors")
                                    .map { it.copy(isAuthorCategory = true, isCategory = true) }
                                tokenAuthors.addAll(subA)
                            }
                            if (series.isEmpty()) {
                                val subS = executeFetchFeed("$cleanBase/search?searchTerm=$enc&searchType=sequences")
                                    .map { it.copy(isSeries = true, isCategory = true) }
                                tokenSeries.addAll(subS)
                            }
                        }
                        if (tokenAuthors.isNotEmpty()) {
                            authors = mergeUniqueByPath(authors + tokenAuthors)
                        }
                        if (tokenSeries.isNotEmpty()) {
                            series = mergeUniqueByPath(series + tokenSeries)
                        }

                        // Pull books directly from the top matched author so "ведьмак сапковский" finds Sapkowski's books
                        val rankedAuthors = rankSearchItems(authors, trimmedQuery, isCategory = true)
                        authors = rankedAuthors
                        val topAuthor = rankedAuthors.firstOrNull()
                        if (topAuthor != null) {
                            val authorBooks = fetchBooksForAuthorCategory(topAuthor)
                            if (authorBooks.isNotEmpty()) {
                                books = mergeUniqueById(authorBooks + books)
                            }
                        }

                        if (books.isEmpty()) {
                            for (token in tokens) {
                                val enc = URLEncoder.encode(token, "UTF-8")
                                val (subBooks, subNext) = executeFetchFeedWithNext("$cleanBase/search?searchTerm=$enc&searchType=books")
                                if (subBooks.isNotEmpty()) {
                                    books = subBooks
                                    booksNextUrl = subNext
                                    break
                                }
                            }
                        }
                    }

                    // Fallback for generic non-Flibusta OPDS catalogs
                    if (books.isEmpty() && series.isEmpty() && authors.isEmpty()) {
                        val (rawFeed, rawNext) = executeFetchFeedWithNext("$cleanBase/search?searchTerm=$encodedQuery")
                        val catItems = rawFeed.filter { it.isCategory }
                        val bookItems = rankSearchItems(rawFeed.filter { !it.isCategory }, trimmedQuery, isCategory = false)
                        Result.success(
                            OpdsSearchResult(
                                query = trimmedQuery,
                                books = bookItems,
                                series = rankSearchItems(catItems.filter { it.title.contains("сери", ignoreCase = true) }, trimmedQuery, isCategory = true),
                                authors = rankSearchItems(catItems.filter { it.title.contains("автор", ignoreCase = true) }, trimmedQuery, isCategory = true),
                                nextPageUrl = rawNext
                            )
                        )
                    } else {
                        Result.success(
                            OpdsSearchResult(
                                query = trimmedQuery,
                                books = rankSearchItems(books.filter { !it.isCategory }, trimmedQuery, isCategory = false),
                                series = rankSearchItems(series, trimmedQuery, isCategory = true),
                                authors = rankSearchItems(authors, trimmedQuery, isCategory = true),
                                nextPageUrl = booksNextUrl
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchBooks(query: String, baseUrl: String = DEFAULT_BASE_URL): Result<List<OpdsBook>> {
        return searchCatalog(query, OpdsSearchType.ALL, baseUrl).map { result ->
            if (result.books.isNotEmpty()) result.books else (result.series + result.authors)
        }
    }

    /**
     * Cheap availability probe for the status light: sends a GET and closes the
     * body without reading it, so only the response code matters.
     */
    suspend fun isCatalogReachable(baseUrl: String = DEFAULT_BASE_URL): Boolean = withContext(Dispatchers.IO) {
        try {
            val httpUrl = baseUrl.trimEnd('/').toHttpUrlOrNull() ?: return@withContext false
            val request = Request.Builder()
                .url(httpUrl)
                .header("User-Agent", USER_AGENT)
                .build()
            statusClient.newCall(request).execute().use { response ->
                response.isSuccessful
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    suspend fun getCategory(path: String, baseUrl: String = DEFAULT_BASE_URL): Result<List<OpdsBook>> = withContext(Dispatchers.IO) {
        try {
            if (path.startsWith(FlibustaWebService.PREFIX_AUTHOR)) {
                val authorUrl = path.removePrefix(FlibustaWebService.PREFIX_AUTHOR)
                val webRes = FlibustaWebService.fetchAuthorPage(authorUrl)
                if (webRes.isSuccess && webRes.getOrNull()?.isNotEmpty() == true) {
                    return@withContext webRes
                }
                // Fallback to OPDS author feed if web HTML was empty/unavailable
                val aid = Regex("""/a/(\d+)""").find(authorUrl)?.groupValues?.get(1)
                if (aid != null) {
                    val opdsUrl = "${baseUrl.trimEnd('/')}/author/$aid/alphabet"
                    return@withContext Result.success(executeFetchFeed(opdsUrl))
                }
                return@withContext webRes
            }
            if (path.startsWith(FlibustaWebService.PREFIX_SERIES)) {
                val seriesUrl = path.removePrefix(FlibustaWebService.PREFIX_SERIES)
                val webRes = FlibustaWebService.fetchSeriesPage(seriesUrl)
                if (webRes.isSuccess && webRes.getOrNull()?.isNotEmpty() == true) {
                    return@withContext webRes
                }
                // Fallback to OPDS sequencebooks feed if web HTML was empty/unavailable
                val sid = Regex("""/(?:s|sequence)/(\d+)""").find(seriesUrl)?.groupValues?.get(1)
                if (sid != null) {
                    val opdsUrl = "${baseUrl.trimEnd('/')}/sequencebooks/$sid"
                    return@withContext Result.success(executeFetchFeed(opdsUrl))
                }
                return@withContext webRes
            }

            val cleanBase = baseUrl.trimEnd('/')
            if (FlibustaWebService.isFlibustaOpdsBase(cleanBase)) {
                val webRoot = FlibustaWebService.webRootFromOpds(cleanBase)
                val opdsAuthorMatch = Regex("""/opds/author/(\d+)$""", RegexOption.IGNORE_CASE).find(path.trimEnd('/'))
                if (opdsAuthorMatch != null) {
                    val webAuthor = FlibustaWebService.fetchAuthorPage("$webRoot/a/${opdsAuthorMatch.groupValues[1]}")
                    if (webAuthor.isSuccess && webAuthor.getOrNull()?.isNotEmpty() == true) {
                        return@withContext webAuthor
                    }
                }
                val opdsSeriesMatch = Regex("""/opds/sequencebooks/(\d+)$""", RegexOption.IGNORE_CASE).find(path.trimEnd('/'))
                if (opdsSeriesMatch != null) {
                    val webSeries = FlibustaWebService.fetchSeriesPage("$webRoot/s/${opdsSeriesMatch.groupValues[1]}")
                    if (webSeries.isSuccess && webSeries.getOrNull()?.isNotEmpty() == true) {
                        return@withContext webSeries
                    }
                }
            }

            val targetUrl = if (path.startsWith("http://", ignoreCase = true) || path.startsWith("https://", ignoreCase = true)) {
                path
            } else {
                resolveUrl(cleanBase, path)
            }

            val httpUrl = targetUrl.toHttpUrlOrNull()
                ?: return@withContext Result.failure(Exception("Некорректный адрес ссылки"))

            val request = Request.Builder()
                .url(httpUrl)
                .header("User-Agent", USER_AGENT)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception("HTTP ${response.code}: ${response.message}"))
                }

                val body = response.body ?: return@withContext Result.failure(Exception("Пустой ответ от сервера"))
                val list = parseFeed(body.byteStream(), targetUrl)
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseFeed(inputStream: InputStream, feedUrl: String): List<OpdsBook> =
        parseFeedWithNext(inputStream, feedUrl).first

    fun parseFeedWithNext(inputStream: InputStream, feedUrl: String): Pair<List<OpdsBook>, String?> {
        val results = mutableListOf<OpdsBook>()
        var nextPageUrl: String? = null
        val parser = Xml.newPullParser()
        parser.setInput(inputStream, null)

        var eventType = parser.eventType
        var inEntry = false
        var currentTitle = ""
        var currentAuthor = ""
        var currentAnnotation = ""
        var currentId = ""
        var currentCoverUrl: String? = null
        var currentFb2Url: String? = null
        var currentEpubUrl: String? = null
        var currentMobiUrl: String? = null
        var currentPdfUrl: String? = null
        var currentDownloadSize: String? = null
        var currentCategoryPath: String? = null
        val currentCategories = mutableListOf<String>()
        var inAuthor = false

        while (eventType != XmlPullParser.END_DOCUMENT) {
            val tagName = parser.name?.lowercase(Locale.ROOT)
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (tagName) {
                        "entry" -> {
                            inEntry = true
                            currentTitle = ""
                            currentAuthor = ""
                            currentAnnotation = ""
                            currentId = ""
                            currentCoverUrl = null
                            currentFb2Url = null
                            currentEpubUrl = null
                            currentMobiUrl = null
                            currentPdfUrl = null
                            currentDownloadSize = null
                            currentCategoryPath = null
                            currentCategories.clear()
                        }
                        "category" -> {
                            if (inEntry) {
                                val label = parser.getAttributeValue(null, "label")?.trim()
                                val term = parser.getAttributeValue(null, "term")?.trim()
                                val value = label?.takeIf { it.isNotBlank() } ?: term?.takeIf { it.isNotBlank() }
                                if (value != null) {
                                    currentCategories.add(value)
                                }
                            }
                        }
                        "title" -> {
                            if (inEntry) {
                                currentTitle = parser.nextText().trim()
                            }
                        }
                        "author" -> {
                            if (inEntry) inAuthor = true
                        }
                        "name" -> {
                            if (inEntry && inAuthor) {
                                val name = parser.nextText().trim()
                                currentAuthor = if (currentAuthor.isEmpty()) name else "$currentAuthor, $name"
                            }
                        }
                        "id" -> {
                            if (inEntry) {
                                currentId = parser.nextText().trim()
                            }
                        }
                        "content", "summary" -> {
                            if (inEntry) {
                                val raw = parser.nextText().trim()
                                val clean = try {
                                    Jsoup.parse(raw).text()
                                } catch (e: Exception) {
                                    raw.replace(Regex("<[^>]*>"), "").replace("&nbsp;", " ")
                                }
                                if (clean.isNotBlank()) {
                                    currentAnnotation = clean
                                }
                            }
                        }
                        "link" -> {
                            if (!inEntry) {
                                val rel = parser.getAttributeValue(null, "rel") ?: ""
                                val href = parser.getAttributeValue(null, "href") ?: ""
                                if (rel.equals("next", ignoreCase = true) && href.isNotBlank()) {
                                    nextPageUrl = resolveUrl(feedUrl, href)
                                }
                            } else {
                                val href = parser.getAttributeValue(null, "href") ?: ""
                                val rel = parser.getAttributeValue(null, "rel") ?: ""
                                val type = parser.getAttributeValue(null, "type") ?: ""
                                val length = parser.getAttributeValue(null, "length")?.toLongOrNull()

                                if (type.startsWith("image/", ignoreCase = true) ||
                                    rel.contains("image", ignoreCase = true) ||
                                    rel.contains("thumbnail", ignoreCase = true) ||
                                    rel.contains("cover", ignoreCase = true)) {
                                    if (currentCoverUrl == null || !rel.contains("thumbnail")) {
                                        currentCoverUrl = resolveUrl(feedUrl, href)
                                    }
                                }

                                if (href.contains("/fb2", ignoreCase = true) ||
                                    type.contains("fb2", ignoreCase = true)) {
                                    currentFb2Url = resolveUrl(feedUrl, href)
                                    if (length != null && length > 0) {
                                        currentDownloadSize = formatFileSize(length)
                                    }
                                }

                                if (href.contains("/epub", ignoreCase = true) ||
                                    type.contains("epub", ignoreCase = true)) {
                                    currentEpubUrl = resolveUrl(feedUrl, href)
                                    if (currentDownloadSize == null && length != null && length > 0) {
                                        currentDownloadSize = formatFileSize(length)
                                    }
                                }

                                if (href.contains("/mobi", ignoreCase = true) ||
                                    type.contains("mobi", ignoreCase = true) ||
                                    href.endsWith(".mobi", ignoreCase = true)) {
                                    currentMobiUrl = resolveUrl(feedUrl, href)
                                    if (currentDownloadSize == null && length != null && length > 0) {
                                        currentDownloadSize = formatFileSize(length)
                                    }
                                }

                                if (href.contains("/pdf", ignoreCase = true) ||
                                    type.contains("pdf", ignoreCase = true) ||
                                    href.endsWith(".pdf", ignoreCase = true)) {
                                    currentPdfUrl = resolveUrl(feedUrl, href)
                                    if (currentDownloadSize == null && length != null && length > 0) {
                                        currentDownloadSize = formatFileSize(length)
                                    }
                                }

                                if (type.contains("atom+xml", ignoreCase = true) ||
                                    rel.contains("subsection", ignoreCase = true) ||
                                    rel.contains("related", ignoreCase = true)) {
                                    if (href.isNotBlank()) {
                                        currentCategoryPath = resolveUrl(feedUrl, href)
                                    }
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (tagName) {
                        "author" -> inAuthor = false
                        "entry" -> {
                            inEntry = false
                            val id = if (currentId.isNotBlank()) currentId else currentTitle.hashCode().toString()
                            val isCat = currentFb2Url == null && currentEpubUrl == null && currentMobiUrl == null && currentPdfUrl == null && currentCategoryPath != null
                            
                            val textToCheck = "$currentTitle $currentAnnotation".lowercase(Locale.ROOT)
                            val isAuthRequired = textToCheck.contains("требуется логин") ||
                                textToCheck.contains("требуется авторизац") ||
                                textToCheck.contains("отслеживаем") ||
                                textToCheck.contains("книжная полка") ||
                                textToCheck.contains("книжные полки") ||
                                textToCheck.contains("моя полка") ||
                                textToCheck.contains("сборники") ||
                                textToCheck.contains("сборник") ||
                                textToCheck.contains("личная полка") ||
                                textToCheck.contains("пользовател") ||
                                textToCheck.contains("профиль") ||
                                textToCheck.contains("вход в систему") ||
                                textToCheck.contains("регистрация")

                            if (currentTitle.isNotBlank() && !isAuthRequired) {
                                val parsedYear = YEAR_REGEX.find(currentAnnotation)?.groupValues?.get(1)
                                val parsedFormat = FORMAT_REGEX.find(currentAnnotation)?.groupValues?.get(1)
                                val parsedLang = LANG_REGEX.find(currentAnnotation)?.groupValues?.get(1)?.uppercase(Locale.ROOT)
                                val parsedSize = SIZE_REGEX.find(currentAnnotation)?.groupValues?.get(1)
                                val parsedDownloads = DOWNLOADS_REGEX.find(currentAnnotation)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                                val cleanedAnnotation = currentAnnotation.replace(META_CLEAN_REGEX, "").trim()
                                val finalDownloadSize = currentDownloadSize ?: parsedSize

                                val countMatch = Regex("""\((\d+)\s*(?:книг|книги|книга|books?)\)""", RegexOption.IGNORE_CASE).find(currentTitle)
                                    ?: Regex("""(\d+)\s+(?:книг|книги|книга|books?)""", RegexOption.IGNORE_CASE).find(currentAnnotation)
                                val parsedItemCount = countMatch?.groupValues?.get(1)?.toIntOrNull()

                                val isSeriesCategory = isCat && (
                                    feedUrl.contains("searchType=sequences", ignoreCase = true) ||
                                    currentCategoryPath.contains("/sequence", ignoreCase = true) ||
                                    currentCategoryPath.contains("/s/", ignoreCase = true) ||
                                    currentTitle.startsWith("Серия:", ignoreCase = true)
                                )

                                val isAuthorCat = isCat && (
                                    feedUrl.contains("searchType=authors", ignoreCase = true) ||
                                    currentCategoryPath.contains("/author", ignoreCase = true) ||
                                    currentCategoryPath.contains("/a/", ignoreCase = true) ||
                                    currentTitle.startsWith("Автор:", ignoreCase = true)
                                )

                                results.add(
                                    OpdsBook(
                                        id = id,
                                        title = currentTitle,
                                        author = currentAuthor,
                                        annotation = cleanedAnnotation,
                                        coverUrl = currentCoverUrl,
                                        fb2Url = currentFb2Url,
                                        epubUrl = currentEpubUrl,
                                        mobiUrl = currentMobiUrl,
                                        pdfUrl = currentPdfUrl,
                                        downloadSize = finalDownloadSize,
                                        isCategory = isCat,
                                        categoryPath = currentCategoryPath,
                                        year = parsedYear,
                                        language = parsedLang,
                                        formatInfo = parsedFormat,
                                        downloadsCount = parsedDownloads,
                                        isSeries = isSeriesCategory,
                                        isAuthorCategory = isAuthorCat,
                                        itemCount = parsedItemCount,
                                        categories = currentCategories.distinct()
                                    )
                                )
                            }
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return results to nextPageUrl
    }

    private fun formatFileSize(bytes: Long): String {
        val mb = bytes / (1024f * 1024f)
        return when {
            mb >= 10f -> String.format(Locale.US, "%.1f МБ", mb)
            mb >= 1f -> String.format(Locale.US, "%.1f МБ", mb)
            mb >= 0.1f -> String.format(Locale.US, "%.1f МБ", mb)
            mb > 0f -> String.format(Locale.US, "%.2f МБ", mb)
            else -> "0 МБ"
        }
    }

    suspend fun downloadAndExtractBook(
        context: Context,
        book: OpdsBook,
        format: BookFormat,
        downloadUrl: String,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val booksDir = File(context.filesDir, "books").apply { mkdirs() }
            val cleanTitle = book.title.replace(Regex("[^a-zA-Z0-9а-яА-ЯёЁ_ -]"), "").take(50).trim()
            val safeBaseName = if (cleanTitle.isNotBlank()) cleanTitle else "book"
            val safeBookId = book.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").takeLast(20)
            val ext = when (format) {
                BookFormat.FB2 -> "fb2"
                BookFormat.EPUB -> "epub"
                BookFormat.PDF -> "pdf"
                BookFormat.MOBI -> "mobi"
                BookFormat.TXT -> "txt"
                BookFormat.CBZ -> "cbz"
                BookFormat.HTML -> "html"
                BookFormat.MD -> "md"
            }
            val destFile = File(booksDir, "${safeBaseName}_${safeBookId}.$ext")

            if (destFile.exists() && destFile.length() > 0) {
                val cachedValid = if (format == BookFormat.EPUB || format == BookFormat.CBZ) {
                    destFile.length() >= 4 && run {
                        val h = ByteArray(4)
                        destFile.inputStream().use { it.read(h) }
                        h[0] == 0x50.toByte() && h[1] == 0x4B.toByte() && h[2] == 0x03.toByte() && h[3] == 0x04.toByte()
                    }
                } else true
                if (cachedValid) {
                    onProgress(100)
                    return@withContext Result.success(destFile)
                } else {
                    destFile.delete()
                }
            }

            val request = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", USER_AGENT)
                .build()

            val tempDownload = File(context.cacheDir, "opds_dl_${System.currentTimeMillis()}.tmp")
            val contentType = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception("HTTP ${response.code}: ${response.message}"))
                }

                val ct = response.header("Content-Type").orEmpty()
                val body = response.body ?: return@withContext Result.failure(Exception("Пустой ответ при скачивании"))
                val contentLength = body.contentLength()
                val buffer = ByteArray(16384)
                var bytesReadTotal = 0L

                body.byteStream().use { input ->
                    tempDownload.outputStream().use { output ->
                        var read = input.read(buffer)
                        while (read != -1) {
                            if (!currentCoroutineContext().isActive) {
                                tempDownload.delete()
                                throw CancellationException("Download cancelled")
                            }
                            output.write(buffer, 0, read)
                            bytesReadTotal += read
                            if (contentLength > 0) {
                                val progress = ((bytesReadTotal * 90) / contentLength).toInt().coerceIn(0, 90)
                                onProgress(progress)
                            }
                            read = input.read(buffer)
                        }
                    }
                }
                ct
            }

            // Check if downloaded file is ZIP (PK.. header: 0x50 0x4B 0x03 0x04)
            val isZip = tempDownload.length() >= 4 && run {
                val header = ByteArray(4)
                tempDownload.inputStream().use { it.read(header) }
                header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() && header[2] == 0x03.toByte() && header[3] == 0x04.toByte()
            }

            // Detect HTML error pages returned with HTTP 200 (common on Flibusta when EPUB conversion fails or book is restricted)
            val looksLikeHtml = !isZip && format != BookFormat.HTML && format != BookFormat.TXT && run {
                val headStr = tempDownload.inputStream().use { stream ->
                    val probe = ByteArray(256)
                    val n = stream.read(probe).coerceAtLeast(0)
                    String(probe, 0, n, Charsets.UTF_8).trimStart().lowercase(Locale.ROOT)
                }
                val isXmlBook = headStr.startsWith("<?xml") || headStr.startsWith("<fictionbook")
                val isHtmlDoc = headStr.startsWith("<!doctype html") || headStr.startsWith("<html")
                val isHtmlMime = contentType.contains("text/html", ignoreCase = true)
                !isXmlBook && (isHtmlDoc || isHtmlMime)
            }
            if (looksLikeHtml) {
                tempDownload.delete()
                return@withContext Result.failure(
                    Exception("Каталог вернул страницу ошибки вместо ${format.name} (возможно, этот формат недоступен или не сконвертировался — попробуйте FB2)")
                )
            }

            if (format == BookFormat.EPUB && !isZip) {
                tempDownload.delete()
                return@withContext Result.failure(
                    Exception("Получен повреждённый EPUB-файл от каталога — попробуйте скачать в FB2")
                )
            }

            if (isZip && format != BookFormat.EPUB && format != BookFormat.CBZ) {
                // Auto-unpack ZIP archive on the fly if it wraps fb2, pdf, or mobi
                val targetExt = when (format) {
                    BookFormat.FB2 -> ".fb2"
                    BookFormat.PDF -> ".pdf"
                    BookFormat.MOBI -> ".mobi"
                    BookFormat.TXT -> ".txt"
                    BookFormat.HTML -> ".html"
                    BookFormat.MD -> ".md"
                    BookFormat.EPUB, BookFormat.CBZ -> ".$ext"
                }
                var extracted = false
                ZipInputStream(tempDownload.inputStream()).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory && (entry.name.endsWith(targetExt, ignoreCase = true) || !entry.name.contains("."))) {
                            destFile.outputStream().use { out ->
                                zis.copyTo(out)
                            }
                            extracted = true
                            break
                        }
                        entry = zis.nextEntry
                    }
                }
                tempDownload.delete()
                if (!extracted) {
                    return@withContext Result.failure(Exception("В скачанном архиве не найден файл $targetExt"))
                }
            } else {
                // Raw file or epub
                if (destFile.exists()) destFile.delete()
                tempDownload.copyTo(destFile, overwrite = true)
                tempDownload.delete()
            }

            onProgress(100)
            Result.success(destFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun isConnectionError(e: Throwable): Boolean {
        return e is java.net.SocketTimeoutException ||
                e is java.net.UnknownHostException ||
                e is java.net.ConnectException ||
                e is java.net.NoRouteToHostException ||
                e is java.io.InterruptedIOException ||
                e.message?.contains("timed out", ignoreCase = true) == true ||
                e.message?.contains("failed to connect", ignoreCase = true) == true ||
                e.message?.contains("Unable to resolve host", ignoreCase = true) == true ||
                // Cloudflare and friends answer with 5xx when the origin is down.
                e.message?.startsWith("HTTP 5") == true
    }
}
