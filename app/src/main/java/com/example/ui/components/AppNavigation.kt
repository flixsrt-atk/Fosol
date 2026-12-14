package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons
import kotlinx.coroutines.withTimeoutOrNull

const val NAV_ROUTE_HOME = "home"
const val NAV_ROUTE_SCAN = "scan"
const val NAV_ROUTE_HISTORY = "history"
const val NAV_ROUTE_FARMS_GUIDE = "farms_guide"
const val NAV_ROUTE_FARMS_GUIDE_PATTERN = "$NAV_ROUTE_FARMS_GUIDE?scanId={scanId}&guideEntryId={guideEntryId}"
const val NAV_ROUTE_NEARBY = "nearby"

data class NavTab(
    val route: String,
    val label: String,
    val accessibilityLabel: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
    val isPrimaryAction: Boolean = false
)

fun buildAppNavTabs(strings: UiStrings): List<NavTab> = listOf(
    NavTab(
        route = NAV_ROUTE_HOME,
        label = strings.navHome,
        accessibilityLabel = strings.navHome,
        selectedIcon = AppIcons.HomeFilled,
        unselectedIcon = AppIcons.Home,
        tag = "nav_home"
    ),
    NavTab(
        route = NAV_ROUTE_SCAN,
        label = strings.navScan,
        accessibilityLabel = strings.navScan,
        selectedIcon = AppIcons.CameraFilled,
        unselectedIcon = AppIcons.Camera,
        tag = "nav_scan",
        isPrimaryAction = true
    ),
    NavTab(
        route = NAV_ROUTE_HISTORY,
        label = strings.navHistory,
        accessibilityLabel = strings.navHistory,
        selectedIcon = AppIcons.HistoryFilled,
        unselectedIcon = AppIcons.History,
        tag = "nav_history"
    ),
    NavTab(
        route = NAV_ROUTE_FARMS_GUIDE,
        label = strings.navFarmsTab,
        accessibilityLabel = strings.navFarmsAndGuide,
        selectedIcon = AppIcons.FarmsFilled,
        unselectedIcon = AppIcons.Farms,
        tag = "nav_farms_guide"
    )
)

fun isNavTabSelected(tabRoute: String, currentRoute: String): Boolean =
    currentRoute == tabRoute ||
        (tabRoute == NAV_ROUTE_FARMS_GUIDE && currentRoute.startsWith(NAV_ROUTE_FARMS_GUIDE))

@Composable
fun AppBottomNavigationBar(
    tabs: List<NavTab>,
    currentRoute: String,
    haptic: HapticFeedback,
    onSelectTab: (String) -> Unit,
    onLongPressHistory: () -> Unit,
    modifier: Modifier = Modifier,
    onLabelTextLayout: ((String, TextLayoutResult) -> Unit)? = null
) {
    Column(modifier = modifier.testTag("app_bottom_navigation")) {
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets.navigationBars
        ) {
            tabs.forEach { tab ->
                val selected = isNavTabSelected(tab.route, currentRoute)
                val longPressModifier = Modifier.historyLongPressModifier(
                    route = tab.route,
                    haptic = haptic,
                    onLongPressHistory = onLongPressHistory
                )
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectTab(tab.route) },
                    alwaysShowLabel = true,
                    icon = { NavTabIcon(tab = tab, selected = selected) },
                    label = {
                        NavTabLabel(
                            tab = tab,
                            selected = selected,
                            onLabelTextLayout = onLabelTextLayout
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = if (tab.isPrimaryAction) {
                            Color.Transparent
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = longPressModifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics {
                            contentDescription = tab.accessibilityLabel
                        }
                        .testTag(tab.tag)
                )
            }
        }
    }
}

@Composable
fun AppNavigationRail(
    tabs: List<NavTab>,
    currentRoute: String,
    haptic: HapticFeedback,
    onSelectTab: (String) -> Unit,
    onLongPressHistory: () -> Unit,
    modifier: Modifier = Modifier,
    onLabelTextLayout: ((String, TextLayoutResult) -> Unit)? = null
) {
    androidx.compose.foundation.layout.Row(
        modifier = modifier
            .fillMaxHeight()
            .testTag("app_navigation_rail")
    ) {
        NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight()
        ) {
            Spacer(modifier = Modifier.weight(1f))
            tabs.forEach { tab ->
                val selected = isNavTabSelected(tab.route, currentRoute)
                val railLongPress = Modifier.historyLongPressModifier(
                    route = tab.route,
                    haptic = haptic,
                    onLongPressHistory = onLongPressHistory
                )
                NavigationRailItem(
                    selected = selected,
                    onClick = { onSelectTab(tab.route) },
                    alwaysShowLabel = true,
                    icon = { NavTabIcon(tab = tab, selected = selected) },
                    label = {
                        NavTabLabel(
                            tab = tab,
                            selected = selected,
                            onLabelTextLayout = onLabelTextLayout
                        )
                    },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = if (tab.isPrimaryAction) {
                            Color.Transparent
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = railLongPress
                        .defaultMinSize(minWidth = 48.dp, minHeight = 56.dp)
                        .semantics {
                            contentDescription = tab.accessibilityLabel
                        }
                        .testTag(tab.tag)
                )
            }
            Spacer(modifier = Modifier.weight(1f))
        }
        VerticalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@Composable
private fun NavTabIcon(
    tab: NavTab,
    selected: Boolean
) {
    if (tab.isPrimaryAction) {
        Surface(
            shape = RoundedCornerShape(50),
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.primaryContainer
            },
            border = if (selected) {
                null
            } else {
                BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
            },
            modifier = Modifier
                .defaultMinSize(minWidth = 60.dp, minHeight = 32.dp)
                .testTag("nav_scan_pill")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.accessibilityLabel,
                    tint = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    } else {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = tab.accessibilityLabel,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun NavTabLabel(
    tab: NavTab,
    selected: Boolean,
    onLabelTextLayout: ((String, TextLayoutResult) -> Unit)?
) {
    Text(
        text = tab.label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected || tab.isPrimaryAction) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        onTextLayout = { result -> onLabelTextLayout?.invoke(tab.tag, result) },
        modifier = Modifier.testTag("${tab.tag}_label")
    )
}

private fun Modifier.historyLongPressModifier(
    route: String,
    haptic: HapticFeedback,
    onLongPressHistory: () -> Unit
): Modifier = if (route == NAV_ROUTE_HISTORY) {
    this.pointerInput(route) {
        val timeoutMs = viewConfiguration.longPressTimeoutMillis
        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial
            )
            val downTime = System.currentTimeMillis()
            var stillDown = true
            var longPressed = false
            while (stillDown) {
                val remaining = (timeoutMs - (System.currentTimeMillis() - downTime))
                    .coerceAtLeast(1L)
                val event = withTimeoutOrNull(remaining) {
                    awaitPointerEvent(pass = PointerEventPass.Initial)
                }
                if (event == null) {
                    longPressed = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPressHistory()
                    break
                }
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null ||
                    !change.pressed ||
                    (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                ) {
                    stillDown = false
                }
            }
            if (longPressed) {
                while (true) {
                    val ev = awaitPointerEvent(pass = PointerEventPass.Initial)
                    ev.changes.forEach { it.consume() }
                    if (ev.changes.none { it.pressed }) break
                }
            }
        }
    }
} else {
    Modifier
}
