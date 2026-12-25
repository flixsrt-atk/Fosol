package com.example

import com.example.data.feed.AgriFeedRepository
import com.example.data.feed.AgriFeedUiState
import com.example.data.feed.FeedArticle
import com.example.data.feed.FeedCategory
import com.example.data.weather.WeatherReport
import com.example.data.weather.WeatherRiskLevel
import com.example.i18n.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AgriFeedParserTest {

    @Test
    fun `parseRssFeed extracts headline source date image and cleans html summary`() {
        val sampleXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/">
              <channel>
                <title>Google News</title>
                <item>
                  <title>BRRI Releases Salt-Tolerant Rice119 Yielding High - BD Agri News</title>
                  <link>https://example.com/news/rice-119</link>
                  <pubDate>Mon, 23 Dec 2026 08:00:00 GMT</pubDate>
                  <source url="https://example.com">BD Agri News</source>
                  <media:content url="https://example.com/images/rice119.jpg" medium="image" />
                  <description>&lt;p&gt;New coastal variety matures in 115 days &amp;amp; boosts yield.&lt;/p&gt;</description>
                </item>
                <item>
                  <title>Organic Bio-Pesticides Expanding Across Haor Districts - AgriTech BD</title>
                  <link>https://example.com/news/ipm-haor</link>
                  <pubDate>Mon, 23 Dec 2026 06:00:00 GMT</pubDate>
                  <description>&lt;img src=&quot;https://example.com/img/spray.png&quot; /&gt; Farmers adopt smart IPM sprayers.</description>
                </item>
                <item>
                  <title>Heavy Fog Warning Raises Late Blight Risk in Rangpur - Crop Watch</title>
                  <link>https://example.com/news/blight-rangpur</link>
                  <pubDate>Mon, 23 Dec 2026 05:00:00 GMT</pubDate>
                  <description>Potato growers urged to inspect leaves early morning.</description>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val items = AgriFeedRepository.parseRssFeed(
            xml = sampleXml,
            defaultCategory = FeedCategory.BANGLADESH_AGRI,
            maxItems = 10,
            fallbackTimeMs = 1_700_000_000_000L
        )

        assertEquals(3, items.size)

        val first = items[0]
        assertEquals("BRRI Releases Salt-Tolerant Rice119 Yielding High", first.title)
        assertEquals("BD Agri News", first.sourceName)
        assertEquals("https://example.com/images/rice119.jpg", first.imageUrl)
        assertEquals("New coastal variety matures in 115 days & boosts yield.", first.summary)
        assertEquals(FeedCategory.BANGLADESH_AGRI, first.category)

        val second = items[1]
        assertEquals(FeedCategory.PESTICIDE_TECH, second.category)
        assertEquals("https://example.com/img/spray.png", second.imageUrl)
        assertEquals("Farmers adopt smart IPM sprayers.", second.summary)

        val third = items[2]
        assertEquals(FeedCategory.CROP_RISKS, third.category)
        assertTrue(third.isRiskAlert)
    }

    @Test
    fun `buildRiskBannerFromWeather returns banner for fog blight and null for low calm weather`() {
        val calm = WeatherReport(
            locationLabel = "Dhaka",
            latitude = 23.8,
            longitude = 90.4,
            temperatureC = 26.0,
            humidityPercent = 58,
            windSpeedMs = 2.0,
            precipitationMm = 0.0,
            symbolCode = "clearsky_day",
            riskLevel = WeatherRiskLevel.LOW,
            spraySuitable = true,
            fetchedAtEpochMs = 1_700_000_000_000L
        )
        assertNull(AgriFeedRepository.buildRiskBannerFromWeather(calm, AppLanguage.ENGLISH))

        val fogRisk = calm.copy(
            locationLabel = "Rangpur",
            temperatureC = 17.0,
            humidityPercent = 91,
            riskLevel = WeatherRiskLevel.HIGH
        )
        val banner = AgriFeedRepository.buildRiskBannerFromWeather(fogRisk, AppLanguage.ENGLISH)
        assertNotNull(banner)
        assertEquals(WeatherRiskLevel.HIGH, banner?.riskLevel)
        assertTrue(banner?.title?.contains("Rangpur") == true)
        assertTrue(banner?.title?.contains("Risk Alert") == true)
    }

    @Test
    fun `unreadCount and filtering honor category search and saved flags`() {
        val a1 = FeedArticle(
            id = "id_1",
            title = "Salt-tolerant paddy launched",
            summary = "Coastal rice news",
            sourceName = "BD Agri",
            publishedAtEpochMs = 3000L,
            url = "https://example.com/1",
            imageUrl = null,
            category = FeedCategory.BANGLADESH_AGRI
        )
        val a2 = FeedArticle(
            id = "id_2",
            title = "IPM Bio-pesticide guide",
            summary = "Eco sprayer",
            sourceName = "Tech BD",
            publishedAtEpochMs = 2000L,
            url = "https://example.com/2",
            imageUrl = null,
            category = FeedCategory.PESTICIDE_TECH
        )
        val a3 = FeedArticle(
            id = "id_3",
            title = "Late blight fog warning",
            summary = "Northern BD risk",
            sourceName = "Crop Watch",
            publishedAtEpochMs = 1000L,
            url = "https://example.com/3",
            imageUrl = null,
            category = FeedCategory.CROP_RISKS,
            isRiskAlert = true
        )

        val state = AgriFeedUiState(
            articles = listOf(a1, a2, a3),
            seenIds = setOf("id_1"),
            bookmarkedIds = setOf("id_2")
        )
        assertEquals(2, state.unreadCount)
        assertEquals(3, state.filteredArticles.size)
        assertEquals(listOf(a3), state.copy(selectedCategory = FeedCategory.CROP_RISKS).filteredArticles)
        assertEquals(listOf(a2), state.copy(savedOnly = true).filteredArticles)
        assertEquals(listOf(a1), state.copy(searchQuery = "coastal").filteredArticles)
    }
}
