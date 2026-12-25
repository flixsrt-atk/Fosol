package com.example.data.feed

import androidx.compose.runtime.Immutable
import com.example.data.weather.WeatherRiskLevel

enum class FeedCategory(val wireName: String) {
    FOR_YOU("for_you"),
    BANGLADESH_AGRI("bd_agri"),
    PESTICIDE_TECH("pesticide_tech"),
    CROP_RISKS("crop_risks");

    companion object {
        fun fromWireName(raw: String?): FeedCategory =
            entries.firstOrNull { it.wireName == raw } ?: BANGLADESH_AGRI

        val contentCategories: List<FeedCategory> = listOf(
            BANGLADESH_AGRI,
            PESTICIDE_TECH,
            CROP_RISKS
        )
    }
}

@Immutable
data class FeedArticle(
    val id: String,
    val title: String,
    val summary: String,
    val sourceName: String,
    val publishedAtEpochMs: Long,
    val url: String,
    val imageUrl: String?,
    val category: FeedCategory,
    val isRiskAlert: Boolean = false
)

@Immutable
data class FeedRiskBanner(
    val id: String,
    val title: String,
    val locationLabel: String,
    val detail: String,
    val riskLevel: WeatherRiskLevel,
    val humidityPercent: Int,
    val precipitationMm: Double,
    val windSpeedMs: Double
)

@Immutable
data class AgriFeedUiState(
    val articles: List<FeedArticle> = emptyList(),
    val selectedCategory: FeedCategory = FeedCategory.FOR_YOU,
    val searchQuery: String = "",
    val savedOnly: Boolean = false,
    val likedIds: Set<String> = emptySet(),
    val bookmarkedIds: Set<String> = emptySet(),
    val seenIds: Set<String> = emptySet(),
    val riskBanner: FeedRiskBanner? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isFromCache: Boolean = false,
    val lastUpdatedEpochMs: Long = 0L,
    val errorMessage: String? = null
) {
    val unreadCount: Int
        get() = articles.count { it.id !in seenIds }.coerceAtMost(99)

    val filteredArticles: List<FeedArticle>
        get() {
            val query = searchQuery.trim().lowercase()
            return articles.filter { article ->
                val matchesCategory = selectedCategory == FeedCategory.FOR_YOU ||
                    article.category == selectedCategory
                val matchesSaved = !savedOnly || article.id in bookmarkedIds
                val matchesQuery = query.isEmpty() ||
                    article.title.lowercase().contains(query) ||
                    article.summary.lowercase().contains(query) ||
                    article.sourceName.lowercase().contains(query)
                matchesCategory && matchesSaved && matchesQuery
            }
        }
}
