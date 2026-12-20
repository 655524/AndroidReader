package com.sakana.reader.engine

import android.util.Base64
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

data class ConvertedEbookResult(
    val title: String,
    val author: String,
    val description: String,
    val coverBytes: ByteArray?,
    val chapters: List<EpubChapterPayload>,
)

/**
 * Pure-Kotlin offline converter for TXT, FB2, MOBI, and AZW3 (KF8/PalmDB).
 * Parses metadata, embedded covers, and chapters into [EpubChapterPayload] lists
 * so they can be packaged as native EPUB3 and inherit 100% of the refined reader engine.
 */
object EbookFormatConverter {
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val MBP_PAGEBREAK_REGEX = Regex("<mbp:pagebreak\\s*/?>", RegexOption.IGNORE_CASE)

    private val CHAPTER_HEADING_REGEX = Regex(
        """^([【\[]?第[零一二三四五六七八九十百千万两0-9]+[章回节卷部篇集][】\]]?[\s:：、.\-—]*.*|卷[零一二三四五六七八九十百0-9]+[\s:：、.\-—]*.*|Chapter\s+\d+.*|CHAPTER\s+\d+.*|Prologue.*|Epilogue.*|楔子.*|序章.*|序言.*|前言.*|引子.*|尾声.*|后记.*|番外.*)$"""
    )

    private val SUPPORTED_CONVERT_EXTS = setOf("txt", "fb2", "mobi", "azw3", "azw", "prc")

    fun isConvertibleExtension(ext: String): Boolean = ext.lowercase() in SUPPORTED_CONVERT_EXTS

    fun detectFormatExtension(displayName: String, mimeType: String): String? {
        val lowerName = displayName.lowercase()
        val byName = when {
            lowerName.endsWith(".epub") -> "epub"
            lowerName.endsWith(".pdf") -> "pdf"
            lowerName.endsWith(".txt") -> "txt"
            lowerName.endsWith(".fb2") -> "fb2"
            lowerName.endsWith(".mobi") -> "mobi"
            lowerName.endsWith(".azw3") -> "azw3"
            lowerName.endsWith(".azw") -> "azw"
            lowerName.endsWith(".prc") -> "prc"
            else -> null
        }
        if (byName != null) return byName

        return when {
            mimeType.equals("application/pdf", ignoreCase = true) -> "pdf"
            mimeType.contains("epub", ignoreCase = true) -> "epub"
            mimeType.equals("text/plain", ignoreCase = true) -> "txt"
            mimeType.contains("fictionbook", ignoreCase = true) -> "fb2"
            mimeType.contains("mobipocket", ignoreCase = true) -> "mobi"
            mimeType.contains("amazon.ebook", ignoreCase = true) -> "azw3"
            else -> null
        }
    }

    fun convertFileToEpubPayloads(file: File, ext: String, fallbackTitle: String): ConvertedEbookResult {
        return when (ext.lowercase()) {
            "txt" -> parseTxt(file, fallbackTitle)
            "fb2" -> parseFb2(file, fallbackTitle)
            "mobi", "azw3", "azw", "prc" -> parseMobiOrAzw3(file, fallbackTitle)
            else -> throw IllegalArgumentException("暂不支持该格式：.$ext")
        }
    }

    // =========================================================================
    // TXT Parser (UTF-8 / UTF-16 / GB18030 auto-detection + smart chapter split)
    // =========================================================================

    private fun parseTxt(file: File, fallbackTitle: String): ConvertedEbookResult {
        val bytes = file.readBytes()
        val text = decodeTextSmart(bytes)
        val lines = text.replace("\r\n", "\n").replace("\r", "\n").split("\n")

        val chapters = mutableListOf<EpubChapterPayload>()
        var currentTitle = "正文"
        val currentParagraphs = mutableListOf<String>()

        fun flushChapter() {
            val cleaned = currentParagraphs.filter { it.isNotBlank() }
            if (cleaned.isNotEmpty()) {
                chapters.add(EpubChapterPayload(currentTitle, cleaned))
            }
            currentParagraphs.clear()
        }

        for (rawLine in lines) {
            val line = rawLine.trim().replace("\u3000", " ").trim()
            if (line.isEmpty()) continue
            val isHeading = line.length in 1..48 && CHAPTER_HEADING_REGEX.matches(line)
            if (isHeading) {
                if (currentParagraphs.isNotEmpty()) {
                    flushChapter()
                }
                currentTitle = line
            } else {
                currentParagraphs.add(line)
            }
        }
        flushChapter()

        // If no chapter headings were detected and file is long, split into clean ~80-paragraph sections
        val finalChapters = if (chapters.size == 1 && chapters[0].paragraphs.size > 120) {
            val allParas = chapters[0].paragraphs
            allParas.chunked(80).mapIndexed { idx, chunk ->
                EpubChapterPayload("第 ${idx + 1} 节", chunk)
            }
        } else if (chapters.isEmpty()) {
            listOf(EpubChapterPayload("正文", listOf("（文件内容为空）")))
        } else {
            chapters
        }

        return ConvertedEbookResult(
            title = fallbackTitle.ifBlank { "TXT 电子书" },
            author = "TXT 文档",
            description = "由本地 TXT 文本自动识别编码并精排导入",
            coverBytes = null,
            chapters = finalChapters,
        )
    }

    // =========================================================================
    // FB2 (FictionBook 2.0 XML) Parser
    // =========================================================================

    private fun parseFb2(file: File, fallbackTitle: String): ConvertedEbookResult {
        val bytes = file.readBytes()
        val xml = decodeTextSmart(bytes)
        val doc = Jsoup.parse(xml, "", Parser.xmlParser())

        val titleInfo = doc.selectFirst("description title-info")
        val title = titleInfo?.selectFirst("book-title")?.text()?.trim()?.ifBlank { null }
            ?: fallbackTitle.ifBlank { "FB2 电子书" }

        val author = titleInfo?.select("author")?.joinToString(" / ") { a ->
            listOfNotNull(
                a.selectFirst("first-name")?.text()?.trim()?.takeIf { it.isNotEmpty() },
                a.selectFirst("middle-name")?.text()?.trim()?.takeIf { it.isNotEmpty() },
                a.selectFirst("last-name")?.text()?.trim()?.takeIf { it.isNotEmpty() },
                a.selectFirst("nickname")?.text()?.trim()?.takeIf { it.isNotEmpty() },
            ).joinToString(" ").trim()
        }?.ifBlank { null } ?: "未知作者"

        val description = titleInfo?.selectFirst("annotation")?.text()?.trim().orEmpty()

        // Extract cover image from <coverpage><image l:href="#cover.jpg"/></coverpage> -> <binary id="cover.jpg">
        val coverRef = titleInfo?.selectFirst("coverpage image")
            ?.let { img -> img.attr("l:href").ifBlank { img.attr("xlink:href") }.ifBlank { img.attr("href") } }
            ?.removePrefix("#")
        val coverBytes = if (!coverRef.isNullOrBlank()) {
            doc.select("binary").firstOrNull { it.attr("id") == coverRef }?.text()?.let { b64 ->
                runCatching { Base64.decode(b64.replace(WHITESPACE_REGEX, ""), Base64.DEFAULT) }.getOrNull()
            }
        } else null

        val chapters = mutableListOf<EpubChapterPayload>()
        val mainBody = doc.selectFirst("body")
        if (mainBody != null) {
            fun collectSection(section: Element, fallbackIdx: Int) {
                val childSections = section.children().filter { it.tagName().equals("section", ignoreCase = true) }
                if (childSections.isNotEmpty()) {
                    // Check for intro paragraphs directly under this container section
                    val introParas = section.children()
                        .filter { it.tagName() in setOf("p", "subtitle", "cite", "poem") }
                        .map { it.text().trim() }
                        .filter { it.isNotEmpty() }
                    val secTitle = section.children().firstOrNull { it.tagName().equals("title", ignoreCase = true) }
                        ?.text()?.trim()
                    if (introParas.isNotEmpty()) {
                        chapters.add(EpubChapterPayload(secTitle ?: "章节 $fallbackIdx", introParas))
                    }
                    childSections.forEachIndexed { idx, child -> collectSection(child, idx + 1) }
                } else {
                    val secTitle = section.children().firstOrNull { it.tagName().equals("title", ignoreCase = true) }
                        ?.text()?.trim()?.ifBlank { null } ?: "第 ${chapters.size + 1} 章"
                    val paras = section.select("p, subtitle, v")
                        .filter { el -> el.parents().none { it.tagName().equals("title", ignoreCase = true) } }
                        .map { it.text().trim() }
                        .filter { it.isNotEmpty() }
                    if (paras.isNotEmpty()) {
                        chapters.add(EpubChapterPayload(secTitle, paras))
                    }
                }
            }

            val topSections = mainBody.children().filter { it.tagName().equals("section", ignoreCase = true) }
            if (topSections.isNotEmpty()) {
                topSections.forEachIndexed { idx, sec -> collectSection(sec, idx + 1) }
            } else {
                val paras = mainBody.select("p, subtitle, v").map { it.text().trim() }.filter { it.isNotEmpty() }
                if (paras.isNotEmpty()) {
                    chapters.add(EpubChapterPayload("正文", paras))
                }
            }
        }

        val finalChapters = chapters.ifEmpty { listOf(EpubChapterPayload("正文", listOf("（未解析到正文内容）"))) }
        return ConvertedEbookResult(
            title = title,
            author = author,
            description = description,
            coverBytes = coverBytes,
            chapters = finalChapters,
        )
    }

    // =========================================================================
    // MOBI / AZW3 (PalmDB + PalmDOC LZ77 + EXTH) Parser
    // =========================================================================

    private fun parseMobiOrAzw3(file: File, fallbackTitle: String): ConvertedEbookResult {
        val data = file.readBytes()
        require(data.size >= 86) { "文件过小，不是有效的 MOBI / AZW3 电子书" }

        val bb = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN)
        // PalmDB Header
        val dbName = String(data, 0, 32, Charsets.ISO_8859_1).trimEnd('\u0000').trim()
        val numRecords = bb.getShort(76).toInt() and 0xFFFF
        require(numRecords >= 2 && 78 + numRecords * 8 <= data.size) { "MOBI / AZW3 记录表损坏" }

        val recordOffsets = IntArray(numRecords)
        for (i in 0 until numRecords) {
            recordOffsets[i] = bb.getInt(78 + i * 8)
        }

        fun getRecord(index: Int): ByteArray {
            if (index !in 0 until numRecords) return ByteArray(0)
            val start = recordOffsets[index]
            val end = if (index + 1 < numRecords) recordOffsets[index + 1] else data.size
            if (start < 0 || end <= start || end > data.size) return ByteArray(0)
            return data.copyOfRange(start, end)
        }

        val rec0 = getRecord(0)
        require(rec0.size >= 16) { "MOBI / AZW3 文件头无效" }
        val r0 = ByteBuffer.wrap(rec0).order(ByteOrder.BIG_ENDIAN)

        val compression = r0.getShort(0).toInt() and 0xFFFF
        val textLength = r0.getInt(4).toLong() and 0xFFFFFFFFL
        val textRecordCount = r0.getShort(8).toInt() and 0xFFFF
        val encryptionType = r0.getShort(12).toInt() and 0xFFFF

        if (encryptionType != 0) {
            throw IllegalStateException("该 MOBI / AZW3 文件受 DRM 加密保护，暂不支持打开")
        }
        if (compression == 17480) {
            throw IllegalStateException("该旧版 MOBI 使用 HUFF/CDIC 压缩，暂不支持直接解包")
        }

        var encodingCode = 65001
        var firstImageIndex = -1
        var title = dbName.ifBlank { fallbackTitle }
        var author = "MOBI / AZW3 文档"
        var description = ""
        var coverOffset = -1
        var extraDataFlags = 0

        if (rec0.size >= 132 && String(rec0, 16, 4, Charsets.ISO_8859_1) == "MOBI") {
            val mobiHeaderLen = r0.getInt(20)
            encodingCode = r0.getInt(28)
            val fullNameOffset = r0.getInt(84)
            val fullNameLen = r0.getInt(88)
            if (fullNameOffset in 0 until rec0.size && fullNameLen > 0 && fullNameOffset + fullNameLen <= rec0.size) {
                val charset = resolveMobiCharset(encodingCode)
                val fullName = String(rec0, fullNameOffset, fullNameLen, charset).trim('\u0000', ' ')
                if (fullName.isNotBlank()) title = fullName
            }
            if (rec0.size >= 112) {
                firstImageIndex = r0.getInt(108)
            }
            if (mobiHeaderLen >= 228 && rec0.size >= 244) {
                extraDataFlags = r0.getShort(242).toInt() and 0xFFFF
            }

            // Parse EXTH metadata block if present (flag bit 0x40 at offset 128)
            val exthFlag = if (rec0.size >= 132) r0.getInt(128) else 0
            val exthStart = 16 + mobiHeaderLen
            if ((exthFlag and 0x40) != 0 && exthStart + 12 <= rec0.size &&
                String(rec0, exthStart, 4, Charsets.ISO_8859_1) == "EXTH"
            ) {
                val exthCount = r0.getInt(exthStart + 8)
                var pos = exthStart + 12
                val metaCharset = resolveMobiCharset(encodingCode)
                val authors = mutableListOf<String>()
                for (i in 0 until exthCount) {
                    if (pos + 8 > rec0.size) break
                    val recType = r0.getInt(pos)
                    val recLen = r0.getInt(pos + 4)
                    if (recLen < 8 || pos + recLen > rec0.size) break
                    val valBytes = rec0.copyOfRange(pos + 8, pos + recLen)
                    when (recType) {
                        100 -> authors.add(String(valBytes, metaCharset).trim())
                        103 -> description = String(valBytes, metaCharset).trim()
                        503 -> {
                            val updatedTitle = String(valBytes, metaCharset).trim()
                            if (updatedTitle.isNotBlank()) title = updatedTitle
                        }
                        201 -> if (valBytes.size >= 4) {
                            coverOffset = ByteBuffer.wrap(valBytes).order(ByteOrder.BIG_ENDIAN).int
                        }
                    }
                    pos += recLen
                }
                if (authors.isNotEmpty()) {
                    author = authors.filter { it.isNotBlank() }.distinct().joinToString(" / ")
                }
            }
        }

        // Extract cover image if valid
        val coverBytes: ByteArray? = if (firstImageIndex > 0 && coverOffset >= 0) {
            val imgRecord = getRecord(firstImageIndex + coverOffset)
            if (isImageBytes(imgRecord)) imgRecord else null
        } else null

        // Decompress text records
        val safeTextCount = textRecordCount.coerceAtMost(numRecords - 1).coerceAtLeast(1)
        val outStream = ByteArrayOutputStream(minOf(textLength.toInt(), 8 * 1024 * 1024).coerceAtLeast(4096))
        for (i in 1..safeTextCount) {
            var rawRec = getRecord(i)
            if (rawRec.isEmpty()) continue
            if (extraDataFlags != 0) {
                rawRec = trimTrailingEntries(rawRec, extraDataFlags)
            }
            val decoded = when (compression) {
                1 -> rawRec
                2 -> decompressPalmDoc(rawRec)
                else -> rawRec
            }
            outStream.write(decoded)
            if (outStream.size() > 32 * 1024 * 1024) break // safety cap 32 MB text
        }

        val charset = resolveMobiCharset(encodingCode)
        val rawHtml = runCatching { String(outStream.toByteArray(), charset) }
            .getOrElse { decodeTextSmart(outStream.toByteArray()) }

        // Split HTML/markup into chapters cleanly
        val chapters = parseMobiHtmlToChapters(rawHtml)
        return ConvertedEbookResult(
            title = title.ifBlank { fallbackTitle.ifBlank { "电子书" } },
            author = author.ifBlank { "未知作者" },
            description = description,
            coverBytes = coverBytes,
            chapters = chapters,
        )
    }

    private fun resolveMobiCharset(code: Int): Charset {
        return when (code) {
            65001 -> Charsets.UTF_8
            1252 -> runCatching { Charset.forName("windows-1252") }.getOrDefault(Charsets.ISO_8859_1)
            936, 54936 -> runCatching { Charset.forName("GB18030") }.getOrDefault(Charsets.UTF_8)
            else -> Charsets.UTF_8
        }
    }

    private fun isImageBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 8) return false
        val isJpeg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()
        val isPng = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        return isJpeg || isPng
    }

    private fun trimTrailingEntries(data: ByteArray, flags: Int): ByteArray {
        var end = data.size
        var f = flags ushr 1
        while (f != 0 && end > 0) {
            if ((f and 1) != 0) {
                var size = 0
                var shift = 0
                var pos = end - 1
                while (pos >= 0 && shift < 28) {
                    val b = data[pos].toInt() and 0xFF
                    size = size or ((b and 0x7F) shl shift)
                    shift += 7
                    pos--
                    if ((b and 0x80) != 0) break
                }
                end = (end - size).coerceAtLeast(0)
            }
            f = f ushr 1
        }
        if ((flags and 1) != 0 && end > 0) {
            val overlap = (data[end - 1].toInt() and 0x03) + 1
            end = (end - overlap).coerceAtLeast(0)
        }
        return if (end == data.size) data else data.copyOfRange(0, end)
    }

    /**
     * Standard PalmDOC LZ77 decompression algorithm — O(N) direct growable ByteArray buffer.
     */
    private fun decompressPalmDoc(src: ByteArray): ByteArray {
        var buf = ByteArray((src.size * 2).coerceAtLeast(256))
        var outPos = 0

        fun ensureCapacity(extra: Int) {
            val needed = outPos + extra
            if (needed > buf.size) {
                var newCap = buf.size * 2
                while (newCap < needed) newCap *= 2
                buf = buf.copyOf(newCap)
            }
        }

        var i = 0
        while (i < src.size) {
            val b = src[i].toInt() and 0xFF
            i++
            when {
                b == 0 -> {
                    ensureCapacity(1)
                    buf[outPos++] = 0
                }
                b in 1..8 -> {
                    val count = b.coerceAtMost(src.size - i)
                    ensureCapacity(count)
                    System.arraycopy(src, i, buf, outPos, count)
                    outPos += count
                    i += count
                }
                b in 9..0x7F -> {
                    ensureCapacity(1)
                    buf[outPos++] = b.toByte()
                }
                b in 0x80..0xBF -> {
                    if (i >= src.size) break
                    val next = src[i].toInt() and 0xFF
                    i++
                    val combined = (b shl 8) or next
                    val distance = (combined shr 3) and 0x07FF
                    val length = (combined and 0x07) + 3
                    if (distance in 1..outPos) {
                        ensureCapacity(length)
                        repeat(length) {
                            buf[outPos] = buf[outPos - distance]
                            outPos++
                        }
                    }
                }
                else -> {
                    // 0xC0..0xFF -> space followed by ASCII char (b xor 0x80)
                    ensureCapacity(2)
                    buf[outPos++] = ' '.code.toByte()
                    buf[outPos++] = (b xor 0x80).toByte()
                }
            }
        }
        return if (outPos == buf.size) buf else buf.copyOf(outPos)
    }

    private fun parseMobiHtmlToChapters(rawHtml: String): List<EpubChapterPayload> {
        // Normalize mbp:pagebreak into a concrete DOM element so chapter splitting respects page breaks
        val normalized = rawHtml
            .replace(MBP_PAGEBREAK_REGEX, "<hr data-sakana-pb=\"1\"/>")
        val doc = Jsoup.parse(normalized)
        val body = doc.body()

        val chapters = mutableListOf<EpubChapterPayload>()
        var currentTitle = "正文"
        val currentParas = mutableListOf<String>()
        var awaitingTitleAfterBreak = false

        fun flush() {
            val cleaned = currentParas.filter { it.isNotBlank() }
            if (cleaned.isNotEmpty()) {
                chapters.add(EpubChapterPayload(currentTitle, cleaned))
            }
            currentParas.clear()
        }

        val blocks = body.select("hr[data-sakana-pb], h1, h2, h3, p, div, li, blockquote")
        if (blocks.isEmpty()) {
            val lines = body.text().split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isNotEmpty()) chapters.add(EpubChapterPayload("正文", lines))
        } else {
            for (el in blocks) {
                val tag = el.tagName().lowercase()
                if (tag == "hr" && el.hasAttr("data-sakana-pb")) {
                    if (currentParas.isNotEmpty()) {
                        flush()
                        currentTitle = "第 ${chapters.size + 1} 章"
                        awaitingTitleAfterBreak = true
                    }
                    continue
                }
                // Avoid duplicating outer <div> text that wraps <p> or pagebreak
                if (tag == "div" && el.selectFirst("p, h1, h2, h3, div, blockquote, hr[data-sakana-pb]") != null) continue
                val txt = el.text().trim()
                if (txt.isEmpty()) continue
                val isShortHeadingAfterBreak = awaitingTitleAfterBreak && txt.length in 1..36 && !txt.endsWith("。")
                if (tag in setOf("h1", "h2", "h3") ||
                    (txt.length in 1..48 && CHAPTER_HEADING_REGEX.matches(txt)) ||
                    isShortHeadingAfterBreak
                ) {
                    if (currentParas.isNotEmpty()) flush()
                    currentTitle = txt
                    awaitingTitleAfterBreak = false
                } else {
                    currentParas.add(txt)
                    awaitingTitleAfterBreak = false
                }
            }
            flush()
        }

        val finalChapters = if (chapters.size == 1 && chapters[0].paragraphs.size > 140) {
            chapters[0].paragraphs.chunked(90).mapIndexed { idx, chunk ->
                EpubChapterPayload("第 ${idx + 1} 节", chunk)
            }
        } else if (chapters.isEmpty()) {
            listOf(EpubChapterPayload("正文", listOf("（未解析到可读正文，可能为纯图片或特殊排版 MOBI/AZW3）")))
        } else {
            chapters
        }
        return finalChapters
    }

    private fun decodeTextSmart(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        return when {
            bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
                String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            else -> {
                val utf8Decoder = Charsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                runCatching { utf8Decoder.decode(ByteBuffer.wrap(bytes)).toString() }
                    .getOrElse {
                        runCatching { String(bytes, Charset.forName("GB18030")) }
                            .getOrElse { String(bytes, Charsets.UTF_8) }
                    }
            }
        }
    }
}
