package com.example

import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.analytics.AnalyticsEvents
import com.example.data.legal.ConsentGateDecision
import com.example.data.legal.ConsentState
import com.example.data.legal.ConsentStateMachine
import com.example.data.legal.ConsentTelemetryController
import com.example.data.legal.ConsentVersions
import com.example.data.legal.TelemetryCollectionBackend
import com.example.data.repository.LanguageRepository
import com.example.debug.PlaceholderUiAudit
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.auth.ConsentGateScreen
import com.example.ui.components.AppNavigationDrawerSheet
import com.example.ui.components.TermsAndPrivacyDialog
import com.example.ui.theme.HealthyCroppingTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class PartDConsentGateTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @After
    fun resetTelemetryBackend() {
        ConsentTelemetryController.setBackendForTesting(null)
        AnalyticsEvents.setCollectionEnabled(false)
    }

    @Test
    fun `D6 consent state machine handles loading, not accepted, accepted, and version bump`() {
        assertEquals(ConsentGateDecision.Loading, ConsentStateMachine.evaluate(null, requiredVersion = 1))

        val unaccepted = ConsentState(termsVersion = 0, acceptedAtEpochMs = 0L, analyticsEnabled = false)
        val missingDecision = ConsentStateMachine.evaluate(unaccepted, requiredVersion = 1)
        assertTrue(missingDecision is ConsentGateDecision.RequireConsent)
        assertTrue(unaccepted.needsConsent(1))

        val missingTimestamp = ConsentState(termsVersion = 1, acceptedAtEpochMs = 0L, analyticsEnabled = true)
        assertTrue(ConsentStateMachine.evaluate(missingTimestamp, requiredVersion = 1) is ConsentGateDecision.RequireConsent)

        val acceptedV1 = ConsentState(termsVersion = 1, acceptedAtEpochMs = 1_700_000_000_000L, analyticsEnabled = false)
        val okDecision = ConsentStateMachine.evaluate(acceptedV1, requiredVersion = 1)
        assertTrue(okDecision is ConsentGateDecision.Accepted)
        assertFalse(acceptedV1.needsConsent(1))

        // Bumping requiredVersion forces re-acceptance even for already accepted users
        val bumpedDecision = ConsentStateMachine.evaluate(acceptedV1, requiredVersion = 2)
        assertTrue(bumpedDecision is ConsentGateDecision.RequireConsent)
        assertTrue(acceptedV1.needsConsent(2))
    }

    @Test
    fun `D3 manifest disables default Analytics and Crashlytics and controller gates telemetry on opt-in`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appInfo = context.packageManager.getApplicationInfo(
            context.packageName,
            PackageManager.GET_META_DATA
        )
        val meta = appInfo.metaData
        assertFalse(
            "firebase_analytics_collection_enabled must be false in AndroidManifest",
            meta.getBoolean("firebase_analytics_collection_enabled", true)
        )
        assertFalse(
            "firebase_crashlytics_collection_enabled must be false in AndroidManifest",
            meta.getBoolean("firebase_crashlytics_collection_enabled", true)
        )

        val analyticsCalls = mutableListOf<Boolean>()
        val crashlyticsCalls = mutableListOf<Boolean>()
        ConsentTelemetryController.setBackendForTesting(object : TelemetryCollectionBackend {
            override fun setAnalyticsEnabled(context: Context, enabled: Boolean) {
                analyticsCalls.add(enabled)
            }

            override fun setCrashlyticsEnabled(context: Context, enabled: Boolean) {
                crashlyticsCalls.add(enabled)
            }
        })

        // Before consent: never activates telemetry backend even if analyticsEnabled flag is somehow set
        val unaccepted = ConsentTelemetryController.sync(
            context = context,
            state = ConsentState(termsVersion = 0, acceptedAtEpochMs = 0L, analyticsEnabled = true),
            requiredVersion = 1
        )
        assertFalse(unaccepted)
        assertFalse(AnalyticsEvents.isCollectionEnabled)
        assertTrue(analyticsCalls.isEmpty())
        assertTrue(crashlyticsCalls.isEmpty())

        // Accepted without analytics opt-in: still disabled
        val acceptedNoTelemetry = ConsentTelemetryController.sync(
            context = context,
            state = ConsentState(termsVersion = 1, acceptedAtEpochMs = 1_700_000_000_000L, analyticsEnabled = false),
            requiredVersion = 1
        )
        assertFalse(acceptedNoTelemetry)
        assertFalse(AnalyticsEvents.isCollectionEnabled)
        assertTrue(analyticsCalls.isEmpty())

        // Accepted WITH analytics opt-in: enables both
        val acceptedWithTelemetry = ConsentTelemetryController.sync(
            context = context,
            state = ConsentState(termsVersion = 1, acceptedAtEpochMs = 1_700_000_000_000L, analyticsEnabled = true),
            requiredVersion = 1
        )
        assertTrue(acceptedWithTelemetry)
        assertTrue(AnalyticsEvents.isCollectionEnabled)
        assertEquals(listOf(true), analyticsCalls)
        assertEquals(listOf(true), crashlyticsCalls)

        // Turning opt-in off or resetting consent immediately disables both
        val turnedOff = ConsentTelemetryController.sync(
            context = context,
            state = ConsentState(termsVersion = 1, acceptedAtEpochMs = 1_700_000_000_000L, analyticsEnabled = false),
            requiredVersion = 1
        )
        assertFalse(turnedOff)
        assertFalse(AnalyticsEvents.isCollectionEnabled)
        assertEquals(listOf(true, false), analyticsCalls)
        assertEquals(listOf(true, false), crashlyticsCalls)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h640dp-mdpi")
    fun `D2 consent screen fits 360x640dp without scrolling at 1x in BN and EN and pins agree button at 1_4x`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val violations = PlaceholderUiAudit.runFullAudit(context)
        assertTrue("Unexpected placeholder audit violations: $violations", violations.isEmpty())

        var activeLanguage by mutableStateOf(AppLanguage.BANGLA)
        var activeScale by mutableStateOf(1.0f)
        var acceptedOptIn: Boolean? = null
        var exitCalls = 0

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            val strings = stringsFor(activeLanguage)
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = baseDensity.density,
                    fontScale = activeScale
                )
            ) {
                HealthyCroppingTheme(language = activeLanguage) {
                    ConsentGateScreen(
                        language = activeLanguage,
                        strings = strings,
                        onLanguageChange = { activeLanguage = it },
                        onAccept = { optIn -> acceptedOptIn = optIn },
                        onExitApp = { exitCalls++ }
                    )
                }
            }
        }

        // Verify both languages at 1.0x fit entirely within 360x640dp above the pinned button with no scrolling needed
        for (lang in listOf(AppLanguage.BANGLA, AppLanguage.ENGLISH)) {
            activeLanguage = lang
            activeScale = 1.0f
            composeRule.waitForIdle()
            val s = stringsFor(lang)

            val langToggleBounds = composeRule.onNodeWithTag("language_toggle_pill")
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
            val logoBounds = composeRule.onNodeWithTag("consent_app_logo")
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
            val titleBounds = composeRule.onNodeWithText(s.consentTitle)
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
            val bodyBounds = composeRule.onNodeWithText(s.consentSubtitle)
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
            val termsBounds = composeRule.onNodeWithTag("consent_terms_link_btn")
                .assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp)
                .getUnclippedBoundsInRoot()
            val privacyBounds = composeRule.onNodeWithTag("consent_privacy_link_btn")
                .assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp)
                .getUnclippedBoundsInRoot()
            val acceptBounds = composeRule.onNodeWithTag("consent_accept_button")
                .assertIsDisplayed()
                .assertIsEnabled()
                .assertHeightIsAtLeast(48.dp)
                .getUnclippedBoundsInRoot()

            assertTrue("Language toggle should be at top-left in $lang", langToggleBounds.left < 64.dp)
            assertTrue("Logo should sit below toggle in $lang", logoBounds.top >= langToggleBounds.bottom)
            assertTrue("Title should sit below logo in $lang", titleBounds.top >= logoBounds.bottom)
            assertTrue("Paragraph should sit below title in $lang", bodyBounds.top >= titleBounds.bottom)
            assertTrue("Terms link should be visible above pinned button in $lang", termsBounds.bottom <= acceptBounds.top)
            assertTrue("Privacy link should be visible above pinned button in $lang", privacyBounds.bottom <= acceptBounds.top)
            assertTrue("Agree button should fit within 640dp height in $lang", acceptBounds.bottom <= 640.dp)
            assertTrue("Agree button should be aligned bottom-right in $lang", acceptBounds.right >= 280.dp)

            // Removed controls must not be present
            assertTrue(composeRule.onAllNodesWithTag("consent_summary_card").fetchSemanticsNodes().isEmpty())
            assertTrue(composeRule.onAllNodesWithTag("consent_agree_checkbox").fetchSemanticsNodes().isEmpty())
            assertTrue(composeRule.onAllNodesWithTag("consent_analytics_toggle").fetchSemanticsNodes().isEmpty())
            assertTrue(composeRule.onAllNodesWithTag("consent_decline_button").fetchSemanticsNodes().isEmpty())
        }

        // Verify at 1.4x font scale in both languages that the Agree button stays pinned and visible
        for (lang in listOf(AppLanguage.BANGLA, AppLanguage.ENGLISH)) {
            activeLanguage = lang
            activeScale = 1.4f
            composeRule.waitForIdle()
            val acceptBounds = composeRule.onNodeWithTag("consent_accept_button")
                .assertIsDisplayed()
                .assertIsEnabled()
                .getUnclippedBoundsInRoot()
            assertTrue("Agree button must remain visible at 1.4x in $lang", acceptBounds.bottom <= 640.dp)
        }

        // Links open bundled offline legal documents
        activeLanguage = AppLanguage.BANGLA
        activeScale = 1.0f
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("consent_terms_link_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("legal_document_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("legal_draft_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("legal_dialog_open_web_button").assertDoesNotExist()
        composeRule.onNodeWithTag("legal_dialog_close_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("consent_privacy_link_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("legal_document_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("legal_dialog_close_button").performClick()
        composeRule.waitForIdle()

        // Single accept button always saves analytics = false
        composeRule.onNodeWithTag("consent_accept_button").performClick()
        composeRule.waitForIdle()
        assertEquals(false, acceptedOptIn)
        assertEquals(0, exitCalls)
    }

    @Test
    fun `D6 HealthyCroppingRoot blocks auth and bootstrap before acceptance even after Back and Decline`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val consentFlow = MutableStateFlow(ConsentState())
        var authProviderCalls = 0
        var bootstrapCalls = 0

        composeRule.setContent {
            HealthyCroppingRoot(
                authProvider = {
                    authProviderCalls++
                    Firebase.auth
                },
                requiredTermsVersion = ConsentVersions.CURRENT_TERMS_VERSION,
                consentFlowOverride = consentFlow,
                onPostConsentBootstrap = {
                    bootstrapCalls++
                }
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("consent_gate_screen").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("auth_screen").fetchSemanticsNodes().isEmpty())
        assertEquals("Firebase.auth must not be accessed before consent acceptance", 0, authProviderCalls)
        assertEquals("RemoteConfig/network bootstrap must not run before consent acceptance", 0, bootstrapCalls)

        // System Back must open Decline/Review dialog instead of reaching Auth
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("consent_decline_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("consent_decline_review_btn").performClick()
        composeRule.waitForIdle()

        assertTrue(composeRule.onAllNodesWithTag("auth_screen").fetchSemanticsNodes().isEmpty())
        assertEquals(0, authProviderCalls)
        assertEquals(0, bootstrapCalls)

        // Repeated Back presses must continue to keep Auth blocked until user accepts
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("consent_decline_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("consent_decline_review_btn").performClick()
        composeRule.waitForIdle()

        assertTrue(composeRule.onAllNodesWithTag("auth_screen").fetchSemanticsNodes().isEmpty())
        assertEquals(0, authProviderCalls)
        assertEquals(0, bootstrapCalls)

        // Accepting transitions cleanly to post-consent bootstrap and AuthScreen
        consentFlow.value = ConsentState(
            termsVersion = ConsentVersions.CURRENT_TERMS_VERSION,
            acceptedAtEpochMs = 1_700_000_000_000L,
            analyticsEnabled = false
        )
        composeRule.waitForIdle()

        assertTrue(composeRule.onAllNodesWithTag("consent_gate_screen").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("auth_screen").assertIsDisplayed()
        assertEquals(1, authProviderCalls)
        assertEquals(1, bootstrapCalls)
    }

    @Test
    fun `D5 TermsAndPrivacyDialog and navigation drawer expose accepted version, analytics toggle, and withdraw consent`() {
        val enStrings = stringsFor(AppLanguage.ENGLISH)
        var termsAndPrivacyMenuClicks = 0
        var withdrawClicks = 0
        var latestAnalyticsOptIn: Boolean? = null

        var showDialog by mutableStateOf(false)

        composeRule.setContent {
            HealthyCroppingTheme {
                AppNavigationDrawerSheet(
                    userName = "Farmer",
                    userEmail = "farmer@example.com",
                    userPhotoUrl = null,
                    upcomingReminderCount = 0,
                    currentLanguage = AppLanguage.ENGLISH,
                    strings = enStrings,
                    onSelectLanguage = {},
                    onOpenNearby = {},
                    onOpenReminderHub = {},
                    onOpenThemeAndColour = {},
                    onOpenLocalUnits = {},
                    onOpenTermsAndPrivacy = {
                        termsAndPrivacyMenuClicks++
                        showDialog = true
                    },
                    onOpenPrivacyPolicy = {},
                    onOpenTermsOfUse = {},
                    onOpenAccountDeletion = {},
                    onOpenAbout = {},
                    onSignOutClick = {}
                )
                if (showDialog) {
                    TermsAndPrivacyDialog(
                        consentState = ConsentState(
                            termsVersion = 1,
                            acceptedAtEpochMs = 1_700_000_000_000L,
                            analyticsEnabled = false
                        ),
                        language = AppLanguage.ENGLISH,
                        strings = enStrings,
                        onToggleAnalytics = { latestAnalyticsOptIn = it },
                        onOpenTermsOfUse = {},
                        onOpenPrivacyPolicy = {},
                        onWithdrawConsent = { withdrawClicks++ },
                        onDismiss = { showDialog = false }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("menu_item_privacy_policy").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("menu_item_terms_of_use").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("menu_item_terms_and_privacy").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, termsAndPrivacyMenuClicks)

        composeRule.onNodeWithTag("terms_and_privacy_dialog").assertIsDisplayed()
        composeRule.onNodeWithText(enStrings.termsPrivacyAcceptedVersionFmt.format(1), substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("terms_privacy_analytics_toggle")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(true, latestAnalyticsOptIn)

        composeRule.onNodeWithTag("terms_privacy_withdraw_button")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(1, withdrawClicks)
    }

    @Test
    fun `D6 pressing Back on consent screen and choosing exit finishes host activity`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val consentFlow = MutableStateFlow(ConsentState())

        composeRule.setContent {
            HealthyCroppingRoot(
                requiredTermsVersion = ConsentVersions.CURRENT_TERMS_VERSION,
                consentFlowOverride = consentFlow,
                onPostConsentBootstrap = {}
            )
        }
        composeRule.waitForIdle()

        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("consent_decline_exit_btn")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        assertTrue("Host activity should finish after clicking Exit app", composeRule.activity.isFinishing)
    }

    @Test
    fun `D6 DataStore fresh install shows consent, accept skips gate on reopen, version bump re-shows gate`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val langRepo = LanguageRepository(context)
        runBlocking { langRepo.clearUserDataKeepingLanguage() }

        var mountRoot by mutableStateOf(true)
        var targetVersion by mutableStateOf(ConsentVersions.CURRENT_TERMS_VERSION)

        try {
            composeRule.setContent {
                if (mountRoot) {
                    HealthyCroppingRoot(
                        requiredTermsVersion = targetVersion,
                        onPostConsentBootstrap = {}
                    )
                }
            }
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("consent_gate_screen").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("consent_gate_screen").assertIsDisplayed()

            // Accept on fresh install -> persists to DataStore (with analytics = false) and advances to AuthScreen
            composeRule.onNodeWithTag("consent_accept_button").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("auth_screen").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("auth_screen").assertIsDisplayed()

            // Simulate app restart with same version -> skips ConsentGateScreen directly to AuthScreen
            mountRoot = false
            composeRule.waitForIdle()
            mountRoot = true
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("auth_screen").fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(composeRule.onAllNodesWithTag("consent_gate_screen").fetchSemanticsNodes().isEmpty())

            // Simulate app update with bumped CURRENT_TERMS_VERSION -> forces ConsentGateScreen again
            mountRoot = false
            composeRule.waitForIdle()
            targetVersion = ConsentVersions.CURRENT_TERMS_VERSION + 1
            mountRoot = true
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("consent_gate_screen").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("consent_gate_screen").assertIsDisplayed()
            assertTrue(composeRule.onAllNodesWithTag("auth_screen").fetchSemanticsNodes().isEmpty())
        } finally {
            runBlocking { langRepo.clearUserDataKeepingLanguage() }
        }
    }
}
