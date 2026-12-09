package com.aura.reader.data.parser

import com.aura.reader.data.model.BlockType
import com.aura.reader.data.model.Chapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class DiscoveredCharacter(
    val name: String,
    val role: String = "",
    val notes: String = "",
    val mentions: Int = 0
)

/**
 * Automatic character discovery without AI or API keys:
 * 1. Wikipedia MediaWiki API (ru.wikipedia.org / en.wikipedia.org) — fetches structured character lists & descriptions.
 * 2. Offline local book text analyzer — finds frequent mid-sentence proper nouns and merges Russian case inflections.
 */
object CharacterAutoDiscovery {

    private const val USER_AGENT = "AuraReader/2.4 (Android; https://github.com/Kouqqu/aura-reader)"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val CHARACTER_SECTION_REGEX = Regex(
        """персонаж|действующие\s+лица|герои|главные\s+герои|characters|protagonists|cast""",
        RegexOption.IGNORE_CASE
    )

    private val CITATION_REGEX = Regex("""\[\d+\]|\[источник[^\]]*\]|\[en\]|\[pl\]""", RegexOption.IGNORE_CASE)

    /**
     * Searches Wikipedia for the book or its series and extracts characters from the
     * "Персонажи" / "Действующие лица" / "Characters" section.
     */
    suspend fun discoverFromWikipedia(
        bookTitle: String,
        bookAuthor: String,
        bookSeries: String? = null
    ): Result<List<DiscoveredCharacter>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = bookTitle.replace(Regex("""\s*\([^)]*\)\s*"""), " ").trim()
            val cleanAuthor = bookAuthor.trim()
            val cleanSeries = bookSeries?.trim()?.ifBlank { null }

            val hasCyrillic = (cleanTitle + cleanAuthor).any { it in '\u0400'..'\u04FF' }
            val langs = if (hasCyrillic) listOf("ru", "en") else listOf("en", "ru")

            val queries = buildList {
                if (cleanTitle.isNotBlank() && cleanAuthor.isNotBlank()) add("$cleanTitle $cleanAuthor")
                if (!cleanSeries.isNullOrBlank() && cleanAuthor.isNotBlank()) add("$cleanSeries $cleanAuthor")
                if (cleanTitle.isNotBlank()) add(cleanTitle)
                if (!cleanSeries.isNullOrBlank()) add(cleanSeries)
            }.distinct()

            for (lang in langs) {
                val visitedPages = mutableSetOf<String>()
                for (q in queries) {
                    val titles = searchWikipediaPages(lang, q)
                    for (pageTitle in titles.take(4)) {
                        if (!visitedPages.add(pageTitle)) continue
                        val chars = extractCharactersFromPage(lang, pageTitle)
                        if (chars.size >= 2) {
                            return@runCatching chars.take(30)
                        }
                    }
                }
            }
            emptyList()
        }
    }

    private fun searchWikipediaPages(lang: String, query: String): List<String> {
        val enc = URLEncoder.encode(query, "UTF-8")
        val url = "https://$lang.wikipedia.org/w/api.php?action=query&list=search&srsearch=$enc&srlimit=5&format=json"
        val jsonStr = httpGet(url) ?: return emptyList()
        val obj = JSONObject(jsonStr)
        val arr = obj.optJSONObject("query")?.optJSONArray("search") ?: return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val title = arr.optJSONObject(i)?.optString("title")?.trim()
            if (!title.isNullOrBlank()) out.add(title)
        }
        return out
    }

    private fun extractCharactersFromPage(lang: String, pageTitle: String): List<DiscoveredCharacter> {
        val encPage = URLEncoder.encode(pageTitle, "UTF-8")
        val sectionsUrl = "https://$lang.wikipedia.org/w/api.php?action=parse&page=$encPage&prop=sections&format=json&redirects=1"
        val sectionsJson = httpGet(sectionsUrl) ?: return emptyList()
        val sections = JSONObject(sectionsJson)
            .optJSONObject("parse")
            ?.optJSONArray("sections") ?: return emptyList()

        val matchingIndices = mutableListOf<String>()
        for (i in 0 until sections.length()) {
            val sec = sections.optJSONObject(i) ?: continue
            val line = sec.optString("line", "")
            val index = sec.optString("index", "")
            if (index.isNotBlank() && CHARACTER_SECTION_REGEX.containsMatchIn(line)) {
                matchingIndices.add(index)
            }
        }

        val results = linkedMapOf<String, DiscoveredCharacter>()
        for (secIdx in matchingIndices.take(2)) {
            val htmlUrl = "https://$lang.wikipedia.org/w/api.php?action=parse&page=$encPage&section=$secIdx&prop=text&format=json&redirects=1"
            val htmlJson = httpGet(htmlUrl) ?: continue
            val html = JSONObject(htmlJson)
                .optJSONObject("parse")
                ?.optJSONObject("text")
                ?.optString("*", "") ?: continue
            if (html.isBlank()) continue

            parseWikipediaCharactersHtml(html).forEach { ch ->
                val key = ch.name.lowercase(Locale.ROOT)
                if (key !in results) results[key] = ch
            }
        }
        return results.values.toList()
    }

    internal fun parseWikipediaCharactersHtml(html: String): List<DiscoveredCharacter> {
        val doc = Jsoup.parseBodyFragment(html)
        doc.select("sup, .mw-editsection, table, .hatnote, .navbox").remove()

        val found = mutableListOf<DiscoveredCharacter>()

        // 1. Bullet lists: <li><b>Name</b> — description</li> or <li>Name — description</li>
        for (li in doc.select("ul > li")) {
            val ownText = cleanWikiText(li.text())
            if (ownText.length < 3) continue
            val parsed = splitNameAndDescription(ownText, li.selectFirst("b, strong, a")?.text())
            if (parsed != null) found.add(parsed)
        }

        // 2. Definition lists: <dt>Name</dt><dd>Description</dd>
        if (found.size < 2) {
            val dts = doc.select("dt")
            for (dt in dts) {
                val name = cleanWikiText(dt.text())
                val dd = dt.nextElementSibling()?.takeIf { it.tagName() == "dd" }
                val desc = cleanWikiText(dd?.text().orEmpty())
                if (isValidCharacterName(name)) {
                    val (role, notes) = extractRoleAndNotes(desc)
                    found.add(DiscoveredCharacter(name = name, role = role, notes = notes))
                }
            }
        }

        // 3. Subheadings <h3>/<h4> followed by <p>
        if (found.size < 2) {
            for (h in doc.select("h3, h4")) {
                val name = cleanWikiText(h.text())
                if (!isValidCharacterName(name)) continue
                val p = h.nextElementSibling()?.takeIf { it.tagName() == "p" }
                val desc = cleanWikiText(p?.text().orEmpty())
                val (role, notes) = extractRoleAndNotes(desc)
                found.add(DiscoveredCharacter(name = name, role = role, notes = notes))
            }
        }

        return found.distinctBy { it.name.lowercase(Locale.ROOT) }
    }

    private fun splitNameAndDescription(fullText: String, boldHint: String?): DiscoveredCharacter? {
        val dashIdx = listOf(" — ", " – ", " - ", ": ")
            .map { fullText.indexOf(it) to it.length }
            .filter { it.first in 2..65 }
            .minByOrNull { it.first }

        val rawName: String
        val rawDesc: String
        if (dashIdx != null) {
            rawName = fullText.substring(0, dashIdx.first).trim()
            rawDesc = fullText.substring(dashIdx.first + dashIdx.second).trim()
        } else if (!boldHint.isNullOrBlank() && fullText.startsWith(boldHint) && boldHint.length in 2..50) {
            rawName = cleanWikiText(boldHint)
            rawDesc = fullText.removePrefix(boldHint).trimStart(' ', ',', ';', '.', '—', '–', '-').trim()
        } else {
            return null
        }

        val cleanName = rawName.replace(Regex("""\s*\([^)]*\)\s*"""), " ").trim()
        if (!isValidCharacterName(cleanName)) return null
        val (role, notes) = extractRoleAndNotes(rawDesc)
        return DiscoveredCharacter(
            name = cleanName,
            role = role,
            notes = notes
        )
    }

    /**
     * Splits a raw Wikipedia description into a concise role (first clause/sentence up to ~64 chars)
     * and clean sentence-bounded notes without cutting mid-word.
     */
    private fun extractRoleAndNotes(rawDesc: String): Pair<String, String> {
        val trimmed = rawDesc.trim()
        if (trimmed.isEmpty()) return "" to ""

        // Prefer splitting at first sentence boundary (. ! ?) if short enough to be a role
        val firstPeriod = trimmed.indexOfFirst { it == '.' || it == '!' || it == '?' }
        if (firstPeriod in 3..68) {
            val role = trimmed.substring(0, firstPeriod).trim()
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            val rest = trimmed.substring(firstPeriod + 1).trim()
            return role to trimCleanly(rest, 320)
        }

        // Otherwise split at first comma/semicolon if concise
        val firstComma = trimmed.indexOfFirst { it == ',' || it == ';' }
        if (firstComma in 3..52) {
            val role = trimmed.substring(0, firstComma).trim()
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            val rest = trimmed.substring(firstComma + 1).trim()
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            return role to trimCleanly(rest, 320)
        }

        // Fallback: no separate role, keep full clean notes
        val capFirst = trimmed.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        return "" to trimCleanly(capFirst, 320)
    }

    private fun trimCleanly(text: String, maxChars: Int): String {
        if (text.length <= maxChars) return text
        val slice = text.substring(0, maxChars)
        // Try ending on a complete sentence
        val lastSentence = slice.lastIndexOfAny(charArrayOf('.', '!', '?'))
        if (lastSentence >= maxChars / 2) {
            return slice.substring(0, lastSentence + 1).trim()
        }
        // Otherwise end on a word boundary with ellipsis
        val lastSpace = slice.lastIndexOf(' ')
        val cut = if (lastSpace > maxChars / 2) slice.substring(0, lastSpace) else slice
        return cut.trimEnd(',', ';', ':', '-', '—', ' ') + "…"
    }

    private fun cleanWikiText(raw: String): String =
        raw.replace(CITATION_REGEX, "")
            .replace('\u00A0', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun isValidCharacterName(name: String): Boolean {
        if (name.length !in 2..48) return false
        if (name.count { it == ' ' } > 4) return false
        if (!name.first().isUpperCase()) return false
        val lower = name.lowercase(Locale.ROOT)
        if (lower.startsWith("см. также") || lower.startsWith("примечан") || lower.startsWith("список")) return false
        return true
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

    // --------------------------------------------------------------------------------------------
    // OFFLINE LOCAL TEXT CHARACTER EXTRACTOR
    // --------------------------------------------------------------------------------------------

    private val RU_STOP_WORDS = setOf(
        "он", "она", "оно", "они", "мы", "вы", "ты", "я", "его", "её", "их", "ему", "ей",
        "это", "этот", "эта", "эти", "тот", "та", "те", "весь", "вся", "всё", "все",
        "как", "что", "где", "когда", "если", "чтобы", "потому", "поэтому", "однако",
        "но", "да", "нет", "ну", "вот", "так", "там", "тут", "здесь", "теперь", "потом",
        "после", "перед", "через", "между", "около", "вдруг", "почти", "уже", "ещё", "еще",
        "только", "даже", "разве", "неужели", "конечно", "может", "быть", "надо", "нужно",
        "можно", "нельзя", "очень", "слишком", "просто", "словно", "будто", "точно",
        "глава", "часть", "книга", "том", "пролог", "эпилог", "конец", "начало",
        "бог", "бога", "богу", "господь", "господи", "черт", "чёрт", "дьявол",
        "январь", "февраль", "март", "апрель", "май", "июнь", "июль", "август",
        "сентябрь", "октябрь", "ноябрь", "декабрь",
        "понедельник", "вторник", "среда", "четверг", "пятница", "суббота", "воскресенье",
        "россия", "москва", "петербург", "лондон", "париж", "европа", "земля"
    )

    private val EN_STOP_WORDS = setOf(
        "the", "and", "but", "for", "with", "that", "this", "from", "they", "them",
        "their", "there", "here", "when", "where", "what", "which", "while", "after",
        "before", "chapter", "part", "book", "prologue", "epilogue", "monday", "tuesday",
        "wednesday", "thursday", "friday", "saturday", "sunday", "january", "february",
        "march", "april", "june", "july", "august", "september", "october", "november", "december"
    )

    private val MID_SENTENCE_NAME_REGEX = Regex(
        """(?<=[\p{Ll},;)]\s)([А-ЯЁ][а-яё]{2,20}(?:\s+(?:из|де|ван|фон)\s+[А-ЯЁ][а-яё]{2,20})?|[A-Z][a-z]{2,20})"""
    )

    /**
     * Scans the book's chapters locally (100% offline) and extracts the most frequently mentioned
     * mid-sentence proper nouns, merging Russian grammatical case inflections by stem.
     */
    suspend fun discoverFromBookText(chapters: List<Chapter>): List<DiscoveredCharacter> = withContext(Dispatchers.Default) {
        val rawCounts = HashMap<String, Int>(256)
        var scannedChars = 0
        val maxCharsToScan = 300_000

        for (chapter in chapters) {
            if (scannedChars >= maxCharsToScan) break
            val texts = if (chapter.blocks.isNotEmpty()) {
                chapter.blocks.asSequence()
                    .filter { it.type == BlockType.PARAGRAPH || it.type == BlockType.EPIGRAPH }
                    .map { it.text }
            } else {
                sequenceOf(chapter.content)
            }
            for (text in texts) {
                if (scannedChars >= maxCharsToScan) break
                scannedChars += text.length
                for (match in MID_SENTENCE_NAME_REGEX.findAll(text)) {
                    val candidate = match.groupValues[1].trim()
                    val lower = candidate.lowercase(Locale.ROOT)
                    if (lower in RU_STOP_WORDS || lower in EN_STOP_WORDS) continue
                    rawCounts[candidate] = (rawCounts[candidate] ?: 0) + 1
                }
            }
        }

        // Merge Russian case inflections (e.g. Геральт / Геральта / Геральту / Геральтом -> Геральт)
        data class StemGroup(var bestForm: String, var bestFormCount: Int, var totalCount: Int)
        val groups = HashMap<String, StemGroup>()

        for ((word, count) in rawCounts) {
            val lower = word.lowercase(Locale.ROOT)
            val stem = if (!word.contains(' ') && lower.length >= 5) {
                lower.take(minOf(lower.length - 1, 6))
            } else {
                lower
            }
            val existing = groups[stem]
            if (existing == null) {
                groups[stem] = StemGroup(word, count, count)
            } else {
                existing.totalCount += count
                // Prefer shorter nominative form when counts are comparable, or strictly higher count
                if (word.length < existing.bestForm.length && count >= existing.bestFormCount / 3) {
                    existing.bestForm = word
                    existing.bestFormCount = count
                } else if (count > existing.bestFormCount * 2) {
                    existing.bestForm = word
                    existing.bestFormCount = count
                }
            }
        }

        groups.values
            .filter { it.totalCount >= 3 }
            .sortedByDescending { it.totalCount }
            .take(20)
            .map { g ->
                DiscoveredCharacter(
                    name = g.bestForm,
                    role = "Упомянут ~${g.totalCount} раз",
                    notes = "",
                    mentions = g.totalCount
                )
            }
    }
}
