package com.aura.reader.data.backup

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.IOException
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import com.aura.reader.data.model.BookFormat
import com.aura.reader.data.model.ReaderFontFamily
import com.aura.reader.data.model.ReaderThemeMode

/** Validates a whole archive before touching the live library. */
internal class BackupArchive private constructor(
    val manifest: JSONObject,
    private val stagingDir: File,
    private val books: List<File>,
    private val installedNames: Map<String, String>,
    private val fonts: List<File> = emptyList()
) : AutoCloseable {
    val bookCount: Int get() = maxOf(JSONArray(manifest.getString("recentBooksJson")).length(), books.size)

    suspend fun install(
        savedBooksDir: File,
        customFontsDir: File? = null,
        saveMetadata: suspend (JSONObject) -> Unit
    ) {
        check(savedBooksDir.isDirectory || savedBooksDir.mkdirs()) { "Cannot create library directory" }
        val created = mutableListOf<File>()
        try {
            for (book in books) {
                val target = File(savedBooksDir, installedNames.getValue(book.name))
                if (target.exists()) {
                    require(digest(target) == digest(book)) { "Restored file conflicts with existing content" }
                } else {
                    if (!book.renameTo(target)) throw IOException("Cannot install restored book")
                    created.add(target)
                }
            }
            if (customFontsDir != null && fonts.isNotEmpty()) {
                customFontsDir.mkdirs()
                for (font in fonts) {
                    val target = File(customFontsDir, font.name)
                    if (!target.exists()) {
                        if (font.renameTo(target)) {
                            created.add(target)
                        }
                    }
                }
            }
            // Original files are never overwritten: interruption before this atomic edit
            // can leave only unreferenced copies, not a damaged existing library.
            saveMetadata(manifest)
        } catch (error: Exception) {
            created.forEach { if (!it.delete()) error.addSuppressed(IOException("Cannot remove unreferenced restored file")) }
            throw error
        }
    }

    override fun close() { stagingDir.deleteRecursively() }

    companion object {
        private const val MAX_MANIFEST_BYTES = 64L * 1024 * 1024
        private const val MAX_BOOK_BYTES = 512L * 1024 * 1024
        private const val MAX_TOTAL_BYTES = 2L * 1024 * 1024 * 1024
        private const val MAX_ENTRIES = 10000

        fun read(input: InputStream, stagingParent: File, savedBooksDir: File): BackupArchive {
            val stage = File(stagingParent, "restore_" + java.util.UUID.randomUUID()).apply {
                check(mkdirs()) { "Cannot create restore staging directory" }
            }
            val tempArchive = File(stage, "_archive.tmp")
            try {
                // Buffer the whole stream to a local temp file first so SAF / Google Drive /
                // Telegram content:// streams cannot stall or break sequential ZLIB reads.
                var archiveBytes = 0L
                val copyBuf = ByteArray(16384)
                tempArchive.outputStream().use { out ->
                    while (true) {
                        val n = input.read(copyBuf)
                        if (n == -1) break
                        archiveBytes += n
                        require(archiveBytes <= MAX_TOTAL_BYTES) { "Backup exceeds size limit" }
                        out.write(copyBuf, 0, n)
                    }
                }

                var manifestText: String? = null
                val books = mutableListOf<File>()
                val fonts = mutableListOf<File>()
                val seen = mutableSetOf<String>()
                var total = 0L
                var count = 0

                fun resolveTargetFile(name: String): File {
                    return if (name == "manifest.json") {
                        File(stage, "manifest.json")
                    } else {
                        require(name.startsWith("books/") || name.startsWith("fonts/")) { "Unexpected backup entry" }
                        val isFont = name.startsWith("fonts/")
                        val leaf = if (isFont) name.removePrefix("fonts/") else name.removePrefix("books/")
                        require(leaf.isNotBlank() && leaf != "." && leaf != ".." &&
                            leaf.none { it == '/' || it == '\\' || it == ':' || it == '\u0000' } &&
                            !leaf.endsWith('.') && !leaf.endsWith(' ')) { "Invalid book filename" }
                        if (isFont) {
                            File(File(stage, "fonts").apply { mkdirs() }, leaf)
                        } else {
                            File(File(stage, "books").apply { mkdirs() }, leaf)
                        }
                    }
                }

                fun registerExtractedFile(name: String, file: File, written: Long) {
                    if (name == "manifest.json") {
                        manifestText = file.readText(Charsets.UTF_8)
                    } else {
                        require(written > 0) { "Empty book in backup" }
                        if (name.startsWith("fonts/")) fonts.add(file) else books.add(file)
                    }
                }

                // 1. Prefer ZipFile (reads Central Directory reliably on Android).
                // If an individual book entry has a corrupted ZLIB stream, skip only that entry
                // so all other intact books in the archive are still restored!
                val openedWithZipFile = try {
                    ZipFile(tempArchive).use { zipFile ->
                        val entries = zipFile.entries()
                        val buffer = ByteArray(8192)
                        while (entries.hasMoreElements()) {
                            val entry = entries.nextElement()
                            require(++count <= MAX_ENTRIES) { "Too many backup entries" }
                            if (!entry.isDirectory) {
                                val name = entry.name
                                require(seen.add(name.lowercase(java.util.Locale.ROOT))) { "Duplicate backup entry" }
                                val limit = if (name == "manifest.json") MAX_MANIFEST_BYTES else MAX_BOOK_BYTES
                                val bytesLimit = minOf(limit, MAX_TOTAL_BYTES - total)
                                var written = 0L
                                val file = resolveTargetFile(name)
                                val entryOk = try {
                                    zipFile.getInputStream(entry).use { entryIn ->
                                        file.outputStream().use { output ->
                                            while (true) {
                                                val n = entryIn.read(buffer)
                                                if (n == -1) break
                                                written += n
                                                require(written <= bytesLimit) { "Backup exceeds size limit" }
                                                output.write(buffer, 0, n)
                                            }
                                        }
                                    }
                                    true
                                } catch (e: EOFException) {
                                    file.delete()
                                    if (name == "manifest.json") throw e else false
                                } catch (e: ZipException) {
                                    file.delete()
                                    if (name == "manifest.json") throw e else false
                                }
                                if (entryOk) {
                                    total += written
                                    registerExtractedFile(name, file, written)
                                }
                            }
                        }
                    }
                    true
                } catch (e: ZipException) {
                    // Archive may be truncated (missing Central Directory) -> fall back to streaming recovery below.
                    false
                } catch (e: EOFException) {
                    false
                }

                // 2. Resilient streaming fallback: recovers manifest.json + all intact entries
                // even if the tail of the backup file was truncated during cloud upload/download.
                if (!openedWithZipFile) {
                    manifestText = null
                    books.clear()
                    fonts.clear()
                    seen.clear()
                    total = 0L
                    count = 0
                    File(stage, "books").deleteRecursively()
                    File(stage, "fonts").deleteRecursively()
                    File(stage, "manifest.json").delete()

                    ZipInputStream(BufferedInputStream(FileInputStream(tempArchive))).use { zip ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val entry = try {
                                zip.nextEntry
                            } catch (e: EOFException) {
                                if (!manifestText.isNullOrBlank()) break else throw e
                            } catch (e: ZipException) {
                                if (!manifestText.isNullOrBlank()) break else throw e
                            } ?: break

                            require(++count <= MAX_ENTRIES) { "Too many backup entries" }
                            if (!entry.isDirectory) {
                                val name = entry.name
                                require(seen.add(name.lowercase(java.util.Locale.ROOT))) { "Duplicate backup entry" }
                                val limit = if (name == "manifest.json") MAX_MANIFEST_BYTES else MAX_BOOK_BYTES
                                val bytesLimit = minOf(limit, MAX_TOTAL_BYTES - total)
                                var written = 0L
                                val file = resolveTargetFile(name)
                                val entryOk = try {
                                    file.outputStream().use { output ->
                                        while (true) {
                                            val n = zip.read(buffer)
                                            if (n == -1) break
                                            written += n
                                            require(written <= bytesLimit) { "Backup exceeds size limit" }
                                            output.write(buffer, 0, n)
                                        }
                                    }
                                    true
                                } catch (e: EOFException) {
                                    file.delete()
                                    if (!manifestText.isNullOrBlank()) false else throw e
                                } catch (e: ZipException) {
                                    file.delete()
                                    if (!manifestText.isNullOrBlank()) false else throw e
                                }
                                if (!entryOk) break
                                total += written
                                registerExtractedFile(name, file, written)
                            }
                            try {
                                zip.closeEntry()
                            } catch (e: EOFException) {
                                if (!manifestText.isNullOrBlank()) break else throw e
                            } catch (e: ZipException) {
                                if (!manifestText.isNullOrBlank()) break else throw e
                            }
                        }
                    }
                }
                tempArchive.delete()

                require(!manifestText.isNullOrBlank()) { "Backup has no manifest.json" }
                val manifest = JSONObject(manifestText)
                validate(manifest)
                val installedNames = books.associate { book ->
                    val stem = book.name.substringBeforeLast('.', book.name).replace(Regex("\\.aura-[0-9a-f]{32}$"), "").take(180)
                    val extension = book.name.substringAfterLast('.', "").take(20)
                    book.name to (stem + ".aura-" + digest(book).take(32) + if (extension.isBlank()) "" else "." + extension)
                }
                val library = JSONArray(manifest.getString("recentBooksJson"))
                for (i in 0 until library.length()) {
                    val book = library.getJSONObject(i)
                    val id = book.getString("id")
                    val matches = books.filter { it.name.startsWith(id + "_") }
                    val originalName = try { File(java.net.URI(book.getString("uriString")).path).name } catch (_: Exception) { "" }
                    val match = matches.firstOrNull { it.name == originalName } ?: matches.singleOrNull()
                    if (match != null) {
                        book.put("uriString", File(savedBooksDir, installedNames.getValue(match.name)).toURI().toString())
                    }
                }
                manifest.put("recentBooksJson", library.toString())
                return BackupArchive(manifest, stage, books, installedNames, fonts)
            } catch (error: Exception) {
                stage.deleteRecursively()
                throw error
            }
        }

        private fun digest(file: File): String {
            val hash = java.security.MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val n = input.read(buffer)
                    if (n == -1) break
                    hash.update(buffer, 0, n)
                }
            }
            return hash.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
        }

        private fun validate(manifest: JSONObject) {
            require(manifest.getInt("version") in 1..2) { "Unsupported backup version" }
            val library = JSONArray(manifest.getString("recentBooksJson"))
            val ids = mutableSetOf<String>()
            for (i in 0 until library.length()) {
                val book = library.getJSONObject(i)
                val id = book.getString("id")
                require(id.isNotBlank() && ids.add(id)) { "Invalid or duplicate book ID" }
                book.getString("title")
                book.getString("uriString")
                BookFormat.valueOf(book.getString("format"))
                for (key in listOf("currentChapterIndex", "currentScrollOffset")) {
                    if (book.has(key)) require(book.getInt(key) >= 0) { "Invalid reading position" }
                }
                if (book.has("collections")) strings(book.getJSONArray("collections"))
            }
            if (manifest.has("userCollections")) strings(manifest.getJSONArray("userCollections"))
            for (key in listOf("bookmarks", "quotes")) {
                val items = manifest.optJSONArray(key) ?: if (manifest.has(key)) error("Invalid " + key) else JSONArray()
                val itemIds = mutableSetOf<String>()
                for (i in 0 until items.length()) {
                    val item = items.getJSONObject(i)
                    require(item.getString("id").isNotBlank() && itemIds.add(item.getString("id")))
                    item.getString("bookId")
                    require(item.getInt("chapterIndex") >= 0)
                    if (key == "bookmarks") {
                        require(item.getInt("scrollOffset") >= 0)
                        item.getString("chapterTitle")
                        item.getString("previewText")
                    } else {
                        item.getString("bookTitle")
                        item.getString("text")
                    }
                }
            }
            if (manifest.has("savedWords")) {
                val words = manifest.optJSONArray("savedWords") ?: JSONArray()
                val wordIds = mutableSetOf<String>()
                for (i in 0 until words.length()) {
                    val item = words.getJSONObject(i)
                    require(item.getString("id").isNotBlank() && wordIds.add(item.getString("id")))
                    item.getString("word")
                    item.getString("definition")
                }
            }
            if (manifest.has("settings")) {
                val settings = manifest.getJSONObject("settings")
                for ((key, range) in listOf("fontSize" to 8.0..96.0, "lineHeight" to 0.5..4.0)) {
                    if (settings.has(key)) require(settings.getDouble(key) in range) { "Invalid " + key }
                }
                if (settings.has("themeMode")) ReaderThemeMode.valueOf(settings.getString("themeMode"))
                if (settings.has("fontFamily")) ReaderFontFamily.valueOf(settings.getString("fontFamily"))
                for (key in listOf("keepScreenOn", "pagingMode", "statsEnabled", "materialYou", "updateNotifications")) {
                    if (settings.has(key)) settings.getBoolean(key)
                }
                for (key in listOf("appLanguage", "catalogUrl")) if (settings.has(key)) settings.getString(key)
            }
        }

        private fun strings(array: JSONArray) {
            for (i in 0 until array.length()) array.getString(i)
        }
    }
}
