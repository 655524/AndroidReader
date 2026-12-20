package com.sakana.reader.engine

import com.sakana.reader.data.local.BookSourceEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.Charset
import java.util.zip.GZIPInputStream
import java.util.zip.InflaterInputStream

data class SourceImportSummary(
    val totalParsed: Int,
    val savedCount: Int,
    val nativeReadyCount: Int,
    val jsTaggedCount: Int,
    val nonTextCount: Int,
)

data class OnlineBookSearchResult(
    val sourceUrl: String,
    val sourceName: String,
    val bookUrl: String,
    val name: String,
    val author: String,
    val coverUrl: String?,
    val intro: String,
    val latestChapter: String,
    val kind: String,
)

data class OnlineChapter(
    val index: Int,
    val title: String,
    val url: String,
)

data class OnlineBookDetail(
    val sourceUrl: String,
    val sourceName: String,
    val bookUrl: String,
    val name: String,
    val author: String,
    val coverUrl: String?,
    val intro: String,
    val tocUrl: String,
    val chapters: List<OnlineChapter>,
)

data class EpubChapterPayload(
    val title: String,
    val paragraphs: List<String>,
)

/**
 * Lightweight native Legado (开源阅读 3.0 / 2.0) compatible book-source engine:
 * - Zero extra Gradle dependencies (pure HttpURLConnection + Jsoup + org.json).
 * - Network/Local/Clipboard JSON import -> Room DB persistence.
 * - Declarative rule evaluation: CSS/Jsoup, Legado shorthand (class./tag./id./children + index/exclude slices),
 *   basic XPath, JSONPath ($.data.list[*]), regex replacements (##pattern##rep), || / && combinators,
 *   GET/POST searchUrl with UTF-8/GBK encoding, redirect-aware relative URL resolution, and multi-page TOC/content.
 */
private val BS_TEMPLATE_EXPR_REGEX = Regex("""\{\{(.+?)\}\}""")
private val BS_TAG_TOKEN_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_-]{0,24}$")
private val BS_EXCL_INDEX_REGEX = Regex("^[0-9,:\\-]+$")
private val BS_DOT_INDEX_REGEX = Regex("^-?[0-9]+(:-?[0-9]+)?(,-?[0-9]+)*$")
private val BS_BRACKET_INDEX_REGEX = Regex("""^(.+?)\[([!0-9,:\-]+)\]$""")
private val BS_WHITESPACE_REGEX = Regex("\\s+")
private val BS_XPATH_CLASS_REGEX = Regex("""\[@class=['"]([^'"]+)['"]\]""")
private val BS_XPATH_ID_REGEX = Regex("""\[@id=['"]([^'"]+)['"]\]""")
private val BS_XPATH_ATTR_REGEX = Regex("""\[@([a-zA-Z0-9_-]+)=['"]([^'"]+)['"]\]""")
private val BS_XPATH_INDEX_REGEX = Regex("""\[(\d+)\]""")
private val BS_CHARSET_REGEX = Regex("""charset\s*=\s*['"]?([a-zA-Z0-9._-]+)""", RegexOption.IGNORE_CASE)
private val BS_JS_BLOCK_REGEX = Regex("<js>[\\s\\S]*?</js>", RegexOption.IGNORE_CASE)
private val BS_AUTHOR_PREFIX_REGEX = Regex("^(作者|著|文|Author)[：:\\s]+", RegexOption.IGNORE_CASE)

object BookSourceEngine {

    private const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private data class HttpResponse(
        val finalUrl: String,
        val statusCode: Int,
        val body: String,
    )

    private data class RequestSpec(
        val url: String,
        val method: String = "GET",
        val body: String? = null,
        val charset: String = "UTF-8",
        val headers: Map<String, String> = emptyMap(),
    )

    private sealed class RuleContext {
        abstract val baseUrl: String
        data class HtmlDoc(val doc: Document, override val baseUrl: String) : RuleContext()
        data class HtmlEl(val el: Element, override val baseUrl: String) : RuleContext()
        data class JsonVal(val value: Any?, override val baseUrl: String) : RuleContext()
        data class PlainText(val text: String, override val baseUrl: String) : RuleContext()
    }

    // =========================================================================
    // 1. Network / Raw JSON Book Source Import
    // =========================================================================

    suspend fun fetchSourcesFromUrl(rawUrl: String): Pair<List<BookSourceEntity>, SourceImportSummary> =
        withContext(Dispatchers.IO) {
            val url = rawUrl.trim()
            require(url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
                "请输入以 http:// 或 https:// 开头的有效书源链接"
            }
            val resp = fetchHttp(
                RequestSpec(
                    url = url,
                    headers = mapOf(
                        "Accept" to "application/json, text/plain, */*",
                    )
                ),
                maxBytes = 14 * 1024 * 1024,
                readTimeoutMs = 20_000,
            )
            if (resp.statusCode !in 200..299) {
                error("网络请求失败（HTTP ${resp.statusCode}）")
            }
            parseSourcesJson(resp.body)
        }

    fun parseSourcesJson(rawInput: String): Pair<List<BookSourceEntity>, SourceImportSummary> {
        val cleaned = rawInput.trim().removePrefix("\uFEFF").trim()
        require(cleaned.isNotEmpty()) { "书源内容为空" }

        val tokener = runCatching { JSONTokener(cleaned).nextValue() }
            .getOrElse { throw IllegalArgumentException("无法解析 JSON 格式，请检查链接是否返回有效的书源 JSON") }

        val objects = mutableListOf<JSONObject>()
        when (tokener) {
            is JSONArray -> {
                for (i in 0 until tokener.length()) {
                    tokener.optJSONObject(i)?.let { objects.add(it) }
                }
            }
            is JSONObject -> {
                if (tokener.has("bookSourceUrl") || tokener.has("bookSourceName")) {
                    objects.add(tokener)
                } else {
                    val nestedKeys = listOf("sources", "bookSources", "data", "list", "items")
                    var found = false
                    for (k in nestedKeys) {
                        val arr = tokener.optJSONArray(k)
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                arr.optJSONObject(i)?.let { objects.add(it) }
                            }
                            found = true
                            break
                        }
                    }
                    if (!found) {
                        throw IllegalArgumentException("JSON 中未找到有效的书源字段（bookSourceUrl）")
                    }
                }
            }
            else -> throw IllegalArgumentException("书源内容必须是 JSON 数组或对象")
        }

        val now = System.currentTimeMillis()
        val dedupMap = LinkedHashMap<String, BookSourceEntity>()

        for (obj in objects) {
            val sourceUrl = obj.optString("bookSourceUrl").trim()
            if (sourceUrl.isBlank()) continue
            val sourceName = obj.optString("bookSourceName").trim().ifBlank {
                runCatching { URL(sourceUrl).host }.getOrDefault(sourceUrl)
            }
            val group = obj.optString("bookSourceGroup").trim()
            val comment = obj.optString("bookSourceComment").trim()
            val sourceType = parseIntFlexible(obj, "bookSourceType", 0)
            val weight = parseIntFlexible(obj, "weight", 0)
            val customOrder = parseIntFlexible(obj, "customOrder", 0)
            val searchUrl = obj.optString("searchUrl").ifBlank { obj.optString("ruleSearchUrl") }.trim()
            val headerJson = normalizeHeaderField(obj.opt("header"))

            // Normalize Legado 3.0 object rules OR Legado 2.0 flat fields
            val ruleSearch = extractRuleObject(
                obj,
                "ruleSearch",
                fallbackMap = mapOf(
                    "bookList" to obj.optString("ruleSearchList"),
                    "name" to obj.optString("ruleSearchName"),
                    "author" to obj.optString("ruleSearchAuthor"),
                    "bookUrl" to obj.optString("ruleSearchNoteUrl"),
                    "coverUrl" to obj.optString("ruleSearchCoverUrl"),
                    "intro" to obj.optString("ruleSearchIntroduce"),
                    "lastChapter" to obj.optString("ruleSearchLastChapter"),
                    "kind" to obj.optString("ruleSearchKind"),
                )
            )
            val ruleBookInfo = extractRuleObject(
                obj,
                "ruleBookInfo",
                fallbackMap = mapOf(
                    "name" to obj.optString("ruleBookName"),
                    "author" to obj.optString("ruleBookAuthor"),
                    "coverUrl" to obj.optString("ruleCoverUrl"),
                    "intro" to obj.optString("ruleIntroduce"),
                    "tocUrl" to obj.optString("ruleChapterUrl"),
                    "lastChapter" to obj.optString("ruleBookLastChapter"),
                )
            )
            val ruleToc = extractRuleObject(
                obj,
                "ruleToc",
                fallbackMap = mapOf(
                    "chapterList" to obj.optString("ruleChapterList"),
                    "chapterName" to obj.optString("ruleChapterName"),
                    "chapterUrl" to obj.optString("ruleContentUrl"),
                    "nextTocUrl" to obj.optString("ruleChapterUrlNext"),
                )
            )
            val ruleContent = extractRuleObject(
                obj,
                "ruleContent",
                fallbackMap = mapOf(
                    "content" to obj.optString("ruleBookContent"),
                    "nextContentUrl" to obj.optString("ruleContentUrlNext"),
                    "replaceRegex" to obj.optString("ruleBookContentReplace"),
                )
            )

            val ruleSearchStr = ruleSearch.toString()
            val ruleBookInfoStr = ruleBookInfo.toString()
            val ruleTocStr = ruleToc.toString()
            val ruleContentStr = ruleContent.toString()

            val hasJs = detectJsRules(
                searchUrl,
                headerJson,
                ruleSearchStr,
                ruleBookInfoStr,
                ruleTocStr,
                ruleContentStr,
            )

            val rawEnabled = if (obj.has("enabled")) obj.optBoolean("enabled", true) else true
            val entity = BookSourceEntity(
                bookSourceUrl = sourceUrl,
                bookSourceName = sourceName,
                bookSourceGroup = group,
                bookSourceType = sourceType,
                bookSourceComment = comment,
                enabled = rawEnabled && sourceType == 0,
                weight = weight,
                customOrder = customOrder,
                searchUrl = searchUrl,
                headerJson = headerJson,
                ruleSearchJson = ruleSearchStr,
                ruleBookInfoJson = ruleBookInfoStr,
                ruleTocJson = ruleTocStr,
                ruleContentJson = ruleContentStr,
                rawJson = obj.toString(),
                hasJsRules = hasJs,
                lastUpdateTime = now,
            )
            dedupMap[sourceUrl] = entity
        }

        val list = dedupMap.values.toList()
        require(list.isNotEmpty()) { "未解析到有效的书源条目" }

        val nonText = list.count { it.bookSourceType != 0 }
        val jsTagged = list.count { it.bookSourceType == 0 && it.hasJsRules }
        val nativeReady = list.count { it.bookSourceType == 0 && !it.hasJsRules }

        val summary = SourceImportSummary(
            totalParsed = objects.size,
            savedCount = list.size,
            nativeReadyCount = nativeReady,
            jsTaggedCount = jsTagged,
            nonTextCount = nonText,
        )
        return list to summary
    }

    // =========================================================================
    // 2. Search Books on a Single Book Source
    // =========================================================================

    suspend fun searchSource(
        source: BookSourceEntity,
        keyword: String,
        page: Int = 1,
    ): List<OnlineBookSearchResult> = withContext(Dispatchers.IO) {
        val q = keyword.trim()
        if (q.isEmpty() || source.searchUrl.isBlank()) return@withContext emptyList()

        val spec = buildRequestSpec(
            rawTemplate = source.searchUrl,
            baseUrl = source.bookSourceUrl,
            sourceHeaderJson = source.headerJson,
            keyword = q,
            page = page,
        ) ?: return@withContext emptyList()

        val resp = fetchHttp(spec, maxBytes = 4 * 1024 * 1024, readTimeoutMs = 12_000)
        if (resp.statusCode !in 200..299 || resp.body.isBlank()) return@withContext emptyList()

        val ruleSearch = parseJsonObjectSafe(source.ruleSearchJson)
        val bookListRule = ruleSearch.optString("bookList").trim()
        val rootCtx = createRootContext(resp.body, resp.finalUrl)

        val results = mutableListOf<OnlineBookSearchResult>()
        val seenUrls = HashSet<String>()

        if (bookListRule.isNotEmpty()) {
            val items = evaluateList(rootCtx, bookListRule)
            for (itemCtx in items) {
                val name = cleanInlineText(evaluateString(itemCtx, ruleSearch.optString("name")))
                if (name.isBlank()) continue
                val rawBookUrl = evaluateString(itemCtx, ruleSearch.optString("bookUrl"), isUrl = true)
                    .ifBlank { resp.finalUrl }
                val bookUrl = resolveUrl(itemCtx.baseUrl, rawBookUrl)
                if (bookUrl.isBlank() || !seenUrls.add(bookUrl)) continue

                val author = cleanAuthor(evaluateString(itemCtx, ruleSearch.optString("author")))
                val rawCover = evaluateString(itemCtx, ruleSearch.optString("coverUrl"), isUrl = true)
                val coverUrl = rawCover.takeIf { it.isNotBlank() }?.let { resolveUrl(itemCtx.baseUrl, it) }
                val intro = cleanBlockText(evaluateString(itemCtx, ruleSearch.optString("intro"))).take(260)
                val latest = cleanInlineText(evaluateString(itemCtx, ruleSearch.optString("lastChapter")))
                val kind = cleanInlineText(evaluateString(itemCtx, ruleSearch.optString("kind")))

                results.add(
                    OnlineBookSearchResult(
                        sourceUrl = source.bookSourceUrl,
                        sourceName = source.bookSourceName,
                        bookUrl = bookUrl,
                        name = name,
                        author = author.ifBlank { "未知作者" },
                        coverUrl = coverUrl,
                        intro = intro,
                        latestChapter = latest,
                        kind = kind,
                    )
                )
                if (results.size >= 30) break
            }
        }

        // Direct book-detail redirect fallback (common on Chinese sites when exact title is searched!)
        if (results.isEmpty()) {
            val ruleInfo = parseJsonObjectSafe(source.ruleBookInfoJson)
            val directName = cleanInlineText(evaluateString(rootCtx, ruleInfo.optString("name")))
            if (directName.isNotBlank() && !directName.contains("搜索") && directName.length <= 80) {
                val directAuthor = cleanAuthor(evaluateString(rootCtx, ruleInfo.optString("author")))
                val directCover = evaluateString(rootCtx, ruleInfo.optString("coverUrl"), isUrl = true)
                    .takeIf { it.isNotBlank() }
                    ?.let { resolveUrl(resp.finalUrl, it) }
                val directIntro = cleanBlockText(evaluateString(rootCtx, ruleInfo.optString("intro"))).take(260)
                results.add(
                    OnlineBookSearchResult(
                        sourceUrl = source.bookSourceUrl,
                        sourceName = source.bookSourceName,
                        bookUrl = resp.finalUrl,
                        name = directName,
                        author = directAuthor.ifBlank { "未知作者" },
                        coverUrl = directCover,
                        intro = directIntro,
                        latestChapter = cleanInlineText(evaluateString(rootCtx, ruleInfo.optString("lastChapter"))),
                        kind = "",
                    )
                )
            }
        }

        results
    }

    // =========================================================================
    // 3. Fetch Book Detail & Chapter List (TOC)
    // =========================================================================

    suspend fun fetchBookDetailAndToc(
        source: BookSourceEntity,
        hit: OnlineBookSearchResult,
    ): OnlineBookDetail = withContext(Dispatchers.IO) {
        val infoSpec = buildRequestSpec(
            rawTemplate = hit.bookUrl,
            baseUrl = source.bookSourceUrl,
            sourceHeaderJson = source.headerJson,
        ) ?: error("书籍链接无效")

        val infoResp = fetchHttp(infoSpec, maxBytes = 5 * 1024 * 1024, readTimeoutMs = 15_000)
        if (infoResp.statusCode !in 200..299 || infoResp.body.isBlank()) {
            error("获取书籍详情失败（HTTP ${infoResp.statusCode}）")
        }

        val infoRoot = createRootContext(infoResp.body, infoResp.finalUrl)
        val ruleInfo = parseJsonObjectSafe(source.ruleBookInfoJson)
        val initRule = ruleInfo.optString("init").trim()
        val infoCtx = if (initRule.isNotEmpty()) {
            evaluateList(infoRoot, initRule).firstOrNull() ?: infoRoot
        } else {
            infoRoot
        }

        val name = cleanInlineText(evaluateString(infoCtx, ruleInfo.optString("name"))).ifBlank { hit.name }
        val author = cleanAuthor(evaluateString(infoCtx, ruleInfo.optString("author"))).ifBlank { hit.author }
        val rawCover = evaluateString(infoCtx, ruleInfo.optString("coverUrl"), isUrl = true)
        val coverUrl = rawCover.takeIf { it.isNotBlank() }?.let { resolveUrl(infoCtx.baseUrl, it) } ?: hit.coverUrl
        val intro = cleanBlockText(evaluateString(infoCtx, ruleInfo.optString("intro"))).ifBlank { hit.intro }

        val tocUrlRule = ruleInfo.optString("tocUrl").trim()
        val rawTocUrl = if (tocUrlRule.isNotEmpty()) {
            evaluateString(infoCtx, tocUrlRule, isUrl = true)
        } else {
            ""
        }
        val initialTocUrl = rawTocUrl.takeIf { it.isNotBlank() }?.let { resolveUrl(infoCtx.baseUrl, it) } ?: infoResp.finalUrl

        // Fetch TOC (supports multi-page nextTocUrl up to 20 pages with cycle protection)
        val ruleToc = parseJsonObjectSafe(source.ruleTocJson)
        val rawListRule = ruleToc.optString("chapterList").trim()
        val reverseList = rawListRule.startsWith("-")
        val chapterListRule = rawListRule.removePrefix("-").removePrefix("+").trim()
        val chapterNameRule = ruleToc.optString("chapterName").trim()
        val chapterUrlRule = ruleToc.optString("chapterUrl").trim()
        val nextTocUrlRule = ruleToc.optString("nextTocUrl").trim()

        val chapters = mutableListOf<OnlineChapter>()
        val seenChapterUrls = HashSet<String>()
        val visitedTocUrls = HashSet<String>()
        var currentTocUrl: String? = initialTocUrl
        var tocPageCount = 0

        while (currentTocUrl != null && tocPageCount < 20 && visitedTocUrls.add(currentTocUrl)) {
            tocPageCount++
            val tocResp = if (currentTocUrl == infoResp.finalUrl) {
                infoResp
            } else {
                val tocSpec = buildRequestSpec(
                    rawTemplate = currentTocUrl,
                    baseUrl = source.bookSourceUrl,
                    sourceHeaderJson = source.headerJson,
                ) ?: break
                val r = fetchHttp(tocSpec, maxBytes = 6 * 1024 * 1024, readTimeoutMs = 15_000)
                if (r.statusCode !in 200..299 || r.body.isBlank()) break
                r
            }

            val tocRoot = createRootContext(tocResp.body, tocResp.finalUrl)
            val rawItems = if (chapterListRule.isNotEmpty()) {
                evaluateList(tocRoot, chapterListRule)
            } else {
                emptyList()
            }

            val pageItems = if (reverseList) rawItems.asReversed() else rawItems
            for (chCtx in pageItems) {
                val chTitle = cleanInlineText(evaluateString(chCtx, chapterNameRule))
                if (chTitle.isBlank()) continue
                val rawChUrl = evaluateString(chCtx, chapterUrlRule, isUrl = true)
                val chUrl = if (rawChUrl.isNotBlank()) resolveUrl(chCtx.baseUrl, rawChUrl) else ""
                if (chUrl.isBlank()) continue
                if (!seenChapterUrls.add(chUrl)) continue
                chapters.add(
                    OnlineChapter(
                        index = chapters.size,
                        title = chTitle,
                        url = chUrl,
                    )
                )
            }

            currentTocUrl = if (nextTocUrlRule.isNotEmpty()) {
                val nextRaw = evaluateString(tocRoot, nextTocUrlRule, isUrl = true)
                nextRaw.takeIf { it.isNotBlank() }?.let { resolveUrl(tocResp.finalUrl, it) }
            } else {
                null
            }
        }

        // Re-index cleanly
        val normalizedChapters = chapters.mapIndexed { idx, ch -> ch.copy(index = idx) }
        OnlineBookDetail(
            sourceUrl = source.bookSourceUrl,
            sourceName = source.bookSourceName,
            bookUrl = infoResp.finalUrl,
            name = name,
            author = author.ifBlank { "未知作者" },
            coverUrl = coverUrl,
            intro = intro,
            tocUrl = initialTocUrl,
            chapters = normalizedChapters,
        )
    }

    // =========================================================================
    // 4. Fetch Single Chapter Content (with nextContentUrl support & retry)
    // =========================================================================

    suspend fun fetchChapterContent(
        source: BookSourceEntity,
        chapter: OnlineChapter,
    ): EpubChapterPayload = withContext(Dispatchers.IO) {
        val ruleContent = parseJsonObjectSafe(source.ruleContentJson)
        val contentRule = ruleContent.optString("content").trim()
        val nextContentUrlRule = ruleContent.optString("nextContentUrl").trim()
        val replaceRegex = ruleContent.optString("replaceRegex").trim()

        val allParagraphs = mutableListOf<String>()
        val visited = HashSet<String>()
        var curUrl: String? = chapter.url
        var subPage = 0

        while (curUrl != null && subPage < 6 && visited.add(curUrl)) {
            subPage++
            val resp = fetchWithRetry(
                rawTemplate = curUrl,
                baseUrl = source.bookSourceUrl,
                sourceHeaderJson = source.headerJson,
            ) ?: break

            val rootCtx = createRootContext(resp.body, resp.finalUrl)
            var rawText = evaluateString(rootCtx, contentRule, preserveParagraphs = true)
            if (replaceRegex.isNotBlank()) {
                rawText = applyReplaceRegexList(rawText, replaceRegex)
            }
            val pageParas = normalizeContentToParagraphs(rawText, chapter.title)
            allParagraphs.addAll(pageParas)

            curUrl = if (nextContentUrlRule.isNotEmpty()) {
                val nextRaw = evaluateString(rootCtx, nextContentUrlRule, isUrl = true)
                val resolved = nextRaw.takeIf { it.isNotBlank() }?.let { resolveUrl(resp.finalUrl, it) }
                // Avoid jumping into the next chapter if nextContentUrl points to a new chapter without subpage marker
                if (resolved != null && resolved != resp.finalUrl && isLikelySubPage(resp.finalUrl, resolved)) {
                    resolved
                } else {
                    null
                }
            } else {
                null
            }
        }

        val finalParagraphs = if (allParagraphs.isEmpty()) {
            listOf("（本章未能提取到正文，可能是该书源依赖动态 JS 或站点已变更）")
        } else {
            allParagraphs
        }

        EpubChapterPayload(
            title = chapter.title,
            paragraphs = finalParagraphs,
        )
    }

    suspend fun downloadCoverBytes(
        coverUrl: String?,
        source: BookSourceEntity,
    ): ByteArray? = withContext(Dispatchers.IO) {
        val url = coverUrl?.trim().orEmpty()
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return@withContext null
        runCatching {
            val headers = parseHeadersMap(source.headerJson).toMutableMap()
            headers.putIfAbsent("Referer", source.bookSourceUrl)
            downloadRawBytes(url, headers, maxBytes = 3 * 1024 * 1024)
        }.getOrNull()
    }

    private fun isLikelySubPage(currentUrl: String, nextUrl: String): Boolean {
        val curClean = currentUrl.substringBefore("?").substringBefore("#")
        val nextClean = nextUrl.substringBefore("?").substringBefore("#")
        val curStem = curClean.substringBeforeLast(".")
        if (nextClean.startsWith("${curStem}_") || nextClean.startsWith("${curStem}-")) return true
        if (nextUrl.contains("page=", ignoreCase = true) || nextUrl.contains("p=", ignoreCase = true)) return true
        // Common Chinese novel sub-page suffix: 12345_2.html vs 12345.html
        val curBase = curStem.substringBeforeLast("_")
        val nextStem = nextClean.substringBeforeLast(".")
        return curBase.length > 6 && nextStem.startsWith("${curBase}_")
    }

    private suspend fun fetchWithRetry(
        rawTemplate: String,
        baseUrl: String,
        sourceHeaderJson: String,
        maxAttempts: Int = 2,
    ): HttpResponse? {
        val spec = buildRequestSpec(rawTemplate, baseUrl, sourceHeaderJson) ?: return null
        repeat(maxAttempts) { attempt ->
            try {
                val r = fetchHttp(spec, maxBytes = 4 * 1024 * 1024, readTimeoutMs = 14_000)
                if (r.statusCode in 200..299 && r.body.isNotBlank()) return r
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                if (attempt == maxAttempts - 1) return null
            }
        }
        return null
    }

    // =========================================================================
    // 5. Rule Evaluation Core (CSS / Legado Shorthand / XPath / JSONPath / Regex)
    // =========================================================================

    private fun createRootContext(body: String, baseUrl: String): RuleContext {
        val trimmed = body.trim().removePrefix("\uFEFF")
        if ((trimmed.startsWith("{") && trimmed.endsWith("}")) ||
            (trimmed.startsWith("[") && trimmed.endsWith("]"))
        ) {
            val parsed = runCatching { JSONTokener(trimmed).nextValue() }.getOrNull()
            if (parsed is JSONObject || parsed is JSONArray) {
                return RuleContext.JsonVal(parsed, baseUrl)
            }
        }
        val doc = Jsoup.parse(body, baseUrl)
        return RuleContext.HtmlDoc(doc, baseUrl)
    }

    private fun evaluateList(ctx: RuleContext, rawRule: String): List<RuleContext> {
        val cleaned = stripJsSuffix(rawRule).trim()
        if (cleaned.isEmpty()) return emptyList()

        // OR combinator (||)
        val orBranches = splitCombinator(cleaned, "||")
        if (orBranches.size > 1) {
            for (branch in orBranches) {
                val res = evaluateList(ctx, branch)
                if (res.isNotEmpty()) return res
            }
            return emptyList()
        }

        // AND combinator (&&)
        val andBranches = splitCombinator(cleaned, "&&")
        if (andBranches.size > 1) {
            return andBranches.flatMap { evaluateList(ctx, it) }
        }

        val ruleWithoutRegex = cleaned.substringBefore("##").trim()
        if (ruleWithoutRegex.isEmpty()) return emptyList()

        // JSONPath list
        if (ruleWithoutRegex.startsWith("$.") || ruleWithoutRegex.startsWith("$[") ||
            ruleWithoutRegex.startsWith("@json:", ignoreCase = true) ||
            ctx is RuleContext.JsonVal
        ) {
            val expr = ruleWithoutRegex.removePrefix("@json:").removePrefix("@JSON:").trim()
            val jsonVal = when (ctx) {
                is RuleContext.JsonVal -> ctx.value
                is RuleContext.HtmlDoc -> runCatching { JSONTokener(ctx.doc.text().trim()).nextValue() }.getOrNull()
                is RuleContext.HtmlEl -> runCatching { JSONTokener(ctx.el.text().trim()).nextValue() }.getOrNull()
                is RuleContext.PlainText -> runCatching { JSONTokener(ctx.text.trim()).nextValue() }.getOrNull()
            } ?: return emptyList()
            val matches = evalJsonPath(jsonVal, expr)
            val expanded = mutableListOf<RuleContext>()
            for (m in matches) {
                if (m is JSONArray) {
                    for (i in 0 until m.length()) {
                        expanded.add(RuleContext.JsonVal(m.opt(i), ctx.baseUrl))
                    }
                } else {
                    expanded.add(RuleContext.JsonVal(m, ctx.baseUrl))
                }
            }
            return expanded
        }

        // HTML / Jsoup / XPath list
        val rootEl: Element = when (ctx) {
            is RuleContext.HtmlDoc -> ctx.doc
            is RuleContext.HtmlEl -> ctx.el
            else -> return emptyList()
        }
        val elements = selectElementsChain(rootEl, ruleWithoutRegex)
        return elements.map { RuleContext.HtmlEl(it, ctx.baseUrl) }
    }

    private fun evaluateString(
        ctx: RuleContext,
        rawRule: String,
        isUrl: Boolean = false,
        preserveParagraphs: Boolean = false,
    ): String {
        val cleaned = stripJsSuffix(rawRule).trim()
        if (cleaned.isEmpty()) return ""

        // Template syntax like "https://example.com/book/{{$.id}}/"
        if (cleaned.contains("{{") && cleaned.contains("}}") && !cleaned.startsWith("@js:")) {
            val replaced = BS_TEMPLATE_EXPR_REGEX.replace(cleaned) { mr ->
                val inner = mr.groupValues[1].trim()
                if (inner.startsWith("java.") || inner.startsWith("source.") || inner.startsWith("cookie.")) {
                    ""
                } else {
                    evaluateString(ctx, inner, isUrl = false, preserveParagraphs = false)
                }
            }
            if (replaced != cleaned) {
                return applyTrailingRegex(replaced, "")
            }
        }

        // OR combinator (||)
        val orBranches = splitCombinator(cleaned, "||")
        if (orBranches.size > 1) {
            for (branch in orBranches) {
                val res = evaluateString(ctx, branch, isUrl = isUrl, preserveParagraphs = preserveParagraphs)
                if (res.isNotBlank()) return res
            }
            return ""
        }

        // AND combinator (&&)
        val andBranches = splitCombinator(cleaned, "&&")
        if (andBranches.size > 1) {
            val sep = if (preserveParagraphs) "\n" else " "
            return andBranches
                .map { evaluateString(ctx, it, isUrl = isUrl, preserveParagraphs = preserveParagraphs) }
                .filter { it.isNotBlank() }
                .joinToString(sep)
        }

        // Split trailing ##regex##replacement
        val hashIdx = cleaned.indexOf("##")
        val exprPart = if (hashIdx >= 0) cleaned.substring(0, hashIdx).trim() else cleaned
        val regexPart = if (hashIdx >= 0) cleaned.substring(hashIdx + 2) else ""

        val rawValue = evaluateSingleExpression(ctx, exprPart, isUrl = isUrl, preserveParagraphs = preserveParagraphs)
        return if (regexPart.isNotEmpty()) {
            applyTrailingRegex(rawValue, regexPart)
        } else {
            rawValue
        }
    }

    private fun evaluateSingleExpression(
        ctx: RuleContext,
        expr: String,
        isUrl: Boolean,
        preserveParagraphs: Boolean,
    ): String {
        if (expr.isEmpty()) return ""

        // Pure regex extraction (:regex or @regex:)
        if (expr.startsWith("@regex:", ignoreCase = true) || expr.startsWith(":")) {
            val pattern = if (expr.startsWith(":")) expr.substring(1) else expr.substringAfter(":")
            val sourceText = when (ctx) {
                is RuleContext.HtmlDoc -> ctx.doc.outerHtml()
                is RuleContext.HtmlEl -> ctx.el.outerHtml()
                is RuleContext.JsonVal -> ctx.value?.toString().orEmpty()
                is RuleContext.PlainText -> ctx.text
            }
            val m = runCatching { Regex(pattern, setOf(RegexOption.DOT_MATCHES_ALL)).find(sourceText) }.getOrNull()
            return if (m != null) {
                if (m.groupValues.size > 1) m.groupValues[1] else m.value
            } else {
                ""
            }
        }

        // JSONPath or JsonVal field lookup
        if (expr.startsWith("$.") || expr.startsWith("$[") ||
            expr.startsWith("@json:", ignoreCase = true) ||
            ctx is RuleContext.JsonVal
        ) {
            val jp = expr.removePrefix("@json:").removePrefix("@JSON:").trim()
            val jsonVal = when (ctx) {
                is RuleContext.JsonVal -> ctx.value
                is RuleContext.HtmlDoc -> runCatching { JSONTokener(ctx.doc.text().trim()).nextValue() }.getOrNull()
                is RuleContext.HtmlEl -> runCatching { JSONTokener(ctx.el.text().trim()).nextValue() }.getOrNull()
                is RuleContext.PlainText -> runCatching { JSONTokener(ctx.text.trim()).nextValue() }.getOrNull()
            } ?: return ""

            val matches = evalJsonPath(jsonVal, jp)
            val sep = if (preserveParagraphs) "\n" else " "
            return matches.mapNotNull { v ->
                when (v) {
                    null, JSONObject.NULL -> null
                    is String -> v
                    is Number, is Boolean -> v.toString()
                    is JSONArray -> (0 until v.length()).mapNotNull { v.opt(it)?.toString() }.joinToString(sep)
                    else -> v.toString()
                }
            }.joinToString(sep)
        }

        // HTML / Jsoup / XPath evaluation
        val rootEl: Element = when (ctx) {
            is RuleContext.HtmlDoc -> ctx.doc
            is RuleContext.HtmlEl -> ctx.el
            is RuleContext.PlainText -> return ctx.text
            is RuleContext.JsonVal -> return ctx.value?.toString().orEmpty()
        }

        // Handle XPath prefix
        val normalizedExpr = if (expr.startsWith("@XPath:", ignoreCase = true) || expr.startsWith("//") || expr.startsWith("./")) {
            convertBasicXPathToLegado(expr.removePrefix("@XPath:").removePrefix("@xpath:"))
        } else {
            expr
        }

        // Split into element-selector segments and optional terminal extractor (@text, @href, @html, etc.)
        val cleanCssExpr = normalizedExpr.removePrefix("@css:").removePrefix("@CSS:").trim()
        val parts = splitAtSegments(cleanCssExpr)
        if (parts.isEmpty()) return ""

        val lastPart = parts.last().trim()
        val extractorName = extractTerminalAttribute(lastPart)

        val targetElements: List<Element> = if (extractorName != null) {
            val selParts = parts.dropLast(1)
            if (selParts.isEmpty()) {
                listOf(rootEl)
            } else {
                selectElementsBySegments(rootEl, selParts)
            }
        } else {
            selectElementsBySegments(rootEl, parts)
        }

        if (targetElements.isEmpty()) return ""

        val attr = extractorName ?: if (isUrl) "href" else "text"
        return extractFromElements(targetElements, attr, preserveParagraphs)
    }

    private fun extractTerminalAttribute(token: String): String? {
        val low = token.lowercase()
        val known = setOf(
            "text", "textnodes", "owntext", "html", "all",
            "href", "src", "data-src", "data-original", "data-lazy-src", "data-url",
            "content", "title", "alt", "value", "id", "class", "name",
        )
        if (low in known) return low
        // Simple single attribute name without CSS syntax chars (like . # [ > : space)
        if (token.matches(BS_TAG_TOKEN_REGEX) &&
            token.lowercase() !in setOf("a", "p", "div", "span", "li", "ul", "ol", "dd", "dt", "dl", "tr", "td", "h1", "h2", "h3", "h4", "img", "meta", "section", "article", "children")
        ) {
            return token
        }
        return null
    }

    private fun extractFromElements(
        elements: List<Element>,
        attr: String,
        preserveParagraphs: Boolean,
    ): String {
        val low = attr.lowercase()
        return when (low) {
            "text" -> {
                if (preserveParagraphs) {
                    elements.joinToString("\n") { htmlElementToParagraphText(it) }
                } else {
                    elements.joinToString(" ") { it.text() }.trim()
                }
            }
            "textnodes" -> {
                val lines = mutableListOf<String>()
                for (el in elements) {
                    for (node in el.childNodes()) {
                        if (node is TextNode) {
                            val t = node.text().trim()
                            if (t.isNotEmpty()) lines.add(t)
                        } else if (node is Element && node.tagName().equals("p", true)) {
                            val t = node.text().trim()
                            if (t.isNotEmpty()) lines.add(t)
                        }
                    }
                }
                lines.joinToString("\n")
            }
            "owntext" -> elements.joinToString("\n") { it.ownText().trim() }.trim()
            "html", "all" -> {
                if (preserveParagraphs) {
                    elements.joinToString("\n") { htmlElementToParagraphText(it) }
                } else {
                    elements.joinToString("\n") { it.html() }
                }
            }
            "href", "src" -> {
                for (el in elements) {
                    val v = el.attr(attr).trim()
                    if (v.isNotEmpty()) return v
                    if (low == "src") {
                        val lazy = el.attr("data-original").ifBlank { el.attr("data-src") }.trim()
                        if (lazy.isNotEmpty()) return lazy
                    }
                }
                ""
            }
            else -> {
                for (el in elements) {
                    val v = el.attr(attr).trim()
                    if (v.isNotEmpty()) return v
                }
                ""
            }
        }
    }

    private fun htmlElementToParagraphText(el: Element): String {
        val clone = el.clone()
        clone.select("script, style, iframe, noscript, ins, button, form").remove()
        clone.select("br").after("\\n")
        clone.select("p, div, li, h1, h2, h3, h4, h5, h6, tr").forEach { block ->
            block.prepend("\\n")
            block.append("\\n")
        }
        return clone.text()
            .replace("\\n", "\n")
            .replace("\u00A0", " ")
            .replace("\u3000", " ")
    }

    private fun selectElementsChain(root: Element, rawSelector: String): List<Element> {
        val normalized = if (rawSelector.startsWith("@XPath:", ignoreCase = true) || rawSelector.startsWith("//") || rawSelector.startsWith("./")) {
            convertBasicXPathToLegado(rawSelector.removePrefix("@XPath:").removePrefix("@xpath:"))
        } else {
            rawSelector.removePrefix("@css:").removePrefix("@CSS:").trim()
        }
        val segments = splitAtSegments(normalized)
        return selectElementsBySegments(root, segments)
    }

    private fun selectElementsBySegments(root: Element, segments: List<String>): List<Element> {
        var current = listOf(root)
        for (segRaw in segments) {
            val seg = segRaw.trim()
            if (seg.isEmpty()) continue
            val next = mutableListOf<Element>()
            for (el in current) {
                next.addAll(selectSingleSegment(el, seg))
            }
            current = next
            if (current.isEmpty()) break
        }
        return current
    }

    private fun selectSingleSegment(el: Element, segment: String): List<Element> {
        if (segment.equals("children", ignoreCase = true)) {
            return el.children().toList()
        }

        // Split optional Legado index / exclude suffix:
        // e.g. "class.bookbox.0", "tag.dd!0:12", "tag.a.-1", "div.item.1:5"
        var selectorPart = segment
        var indexSpec: String? = null
        var isExclude = false

        val exclIdx = segment.lastIndexOf('!')
        if (exclIdx > 0 && segment.substring(exclIdx + 1).matches(BS_EXCL_INDEX_REGEX)) {
            selectorPart = segment.substring(0, exclIdx)
            indexSpec = segment.substring(exclIdx + 1)
            isExclude = true
        } else {
            val dotIdx = segment.lastIndexOf('.')
            if (dotIdx > 0 && segment.substring(dotIdx + 1).matches(BS_DOT_INDEX_REGEX)) {
                selectorPart = segment.substring(0, dotIdx)
                indexSpec = segment.substring(dotIdx + 1)
            }
        }

        // Handle bracket index like "div.item[0]" or "li[1:10]"
        val bracketMatch = BS_BRACKET_INDEX_REGEX.find(selectorPart)
        if (bracketMatch != null && indexSpec == null) {
            selectorPart = bracketMatch.groupValues[1]
            val inner = bracketMatch.groupValues[2]
            if (inner.startsWith("!")) {
                isExclude = true
                indexSpec = inner.substring(1)
            } else {
                indexSpec = inner
            }
        }

        val css = convertLegadoTokenToCss(selectorPart.trim())
        val matched: List<Element> = if (css.isEmpty()) {
            listOf(el)
        } else {
            runCatching { el.select(css).toList() }.getOrElse { emptyList() }
        }

        return if (indexSpec != null) {
            applyIndexFilter(matched, indexSpec, isExclude)
        } else {
            matched
        }
    }

    private fun convertLegadoTokenToCss(token: String): String {
        if (token.isEmpty()) return ""
        return when {
            token.startsWith("class.") -> {
                val cls = token.removePrefix("class.").trim().split(BS_WHITESPACE_REGEX).filter { it.isNotEmpty() }
                if (cls.isEmpty()) "" else cls.joinToString(".") { ".$it" }.replace("..", ".")
            }
            token.startsWith("id.") -> "#${token.removePrefix("id.").trim()}"
            token.startsWith("tag.") -> token.removePrefix("tag.").trim()
            token.startsWith("text.") -> ":containsOwn(${token.removePrefix("text.").trim()})"
            else -> token
        }
    }

    private fun applyIndexFilter(items: List<Element>, spec: String, exclude: Boolean): List<Element> {
        if (items.isEmpty()) return emptyList()
        val n = items.size
        val selectedIndices = LinkedHashSet<Int>()

        fun normIdx(raw: Int): Int = if (raw < 0) n + raw else raw

        for (part in spec.split(",")) {
            val p = part.trim()
            if (p.isEmpty()) continue
            if (p.contains(":")) {
                val bounds = p.split(":")
                val start = normIdx(bounds.getOrNull(0)?.toIntOrNull() ?: 0).coerceIn(0, n)
                val endRaw = bounds.getOrNull(1)?.toIntOrNull()
                val end = if (endRaw == null) n else normIdx(endRaw).coerceIn(0, n)
                if (start <= end) {
                    for (i in start until end.coerceAtMost(n)) selectedIndices.add(i)
                }
            } else {
                val idx = p.toIntOrNull()?.let { normIdx(it) } ?: continue
                if (idx in 0 until n) selectedIndices.add(idx)
            }
        }

        return if (exclude) {
            items.filterIndexed { idx, _ -> idx !in selectedIndices }
        } else {
            selectedIndices.mapNotNull { items.getOrNull(it) }
        }
    }

    private fun convertBasicXPathToLegado(xpath: String): String {
        var s = xpath.trim().removePrefix("./").removePrefix("//").removePrefix("/")
        var attr: String? = null
        when {
            s.endsWith("/text()") -> {
                s = s.removeSuffix("/text()")
                attr = "text"
            }
            s.contains("/@") -> {
                attr = s.substringAfterLast("/@")
                s = s.substringBeforeLast("/@")
            }
        }
        val css = s
            .replace(BS_XPATH_CLASS_REGEX) { mr ->
                mr.groupValues[1].trim().split(BS_WHITESPACE_REGEX).joinToString("") { ".$it" }
            }
            .replace(BS_XPATH_ID_REGEX) { "#${it.groupValues[1]}" }
            .replace(BS_XPATH_ATTR_REGEX) { "[${it.groupValues[1]}=${it.groupValues[2]}]" }
            .replace(BS_XPATH_INDEX_REGEX) { ":nth-of-type(${it.groupValues[1]})" }
            .replace("//", " ")
            .replace("/", " > ")
            .trim()
        return if (attr != null) "$css@$attr" else css
    }

    // Lightweight JSONPath evaluator: supports $.a.b[*].c, $..field, [0], [-1], bare field names
    private fun evalJsonPath(root: Any?, rawPath: String): List<Any?> {
        if (root == null) return emptyList()
        var path = rawPath.trim()
        if (path == "$" || path.isEmpty()) return listOf(root)
        path = path.removePrefix("$")

        var current: List<Any?> = listOf(root)
        var i = 0
        while (i < path.length && current.isNotEmpty()) {
            when {
                path.startsWith("..", i) -> {
                    i += 2
                    val start = i
                    while (i < path.length && path[i] != '.' && path[i] != '[') i++
                    val field = path.substring(start, i)
                    val next = mutableListOf<Any?>()
                    for (node in current) {
                        collectJsonRecursive(node, field, next)
                    }
                    current = next
                }
                path[i] == '.' -> {
                    i++
                }
                path[i] == '[' -> {
                    val close = path.indexOf(']', i)
                    if (close < 0) break
                    val inner = path.substring(i + 1, close).trim().trim('\'', '"')
                    i = close + 1
                    val next = mutableListOf<Any?>()
                    for (node in current) {
                        when {
                            inner == "*" -> {
                                when (node) {
                                    is JSONArray -> for (k in 0 until node.length()) next.add(node.opt(k))
                                    is JSONObject -> node.keys().forEach { k -> next.add(node.opt(k)) }
                                }
                            }
                            inner.toIntOrNull() != null -> {
                                val idxRaw = inner.toInt()
                                if (node is JSONArray && node.length() > 0) {
                                    val idx = if (idxRaw < 0) node.length() + idxRaw else idxRaw
                                    if (idx in 0 until node.length()) next.add(node.opt(idx))
                                }
                            }
                            else -> {
                                if (node is JSONObject && node.has(inner)) {
                                    next.add(node.opt(inner))
                                }
                            }
                        }
                    }
                    current = next
                }
                else -> {
                    val start = i
                    while (i < path.length && path[i] != '.' && path[i] != '[') i++
                    val field = path.substring(start, i)
                    val next = mutableListOf<Any?>()
                    for (node in current) {
                        when (node) {
                            is JSONObject -> if (node.has(field)) next.add(node.opt(field))
                            is JSONArray -> {
                                for (k in 0 until node.length()) {
                                    val item = node.opt(k)
                                    if (item is JSONObject && item.has(field)) {
                                        next.add(item.opt(field))
                                    }
                                }
                            }
                        }
                    }
                    current = next
                }
            }
        }
        return current
    }

    private fun collectJsonRecursive(node: Any?, targetField: String, out: MutableList<Any?>) {
        when (node) {
            is JSONObject -> {
                if (node.has(targetField)) {
                    out.add(node.opt(targetField))
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    collectJsonRecursive(node.opt(k), targetField, out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectJsonRecursive(node.opt(i), targetField, out)
                }
            }
        }
    }

    // =========================================================================
    // 6. URL Templates, HTTP Transport & Text Normalization Helpers
    // =========================================================================

    private fun buildRequestSpec(
        rawTemplate: String,
        baseUrl: String,
        sourceHeaderJson: String,
        keyword: String = "",
        page: Int = 1,
    ): RequestSpec? {
        val stripped = stripJsSuffix(rawTemplate).trim()
        if (stripped.isEmpty()) return null

        var urlPart = stripped
        var optionJson: JSONObject? = null
        val commaBrace = stripped.indexOf(",{")
        if (commaBrace > 0) {
            urlPart = stripped.substring(0, commaBrace).trim()
            val optStr = stripped.substring(commaBrace + 1).trim()
            optionJson = runCatching { JSONObject(optStr) }.getOrNull()
        }

        val charset = optionJson?.optString("charset")?.takeIf { it.isNotBlank() } ?: "UTF-8"
        val method = optionJson?.optString("method")?.uppercase()?.takeIf { it == "POST" || it == "GET" } ?: "GET"
        val encodedKey = runCatching { URLEncoder.encode(keyword, charset) }
            .getOrElse { URLEncoder.encode(keyword, "UTF-8") }

        fun substituteVars(input: String, encodeKey: Boolean): String {
            val kVal = if (encodeKey) encodedKey else keyword
            return input
                .replace("{{key}}", kVal)
                .replace("{{page}}", page.toString())
                .replace("{{source.bookSourceUrl}}", baseUrl)
                .replace("searchKey", kVal)
        }

        val finalUrl = resolveUrl(baseUrl, substituteVars(urlPart, encodeKey = true))
        if (!finalUrl.startsWith("http://", true) && !finalUrl.startsWith("https://", true)) return null

        val rawBody = optionJson?.optString("body")?.takeIf { it.isNotBlank() }
        val isJsonBody = rawBody?.trim()?.let { it.startsWith("{") || it.startsWith("[") } == true
        val finalBody = rawBody?.let { substituteVars(it, encodeKey = !isJsonBody) }

        val mergedHeaders = LinkedHashMap<String, String>()
        mergedHeaders.putAll(parseHeadersMap(sourceHeaderJson))
        optionJson?.opt("headers")?.let { h ->
            mergedHeaders.putAll(parseHeadersMap(normalizeHeaderField(h)))
        }
        mergedHeaders.putIfAbsent("Referer", baseUrl)

        return RequestSpec(
            url = finalUrl,
            method = method,
            body = finalBody,
            charset = charset,
            headers = mergedHeaders,
        )
    }

    private fun fetchHttp(
        spec: RequestSpec,
        maxBytes: Int = 5 * 1024 * 1024,
        connectTimeoutMs: Int = 10_000,
        readTimeoutMs: Int = 15_000,
    ): HttpResponse {
        var currentUrl = spec.url
        var method = spec.method
        var body = spec.body
        val cookies = LinkedHashMap<String, String>()

        repeat(6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = method
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("User-Agent", spec.headers["User-Agent"] ?: DEFAULT_USER_AGENT)
                setRequestProperty("Accept-Encoding", "gzip, deflate")
                setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                spec.headers.forEach { (k, v) ->
                    if (!k.equals("Accept-Encoding", ignoreCase = true)) {
                        setRequestProperty(k, v)
                    }
                }
                if (cookies.isNotEmpty() && !spec.headers.keys.any { it.equals("Cookie", true) }) {
                    setRequestProperty("Cookie", cookies.entries.joinToString("; ") { "${it.key}=${it.value}" })
                }
            }

            try {
                val postBody = body
                if (method == "POST" && postBody != null) {
                    val isJson = postBody.trim().startsWith("{") || postBody.trim().startsWith("[")
                    if (!spec.headers.keys.any { it.equals("Content-Type", true) }) {
                        conn.setRequestProperty(
                            "Content-Type",
                            if (isJson) "application/json; charset=${spec.charset}"
                            else "application/x-www-form-urlencoded; charset=${spec.charset}"
                        )
                    }
                    conn.doOutput = true
                    val cs = runCatching { Charset.forName(spec.charset) }.getOrDefault(Charsets.UTF_8)
                    conn.outputStream.use { os -> os.write(postBody.toByteArray(cs)) }
                }

                val code = conn.responseCode
                conn.headerFields?.get("Set-Cookie")?.forEach { rawCookie ->
                    val pair = rawCookie.substringBefore(";").trim()
                    val eq = pair.indexOf('=')
                    if (eq > 0) {
                        cookies[pair.substring(0, eq).trim()] = pair.substring(eq + 1).trim()
                    }
                }

                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location")
                    if (!loc.isNullOrBlank()) {
                        currentUrl = resolveUrl(currentUrl, loc)
                        if (code == 301 || code == 302 || code == 303) {
                            method = "GET"
                            body = null
                        }
                        return@repeat
                    }
                }

                val rawStream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
                val decodedStream = wrapDecompressionStream(rawStream, conn.contentEncoding)
                val bytes = readBoundedBytes(decodedStream, maxBytes)
                val text = decodeBytesSmart(bytes, conn.contentType, spec.charset)
                return HttpResponse(finalUrl = currentUrl, statusCode = code, body = text)
            } finally {
                conn.disconnect()
            }
        }
        return HttpResponse(finalUrl = currentUrl, statusCode = 0, body = "")
    }

    private fun downloadRawBytes(
        urlStr: String,
        headers: Map<String, String>,
        maxBytes: Int,
    ): ByteArray? {
        var currentUrl = urlStr
        repeat(4) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", headers["User-Agent"] ?: DEFAULT_USER_AGENT)
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            try {
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location")
                    if (!loc.isNullOrBlank()) {
                        currentUrl = resolveUrl(currentUrl, loc)
                        return@repeat
                    }
                }
                if (code !in 200..299) return null
                val stream = wrapDecompressionStream(conn.inputStream, conn.contentEncoding)
                return readBoundedBytes(stream, maxBytes)
            } finally {
                conn.disconnect()
            }
        }
        return null
    }

    private fun wrapDecompressionStream(input: InputStream, encoding: String?): InputStream {
        return when {
            encoding.equals("gzip", ignoreCase = true) -> GZIPInputStream(input)
            encoding.equals("deflate", ignoreCase = true) -> InflaterInputStream(input)
            else -> input
        }
    }

    private fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray {
        input.use { ins ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val n = ins.read(buf)
                if (n <= 0) break
                val allowed = minOf(n, maxBytes - total)
                if (allowed > 0) {
                    out.write(buf, 0, allowed)
                    total += allowed
                }
                if (total >= maxBytes) break
            }
            return out.toByteArray()
        }
    }

    private fun decodeBytesSmart(bytes: ByteArray, contentType: String?, preferredCharset: String): String {
        if (bytes.isEmpty()) return ""
        val headerCs = contentType?.let {
            BS_CHARSET_REGEX
                .find(it)?.groupValues?.getOrNull(1)
        }
        val sniffHead = String(bytes, 0, minOf(bytes.size, 4096), Charsets.ISO_8859_1)
        val metaCs = BS_CHARSET_REGEX
            .find(sniffHead)?.groupValues?.getOrNull(1)

        val chosenName = headerCs ?: metaCs ?: preferredCharset
        val normalizedName = when (chosenName.lowercase()) {
            "gb2312", "gbk" -> "GB18030"
            else -> chosenName
        }
        val primaryCs = runCatching { Charset.forName(normalizedName) }.getOrDefault(Charsets.UTF_8)
        val decoded = String(bytes, primaryCs)

        // Fallback check: if UTF-8 was assumed without explicit header/meta and yields replacement chars, try GB18030
        if (headerCs == null && metaCs == null && primaryCs == Charsets.UTF_8 && decoded.count { it == '\uFFFD' } >= 3) {
            val gbk = runCatching { String(bytes, Charset.forName("GB18030")) }.getOrNull()
            if (gbk != null && gbk.count { it == '\uFFFD' } < decoded.count { it == '\uFFFD' }) {
                return gbk
            }
        }
        return decoded
    }

    fun resolveUrl(baseUrl: String, relative: String): String {
        val rel = relative.trim()
        if (rel.isEmpty()) return ""
        if (rel.startsWith("http://", true) || rel.startsWith("https://", true)) return rel
        if (rel.startsWith("//")) {
            val proto = if (baseUrl.startsWith("http://", true)) "http:" else "https:"
            return "$proto$rel"
        }
        return runCatching { URL(URL(baseUrl), rel).toString() }.getOrDefault(rel)
    }

    private fun stripJsSuffix(rule: String): String {
        var s = rule.trim()
        // Remove <js>...</js> blocks
        s = s.replace(BS_JS_BLOCK_REGEX, "").trim()
        // Strip @js:... suffix while keeping static prefix if present
        val jsIdx = s.indexOf("@js:", ignoreCase = true)
        if (jsIdx >= 0) {
            s = s.substring(0, jsIdx).trim()
        }
        if (s.startsWith("js:", ignoreCase = true)) return ""
        return s
    }

    private fun detectJsRules(vararg fields: String): Boolean {
        val joined = fields.joinToString("\n")
        return joined.contains("<js>", ignoreCase = true) ||
            joined.contains("@js:", ignoreCase = true) ||
            joined.contains("java.ajax", ignoreCase = true) ||
            joined.contains("java.post", ignoreCase = true) ||
            joined.contains("java.get(", ignoreCase = true) ||
            joined.contains("webView\":true", ignoreCase = true) ||
            joined.contains("webView\": true", ignoreCase = true)
    }

    private fun splitCombinator(input: String, op: String): List<String> {
        val result = mutableListOf<String>()
        var depth = 0
        var start = 0
        var i = 0
        while (i <= input.length - op.length) {
            when (input[i]) {
                '(', '[', '{' -> depth++
                ')', ']', '}' -> depth = (depth - 1).coerceAtLeast(0)
            }
            if (depth == 0 && input.startsWith(op, i)) {
                result.add(input.substring(start, i).trim())
                i += op.length
                start = i
                continue
            }
            i++
        }
        result.add(input.substring(start).trim())
        return result.filter { it.isNotEmpty() }
    }

    private fun splitAtSegments(expr: String): List<String> {
        val parts = mutableListOf<String>()
        var depth = 0
        var start = 0
        for (i in expr.indices) {
            when (expr[i]) {
                '(', '[', '{' -> depth++
                ')', ']', '}' -> depth = (depth - 1).coerceAtLeast(0)
                '@' -> if (depth == 0) {
                    parts.add(expr.substring(start, i))
                    start = i + 1
                }
            }
        }
        parts.add(expr.substring(start))
        return parts.filter { it.isNotBlank() }
    }

    private fun applyTrailingRegex(value: String, regexPart: String): String {
        if (value.isEmpty() || regexPart.isEmpty()) return value
        val firstOnly = regexPart.endsWith("###")
        val trimmed = if (firstOnly) regexPart.removeSuffix("###") else regexPart
        val pieces = trimmed.split("##", limit = 2)
        val pattern = pieces[0]
        val replacement = pieces.getOrElse(1) { "" }
        if (pattern.isEmpty()) return value
        return runCatching {
            val rx = Regex(pattern, setOf(RegexOption.MULTILINE))
            if (firstOnly) rx.replaceFirst(value, replacement) else rx.replace(value, replacement)
        }.getOrDefault(value)
    }

    private fun applyReplaceRegexList(value: String, replaceRegex: String): String {
        var out = value
        for (line in replaceRegex.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val part = trimmed.removePrefix("##")
            out = applyTrailingRegex(out, part)
        }
        return out
    }

    private fun normalizeContentToParagraphs(raw: String, chapterTitle: String): List<String> {
        val cleanTitle = chapterTitle.trim()
        val rawLines = raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split("\n")

        val paragraphs = mutableListOf<String>()
        for (line in rawLines) {
            val t = line.replace('\u00A0', ' ').replace('\u3000', ' ').trim()
            if (t.isEmpty()) continue
            // Skip duplicate heading on very first line
            if (paragraphs.isEmpty() && cleanTitle.isNotEmpty() && t.equals(cleanTitle, ignoreCase = true)) {
                continue
            }
            paragraphs.add(t)
        }
        return paragraphs
    }

    private fun cleanInlineText(s: String): String =
        s.replace(BS_WHITESPACE_REGEX, " ").trim()

    private fun cleanBlockText(s: String): String =
        s.replace("\r\n", "\n")
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")

    private fun cleanAuthor(raw: String): String =
        cleanInlineText(raw)
            .replace(BS_AUTHOR_PREFIX_REGEX, "")
            .trim()

    private fun extractRuleObject(
        parent: JSONObject,
        key: String,
        fallbackMap: Map<String, String>,
    ): JSONObject {
        val existing = parent.opt(key)
        val obj = when (existing) {
            is JSONObject -> existing
            is String -> runCatching { JSONObject(existing) }.getOrNull()
            else -> null
        }
        if (obj != null && obj.length() > 0) return obj

        val built = JSONObject()
        fallbackMap.forEach { (k, v) ->
            if (v.isNotBlank()) built.put(k, v)
        }
        return built
    }

    private fun parseJsonObjectSafe(raw: String): JSONObject =
        runCatching { JSONObject(raw) }.getOrElse { JSONObject() }

    private fun normalizeHeaderField(raw: Any?): String = when (raw) {
        is JSONObject -> raw.toString()
        is String -> raw.trim()
        else -> ""
    }

    private fun parseHeadersMap(headerJson: String): Map<String, String> {
        if (headerJson.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(headerJson)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k)
                    if (v.isNotBlank()) put(k, v)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun parseIntFlexible(obj: JSONObject, key: String, defaultVal: Int): Int {
        if (!obj.has(key)) return defaultVal
        val raw = obj.opt(key)
        return when (raw) {
            is Number -> raw.toInt()
            is String -> raw.trim().toIntOrNull() ?: defaultVal
            else -> defaultVal
        }
    }
}
