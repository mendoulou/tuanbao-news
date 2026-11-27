package com.tuanbao.news.data

/**
 * Parses CCTV's official "本期节目主要内容" text.
 *
 * The source text is a numbered list, for example:
 *
 * 本期节目主要内容：
 * 1.习近平会见印度尼西亚总统；
 * 2.习近平会见澳大利亚总理；
 * ...
 * 10.国内联播快讯：
 * （1）财政部成功在香港发行美元主权债券；
 * ...
 *
 * The parser keeps the official wording; it only removes numbering punctuation
 * and groups the 联播快讯 sub-items under their parent item.
 */
object BriefParser {

    private val numbered = Regex("^(\\d{1,2})[.、]\\s*(.*)$")
    private val subItem = Regex("^[（(]\\s*\\d+\\s*[）)]\\s*.*$")

    fun parse(brief: String?): List<BriefItem> {
        if (brief.isNullOrBlank()) return emptyList()

        val lines = brief
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split('\n')
            .map { it.trim().trim('　', ' ') }
            .filter { it.isNotEmpty() }

        val items = mutableListOf<MutableBrief>()
        var current: MutableBrief? = null

        for (line in lines) {
            when {
                line.startsWith("本期节目主要内容") -> Unit
                line.startsWith("（《新闻联播》") || line.startsWith("(《新闻联播》") -> Unit
                line.startsWith("（") || line.startsWith("(") -> {
                    if (subItem.matches(line)) {
                        current?.subItems?.add(line)
                    }
                }
                else -> {
                    val match = numbered.find(line)
                    if (match != null) {
                        val number = match.groupValues[1].toIntOrNull() ?: (items.size + 1)
                        val title = match.groupValues[2]
                            .trim()
                            .trimEnd('；', ';', '：', ':')
                            .trim()
                        if (title.isNotEmpty()) {
                            current = MutableBrief(number, title)
                            items.add(current)
                        }
                    } else if (current != null) {
                        // A very long heading can wrap to the next line.
                        current.title = (current.title + line).trim()
                    }
                }
            }
        }

        return items.map { BriefItem(it.number, it.title, it.subItems.toList()) }
    }

    /**
     * Attaches VDN segment timestamps to the official brief. Titles are matched
     * first; when the two lists have the same length, their order is the
     * fallback. Items without a segment remain readable but not jumpable.
     */
    fun pair(items: List<BriefItem>, segments: List<MediaSegment>): List<BriefEntry> {
        if (items.isEmpty()) return emptyList()
        val used = mutableSetOf<Int>()

        return items.mapIndexed { index, item ->
            val normalizedTitle = normalize(item.title)
            var matched = segments.indices.firstOrNull { segmentIndex ->
                if (segmentIndex in used) return@firstOrNull false
                val segmentTitle = normalize(segments[segmentIndex].title)
                segmentTitle == normalizedTitle ||
                    segmentTitle.contains(normalizedTitle) ||
                    normalizedTitle.contains(segmentTitle)
            }

            if (matched == null && segments.size == items.size && index < segments.size && index !in used) {
                matched = index
            }

            if (matched != null) used.add(matched)
            BriefEntry(item = item, segment = matched?.let { segments[it] })
        }
    }

    private fun normalize(value: String): String {
        return value
            .replace("[视频]", "")
            .replace("[音频]", "")
            .replace(Regex("[\\s\\u3000]"), "")
            .replace(Regex("[，。；：、！？,.!?;:\"'“”‘’《》<>()（）\\[\\]]"), "")
    }

    private class MutableBrief(
        val number: Int,
        var title: String,
        val subItems: MutableList<String> = mutableListOf(),
    )
}
