package com.aura.reader.data.parser

import com.aura.reader.data.model.BookFormat
import java.io.BufferedOutputStream
import java.io.File
import java.nio.charset.Charset
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Safely writes updated book metadata (title, author, series, description)
 * directly back into local EPUB and FB2 / FB2.ZIP files using atomic temp-file replacement.
 */
object BookFileMetadataWriter {

    fun writeMetadata(
        file: File,
        format: BookFormat,
        title: String,
        author: String,
        series: String?,
        seriesNumber: Int?,
        description: String?
    ): Result<Unit> = runCatching {
        require(file.exists() && file.canWrite()) { "Файл книги недоступен для записи" }
        when (format) {
            BookFormat.EPUB -> updateEpub(file, title, author, series, seriesNumber, description)
            BookFormat.FB2 -> updateFb2(file, title, author, series, seriesNumber, description)
            else -> error("Запись метаданных в файл поддерживается только для EPUB и FB2")
        }
    }

    private fun updateEpub(
        epubFile: File,
        title: String,
        author: String,
        series: String?,
        seriesNumber: Int?,
        description: String?
    ) {
        val tempFile = File(epubFile.parentFile, "${epubFile.name}.meta.tmp")
        try {
            ZipFile(epubFile).use { zip ->
                val containerEntry = zip.getEntry("META-INF/container.xml")
                    ?: error("В EPUB отсутствует META-INF/container.xml")
                val containerXml = zip.getInputStream(containerEntry).use { it.readBytes().toString(Charsets.UTF_8) }
                val opfPath = Regex("""full-path\s*=\s*["']([^"']+)["']""")
                    .find(containerXml)?.groupValues?.getOrNull(1)
                    ?: error("Не найден путь к OPF в container.xml")

                val opfEntry = zip.getEntry(opfPath)
                    ?: error("Не найден OPF-файл: $opfPath")
                val origOpf = zip.getInputStream(opfEntry).use { it.readBytes().toString(Charsets.UTF_8) }
                val updatedOpf = patchOpfXml(origOpf, title, author, series, seriesNumber, description)

                ZipOutputStream(BufferedOutputStream(tempFile.outputStream())).use { zos ->
                    val entries = zip.entries()
                    val allEntries = mutableListOf<ZipEntry>()
                    while (entries.hasMoreElements()) {
                        allEntries.add(entries.nextElement())
                    }
                    // EPUB spec requires `mimetype` first and uncompressed (STORED)
                    val sorted = allEntries.sortedBy { if (it.name == "mimetype") 0 else 1 }
                    for (entry in sorted) {
                        val data = if (entry.name == opfPath) {
                            updatedOpf.toByteArray(Charsets.UTF_8)
                        } else if (entry.isDirectory) {
                            ByteArray(0)
                        } else {
                            zip.getInputStream(entry).use { it.readBytes() }
                        }

                        if (entry.name == "mimetype") {
                            val stored = ZipEntry("mimetype").apply {
                                method = ZipEntry.STORED
                                size = data.size.toLong()
                                compressedSize = data.size.toLong()
                                crc = CRC32().apply { update(data) }.value
                            }
                            zos.putNextEntry(stored)
                            zos.write(data)
                            zos.closeEntry()
                        } else {
                            val newEntry = ZipEntry(entry.name)
                            zos.putNextEntry(newEntry)
                            if (!entry.isDirectory && data.isNotEmpty()) {
                                zos.write(data)
                            }
                            zos.closeEntry()
                        }
                    }
                }
            }
            atomicReplace(tempFile, epubFile)
        } catch (e: Exception) {
            tempFile.delete()
            throw e
        }
    }

    internal fun patchOpfXml(
        xml: String,
        title: String,
        author: String,
        series: String?,
        seriesNumber: Int?,
        description: String?
    ): String {
        var result = xml
        val escapedTitle = escapeXml(title.trim())
        val escapedAuthor = escapeXml(author.trim())

        // Replace or insert <dc:title>
        val titleRegex = Regex("""<dc:title\b[^>]*>[\s\S]*?</dc:title>""", RegexOption.IGNORE_CASE)
        result = if (titleRegex.containsMatchIn(result)) {
            titleRegex.replaceFirst(result, Regex.escapeReplacement("<dc:title>$escapedTitle</dc:title>"))
        } else {
            insertBeforeMetadataEnd(result, "  <dc:title>$escapedTitle</dc:title>\n")
        }

        // Replace or insert <dc:creator>
        if (escapedAuthor.isNotEmpty()) {
            val creatorRegex = Regex("""<dc:creator\b[^>]*>[\s\S]*?</dc:creator>""", RegexOption.IGNORE_CASE)
            result = if (creatorRegex.containsMatchIn(result)) {
                creatorRegex.replaceFirst(result, Regex.escapeReplacement("<dc:creator>$escapedAuthor</dc:creator>"))
            } else {
                insertBeforeMetadataEnd(result, "  <dc:creator>$escapedAuthor</dc:creator>\n")
            }
        }

        // Replace or insert <dc:description>
        if (!description.isNullOrBlank()) {
            val escapedDesc = escapeXml(description.trim())
            val descRegex = Regex("""<dc:description\b[^>]*>[\s\S]*?</dc:description>""", RegexOption.IGNORE_CASE)
            result = if (descRegex.containsMatchIn(result)) {
                descRegex.replaceFirst(result, Regex.escapeReplacement("<dc:description>$escapedDesc</dc:description>"))
            } else {
                insertBeforeMetadataEnd(result, "  <dc:description>$escapedDesc</dc:description>\n")
            }
        }

        // Update Calibre series meta tags if series is provided
        val cleanSeries = series?.trim()?.ifBlank { null }
        val seriesMetaRegex = Regex("""<meta\s+name\s*=\s*["']calibre:series["'][^>]*/>""", RegexOption.IGNORE_CASE)
        val seriesIdxRegex = Regex("""<meta\s+name\s*=\s*["']calibre:series_index["'][^>]*/>""", RegexOption.IGNORE_CASE)
        result = seriesMetaRegex.replace(result, "")
        result = seriesIdxRegex.replace(result, "")
        if (cleanSeries != null) {
            val sb = StringBuilder()
            sb.append("  <meta name=\"calibre:series\" content=\"${escapeXml(cleanSeries)}\"/>\n")
            if (seriesNumber != null) {
                sb.append("  <meta name=\"calibre:series_index\" content=\"$seriesNumber\"/>\n")
            }
            result = insertBeforeMetadataEnd(result, sb.toString())
        }

        return result
    }

    private fun insertBeforeMetadataEnd(xml: String, snippet: String): String {
        val idx = xml.indexOf("</metadata>", ignoreCase = true)
        return if (idx >= 0) {
            xml.substring(0, idx) + snippet + xml.substring(idx)
        } else {
            xml
        }
    }

    private fun updateFb2(
        fb2File: File,
        title: String,
        author: String,
        series: String?,
        seriesNumber: Int?,
        description: String?
    ) {
        val header = ByteArray(4)
        val isZip = fb2File.length() >= 4 && fb2File.inputStream().use { it.read(header) } == 4 &&
            header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() &&
            header[2] == 0x03.toByte() && header[3] == 0x04.toByte()

        val tempFile = File(fb2File.parentFile, "${fb2File.name}.meta.tmp")
        try {
            if (isZip) {
                ZipFile(fb2File).use { zip ->
                    ZipOutputStream(BufferedOutputStream(tempFile.outputStream())).use { zos ->
                        val entries = zip.entries()
                        while (entries.hasMoreElements()) {
                            val entry = entries.nextElement()
                            val bytes = if (entry.isDirectory) ByteArray(0) else zip.getInputStream(entry).use { it.readBytes() }
                            val outBytes = if (!entry.isDirectory && entry.name.endsWith(".fb2", ignoreCase = true)) {
                                patchFb2Bytes(bytes, title, author, series, seriesNumber, description)
                            } else {
                                bytes
                            }
                            zos.putNextEntry(ZipEntry(entry.name))
                            if (!entry.isDirectory && outBytes.isNotEmpty()) {
                                zos.write(outBytes)
                            }
                            zos.closeEntry()
                        }
                    }
                }
            } else {
                val origBytes = fb2File.readBytes()
                val patched = patchFb2Bytes(origBytes, title, author, series, seriesNumber, description)
                tempFile.writeBytes(patched)
            }
            atomicReplace(tempFile, fb2File)
        } catch (e: Exception) {
            tempFile.delete()
            throw e
        }
    }

    internal fun patchFb2Bytes(
        bytes: ByteArray,
        title: String,
        author: String,
        series: String?,
        seriesNumber: Int?,
        description: String?
    ): ByteArray {
        val headAscii = String(bytes, 0, minOf(bytes.size, 256), Charsets.ISO_8859_1)
        val encName = Regex("""encoding\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(headAscii)?.groupValues?.getOrNull(1)
        val charset = runCatching {
            if (!encName.isNullOrBlank()) Charset.forName(encName) else Charsets.UTF_8
        }.getOrDefault(Charsets.UTF_8)

        val xml = String(bytes, charset)
        val titleInfoRegex = Regex("""(<title-info\b[^>]*>)([\s\S]*?)(</title-info>)""", RegexOption.IGNORE_CASE)
        val match = titleInfoRegex.find(xml) ?: return bytes

        var inner = match.groupValues[2]
        val escapedTitle = escapeXml(title.trim())

        // Update <book-title>
        val bookTitleRegex = Regex("""<book-title\b[^>]*>[\s\S]*?</book-title>""", RegexOption.IGNORE_CASE)
        inner = if (bookTitleRegex.containsMatchIn(inner)) {
            bookTitleRegex.replaceFirst(inner, Regex.escapeReplacement("<book-title>$escapedTitle</book-title>"))
        } else {
            "\n  <book-title>$escapedTitle</book-title>$inner"
        }

        // Update <author>
        val trimmedAuthor = author.trim()
        if (trimmedAuthor.isNotEmpty()) {
            val parts = trimmedAuthor.split(Regex("\\s+"))
            val firstName = escapeXml(parts.firstOrNull().orEmpty())
            val lastName = escapeXml(if (parts.size > 1) parts.drop(1).joinToString(" ") else "")
            val authorBlock = buildString {
                append("<author>")
                if (firstName.isNotEmpty()) append("<first-name>$firstName</first-name>")
                if (lastName.isNotEmpty()) append("<last-name>$lastName</last-name>")
                append("</author>")
            }
            val authorRegex = Regex("""<author\b[^>]*>[\s\S]*?</author>""", RegexOption.IGNORE_CASE)
            inner = if (authorRegex.containsMatchIn(inner)) {
                authorRegex.replaceFirst(inner, Regex.escapeReplacement(authorBlock))
            } else {
                "\n  $authorBlock$inner"
            }
        }

        // Update <sequence .../>
        val seqRegex = Regex("""<sequence\b[^>]*/?>""", RegexOption.IGNORE_CASE)
        inner = seqRegex.replace(inner, "")
        val cleanSeries = series?.trim()?.ifBlank { null }
        if (cleanSeries != null) {
            val numAttr = if (seriesNumber != null) """ number="$seriesNumber"""" else ""
            inner = "$inner\n  <sequence name=\"${escapeXml(cleanSeries)}\"$numAttr/>"
        }

        // Update <annotation> if description provided
        if (!description.isNullOrBlank()) {
            val paragraphs = description.trim().split(Regex("\r?\n+"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n    ") { "<p>${escapeXml(it)}</p>" }
            val annBlock = "<annotation>\n    $paragraphs\n  </annotation>"
            val annRegex = Regex("""<annotation\b[^>]*>[\s\S]*?</annotation>""", RegexOption.IGNORE_CASE)
            inner = if (annRegex.containsMatchIn(inner)) {
                annRegex.replaceFirst(inner, Regex.escapeReplacement(annBlock))
            } else {
                "$inner\n  $annBlock"
            }
        }

        val patched = xml.substring(0, match.range.first) +
            match.groupValues[1] + inner + match.groupValues[3] +
            xml.substring(match.range.last + 1)
        return patched.toByteArray(charset)
    }

    private fun atomicReplace(tempFile: File, targetFile: File) {
        try {
            Files.move(
                tempFile.toPath(),
                targetFile.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        } catch (_: Exception) {
            Files.move(
                tempFile.toPath(),
                targetFile.toPath(),
                StandardCopyOption.REPLACE_EXISTING
            )
        }
    }

    private fun escapeXml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
