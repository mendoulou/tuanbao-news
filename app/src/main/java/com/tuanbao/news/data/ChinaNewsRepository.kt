package com.tuanbao.news.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.File
import java.io.StringReader
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory

@Serializable
data class NewsItem(
    val title: String,
    val link: String,
    val summary: String,
    val publishedAtMs: Long = 0L,
)

data class NewsFeed(
    val items: List<NewsItem>,
    val updatedAtMs: Long,
    val fromCache: Boolean = false,
)

data class NewsArticle(
    val title: String,
    val source: String,
    val paragraphs: List<String>,
    val fallback: Boolean = false,
)

/**
 * Reads China News Service's official 时政 RSS feed. Only the headline and
 * the RSS-provided summary are used; the app links back to the original
 * article instead of republishing the full text.
 */
class ChinaNewsRepository(context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val cacheFile = File(context.applicationContext.filesDir, "chinanews-cache.json")
    private val articleCache = mutableMapOf<String, NewsArticle>()

    suspend fun load(): NewsFeed = withContext(Dispatchers.IO) {
        try {
            val xml = get(RSS_URL)
            val items = RssParser.parse(xml)
                .filter(NewsFilter::isAllowed)
                .take(MAX_ITEMS)
            if (items.isEmpty()) throw IllegalStateException("empty feed")

            val feed = NewsFeed(items = items, updatedAtMs = System.currentTimeMillis())
            runCatching {
                cacheFile.writeText(
                    json.encodeToString(NewsCache(feed.updatedAtMs, feed.items)),
                )
            }
            feed
        } catch (t: Throwable) {
            readCache() ?: throw t
        }
    }

    suspend fun loadArticle(item: NewsItem): NewsArticle = withContext(Dispatchers.IO) {
        articleCache[item.link]?.let { return@withContext it }

        val html = get(item.link)
        val doc = Jsoup.parse(html, item.link)
        val container = doc.selectFirst("div.left_zw")
            ?: doc.selectFirst("div.content_maincontent_content")

        val paragraphs = container
            ?.select("p")
            ?.map { it.text().trim() }
            ?.filter { text ->
                text.isNotBlank() &&
                    text != "（完）" &&
                    !text.startsWith("【编辑:") &&
                    !text.startsWith("【编辑：")
            }
            .orEmpty()

        val rawTitle = doc.selectFirst("div.content_left_title")?.text()?.trim()
            ?: doc.selectFirst("h1")?.text()?.trim()
            ?: doc.title().substringBefore("-中新网").trim()
        val title = rawTitle.takeIf { it.isNotBlank() } ?: item.title

        val article = if (paragraphs.isEmpty()) {
            NewsArticle(
                title = title,
                source = "中国新闻网",
                paragraphs = listOf(item.summary.ifBlank { "请稍后重试。" }),
                fallback = true,
            )
        } else {
            NewsArticle(
                title = title,
                source = "中国新闻网",
                paragraphs = paragraphs,
                fallback = false,
            )
        }
        articleCache[item.link] = article
        article
    }

    private fun readCache(): NewsFeed? {
        if (!cacheFile.exists()) return null
        return runCatching {
            val cache = json.decodeFromString<NewsCache>(cacheFile.readText())
            cache.items.takeIf { it.isNotEmpty() }?.let {
                NewsFeed(items = it, updatedAtMs = cache.savedAt, fromCache = true)
            }
        }.getOrNull()
    }

    private fun get(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/rss+xml, application/xml, text/xml, */*")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
            return response.body?.string() ?: throw IllegalStateException("empty body")
        }
    }

    @Serializable
    private data class NewsCache(
        val savedAt: Long,
        val items: List<NewsItem>,
    )

    companion object {
        private const val RSS_URL = "https://www.chinanews.com.cn/rss/china.xml"
        private const val MAX_ITEMS = 30

        private const val USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/155.0.0.0 Safari/537.36"
    }
}

object RssParser {

    private val rssDate = DateTimeFormatter.RFC_1123_DATE_TIME
    private val whitespace = Regex("[\\s\\u3000]+")

    fun parse(xml: String): List<NewsItem> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            isExpandEntityReferences = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }

        val document = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
        val nodes = document.getElementsByTagName("item")
        val items = ArrayList<NewsItem>(nodes.length)

        for (index in 0 until nodes.length) {
            val element = nodes.item(index) as? Element ?: continue
            val title = childText(element, "title")
            val link = childText(element, "link")
            if (title.isBlank() || link.isBlank()) continue
            val summary = childText(element, "description")
            val published = childText(element, "pubDate")
            items.add(
                NewsItem(
                    title = clean(title),
                    link = link.trim(),
                    summary = clean(summary).let { if (it.length > 520) it.take(520) + "…" else it },
                    publishedAtMs = parseDate(published),
                ),
            )
        }
        return items
    }

    private fun childText(parent: Element, tag: String): String {
        val nodes = parent.getElementsByTagName(tag)
        return if (nodes.length == 0) "" else nodes.item(0)?.textContent.orEmpty()
    }

    private fun clean(value: String): String =
        value.replace(' ', ' ').replace(whitespace, " ").trim()

    private fun parseDate(value: String): Long {
        if (value.isBlank()) return 0L
        return runCatching {
            OffsetDateTime.parse(value.trim(), rssDate).toInstant().toEpochMilli()
        }.getOrElse { 0L }
    }
}

/**
 * A small child-safety filter for the China News feed. The RSS contains the
 * whole 时政 channel, including crime and accident stories; those are not a
 * good fit for the intended audience. The filter is deliberately simple and
 * keeps all non-matching stories in their original official wording.
 */
object NewsFilter {

    private val blocked = listOf(
        "性侵", "强奸", "猥亵", "自杀", "坠亡", "身亡", "遗体",
        "凶杀", "杀人", "命案", "毒品", "吸毒", "赌博", "色情",
        "嫖娼", "拐卖", "虐待", "枪击", "爆炸", "恐怖袭击",
        "车祸", "事故", "死亡", "遇难", "丧生", "火灾", "地震",
        "洪水", "疫情", "病例", "隔离", "落马", "受贿", "判刑",
        "逮捕", "通缉", "诈骗",
    )

    fun isAllowed(item: NewsItem): Boolean {
        if (item.title.isBlank() || item.link.isBlank()) return false
        val text = item.title + " " + item.summary
        return blocked.none { text.contains(it) }
    }
}
