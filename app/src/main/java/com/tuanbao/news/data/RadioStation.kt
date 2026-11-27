package com.tuanbao.news.data

data class RadioSlot(
    val time: String,
    val title: String,
    val note: String,
)

/**
 * A live radio station shown in the 广播 tab.
 *
 * [streamUrl] is used directly when it is a stable public URL. Some stations
 * (FM105.5) are resolved shortly before playback through their public
 * aggregator / 云听 redirect so the signed URL is always fresh.
 */
data class RadioStation(
    val id: String,
    val name: String,
    val shortName: String,
    val broadcaster: String,
    val subtitle: String,
    val streamUrl: String?,
    val streamSource: String,
    val description: String,
    val discLine: String,
    val scheduleUrl: String? = null,
    val slots: List<RadioSlot> = emptyList(),
)

object RadioCatalog {
    val chinaVoice = RadioStation(
        id = "cnr",
        name = "中国之声",
        shortName = "中国之声",
        broadcaster = "中央广播电视总台",
        subtitle = "中央广播电视总台 · 新闻广播",
        streamUrl = "https://ngcdn001.cnr.cn/live/zgzs/index.m3u8",
        streamSource = "央广网",
        description = "24 小时新闻广播，滚动播报国内外新闻。",
        discLine = "CNR · VOICE OF CHINA",
        scheduleUrl = "https://www.cnr.cn/jmb/erji/zgzs.html",
        slots = listOf(
            RadioSlot("06:30", "新闻和报纸摘要", "直播 · 30 分钟"),
            RadioSlot("18:30", "全国新闻联播", "直播 · 30 分钟"),
            RadioSlot("21:00", "央广夜新闻", "直播 · 3 小时"),
        ),
    )

    val fm1055 = RadioStation(
        id = "fm1055",
        name = "陕西青少广播",
        shortName = "FM105.5",
        broadcaster = "陕西广播电视台",
        subtitle = "陕西广播电视台 · 青少广播",
        streamUrl = null,
        streamSource = "云听",
        description = "FM105.5 陕西青少广播，面向青少年的资讯与音乐电台。",
        discLine = "MY FM 105.5",
        scheduleUrl = "https://yunfm.com/fm406.html",
    )

    val all = listOf(chinaVoice, fm1055)
}
