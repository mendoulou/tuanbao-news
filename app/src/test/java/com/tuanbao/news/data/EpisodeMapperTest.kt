package com.tuanbao.news.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate

class EpisodeMapperTest {

    private val today: LocalDate = LocalDate.of(2026, 11, 20)

    private fun item(
        date: String,
        time: String,
        guid: String,
        length: String = "00:30:00",
    ): ColumnItem = ColumnItem(
        title = "《新闻联播》 ${date.replace("-", "")} $time",
        guid = guid,
        time = "$date $time:00",
        length = length,
    )

    @Test
    fun prefers1900Over2100() {
        val items = listOf(
            item("2026-11-20", "21:00", "late"),
            item("2026-11-20", "19:00", "main"),
            item("2026-11-19", "21:00", "prev"),
        )

        val episodes = EpisodeMapper.fromArchive(items, today, null)

        assertEquals("main", episodes.first { it.date == today }.guid)
        assertEquals(2, episodes.size)
    }

    @Test
    fun addsTodayFromEpgWhenArchiveMissing() {
        val epg = EpgProgram(
            t = "新闻联播",
            st = 1795172400,
            et = 1795174720,
            showTime = "19:00",
        )
        val items = listOf(item("2026-11-19", "21:00", "prev"))

        val episodes = EpisodeMapper.fromArchive(items, today, epg)
        val todayEpisode = episodes.first { it.date == today }

        assertEquals(1795172400000L, todayEpisode.epgStartMs)
        assertEquals(1795174720000L, todayEpisode.epgEndMs)
        assertNotNull(episodes.firstOrNull { it.date == LocalDate.of(2026, 11, 19) })
    }

    @Test
    fun limitsToThirtyDaysAndSortsDescending() {
        val items = (0 until 40).map { index ->
            val date = today.minusDays(index.toLong())
            item(date.toString(), "19:00", "g$index")
        }

        val episodes = EpisodeMapper.fromArchive(items, today, null)

        assertEquals(30, episodes.size)
        assertEquals(today, episodes.first().date)
        assertEquals(today.minusDays(29), episodes.last().date)
    }
}
