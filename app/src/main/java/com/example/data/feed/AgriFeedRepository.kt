package com.example.data.feed

import android.content.Context
import android.util.Log
import com.example.data.weather.WeatherReport
import com.example.data.weather.WeatherRiskLevel
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.StringReader
import java.net.URI
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class FeedFetchResult(
    val articles: List<FeedArticle>,
    val fromCache: Boolean,
    val fetchedAtEpochMs: Long,
    val errorMessage: String? = null
)

class AgriFeedRepository(
    context: Context? = null,
    httpClient: OkHttpClient? = null,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private val appContext: Context? = context?.applicationContext
    private val client: OkHttpClient by lazy {
        httpClient ?: OkHttpClient.Builder()
            .followRedirects(true)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    suspend fun loadFeed(
        language: AppLanguage,
        forceRefresh: Boolean = false
    ): FeedFetchResult = withContext(Dispatchers.IO) {
        val cached = readCache(language)
        val now = clockMs()
        if (!forceRefresh && cached != null && cached.articles.isNotEmpty() &&
            now - cached.fetchedAtEpochMs < CACHE_TTL_MS
        ) {
            return@withContext cached
        }

        val fetchedArticles = try {
            coroutineScope {
                FeedCategory.contentCategories.map { category ->
                    async {
                        fetchCategoryRss(category, language)
                    }
                }.awaitAll().flatten()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Failed fetching live Agri Feed", e)
            emptyList()
        }

        val deduped = deduplicateAndSort(fetchedArticles)
        if (deduped.isNotEmpty()) {
            writeCache(language, deduped, now)
            return@withContext FeedFetchResult(
                articles = deduped,
                fromCache = false,
                fetchedAtEpochMs = now,
                errorMessage = null
            )
        }

        if (cached != null && cached.articles.isNotEmpty()) {
            return@withContext cached.copy(fromCache = true, errorMessage = null)
        }

        val strings = stringsFor(language)
        FeedFetchResult(
            articles = emptyList(),
            fromCache = false,
            fetchedAtEpochMs = 0L,
            errorMessage = strings.feedLoadErrorMessage
        )
    }

    private fun fetchCategoryRss(category: FeedCategory, language: AppLanguage): List<FeedArticle> {
        val url = buildGoogleNewsRssUrl(category, language)
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/rss+xml, application/xml, text/xml;q=0.9, */*;q=0.8")
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "RSS HTTP ${response.code} for $category")
                    return emptyList()
                }
                val xml = response.body?.string().orEmpty()
                if (xml.isBlank()) return emptyList()
                parseRssFeed(
                    xml = xml,
                    defaultCategory = category,
                    maxItems = MAX_ITEMS_PER_CATEGORY,
                    fallbackTimeMs = clockMs()
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "RSS fetch failed for $category: ${e.message}")
            emptyList()
        }
    }

    private fun cacheFile(language: AppLanguage): File? {
        val dir = appContext?.filesDir ?: return null
        return File(dir, "agri_feed_cache_${language.code}.json")
    }

    private fun readCache(language: AppLanguage): FeedFetchResult? {
        val file = cacheFile(language) ?: return null
        if (!file.exists()) return null
        return try {
            val root = JSONObject(file.readText())
            val fetchedAt = root.optLong("fetchedAtEpochMs", 0L)
            val arr = root.optJSONArray("articles") ?: JSONArray()
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val title = obj.optString("title")
                    val url = obj.optString("url")
                    if (id.isBlank() || title.isBlank() || url.isBlank()) continue
                    add(
                        FeedArticle(
                            id = id,
                            title = title,
                            summary = obj.optString("summary"),
                            sourceName = obj.optString("sourceName"),
                            publishedAtEpochMs = obj.optLong("publishedAtEpochMs", 0L),
                            url = url,
                            imageUrl = obj.optString("imageUrl").takeIf { it.isNotBlank() },
                            category = FeedCategory.fromWireName(obj.optString("category")),
                            isRiskAlert = obj.optBoolean("isRiskAlert", false)
                        )
                    )
                }
            }
            FeedFetchResult(
                articles = list,
                fromCache = true,
                fetchedAtEpochMs = fetchedAt
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed reading Agri Feed cache", e)
            null
        }
    }

    private fun writeCache(language: AppLanguage, articles: List<FeedArticle>, fetchedAtMs: Long) {
        val file = cacheFile(language) ?: return
        try {
            val arr = JSONArray()
            articles.forEach { a ->
                arr.put(
                    JSONObject().apply {
                        put("id", a.id)
                        put("title", a.title)
                        put("summary", a.summary)
                        put("sourceName", a.sourceName)
                        put("publishedAtEpochMs", a.publishedAtEpochMs)
                        put("url", a.url)
                        put("imageUrl", a.imageUrl.orEmpty())
                        put("category", a.category.wireName)
                        put("isRiskAlert", a.isRiskAlert)
                    }
                )
            }
            val root = JSONObject().apply {
                put("fetchedAtEpochMs", fetchedAtMs)
                put("articles", arr)
            }
            file.writeText(root.toString())
        } catch (e: Exception) {
            Log.w(TAG, "Failed writing Agri Feed cache", e)
        }
    }

    companion object {
        private const val TAG = "AgriFeedRepository"
        private const val USER_AGENT = "HealthyCropping/1.1 (Android Agri Feed)"
        private const val MAX_ITEMS_PER_CATEGORY = 8
        const val CACHE_TTL_MS = 30L * 60L * 1000L

        fun buildGoogleNewsRssUrl(category: FeedCategory, language: AppLanguage): String {
            val (query, hl, gl, ceid) = when (language) {
                AppLanguage.BANGLA -> when (category) {
                    FeedCategory.PESTICIDE_TECH -> Quad(
                        "কীটনাশক OR বালাইনাশক OR কৃষি প্রযুক্তি বাংলাদেশ",
                        "bn", "BD", "BD:bn"
                    )
                    FeedCategory.CROP_RISKS -> Quad(
                        "ফসলের রোগ OR ব্লাইট OR আবহাওয়া সতর্কতা বাংলাদেশ",
                        "bn", "BD", "BD:bn"
                    )
                    else -> Quad(
                        "বাংলাদেশ কৃষি ধান ফসল ব্রি",
                        "bn", "BD", "BD:bn"
                    )
                }
                AppLanguage.ENGLISH -> when (category) {
                    FeedCategory.PESTICIDE_TECH -> Quad(
                        "biopesticide OR \"smart farming\" OR IPM pesticide technology agriculture",
                        "en-US", "BD", "BD:en"
                    )
                    FeedCategory.CROP_RISKS -> Quad(
                        "Bangladesh crop disease OR blight OR fog weather risk farmers",
                        "en-US", "BD", "BD:en"
                    )
                    else -> Quad(
                        "Bangladesh agriculture rice BRRI farmers yield",
                        "en-US", "BD", "BD:en"
                    )
                }
            }
            val encodedQuery = URLEncoder.encode(query, Charsets.UTF_8.name())
            return "https://news.google.com/rss/search?q=$encodedQuery&hl=$hl&gl=$gl&ceid=$ceid"
        }

        fun parseRssFeed(
            xml: String,
            defaultCategory: FeedCategory,
            maxItems: Int = MAX_ITEMS_PER_CATEGORY,
            fallbackTimeMs: Long = System.currentTimeMillis()
        ): List<FeedArticle> {
            if (xml.isBlank()) return emptyList()
            val items = mutableListOf<FeedArticle>()
            try {
                val factory = XmlPullParserFactory.newInstance().apply {
                    isNamespaceAware = false
                }
                val parser = factory.newPullParser()
                parser.setInput(StringReader(xml))

                var insideItem = false
                var currentTag = ""
                var rawTitle = ""
                var rawLink = ""
                var rawDesc = ""
                var rawPubDate = ""
                var rawSource = ""
                var rawImageUrl: String? = null

                var eventType = parser.eventType
                while (eventType != XmlPullParser.END_DOCUMENT && items.size < maxItems) {
                    when (eventType) {
                        XmlPullParser.START_TAG -> {
                            val name = parser.name.orEmpty().lowercase(Locale.US)
                            if (name == "item") {
                                insideItem = true
                                rawTitle = ""
                                rawLink = ""
                                rawDesc = ""
                                rawPubDate = ""
                                rawSource = ""
                                rawImageUrl = null
                            } else if (insideItem) {
                                currentTag = name
                                if (name == "media:content" || name == "media:thumbnail" || name == "enclosure") {
                                    val candidate = parser.getAttributeValue(null, "url")
                                    val type = parser.getAttributeValue(null, "type").orEmpty()
                                    if (!candidate.isNullOrBlank() &&
                                        isValidHttpUrl(candidate) &&
                                        (name != "enclosure" || type.startsWith("image/"))
                                    ) {
                                        rawImageUrl = rawImageUrl ?: candidate
                                    }
                                }
                            }
                        }

                        XmlPullParser.TEXT -> {
                            if (insideItem && currentTag.isNotEmpty()) {
                                val text = parser.text.orEmpty()
                                when (currentTag) {
                                    "title" -> rawTitle += text
                                    "link" -> rawLink += text
                                    "description" -> rawDesc += text
                                    "pubdate" -> rawPubDate += text
                                    "source" -> rawSource += text
                                }
                            }
                        }

                        XmlPullParser.END_TAG -> {
                            val name = parser.name.orEmpty().lowercase(Locale.US)
                            if (name == "item" && insideItem) {
                                val cleanedLink = rawLink.trim()
                                val (cleanTitle, suffixSource) = splitTitleAndSource(
                                    decodeHtmlEntities(rawTitle.trim())
                                )
                                val source = decodeHtmlEntities(rawSource.trim())
                                    .ifBlank { suffixSource }
                                    .ifBlank { extractHostLabel(cleanedLink) }

                                if (cleanTitle.isNotBlank() && isValidHttpUrl(cleanedLink)) {
                                    val extractedImg = rawImageUrl ?: extractImageUrlFromHtml(rawDesc)
                                    val cleanSummary = cleanDescriptionSummary(
                                        rawHtml = rawDesc,
                                        title = cleanTitle,
                                        sourceName = source
                                    )
                                    val publishedMs = parseRssDate(rawPubDate.trim(), fallbackTimeMs)
                                    val resolvedCategory = classifyCategory(
                                        title = cleanTitle,
                                        summary = cleanSummary,
                                        fallback = defaultCategory
                                    )
                                    items.add(
                                        FeedArticle(
                                            id = stableArticleId(cleanedLink, cleanTitle),
                                            title = cleanTitle,
                                            summary = cleanSummary,
                                            sourceName = source,
                                            publishedAtEpochMs = publishedMs,
                                            url = cleanedLink,
                                            imageUrl = extractedImg,
                                            category = resolvedCategory,
                                            isRiskAlert = resolvedCategory == FeedCategory.CROP_RISKS
                                        )
                                    )
                                }
                                insideItem = false
                                currentTag = ""
                            } else if (insideItem && name == currentTag) {
                                currentTag = ""
                            }
                        }
                    }
                    eventType = parser.next()
                }
            } catch (e: Exception) {
                Log.w(TAG, "XML parsing error on RSS feed", e)
            }
            return items
        }

        fun deduplicateAndSort(articles: List<FeedArticle>): List<FeedArticle> {
            val seenKeys = mutableSetOf<String>()
            return articles
                .sortedByDescending { it.publishedAtEpochMs }
                .filter { article ->
                    val normTitle = article.title.lowercase(Locale.ROOT)
                        .replace(Regex("""[^\p{L}\p{N}]+"""), " ")
                        .trim()
                    val key = "$normTitle"
                    if (key.isBlank() || !seenKeys.add(key)) {
                        false
                    } else {
                        true
                    }
                }
        }

        fun buildRiskBannerFromWeather(
            report: WeatherReport?,
            language: AppLanguage
        ): FeedRiskBanner? {
            if (report == null) return null
            val hasWeatherRisk = report.riskLevel == WeatherRiskLevel.HIGH ||
                report.riskLevel == WeatherRiskLevel.MODERATE ||
                report.humidityPercent >= 82 ||
                report.precipitationMm >= 5.0 ||
                report.windSpeedMs >= 5.0
            if (!hasWeatherRisk) return null

            val strings = stringsFor(language)
            val loc = report.locationLabel.ifBlank {
                if (language == AppLanguage.BANGLA) "আপনার এলাকা" else "your area"
            }
            val effectiveLevel = when {
                report.riskLevel == WeatherRiskLevel.HIGH ||
                    report.humidityPercent >= 88 ||
                    report.precipitationMm >= 10.0 ||
                    report.windSpeedMs >= 8.0 -> WeatherRiskLevel.HIGH
                else -> WeatherRiskLevel.MODERATE
            }
            val reason = when {
                report.precipitationMm >= 5.0 -> String.format(
                    strings.feedRiskRainReasonFmt,
                    report.precipitationMm
                )
                report.humidityPercent >= 82 && report.temperatureC <= 22.0 ->
                    strings.feedRiskFogBlightReason
                report.humidityPercent >= 82 -> String.format(
                    strings.feedRiskHumidityReasonFmt,
                    report.humidityPercent
                )
                report.windSpeedMs >= 5.0 -> String.format(
                    strings.feedRiskWindReasonFmt,
                    report.windSpeedMs
                )
                else -> strings.weatherAlertBodyHint
            }
            val title = String.format(strings.feedRiskBannerTitleFmt, reason, loc)
            val detail = String.format(
                strings.feedRiskBannerDetailFmt,
                report.temperatureC.roundToInt(),
                report.humidityPercent,
                report.precipitationMm
            )
            val stableId = "weather_${effectiveLevel.name}_${loc.lowercase(Locale.ROOT).trim()}"
            return FeedRiskBanner(
                id = stableId,
                title = title,
                locationLabel = loc,
                detail = detail,
                riskLevel = effectiveLevel,
                humidityPercent = report.humidityPercent,
                precipitationMm = report.precipitationMm,
                windSpeedMs = report.windSpeedMs
            )
        }

        fun splitTitleAndSource(rawTitle: String): Pair<String, String> {
            val cleaned = rawTitle.replace(Regex("""\s+"""), " ").trim()
            val dashIndex = cleaned.lastIndexOf(" - ")
            return if (dashIndex > 12 && dashIndex < cleaned.length - 4) {
                val headline = cleaned.substring(0, dashIndex).trim()
                val source = cleaned.substring(dashIndex + 3).trim()
                headline to source
            } else {
                cleaned to ""
            }
        }

        fun cleanDescriptionSummary(rawHtml: String, title: String, sourceName: String): String {
            if (rawHtml.isBlank()) return ""
            val stripped = rawHtml
                .replace(Regex("""<script[\s\S]*?</script>""", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("""<style[\s\S]*?</style>""", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("""<[^>]+>"""), " ")
            val decoded = decodeHtmlEntities(stripped)
                .replace(Regex("""\s+"""), " ")
                .trim()
            if (decoded.isBlank()) return ""
            val normalizedTitle = title.lowercase(Locale.ROOT).take(32)
            var candidate = decoded
            if (sourceName.isNotBlank() && candidate.endsWith(sourceName)) {
                candidate = candidate.removeSuffix(sourceName).trim()
            }
            if (candidate.lowercase(Locale.ROOT).startsWith(normalizedTitle) &&
                candidate.length <= title.length + sourceName.length + 12
            ) {
                return ""
            }
            return if (candidate.length > 160) {
                candidate.take(157).trimEnd() + "…"
            } else {
                candidate
            }
        }

        fun extractImageUrlFromHtml(html: String): String? {
            if (html.isBlank()) return null
            val match = Regex("""<img[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(html) ?: return null
            val url = decodeHtmlEntities(match.groupValues[1].trim())
            return url.takeIf { isValidHttpUrl(it) }
        }

        fun classifyCategory(
            title: String,
            summary: String,
            fallback: FeedCategory
        ): FeedCategory {
            val text = "$title $summary".lowercase(Locale.ROOT)
            val riskKeywords = listOf(
                "risk", "alert", "blight", "blast", "outbreak", "disease", "flood",
                "drought", "cyclone", "fog", "warning", "fungus", "rot", "pest attack",
                "রোগ", "ব্লাইট", "ব্লাস্ট", "সতর্কতা", "ঝুঁকি", "বন্যা", "খরা", "ঘূর্ণিঝড়", "কুয়াশা", "পচন", "ধসা"
            )
            val techKeywords = listOf(
                "pesticide", "biopesticide", "bio-pesticide", "ipm", "sprayer", "drone",
                "fungicide", "insecticide", "herbicide", "organic spray", "agritech", "smart farm",
                "কীটনাশক", "বালাইনাশক", "ছত্রাকনাশক", "স্প্রে", "ড্রোন", "প্রযুক্তি", "জৈব", "আইপিএম"
            )
            return when {
                riskKeywords.any { text.contains(it) } -> FeedCategory.CROP_RISKS
                techKeywords.any { text.contains(it) } -> FeedCategory.PESTICIDE_TECH
                else -> fallback
            }
        }

        fun parseRssDate(raw: String, fallbackMs: Long): Long {
            if (raw.isBlank()) return fallbackMs
            val patterns = listOf(
                "EEE, dd MMM yyyy HH:mm:ss zzz",
                "EEE, dd MMM yyyy HH:mm:ss Z",
                "dd MMM yyyy HH:mm:ss Z",
                "yyyy-MM-dd'T'HH:mm:ss'Z'"
            )
            for (pattern in patterns) {
                try {
                    val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("GMT")
                    }
                    val parsed = sdf.parse(raw)
                    if (parsed != null) return parsed.time
                } catch (_: Exception) {
                    // Try next pattern
                }
            }
            return fallbackMs
        }

        fun decodeHtmlEntities(input: String): String {
            if (!input.contains('&')) return input
            return input
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .replace("&nbsp;", " ")
                .replace("&#8217;", "'")
                .replace("&#8216;", "'")
                .replace("&#8220;", "\"")
                .replace("&#8221;", "\"")
                .replace("&#8211;", "-")
                .replace("&#8212;", "-")
                .replace("\u2013", "-")
                .replace("\u2014", "-")
        }

        fun isValidHttpUrl(url: String): Boolean {
            return try {
                val uri = URI(url)
                val scheme = uri.scheme?.lowercase(Locale.US)
                (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
            } catch (_: Exception) {
                false
            }
        }

        private fun extractHostLabel(url: String): String = try {
            URI(url).host.orEmpty().removePrefix("www.").ifBlank { "Agri News" }
        } catch (_: Exception) {
            "Agri News"
        }

        private fun stableArticleId(url: String, title: String): String {
            val md = MessageDigest.getInstance("SHA-256")
            val digest = md.digest("$url|$title".toByteArray(Charsets.UTF_8))
            return digest.take(10).joinToString("") { "%02x".format(it) }
        }

        private data class Quad(
            val query: String,
            val hl: String,
            val gl: String,
            val ceid: String
        )
    }
}
