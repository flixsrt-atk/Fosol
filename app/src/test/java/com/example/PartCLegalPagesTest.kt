package com.example

import android.content.Context
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.legal.LegalDocType
import com.example.data.legal.LegalDocumentCatalog
import com.example.debug.PlaceholderUiAudit
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.auth.AuthScreen
import com.example.ui.components.AppNavigationDrawerSheet
import com.example.ui.components.LegalDocumentDialog
import com.example.ui.theme.HealthyCroppingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class PartCLegalPagesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun projectRoot(): File =
        generateSequence(File(System.getProperty("user.dir") ?: ".")) { it.parentFile }
            .first { File(it, "settings.gradle.kts").exists() }

    @Test
    fun `C1 static legal html pages exist, link together, are bilingual, and keep placeholders`() {
        val root = projectRoot()
        val indexHtml = File(root, "index.html").readText()
        val privacyHtml = File(root, "privacy-policy.html").readText()
        val termsHtml = File(root, "terms.html").readText()
        val deletionHtml = File(root, "account-deletion.html").readText()

        listOf(indexHtml, privacyHtml, termsHtml, deletionHtml).forEach { html ->
            assertTrue(html.contains("lang=\"bn\""))
            assertTrue(html.contains("lang=\"en\""))
            assertFalse("Unexpected INSERT_ token left in HTML", html.contains("INSERT_", ignoreCase = true))
            assertFalse("Broken mailto link left in draft HTML", html.contains("mailto:"))
            assertTrue(html.contains("HealthyCropping student project (draft)"))
            assertTrue(html.contains("To be provided before public release"))
            assertTrue(html.contains("Draft"))
        }

        // Navigation links between pages
        assertTrue(indexHtml.contains("privacy-policy.html"))
        assertTrue(indexHtml.contains("terms.html"))
        assertTrue(indexHtml.contains("account-deletion.html"))
        assertTrue(privacyHtml.contains("index.html"))
        assertTrue(privacyHtml.contains("terms.html"))
        assertTrue(privacyHtml.contains("account-deletion.html"))
        assertTrue(termsHtml.contains("index.html"))
        assertTrue(termsHtml.contains("privacy-policy.html"))
        assertTrue(termsHtml.contains("account-deletion.html"))
        assertTrue(deletionHtml.contains("index.html"))
        assertTrue(deletionHtml.contains("privacy-policy.html"))
        assertTrue(deletionHtml.contains("terms.html"))
    }

    @Test
    fun `C2 privacy policy html and offline asset cover all required disclosures`() {
        val root = projectRoot()
        val privacyHtml = File(root, "privacy-policy.html").readText()

        // Data collected, processors, cross-border storage, opt-in analytics, in-app deletion
        val expectedTokens = listOf(
            "Google",
            "Firebase",
            "Gemini",
            "MET Norway",
            "OpenStreetMap",
            "Overpass",
            "Nominatim",
            "opt",
            "Bangladesh",
            "13"
        )
        expectedTokens.forEach { token ->
            assertTrue("privacy-policy.html missing $token", privacyHtml.contains(token, ignoreCase = true))
        }

        val context = ApplicationProvider.getApplicationContext<Context>()
        val offlinePrivacy = LegalDocumentCatalog.loadDocument(context, LegalDocType.PRIVACY_POLICY)
        assertNotNull(offlinePrivacy)
        val doc = offlinePrivacy!!
        assertTrue(doc.sections.size >= 7)
        assertEquals("HealthyCropping student project (draft)", doc.legalEntity)
        assertEquals("To be provided before public release", doc.contactEmail)
        assertEquals("Draft", doc.effectiveDate)
        val allEnText = doc.sections.joinToString("\n") { "${it.headingEn} ${it.bodyEn}" }
        val allBnText = doc.sections.joinToString("\n") { "${it.headingBn} ${it.bodyBn}" }
        assertTrue(allEnText.contains("MET Norway"))
        assertTrue(allEnText.contains("OpenStreetMap"))
        assertTrue(allEnText.contains("opt", ignoreCase = true))
        assertTrue(allBnText.contains("MET Norway"))
        assertTrue(allBnText.contains("বাংলাদেশের বাইরে"))
    }

    @Test
    fun `C3 terms of use html and offline asset cover AI disclaimer, Krishi officer, license, warranty, re-acceptance`() {
        val root = projectRoot()
        val termsHtml = File(root, "terms.html").readText()
        listOf(
            "16123",
            "Krishi",
            "license",
            "warranty",
            "MET Norway",
            "OpenStreetMap",
            "To be confirmed before public release"
        ).forEach { token ->
            assertTrue("terms.html missing $token", termsHtml.contains(token, ignoreCase = true))
        }

        val context = ApplicationProvider.getApplicationContext<Context>()
        val offlineTerms = LegalDocumentCatalog.loadDocument(context, LegalDocType.TERMS_OF_USE)
        assertNotNull(offlineTerms)
        val doc = offlineTerms!!
        assertTrue(doc.sections.size >= 6)
        assertEquals("To be confirmed before public release", doc.governingLaw)
        val allEnText = doc.sections.joinToString("\n") { "${it.headingEn} ${it.bodyEn}" }
        val allBnText = doc.sections.joinToString("\n") { "${it.headingBn} ${it.bodyBn}" }
        assertTrue(allEnText.contains("not professional", ignoreCase = true))
        assertTrue(allEnText.contains("Krishi officer", ignoreCase = true))
        assertTrue(allEnText.contains("16123"))
        assertTrue(allBnText.contains("১৬১২৩") || allBnText.contains("16123"))
        assertTrue(allBnText.contains("কৃষি"))
    }

    @Test
    fun `C4 BuildConfig legal URLs are single source of truth and dialog switches Bangla English offline`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(BuildConfig.LEGAL_BASE_URL.startsWith("https://"))
        assertEquals("${BuildConfig.LEGAL_BASE_URL}/privacy-policy.html", BuildConfig.PRIVACY_POLICY_URL)
        assertEquals("${BuildConfig.LEGAL_BASE_URL}/terms.html", BuildConfig.TERMS_OF_USE_URL)
        assertEquals("${BuildConfig.LEGAL_BASE_URL}/account-deletion.html", BuildConfig.ACCOUNT_DELETION_URL)

        // Ensure duplicate legal URL strings were removed from strings.xml
        assertEquals(0, context.resources.getIdentifier("privacy_policy_url", "string", context.packageName))
        assertEquals(0, context.resources.getIdentifier("terms_of_use_url", "string", context.packageName))
        assertEquals(0, context.resources.getIdentifier("account_deletion_url", "string", context.packageName))

        // Verify Part B5 + legal INSERT_ audit passes with zero violations
        val violations = PlaceholderUiAudit.runFullAudit(context)
        assertTrue("Unexpected placeholder audit violations: $violations", violations.isEmpty())
        assertTrue(PlaceholderUiAudit.auditLegalPlaceholders(context).isEmpty())
        assertTrue(BuildConfig.LEGAL_DRAFT)
        assertFalse(BuildConfig.LEGAL_WEB_LINK_ENABLED)

        var openedWebUrl: String? = null
        var dismissed = false
        val bnStrings = stringsFor(AppLanguage.BANGLA)

        composeRule.setContent {
            HealthyCroppingTheme {
                LegalDocumentDialog(
                    docType = LegalDocType.TERMS_OF_USE,
                    initialLanguage = AppLanguage.BANGLA,
                    strings = bnStrings,
                    webUrl = BuildConfig.TERMS_OF_USE_URL,
                    onOpenWebUrl = { openedWebUrl = it },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("legal_document_dialog").assertIsDisplayed()
        composeRule.onNodeWithText(bnStrings.legalOfflineBadge).assertIsDisplayed()
        composeRule.onNodeWithTag("legal_draft_badge").assertIsDisplayed()
        composeRule.onNodeWithText(bnStrings.legalDraftBadge).assertIsDisplayed()
        composeRule.onNodeWithText("ব্যবহারের শর্তাবলি", substring = true).assertIsDisplayed()
        // Draft mode hides the external web link button while LEGAL_WEB_LINK_ENABLED is false
        composeRule.onNodeWithTag("legal_dialog_open_web_button").assertDoesNotExist()

        // Switch to English inside the offline viewer
        composeRule.onNodeWithTag("legal_lang_en_chip")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Terms of Use", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Draft", substring = false).assertIsDisplayed()

        composeRule.onNodeWithTag("legal_dialog_close_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(dismissed)
        assertEquals(null, openedWebUrl)
    }

    @Test
    fun `C4 LegalDocumentDialog hides Draft badge and shows web link when live flags are enabled`() {
        var openedWebUrl: String? = null
        val enStrings = stringsFor(AppLanguage.ENGLISH)

        composeRule.setContent {
            HealthyCroppingTheme {
                LegalDocumentDialog(
                    docType = LegalDocType.TERMS_OF_USE,
                    initialLanguage = AppLanguage.ENGLISH,
                    strings = enStrings,
                    webUrl = BuildConfig.TERMS_OF_USE_URL,
                    isDraft = false,
                    showWebLink = true,
                    onOpenWebUrl = { openedWebUrl = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("legal_draft_badge").assertDoesNotExist()
        composeRule.onNodeWithTag("legal_dialog_open_web_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(BuildConfig.TERMS_OF_USE_URL, openedWebUrl)
    }

    @Test
    fun `C4 AuthScreen exposes accessible offline Privacy Policy and Terms of Use links`() {
        val bnStrings = stringsFor(AppLanguage.BANGLA)
        composeRule.setContent {
            HealthyCroppingTheme {
                AuthScreen(
                    language = AppLanguage.BANGLA,
                    strings = bnStrings,
                    onLanguageChange = {},
                    onAuthSuccess = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_privacy_link_button")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("legal_document_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("legal_section_data_collected").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("legal_dialog_close_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_terms_link_button")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("legal_document_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("legal_section_ai_disclaimer").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `C4 AppNavigationDrawerSheet opens Privacy Policy and Terms of Use items`() {
        val enStrings = stringsFor(AppLanguage.ENGLISH)
        var privacyClicks = 0
        var termsClicks = 0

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
                    onOpenTermsAndPrivacy = {},
                    onOpenPrivacyPolicy = { privacyClicks++ },
                    onOpenTermsOfUse = { termsClicks++ },
                    onOpenAccountDeletion = {},
                    onOpenAbout = {},
                    onSignOutClick = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("menu_item_privacy_policy").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("menu_item_terms_of_use").performScrollTo().performClick()

        assertEquals(1, privacyClicks)
        assertEquals(1, termsClicks)
    }
}
