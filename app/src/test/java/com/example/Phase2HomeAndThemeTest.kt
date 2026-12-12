package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CareReminder
import com.example.data.model.CropType
import com.example.data.model.FarmRecord
import com.example.data.model.HealthStatus
import com.example.data.model.ReminderStatus
import com.example.data.model.ScanRecord
import com.example.data.repository.AppTextScale
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ColorSource
import com.example.data.repository.LanguageRepository
import com.example.data.repository.ThemeBrightnessMode
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.components.ThemePickerDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.theme.LocalAppTextScale
import com.example.ui.theme.ReferenceDarkColorScheme
import com.example.ui.theme.ReferenceLightColorScheme
import com.example.ui.theme.StatusHealthyBg
import com.example.ui.theme.StatusHealthyDarkBg
import com.example.ui.theme.StatusHealthyDarkFg
import com.example.ui.theme.StatusHealthyFg
import com.example.ui.theme.StatusMildBg
import com.example.ui.theme.StatusMildDarkBg
import com.example.ui.theme.StatusMildDarkFg
import com.example.ui.theme.StatusMildFg
import com.example.ui.theme.StatusSevereBg
import com.example.ui.theme.StatusSevereDarkBg
import com.example.ui.theme.StatusSevereDarkFg
import com.example.ui.theme.StatusSevereFg
import com.example.ui.viewmodel.UiState
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Date
import kotlin.math.max
import kotlin.math.min

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class Phase2HomeAndThemeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val l1 = fg.luminance().toDouble()
        val l2 = bg.luminance().toDouble()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    @Test
    fun `botanical light and dark schemes satisfy 4_5 contrast and dark has distinct tonal steps`() {
        val light = ReferenceLightColorScheme
        assertTrue(contrastRatio(light.onBackground, light.background) >= 4.5)
        assertTrue(contrastRatio(light.onSurface, light.surface) >= 4.5)
        assertTrue(contrastRatio(light.onSurfaceVariant, light.surfaceContainerLow) >= 4.5)
        assertTrue(contrastRatio(light.onPrimary, light.primary) >= 4.5)
        assertTrue(contrastRatio(light.onPrimaryContainer, light.primaryContainer) >= 4.5)
        assertTrue(contrastRatio(light.onSecondaryContainer, light.secondaryContainer) >= 4.5)
        assertTrue(contrastRatio(StatusHealthyFg, StatusHealthyBg) >= 4.5)
        assertTrue(contrastRatio(StatusMildFg, StatusMildBg) >= 4.5)
        assertTrue(contrastRatio(StatusSevereFg, StatusSevereBg) >= 4.5)

        val dark = ReferenceDarkColorScheme
        assertTrue(contrastRatio(dark.onBackground, dark.background) >= 4.5)
        assertTrue(contrastRatio(dark.onSurface, dark.surface) >= 4.5)
        assertTrue(contrastRatio(dark.onSurfaceVariant, dark.surfaceContainerLow) >= 4.5)
        assertTrue(contrastRatio(dark.onPrimary, dark.primary) >= 4.5)
        assertTrue(contrastRatio(dark.onPrimaryContainer, dark.primaryContainer) >= 4.5)
        assertTrue(contrastRatio(dark.onSecondaryContainer, dark.secondaryContainer) >= 4.5)
        assertTrue(contrastRatio(StatusHealthyDarkFg, StatusHealthyDarkBg) >= 4.5)
        assertTrue(contrastRatio(StatusMildDarkFg, StatusMildDarkBg) >= 4.5)
        assertTrue(contrastRatio(StatusSevereDarkFg, StatusSevereDarkBg) >= 4.5)

        // Ensure dark surfaces have distinct stepped tonal luminance rather than flat identical surface hex
        val darkTones = listOf(
            dark.background,
            dark.surface,
            dark.surfaceContainerLow,
            dark.surfaceContainer,
            dark.surfaceContainerHigh,
            dark.surfaceContainerHighest
        )
        assertEquals(darkTones.size, darkTones.toSet().size)
        for (i in 0 until darkTones.lastIndex) {
            assertTrue(
                "Dark tonal step $i must ascend monotonically",
                darkTones[i].luminance() < darkTones[i + 1].luminance()
            )
        }
    }

    @Test
    fun `text scale persists via LanguageRepository and ThemePickerDialog updates font scale`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val repo = LanguageRepository(context)
        runBlocking {
            repo.setThemePreference(
                AppThemePreference(
                    colorSource = ColorSource.Botanical,
                    brightnessMode = ThemeBrightnessMode.DARK,
                    textScale = AppTextScale.EXTRA_LARGE
                )
            )
            val saved = repo.themePreferenceFlow.first()
            assertEquals(ColorSource.Botanical, saved.colorSource)
            assertEquals(ThemeBrightnessMode.DARK, saved.brightnessMode)
            assertEquals(AppTextScale.EXTRA_LARGE, saved.textScale)
        }

        val strings = stringsFor(AppLanguage.ENGLISH)
        var pref by mutableStateOf(AppThemePreference())
        var observedFontScale = 1f
        var observedScaleEnum = AppTextScale.NORMAL

        composeRule.setContent {
            HealthyCroppingTheme(themePreference = pref) {
                observedFontScale = LocalDensity.current.fontScale
                observedScaleEnum = LocalAppTextScale.current
                ThemePickerDialog(
                    currentPreference = pref,
                    strings = strings,
                    onSelectPreference = { pref = it },
                    onDismiss = {},
                    wallpaperSeedProvider = { null }
                )
            }
        }
        composeRule.waitForIdle()
        assertEquals(AppTextScale.NORMAL, observedScaleEnum)
        assertEquals(1.0f, observedFontScale, 0.01f)

        composeRule.onNodeWithTag("text_scale_large").performClick()
        composeRule.waitForIdle()
        assertEquals(AppTextScale.LARGE, observedScaleEnum)
        assertEquals(1.2f, observedFontScale, 0.01f)

        composeRule.onNodeWithTag("text_scale_extra_large").performClick()
        composeRule.waitForIdle()
        assertEquals(AppTextScale.EXTRA_LARGE, observedScaleEnum)
        assertEquals(1.4f, observedFontScale, 0.01f)
    }

    @Test
    fun `home empty state hides zero stats and shows today hero add farm and compact reminders`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var farmsOpened = false
        var scanStarted = false

        composeRule.setContent {
            HealthyCroppingTheme {
                HomeScreen(
                    userName = "Karim",
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    farmsState = UiState.Success(emptyList()),
                    scansState = UiState.Success(emptyList()),
                    isOnline = true,
                    pendingCount = 0,
                    isSyncingPending = false,
                    onSyncPending = {},
                    onStartScan = { scanStarted = true },
                    onOpenHistory = {},
                    onSelectScan = {},
                    upcomingReminders = emptyList(),
                    onOpenFarms = { farmsOpened = true },
                    weatherAlertsEnabled = true
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_today_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_weather_risk_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("home_today_due_pill").assertDoesNotExist()
        composeRule.onNodeWithTag("home_today_treatments_pill").assertDoesNotExist()
        composeRule.onNodeWithTag("home_scan_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_scan_cta_button").assertIsDisplayed()

        // No zero-count farm health strip when farms are empty; show Add first farm action instead
        composeRule.onNodeWithTag("home_farm_health_strip").assertDoesNotExist()
        composeRule.onNodeWithTag("home_see_all_button").assertDoesNotExist()
        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_add_first_farm_card"))
        composeRule.onNodeWithTag("home_add_first_farm_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_add_first_farm_button").performClick()
        assertTrue(farmsOpened)

        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_care_reminders_card"))
        composeRule.onNodeWithTag("home_care_reminders_card").assertIsDisplayed()
        composeRule.onNodeWithText(strings.homeRemindersCompactEmpty).assertIsDisplayed()

        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_scan_cta_button"))
        composeRule.onNodeWithTag("home_scan_cta_button").performClick()
        assertTrue(scanStarted)
    }

    @Test
    fun `home populated state caps recent scans at 5 and groups reminders Today Tomorrow Later`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val farms = listOf(
            FarmRecord(id = "f1", name = "North Plot", primaryCrop = CropType.RICE.wireName),
            FarmRecord(id = "f2", name = "South Field", primaryCrop = CropType.POTATO.wireName)
        )
        val scans = (1..7).map { idx ->
            ScanRecord(
                id = "scan_$idx",
                cropType = CropType.RICE.wireName,
                cropDisplayName = "Rice",
                diseaseName = "Leaf Spot $idx",
                healthStatus = HealthStatus.MILD.wireName,
                treatmentStartedAt = if (idx == 1) Timestamp(Date()) else null
            )
        }
        val calToday = Calendar.getInstance().apply {
            add(Calendar.MINUTE, 30)
        }
        val calTomorrow = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 9)
        }
        val calLater = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 4)
            set(Calendar.HOUR_OF_DAY, 10)
        }
        val reminders = listOf(
            CareReminder(
                id = "rem_today",
                diseaseName = "Inspect rice plot",
                cropDisplayName = "Rice",
                triggerAtEpochMs = calToday.timeInMillis,
                status = ReminderStatus.PENDING.wireName
            ),
            CareReminder(
                id = "rem_tomorrow",
                diseaseName = "Check soil moisture",
                cropDisplayName = "Rice",
                triggerAtEpochMs = calTomorrow.timeInMillis,
                status = ReminderStatus.PENDING.wireName
            ),
            CareReminder(
                id = "rem_later",
                diseaseName = "Follow-up scan",
                cropDisplayName = "Potato",
                triggerAtEpochMs = calLater.timeInMillis,
                status = ReminderStatus.PENDING.wireName
            )
        )

        composeRule.setContent {
            HealthyCroppingTheme {
                HomeScreen(
                    userName = "Rahima",
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    farmsState = UiState.Success(farms),
                    scansState = UiState.Success(scans),
                    isOnline = true,
                    pendingCount = 0,
                    isSyncingPending = false,
                    onSyncPending = {},
                    onStartScan = {},
                    onOpenHistory = {},
                    onSelectScan = {},
                    upcomingReminders = reminders
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_today_due_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("home_today_treatments_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_farm_health_strip"))
        composeRule.onNodeWithTag("home_farm_health_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("home_manage_farms_button").assertIsDisplayed()

        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_see_all_button"))
        composeRule.onNodeWithTag("home_see_all_button").assertIsDisplayed()

        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("scan_card_scan_5"))
        composeRule.onNodeWithTag("scan_card_scan_5").assertIsDisplayed()
        val scan6Nodes = composeRule.onAllNodes(hasTestTag("scan_card_scan_6")).fetchSemanticsNodes()
        assertTrue("Home recent scans should be capped at 5 items", scan6Nodes.isEmpty())

        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_reminders_group_today"))
        composeRule.onNodeWithTag("home_reminders_group_today").assertIsDisplayed()
        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_reminders_group_tomorrow"))
        composeRule.onNodeWithTag("home_reminders_group_tomorrow").assertIsDisplayed()
        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_reminders_group_later"))
        composeRule.onNodeWithTag("home_reminders_group_later").assertIsDisplayed()
        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("reminder_row_rem_later"))
        composeRule.onNodeWithTag("reminder_row_rem_later").assertIsDisplayed()
    }

    @Test
    fun `home renders in Bangla dark theme at 2_0x font scale without failure`() {
        val bnStrings = stringsFor(AppLanguage.BANGLA)
        val farms = listOf(FarmRecord(id = "f1", name = "উত্তর জমি", primaryCrop = CropType.RICE.wireName))
        val scans = listOf(
            ScanRecord(
                id = "s1",
                cropType = CropType.RICE.wireName,
                cropDisplayName = "ধান",
                diseaseName = "পাতা পোড়া",
                healthStatus = HealthStatus.MILD.wireName
            )
        )

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 2.0f)
            ) {
                HealthyCroppingTheme(
                    themePreference = AppThemePreference(
                        colorSource = ColorSource.Botanical,
                        brightnessMode = ThemeBrightnessMode.DARK,
                        textScale = AppTextScale.NORMAL
                    )
                ) {
                    HomeScreen(
                        userName = "আব্দুল করিম",
                        strings = bnStrings,
                        language = AppLanguage.BANGLA,
                        farmsState = UiState.Success(farms),
                        scansState = UiState.Success(scans),
                        isOnline = false,
                        pendingCount = 1,
                        isSyncingPending = false,
                        onSyncPending = {},
                        onStartScan = {},
                        onOpenHistory = {},
                        onSelectScan = {},
                        upcomingReminders = emptyList()
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_today_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_scan_cta_button"))
        composeRule.onNodeWithTag("home_scan_cta_button").assertIsDisplayed()
        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_farm_health_strip"))
        composeRule.onNodeWithTag("home_farm_health_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_care_reminders_card"))
        composeRule.onNodeWithTag("home_care_reminders_card").assertIsDisplayed()
    }
}
