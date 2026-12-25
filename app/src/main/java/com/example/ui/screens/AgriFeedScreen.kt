package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.feed.AgriFeedUiState
import com.example.data.feed.FeedArticle
import com.example.data.feed.FeedCategory
import com.example.data.feed.FeedImageLoader
import com.example.data.feed.FeedRiskBanner
import com.example.data.weather.MET_NORWAY_ATTRIBUTION
import com.example.data.weather.WeatherRiskLevel
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons
import com.example.ui.theme.LocalUseDarkTheme
import com.example.ui.theme.RiskAmberDarkBg
import com.example.ui.theme.RiskAmberDarkBorder
import com.example.ui.theme.RiskAmberDarkIcon
import com.example.ui.theme.RiskAmberDarkInk
import com.example.ui.theme.RiskAmberLightBg
import com.example.ui.theme.RiskAmberLightBorder
import com.example.ui.theme.RiskAmberLightIcon
import com.example.ui.theme.RiskAmberLightInk
import com.example.ui.theme.appPrimaryButtonColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgriFeedScreen(
    uiState: AgriFeedUiState,
    strings: UiStrings,
    language: AppLanguage,
    hasNotificationPermission: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSelectCategory: (FeedCategory) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleSavedOnly: () -> Unit,
    onToggleLike: (String) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onRequestUnifiedNotifications: () -> Unit,
    onMarkFeedSeen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchExpanded by remember { mutableStateOf(uiState.searchQuery.isNotBlank()) }
    var selectedArticle by remember { mutableStateOf<FeedArticle?>(null) }
    var showRiskDetailDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.articles.size) {
        if (uiState.articles.isNotEmpty()) {
            onMarkFeedSeen()
        }
    }

    val filtered = uiState.filteredArticles
    val pullState = rememberPullToRefreshState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("agri_feed_screen")
    ) {
        FeedTopBar(
            strings = strings,
            searchExpanded = searchExpanded,
            searchQuery = uiState.searchQuery,
            savedOnly = uiState.savedOnly,
            onBack = onBack,
            onExpandSearch = { searchExpanded = true },
            onCloseSearch = {
                searchExpanded = false
                onSearchQueryChange("")
            },
            onSearchQueryChange = onSearchQueryChange,
            onToggleSavedOnly = onToggleSavedOnly
        )

        FeedCategoryChipsRow(
            selected = uiState.selectedCategory,
            strings = strings,
            onSelect = onSelectCategory
        )

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            state = pullState,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullState,
                    isRefreshing = uiState.isRefreshing,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            },
            modifier = Modifier.weight(1f)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter)
                    .testTag("agri_feed_list")
            ) {
                if (uiState.riskBanner != null && !uiState.savedOnly) {
                    item(key = "risk_alert_banner") {
                        FeedRiskAlertBanner(
                            banner = uiState.riskBanner,
                            onClick = { showRiskDetailDialog = true }
                        )
                    }
                }

                if (uiState.isFromCache && uiState.articles.isNotEmpty()) {
                    item(key = "offline_banner") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("feed_offline_banner")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WifiOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.feedOfflineBanner,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                when {
                    uiState.isLoading && uiState.articles.isEmpty() -> {
                        items(4, key = { "skeleton_$it" }) { idx ->
                            FeedSkeletonCard(isHero = idx == 0)
                        }
                    }

                    filtered.isEmpty() -> {
                        item(key = "empty_state") {
                            FeedEmptyState(
                                title = when {
                                    uiState.savedOnly -> strings.feedSavedEmptyTitle
                                    uiState.errorMessage != null -> uiState.errorMessage
                                    else -> strings.feedEmptyTitle
                                },
                                subtitle = when {
                                    uiState.savedOnly -> strings.feedSavedEmptySubtitle
                                    else -> strings.feedEmptySubtitle
                                },
                                showRetry = !uiState.savedOnly,
                                retryLabel = strings.feedRetryBtn,
                                onRetry = onRefresh
                            )
                        }
                    }

                    else -> {
                        itemsIndexed(
                            items = filtered,
                            key = { _, item -> item.id }
                        ) { index, article ->
                            val isLiked = article.id in uiState.likedIds
                            val isBookmarked = article.id in uiState.bookmarkedIds
                            val showAsHero = index == 0 && uiState.searchQuery.isBlank() && !uiState.savedOnly
                            if (showAsHero) {
                                FeedHeroCard(
                                    article = article,
                                    strings = strings,
                                    language = language,
                                    isLiked = isLiked,
                                    isBookmarked = isBookmarked,
                                    onClick = { selectedArticle = article },
                                    onToggleLike = { onToggleLike(article.id) },
                                    onToggleBookmark = { onToggleBookmark(article.id) },
                                    onShare = { shareArticle(context, article) },
                                    onOpenExternal = { openExternalUrl(context, article.url) }
                                )
                            } else {
                                FeedCompactCard(
                                    article = article,
                                    strings = strings,
                                    language = language,
                                    isLiked = isLiked,
                                    isBookmarked = isBookmarked,
                                    onClick = { selectedArticle = article },
                                    onToggleLike = { onToggleLike(article.id) },
                                    onToggleBookmark = { onToggleBookmark(article.id) },
                                    onShare = { shareArticle(context, article) },
                                    onOpenExternal = { openExternalUrl(context, article.url) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedArticle?.let { article ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedArticle = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            FeedArticleReaderSheet(
                article = article,
                strings = strings,
                language = language,
                isBookmarked = article.id in uiState.bookmarkedIds,
                hasNotificationPermission = hasNotificationPermission,
                onToggleBookmark = { onToggleBookmark(article.id) },
                onShare = { shareArticle(context, article) },
                onOpenExternal = {
                    openExternalUrl(context, article.url)
                    selectedArticle = null
                },
                onEnableUnifiedAlerts = onRequestUnifiedNotifications
            )
        }
    }

    if (showRiskDetailDialog && uiState.riskBanner != null) {
        val banner = uiState.riskBanner
        val isDark = LocalUseDarkTheme.current
        val iconTint = if (isDark) RiskAmberDarkIcon else RiskAmberLightIcon
        AlertDialog(
            onDismissRequest = { showRiskDetailDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Icon(
                    imageVector = AppIcons.AlertTriangle,
                    contentDescription = null,
                    tint = if (banner.riskLevel == WeatherRiskLevel.HIGH) {
                        MaterialTheme.colorScheme.error
                    } else {
                        iconTint
                    },
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = banner.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = banner.detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${strings.weatherAlertBodyHint} ($MET_NORWAY_ATTRIBUTION)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = if (hasNotificationPermission) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (hasNotificationPermission) {
                                "${strings.feedRiskNotifEnabledChip} • ${strings.feedNotifUnifiedHint}"
                            } else {
                                strings.feedNotifUnifiedHint
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                if (!hasNotificationPermission) {
                    Button(
                        onClick = {
                            showRiskDetailDialog = false
                            onRequestUnifiedNotifications()
                        },
                        colors = appPrimaryButtonColors(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("feed_risk_enable_notifications_button")
                    ) {
                        Text(strings.feedRiskEnableNotifBtn)
                    }
                } else {
                    TextButton(
                        onClick = { showRiskDetailDialog = false },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(strings.legalCloseBtn)
                    }
                }
            },
            dismissButton = if (!hasNotificationPermission) {
                {
                    TextButton(
                        onClick = { showRiskDetailDialog = false },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(strings.legalCloseBtn)
                    }
                }
            } else {
                null
            }
        )
    }
}

@Composable
private fun FeedTopBar(
    strings: UiStrings,
    searchExpanded: Boolean,
    searchQuery: String,
    savedOnly: Boolean,
    onBack: () -> Unit,
    onExpandSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleSavedOnly: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        IconButton(
            onClick = {
                if (searchExpanded) onCloseSearch() else onBack()
            },
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .testTag("feed_back_button")
        ) {
            Icon(
                imageVector = AppIcons.ArrowBack,
                contentDescription = strings.aboutBackDesc,
                tint = MaterialTheme.colorScheme.onSurface
            )
        }

        if (searchExpanded) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .padding(end = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = strings.feedSearchHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("feed_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = strings.feedSearchDesc,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        } else {
            Icon(
                imageVector = Icons.Outlined.Newspaper,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = strings.feedTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onExpandSearch,
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("feed_search_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = strings.feedSearchDesc,
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(
                onClick = onToggleSavedOnly,
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("feed_saved_filter_button")
            ) {
                Icon(
                    imageVector = if (savedOnly) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = strings.feedSavedFilterDesc,
                    tint = if (savedOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun FeedCategoryChipsRow(
    selected: FeedCategory,
    strings: UiStrings,
    onSelect: (FeedCategory) -> Unit
) {
    val chips = listOf(
        FeedCategory.FOR_YOU to strings.feedCatForYou,
        FeedCategory.BANGLADESH_AGRI to strings.feedCatBdAgri,
        FeedCategory.PESTICIDE_TECH to strings.feedCatPesticideTech,
        FeedCategory.CROP_RISKS to strings.feedCatCropRisks
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("feed_category_chips")
    ) {
        items(chips, key = { it.first.wireName }) { (category, label) ->
            val isSelected = selected == category
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = if (isSelected) {
                    null
                } else {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                },
                onClick = { onSelect(category) },
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .semantics { contentDescription = label }
                    .testTag("feed_chip_${category.wireName}")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun FeedRiskAlertBanner(
    banner: FeedRiskBanner,
    onClick: () -> Unit
) {
    val isDark = LocalUseDarkTheme.current
    val bgColor = if (isDark) RiskAmberDarkBg else RiskAmberLightBg
    val borderColor = if (isDark) RiskAmberDarkBorder else RiskAmberLightBorder
    val inkColor = if (isDark) RiskAmberDarkInk else RiskAmberLightInk
    val iconColor = if (isDark) RiskAmberDarkIcon else RiskAmberLightIcon

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag("feed_risk_alert_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = AppIcons.AlertTriangle,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = banner.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = inkColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = AppIcons.ArrowRight,
                contentDescription = null,
                tint = inkColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun FeedHeroCard(
    article: FeedArticle,
    strings: UiStrings,
    language: AppLanguage,
    isLiked: Boolean,
    isBookmarked: Boolean,
    onClick: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleBookmark: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("feed_hero_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FeedCategoryPill(category = article.category, strings = strings)

            FeedArticleImage(
                imageUrl = article.imageUrl,
                category = article.category,
                contentDescription = article.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
            )

            Text(
                text = article.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (article.summary.isNotBlank()) {
                Text(
                    text = article.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FeedCardFooter(
                article = article,
                strings = strings,
                language = language,
                isLiked = isLiked,
                isBookmarked = isBookmarked,
                onToggleLike = onToggleLike,
                onToggleBookmark = onToggleBookmark,
                onShare = onShare,
                onOpenExternal = onOpenExternal
            )
        }
    }
}

@Composable
private fun FeedCompactCard(
    article: FeedArticle,
    strings: UiStrings,
    language: AppLanguage,
    isLiked: Boolean,
    isBookmarked: Boolean,
    onClick: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleBookmark: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("feed_compact_card_${article.id}")
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    FeedCategoryPill(category = article.category, strings = strings)
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FeedArticleImage(
                    imageUrl = article.imageUrl,
                    category = article.category,
                    contentDescription = article.title,
                    modifier = Modifier
                        .size(96.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            FeedCardFooter(
                article = article,
                strings = strings,
                language = language,
                isLiked = isLiked,
                isBookmarked = isBookmarked,
                onToggleLike = onToggleLike,
                onToggleBookmark = onToggleBookmark,
                onShare = onShare,
                onOpenExternal = onOpenExternal
            )
        }
    }
}

@Composable
private fun FeedCategoryPill(category: FeedCategory, strings: UiStrings) {
    val label = when (category) {
        FeedCategory.FOR_YOU -> strings.feedCatForYou
        FeedCategory.BANGLADESH_AGRI -> strings.feedCatBdAgri
        FeedCategory.PESTICIDE_TECH -> strings.feedCatPesticideTech
        FeedCategory.CROP_RISKS -> strings.feedCatCropRisks
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun FeedCardFooter(
    article: FeedArticle,
    strings: UiStrings,
    language: AppLanguage,
    isLiked: Boolean,
    isBookmarked: Boolean,
    onToggleLike: () -> Unit,
    onToggleBookmark: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val timeLabel = remember(article.publishedAtEpochMs, language) {
        formatRelativeTime(article.publishedAtEpochMs, strings, language)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = buildString {
                if (article.sourceName.isNotBlank()) {
                    append(article.sourceName)
                    append(" • ")
                }
                append(timeLabel)
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        IconButton(
            onClick = onToggleLike,
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .testTag("feed_like_${article.id}")
        ) {
            Icon(
                imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = if (isLiked) strings.feedUnlikeDesc else strings.feedLikeDesc,
                tint = if (isLiked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }

        IconButton(
            onClick = onShare,
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .testTag("feed_share_${article.id}")
        ) {
            Icon(
                imageVector = AppIcons.Share,
                contentDescription = strings.feedShareBtn,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("feed_more_${article.id}")
            ) {
                Icon(
                    imageVector = AppIcons.MoreVert,
                    contentDescription = strings.feedMoreDesc,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = {
                        Text(if (isBookmarked) strings.feedBookmarkedBtn else strings.feedBookmarkBtn)
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = null
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onToggleBookmark()
                    }
                )
                DropdownMenuItem(
                    text = { Text(strings.feedReadFullArticleBtn) },
                    leadingIcon = {
                        Icon(imageVector = AppIcons.ExternalLink, contentDescription = null)
                    },
                    onClick = {
                        menuExpanded = false
                        onOpenExternal()
                    }
                )
            }
        }
    }
}

@Composable
private fun FeedArticleImage(
    imageUrl: String?,
    category: FeedCategory,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val fallbackRes = fallbackDrawableFor(category)
    val remoteBitmap by produceState<Bitmap?>(
        initialValue = imageUrl?.let { FeedImageLoader.getCached(it) },
        key1 = imageUrl
    ) {
        if (!imageUrl.isNullOrBlank() && value == null) {
            value = FeedImageLoader.load(imageUrl)
        }
    }

    val loaded = remoteBitmap
    if (loaded != null) {
        Image(
            bitmap = loaded.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Image(
            painter = painterResource(id = fallbackRes),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}

@Composable
private fun FeedArticleReaderSheet(
    article: FeedArticle,
    strings: UiStrings,
    language: AppLanguage,
    isBookmarked: Boolean,
    hasNotificationPermission: Boolean,
    onToggleBookmark: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onEnableUnifiedAlerts: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        FeedArticleImage(
            imageUrl = article.imageUrl,
            category = article.category,
            contentDescription = article.title,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(18.dp))
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FeedCategoryPill(category = article.category, strings = strings)
            Text(
                text = buildString {
                    if (article.sourceName.isNotBlank()) {
                        append(article.sourceName)
                        append(" • ")
                    }
                    append(formatRelativeTime(article.publishedAtEpochMs, strings, language))
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            text = article.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (article.summary.isNotBlank()) {
            Text(
                text = article.summary,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!hasNotificationPermission && article.category == FeedCategory.CROP_RISKS) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.feedNotifUnifiedHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onEnableUnifiedAlerts,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(strings.feedRiskEnableNotifBtn)
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onToggleBookmark,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isBookmarked) strings.feedBookmarkedBtn else strings.feedBookmarkBtn)
            }
            OutlinedButton(
                onClick = onShare,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = AppIcons.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.feedShareBtn)
            }
        }

        Button(
            onClick = onOpenExternal,
            colors = appPrimaryButtonColors(),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("feed_open_full_article_button")
        ) {
            Text(
                text = strings.feedReadFullArticleBtn,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = AppIcons.ExternalLink,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun FeedSkeletonCard(isHero: Boolean) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (isHero) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(100.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .height(20.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.65f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                )
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .width(84.dp)
                            .height(20.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(18.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                )
            }
        }
    }
}

@Composable
private fun FeedEmptyState(
    title: String,
    subtitle: String,
    showRetry: Boolean,
    retryLabel: String,
    onRetry: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
            ) {
                Icon(
                    imageVector = Icons.Outlined.Newspaper,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (showRetry) {
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onRetry,
                    colors = appPrimaryButtonColors(),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("feed_retry_button")
                ) {
                    Text(retryLabel)
                }
            }
        }
    }
}

@DrawableRes
private fun fallbackDrawableFor(category: FeedCategory): Int = when (category) {
    FeedCategory.PESTICIDE_TECH -> R.drawable.img_feed_pesticide_tech
    FeedCategory.CROP_RISKS -> R.drawable.img_feed_crop_risk
    FeedCategory.FOR_YOU,
    FeedCategory.BANGLADESH_AGRI -> R.drawable.img_feed_bd_agri
}

private fun formatRelativeTime(
    publishedAtEpochMs: Long,
    strings: UiStrings,
    language: AppLanguage,
    nowMs: Long = System.currentTimeMillis()
): String {
    if (publishedAtEpochMs <= 0L) return strings.feedJustNow
    val diffMs = (nowMs - publishedAtEpochMs).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    val hours = diffMs / 3_600_000L
    val days = diffMs / 86_400_000L
    return when {
        minutes < 2L -> strings.feedJustNow
        minutes < 60L -> String.format(strings.feedMinutesAgoFmt, localizeFeedDigits(minutes.toString(), language))
        hours < 24L -> String.format(strings.feedHoursAgoFmt, localizeFeedDigits(hours.toString(), language))
        else -> String.format(strings.feedDaysAgoFmt, localizeFeedDigits(days.toString(), language))
    }
}

private fun localizeFeedDigits(raw: String, language: AppLanguage): String {
    if (language != AppLanguage.BANGLA) return raw
    val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
    return buildString(raw.length) {
        for (ch in raw) {
            if (ch in '0'..'9') append(bnDigits[ch - '0']) else append(ch)
        }
    }
}

private fun shareArticle(context: Context, article: FeedArticle) {
    val text = "${article.title}\n${article.url}"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, article.title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, article.title))
    }
}

private fun openExternalUrl(context: Context, url: String) {
    if (url.isBlank()) return
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    runCatching {
        context.startActivity(intent)
    }
}
