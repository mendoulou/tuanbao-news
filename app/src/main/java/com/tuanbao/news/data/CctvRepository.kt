package com.tuanbao.news.data

import android.content.Context
import com.tuanbao.news.util.basicDate
import com.tuanbao.news.util.today
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class CctvRepository(context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    private val cacheDir = File(context.applicationContext.filesDir, "cctv-cache").apply { mkdirs() }
    private val epgMemory = mutableMapOf<LocalDate, EpgProgram?>()

    data class HomeData(
        val episodes: List<Episode>,
        val today: LocalDate,
        val todayEpg: EpgProgram?,
    )

    suspend fun loadHome(): HomeData = withContext(Dispatchers.IO) {
        val today = today()
        val archive = try {
            fetchArchive()
        } catch (t: Throwable) {
            readArchiveCache() ?: throw t
        }
        val epg = try {
            fetchEpg(today)
        } catch (_: Throwable) {
            null
        }
        HomeData(
            episodes = EpisodeMapper.fromArchive(archive, today, epg),
            today = today,
            todayEpg = epg,
        )
    }

    suspend fun fetchEpg(date: LocalDate): EpgProgram? = withContext(Dispatchers.IO) {
        epgMemory[date]?.let { return@withContext it }

        val body = try {
            get("https://api.cntv.cn/epg/epginfo?serviceId=shiyi&d=${basicDate(date)}&c=cctv1")
        } catch (_: Throwable) {
            return@withContext null
        }

        val programs = runCatching {
            json.decodeFromString<EpgResponse>(body)
        }.getOrNull()?.cctv1?.program.orEmpty()

        val target = programs
            .filter { it.showTime == "19:00" && it.t.contains("新闻联播") }
            .ifEmpty { programs.filter { it.t.contains("新闻联播") && it.showTime.startsWith("19") } }
            .ifEmpty { programs.filter { it.t.contains("新闻联播") } }
            .firstOrNull()

        epgMemory[date] = target
        target
    }

    suspend fun resolvePlayback(episode: Episode, live: Boolean): PlaybackSource {
        if (live) return PlaybackSource.Live(LIVE_URLS)

        // Prefer the official per-episode VOD: it starts at a keyframe and is
        // the most compatible across devices. Timeshift is the fallback for a
        // very recently aired episode that is not in the VOD list yet.
        val guid = episode.guid
        if (!guid.isNullOrBlank()) {
            val vod = resolveVod(guid)
            if (vod is PlaybackSource.Vod || vod is PlaybackSource.Chapters) {
                return vod
            }
        }

        val now = System.currentTimeMillis()
        var start = episode.epgStartMs
        var end = episode.epgEndMs

        if (start == null || end == null) {
            val epg = runCatching { fetchEpg(episode.date) }.getOrNull()
            start = start ?: epg?.st?.times(1000L)
            end = end ?: epg?.et?.times(1000L)
        }

        if (start != null && start <= now && now - start <= TIMESHIFT_WINDOW_MS) {
            val endMs = end ?: (start + 30 * 60 * 1000L)
            val urls = LIVE_URLS.map { "$it&begintimeabs=$start" }
            return PlaybackSource.Timeshift(urls = urls, startMs = start, endMs = endMs)
        }

        return PlaybackSource.Failed("该节目暂时无法播放")
    }

    suspend fun resolveVod(guid: String): PlaybackSource = withContext(Dispatchers.IO) {
        try {
            val body = get("https://vdn.apps.cntv.cn/api/getHttpVideoInfo.do?pid=$guid")
            val parsed = json.decodeFromString<VdnResponse>(body)
            val segments = parsed.segments.mapNotNull { segment ->
                val title = segment.title.replace("[视频]", "").trim()
                if (title.isBlank() || segment.start < 0L) return@mapNotNull null
                val end = if (segment.end > segment.start) segment.end else segment.start
                MediaSegment(title = title, startMs = segment.start, endMs = end)
            }
            val hls = parsed.hlsUrl?.takeIf { it.isNotBlank() }
            if (hls != null) {
                return@withContext PlaybackSource.Vod(listOf(hls), segments)
            }
            val chapters = parsed.video?.chapters
                ?.mapNotNull { chapter -> chapter.url.takeIf { it.isNotBlank() } }
                .orEmpty()
            if (chapters.isNotEmpty()) {
                PlaybackSource.Chapters(chapters, segments)
            } else {
                PlaybackSource.Failed("该节目暂时无法播放")
            }
        } catch (_: Throwable) {
            PlaybackSource.Failed("网络连接失败，请重试")
        }
    }

    fun liveUrls(): List<String> = LIVE_URLS

    private suspend fun fetchArchive(): List<ColumnItem> = withContext(Dispatchers.IO) {
        val all = mutableListOf<ColumnItem>()
        var firstPageError: Throwable? = null

        for (page in 1..2) {
            try {
                val url = "https://api.cntv.cn/NewVideo/getVideoListByColumn" +
                    "?id=$COLUMN_ID&n=40&sort=desc&p=$page&mode=0&serviceId=tvcctv"
                val body = get(url)
                val parsed = json.decodeFromString<ColumnResponse>(body)
                all += parsed.data?.list.orEmpty()
            } catch (t: Throwable) {
                if (page == 1) {
                    firstPageError = t
                    break
                }
            }
        }

        if (firstPageError != null || all.isEmpty()) {
            throw firstPageError ?: IllegalStateException("empty archive")
        }

        val cache = ArchiveCache(System.currentTimeMillis(), all)
        runCatching { writeText("archive.json", json.encodeToString(cache)) }
        all
    }

    private fun readArchiveCache(): List<ColumnItem>? {
        val file = File(cacheDir, "archive.json")
        if (!file.exists()) return null
        return runCatching {
            json.decodeFromString<ArchiveCache>(file.readText()).items
        }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private fun writeText(name: String, text: String) {
        runCatching {
            val file = File(cacheDir, name)
            file.parentFile?.mkdirs()
            file.writeText(text)
        }
    }

    private fun get(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Referer", "https://tv.cctv.com/")
            .header("Accept", "*/*")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            return response.body?.string() ?: throw IllegalStateException("empty body")
        }
    }

    @Serializable
    private data class ArchiveCache(
        val savedAt: Long,
        val items: List<ColumnItem>,
    )

    companion object {
        private const val COLUMN_ID = "TOPC1451528971114112"
        private const val TIMESHIFT_WINDOW_MS = 7L * 24 * 60 * 60 * 1000

        private const val USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/155.0.0.0 Safari/537.36"

        private val LIVE_URLS = listOf(
            "https://ldncctvwbcdbyte.volcfcdn.com/ldncctvwbcd/cdrmldcctv1_1/index.m3u8?b=200-2100",
            "https://ldncctvwbcdbd.a.bdydns.com/ldncctvwbcd/cdrmldcctv1_1/index.m3u8?b=200-2100",
        )
    }
}
