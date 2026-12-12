package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.components.AppBottomNavigationBar
import com.example.ui.components.AppNavigationRail
import com.example.ui.components.NAV_ROUTE_FARMS_GUIDE
import com.example.ui.components.NAV_ROUTE_HISTORY
import com.example.ui.components.NAV_ROUTE_HOME
import com.example.ui.components.NAV_ROUTE_SCAN
import com.example.ui.components.buildAppNavTabs
import com.example.ui.theme.HealthyCroppingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-420dpi")
class Phase2NavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `bottom navigation bar displays emphasized Scan pill and unclipped single-line Bangla labels at 1_3x scale`() {
        val bnStrings = stringsFor(AppLanguage.BANGLA)
        val tabs = buildAppNavTabs(bnStrings)
        var currentRoute by mutableStateOf(NAV_ROUTE_HOME)
        val layouts = mutableMapOf<String, TextLayoutResult>()

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)
            ) {
                HealthyCroppingTheme {
                    AppBottomNavigationBar(
                        tabs = tabs,
                        currentRoute = currentRoute,
                        haptic = LocalHapticFeedback.current,
                        onSelectTab = { currentRoute = it },
                        onLongPressHistory = {},
                        onLabelTextLayout = { tag, result -> layouts[tag] = result }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("app_bottom_navigation").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_scan_pill", useUnmergedTree = true).assertIsDisplayed()

        tabs.forEach { tab ->
            composeRule.onNodeWithTag(tab.tag)
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
            composeRule.onNodeWithText(tab.label, useUnmergedTree = true).assertIsDisplayed()
            val layout = layouts[tab.tag]
            assertTrue("Expected text layout for ${tab.tag}", layout != null)
            assertEquals("Label ${tab.tag} must stay single line", 1, layout!!.lineCount)
            assertFalse(
                "Bangla label '${tab.label}' clipped at 1.3x scale on 360dp phone",
                layout.didOverflowWidth
            )
        }

        composeRule.onNodeWithTag("nav_scan").performClick()
        composeRule.waitForIdle()
        assertEquals(NAV_ROUTE_SCAN, currentRoute)
        composeRule.onNodeWithTag("nav_scan").assertIsSelected()

        composeRule.onNodeWithTag("nav_farms_guide").performClick()
        composeRule.waitForIdle()
        assertEquals(NAV_ROUTE_FARMS_GUIDE, currentRoute)
        composeRule.onNodeWithTag("nav_farms_guide").assertIsSelected()
    }

    @Test
    fun `bottom navigation bar displays single-line unclipped English labels at 1_3x scale`() {
        val enStrings = stringsFor(AppLanguage.ENGLISH)
        val tabs = buildAppNavTabs(enStrings)
        val layouts = mutableMapOf<String, TextLayoutResult>()

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)
            ) {
                HealthyCroppingTheme {
                    AppBottomNavigationBar(
                        tabs = tabs,
                        currentRoute = NAV_ROUTE_SCAN,
                        haptic = LocalHapticFeedback.current,
                        onSelectTab = {},
                        onLongPressHistory = {},
                        onLabelTextLayout = { tag, result -> layouts[tag] = result }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        tabs.forEach { tab ->
            val layout = layouts[tab.tag]
            assertTrue("Expected text layout for ${tab.tag}", layout != null)
            assertEquals("Label ${tab.tag} must stay single line", 1, layout!!.lineCount)
            assertFalse(
                "English label '${tab.label}' clipped at 1.3x scale on 360dp phone",
                layout.didOverflowWidth
            )
        }
        composeRule.onNodeWithTag("nav_scan").assertIsSelected()
        composeRule.onNodeWithTag("nav_scan_pill", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `navigation rail highlights farms route with query args and keeps unclipped single-line Bangla labels`() {
        val bnStrings = stringsFor(AppLanguage.BANGLA)
        val tabs = buildAppNavTabs(bnStrings)
        var currentRoute by mutableStateOf("$NAV_ROUTE_FARMS_GUIDE?scanId=scan_123")
        val layouts = mutableMapOf<String, TextLayoutResult>()

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)
            ) {
                HealthyCroppingTheme {
                    AppNavigationRail(
                        tabs = tabs,
                        currentRoute = currentRoute,
                        haptic = LocalHapticFeedback.current,
                        onSelectTab = { currentRoute = it },
                        onLongPressHistory = {},
                        onLabelTextLayout = { tag, result -> layouts[tag] = result }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("app_navigation_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_farms_guide").assertIsSelected()
        composeRule.onNodeWithTag("nav_scan_pill", useUnmergedTree = true).assertIsDisplayed()

        tabs.forEach { tab ->
            composeRule.onNodeWithTag(tab.tag)
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
            val layout = layouts[tab.tag]
            assertTrue("Expected text layout for rail ${tab.tag}", layout != null)
            assertEquals(1, layout!!.lineCount)
            assertFalse(layout.didOverflowWidth)
        }

        composeRule.onNodeWithTag("nav_history").performClick()
        composeRule.waitForIdle()
        assertEquals(NAV_ROUTE_HISTORY, currentRoute)
        composeRule.onNodeWithTag("nav_history").assertIsSelected()
    }
}
