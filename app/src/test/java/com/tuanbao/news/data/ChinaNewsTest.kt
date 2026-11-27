package com.tuanbao.news.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChinaNewsTest {

    private val xml = """
        <?xml version="1.0" encoding="utf-8"?>
        <rss version="2.0">
          <channel>
            <title>中新网时政新闻</title>
            <item>
              <title>多国驻华使节走进浙江舟山 探访渔业可持续发展经验</title>
              <link>https://www.chinanews.com.cn/gn/2026/11-21/10735801.shtml</link>
              <description>
                  中新网舟山11月21日电(鲍梦妮)11月17日至19日，来自智利、阿根廷、乌拉圭等8个国家的驻华使节走进浙江舟山，了解中国渔业可持续发展经验。
              </description>
              <pubDate>Sat, 21 Nov 2026 18:17:50 +0800</pubDate>
            </item>
            <item>
              <title>带 <b>HTML</b> 的标题</title>
              <link>https://www.chinanews.com.cn/gn/2026/11-21/10735802.shtml</link>
              <description>第一段 &amp; 第二段</description>
              <pubDate>Sat, 21 Nov 2026 18:10:00 +0800</pubDate>
            </item>
          </channel>
        </rss>
    """.trimIndent()

    @Test
    fun parsesRssItemsAndDates() {
        val items = RssParser.parse(xml)

        assertEquals(2, items.size)
        assertEquals("多国驻华使节走进浙江舟山 探访渔业可持续发展经验", items[0].title)
        assertEquals(
            "https://www.chinanews.com.cn/gn/2026/11-21/10735801.shtml",
            items[0].link,
        )
        assertTrue(items[0].summary.startsWith("中新网舟山"))
        assertTrue(items[0].publishedAtMs > 0L)
        assertEquals("带 HTML 的标题", items[1].title)
        assertEquals("第一段 & 第二段", items[1].summary)
    }

    @Test
    fun filterBlocksCrimeAndAccidentStories() {
        val crime = NewsItem(
            title = "最高检发布指导性案例 涉性侵害未成年人犯罪抗诉",
            link = "https://example.com/1",
            summary = "依法严惩性侵害未成年人犯罪",
        )
        val politics = NewsItem(
            title = "多国驻华使节走进浙江舟山 探访渔业可持续发展经验",
            link = "https://example.com/2",
            summary = "来自8个国家的驻华使节走进浙江舟山。",
        )

        assertFalse(NewsFilter.isAllowed(crime))
        assertTrue(NewsFilter.isAllowed(politics))
    }
}
