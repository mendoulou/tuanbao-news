package com.tuanbao.news.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BriefParserTest {

    private val sample = """
        本期节目主要内容：
        1.习近平会见印度尼西亚总统；
        2.习近平会见澳大利亚总理；
        3.习近平会见新加坡总理；
        4.习近平会见泰国总理；
        5.习近平会见马来西亚总理；
        6.李强同澳大利亚总理举行第十一轮中澳总理年度会晤；
        7.赵乐际会见澳大利亚总理；
        8.丁薛祥将访问新加坡并主持中新双边合作机制会议；
        9.第三届兰花奖颁奖典礼在京举行；
        10.国内联播快讯：
        （1）财政部成功在香港发行美元主权债券；
        （2）中国147项可持续发展指标接近或实现2030年目标；
        （3）我国发现距今39.5亿年亚洲最古老岩石；
        （4）《高端访谈》今晚播出对秘鲁总统藤森庆子的专访；
        11.推动亚太合作迈出新步伐 开创新局面——国际社会高度评价习近平主席重要讲话；
        12.国际人士表示中俄美元首会晤为世界和平与稳定注入信心和动力；
        13.国际联播快讯：
        （1）日本民众集会反对高市政府扩军修宪动向；
        （2）也门胡塞武装称打击沙特境内多地目标；
        （3）巴称加沙地带多地遭以军袭击致人员伤亡。
        （《新闻联播》 20261120 19:00）
    """.trimIndent()

    @Test
    fun parsesTopLevelItemsAndSubItems() {
        val items = BriefParser.parse(sample)

        assertEquals(13, items.size)
        assertEquals("习近平会见印度尼西亚总统", items.first().title)
        assertEquals(10, items[9].number)
        assertEquals(4, items[9].subItems.size)
        assertTrue(items[9].subItems.first().contains("财政部"))
        assertEquals(3, items[12].subItems.size)
        assertTrue(items.none { it.title.contains("新闻联播》 20261120") })
    }

    @Test
    fun pairsOfficialSegmentsByTitle() {
        val items = BriefParser.parse(sample)
        val segments = listOf(
            MediaSegment("习近平会见印度尼西亚总统", 69_840L, 293_240L),
            MediaSegment("习近平会见澳大利亚总理", 294_200L, 485_200L),
            MediaSegment("国内联播快讯", 1_329_920L, 1_415_320L),
        )

        val entries = BriefParser.pair(items, segments)

        assertEquals(13, entries.size)
        assertNotNull(entries[0].segment)
        assertEquals(69_840L, entries[0].segment?.startMs)
        assertNotNull(entries[1].segment)
        assertEquals(294_200L, entries[1].segment?.startMs)
        assertNotNull(entries[9].segment)
        assertEquals(1_329_920L, entries[9].segment?.startMs)
        assertNull(entries[2].segment)
    }

    @Test
    fun fallsBackToOrderWhenCountsMatch() {
        val items = BriefParser.parse(
            """
                1.第一条；
                2.第二条；
            """.trimIndent(),
        )
        val segments = listOf(
            MediaSegment("完全不同的标题一", 10_000L, 20_000L),
            MediaSegment("完全不同的标题二", 30_000L, 40_000L),
        )

        val entries = BriefParser.pair(items, segments)

        assertEquals(10_000L, entries[0].segment?.startMs)
        assertEquals(30_000L, entries[1].segment?.startMs)
    }

    @Test
    fun emptyBriefReturnsEmptyList() {
        assertTrue(BriefParser.parse(null).isEmpty())
        assertTrue(BriefParser.parse("").isEmpty())
        assertTrue(BriefParser.parse("没有编号的简介").isEmpty())
    }
}
