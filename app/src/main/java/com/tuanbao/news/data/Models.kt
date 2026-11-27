package com.tuanbao.news.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable
data class ColumnResponse(
    val data: ColumnData? = null,
)

@Serializable
data class ColumnData(
    val total: Int = 0,
    val list: List<ColumnItem> = emptyList(),
)

@Serializable
data class ColumnItem(
    val title: String = "",
    val guid: String = "",
    val time: String = "",
    val length: String = "",
    val image: String = "",
    val url: String = "",
    val brief: String = "",
)

@Serializable
data class EpgResponse(
    val cctv1: EpgChannel? = null,
)

@Serializable
data class EpgChannel(
    val program: List<EpgProgram> = emptyList(),
)

@Serializable
data class EpgProgram(
    val t: String = "",
    val st: Long = 0L,
    val et: Long = 0L,
    @SerialName("showTime") val showTime: String = "",
)

@Serializable
data class VdnResponse(
    @SerialName("hls_url") val hlsUrl: String? = null,
    val video: VdnVideo? = null,
    val segments: List<VdnSegment> = emptyList(),
)

@Serializable
data class VdnVideo(
    val totalLength: String = "",
    val chapters: List<VdnChapter> = emptyList(),
)

@Serializable
data class VdnChapter(
    val duration: String = "",
    val url: String = "",
)

@Serializable
data class VdnSegment(
    val start: Long = 0L,
    val end: Long = 0L,
    val title: String = "",
)

/** A jumpable official segment of the episode, in milliseconds from the start. */
data class MediaSegment(
    val title: String,
    val startMs: Long,
    val endMs: Long,
)

data class BriefItem(
    val number: Int,
    val title: String,
    val subItems: List<String> = emptyList(),
)

data class BriefEntry(
    val item: BriefItem,
    val segment: MediaSegment? = null,
)

/**
 * One daily episode of 新闻联播.
 *
 * [epgStartMs]/[epgEndMs] are only known for the current day when the home
 * screen loads, or after the EPG for that date has been fetched on demand.
 * Older archive entries rely on [guid] and the CCTV VOD API.
 */
data class Episode(
    val date: LocalDate,
    val title: String = "新闻联播",
    val guid: String? = null,
    val durationSec: Int = 0,
    val epgStartMs: Long? = null,
    val epgEndMs: Long? = null,
    val imageUrl: String? = null,
    val brief: String? = null,
)

enum class EpisodeState {
    LIVE,
    UPCOMING,
    REPLAY,
}

sealed interface PlaybackRequest {
    val episode: Episode

    data class Live(override val episode: Episode) : PlaybackRequest
    data class Replay(override val episode: Episode) : PlaybackRequest
}

sealed interface PlaybackSource {
    data class Live(val urls: List<String>) : PlaybackSource
    data class Timeshift(val urls: List<String>, val startMs: Long, val endMs: Long) : PlaybackSource
    data class Vod(
        val urls: List<String>,
        val segments: List<MediaSegment> = emptyList(),
    ) : PlaybackSource
    data class Chapters(
        val urls: List<String>,
        val segments: List<MediaSegment> = emptyList(),
    ) : PlaybackSource
    data class Failed(val message: String) : PlaybackSource
}
