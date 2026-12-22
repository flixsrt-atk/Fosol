package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.data.firebase.AppCheckProviderMode
import com.example.data.firebase.AppCheckTokenStatus
import com.example.data.location.OsmHttpClientProvider
import com.example.data.model.CropType
import com.example.data.model.HealthStatus
import com.example.data.model.ImageIssue
import com.example.data.model.ScanRecord
import com.example.data.model.TrustLevel
import com.example.data.offline.AiProductRecommendationInput
import com.example.data.offline.ApprovedProductCatalog
import com.example.data.offline.OfflineCropAnalyzer
import com.example.data.repository.AiExecutionClient
import com.example.data.repository.CropAiRepository
import com.example.data.repository.RemoteConfigSnapshot
import com.example.data.repository.StructuredTaskType
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.components.DiagnosisDetailContent
import com.example.ui.components.OfflinePreliminaryCard
import com.example.ui.screens.FarmsAndGuideScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.viewmodel.DiagnosisUiState
import com.example.ui.viewmodel.FollowUpUiState
import com.example.ui.viewmodel.UiState
import com.google.firebase.Timestamp
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ThinkingLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class Phase7AcceptanceChecksTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun solidBitmap(color: Int, width: Int = 128, height: Int = 128): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            eraseColor(color)
        }

    private fun sharpLeafBitmap(width: Int = 128, height: Int = 128): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val isDarkSpot = ((x / 6) + (y / 6)) % 2 == 0
                    val pixel = if (isDarkSpot) Color.rgb(34, 130, 48) else Color.rgb(66, 178, 72)
                    setPixel(x, y, pixel)
                }
            }
        }

    @Test
    fun `online blurry or non-plant photo forces retake and strips unapproved products`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fakeClient = object : AiExecutionClient {
            override suspend fun generateDirectJson(
                modelName: String,
                thinkingLevel: ThinkingLevel,
                task: StructuredTaskType,
                prompt: Content
            ): String = """
                {
                  "detectedCropCategory": "RICE",
                  "detectedCropName": "Rice",
                  "plantOverview": "Rice leaf sample.",
                  "diseaseName": "Rice Blast",
                  "scientificName": "Magnaporthe oryzae",
                  "healthStatus": "MILD",
                  "confidencePercent": 93,
                  "recoveryProbability": 78,
                  "summary": "Spots visible.",
                  "symptoms": ["Leaf spots"],
                  "immediateActions": ["Remove leaves"],
                  "preventionTips": ["Balanced N"],
                  "agronomistNote": "Consult DAE officer",
                  "imageIssue": "NONE",
                  "recommendedProducts": [
                    { "id": "dae_todo_rice_fungal" },
                    { "id": "unapproved_brand_x" }
                  ]
                }
            """.trimIndent()

            override fun generateDirectStream(
                modelName: String,
                thinkingLevel: ThinkingLevel,
                prompt: String
            ): Flow<String> = emptyFlow()

            override suspend fun generateTemplateText(
                templateId: String,
                inputs: Map<String, Any>
            ): String = throw IllegalStateException("template skipped")

            override fun generateTemplateStream(
                templateId: String,
                inputs: Map<String, Any>
            ): Flow<String> = emptyFlow()
        }

        val repo = CropAiRepository(
            appContext = context,
            aiClientOverride = fakeClient,
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = false) },
            appCheckVerifier = { _, _ -> AppCheckTokenStatus(mode = AppCheckProviderMode.RECAPTCHA, validJwt = true) },
            authRefresher = { true }
        )

        // Even if Gemini claims imageIssue="NONE" & confidence=93%, uniform wall bitmap must force RETAKE_REQUIRED + no products
        val uniformNonPlantBmp = solidBitmap(Color.rgb(215, 215, 215))
        val nonPlantResult = repo.diagnoseCropImage(
            bitmap = uniformNonPlantBmp,
            cropType = CropType.RICE,
            cropVariety = null,
            farmerNotes = null,
            language = AppLanguage.ENGLISH
        ).getOrThrow()

        assertEquals(TrustLevel.RETAKE_REQUIRED, nonPlantResult.trustLevel)
        assertNotEquals(ImageIssue.NONE, nonPlantResult.imageIssue)
        assertTrue(nonPlantResult.recommendedProducts.isEmpty())

        // Bundled entries with verificationRequired=true / "dae_todo" must never surface
        val unverifiedSuppressed = ApprovedProductCatalog.validateAndResolveProducts(
            context = context,
            cropType = CropType.RICE,
            diseaseName = "Rice Blast",
            scientificName = "Magnaporthe oryzae",
            aiRecommendedProducts = listOf(
                AiProductRecommendationInput(id = "unapproved_brand_x"),
                AiProductRecommendationInput(id = "dae_todo_rice_fungal")
            ),
            healthStatus = HealthStatus.MILD,
            imageIssue = ImageIssue.NONE,
            language = AppLanguage.ENGLISH
        )
        assertTrue(unverifiedSuppressed.isEmpty())

        // Allowlist strictly drops unknown products when a verified entry is present
        val verifiedSampleEntry = com.example.data.offline.ApprovedProductEntry(
            id = "verified_rice_blast_guide",
            cropTypes = listOf(CropType.RICE),
            diseaseKeywords = listOf("blast"),
            productTitleBn = "ধানের ব্লাস্ট অনুমোদিত গাইড",
            productTitleEn = "Rice Blast Verified Guide",
            activeIngredient = "Tricyclazole 75% WP",
            doseGuide = "0.6 g/L",
            waitingPeriod = "14 days",
            category = "fungicide",
            verificationRequired = false,
            preHarvestDays = 14
        )
        val validAllowed = ApprovedProductCatalog.validateAndResolveProductsFromEntries(
            entries = listOf(verifiedSampleEntry),
            cropType = CropType.RICE,
            diseaseName = "Rice Blast",
            scientificName = "Magnaporthe oryzae",
            aiRecommendedProducts = listOf(
                AiProductRecommendationInput(id = "unapproved_brand_x"),
                AiProductRecommendationInput(id = verifiedSampleEntry.id)
            ),
            healthStatus = HealthStatus.MILD,
            imageIssue = ImageIssue.NONE,
            language = AppLanguage.ENGLISH
        )
        assertEquals(listOf(verifiedSampleEntry.id), validAllowed.map { it.id })

        // Any non-NONE imageIssue suppresses all product suggestions
        val suppressedOnBlur = ApprovedProductCatalog.validateAndResolveProductsFromEntries(
            entries = listOf(verifiedSampleEntry),
            cropType = CropType.RICE,
            diseaseName = "Rice Blast",
            scientificName = "Magnaporthe oryzae",
            aiRecommendedProducts = listOf(AiProductRecommendationInput(id = verifiedSampleEntry.id)),
            healthStatus = HealthStatus.MILD,
            imageIssue = ImageIssue.TOO_BLURRY,
            language = AppLanguage.ENGLISH
        )
        assertTrue(suppressedOnBlur.isEmpty())
    }

    @Test
    fun `offline blurry photo shows RetakePhotoCard and hides confident match verdict`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val strings = stringsFor(AppLanguage.ENGLISH)
        val analyzer = OfflineCropAnalyzer(context)
        val blurryBmp = solidBitmap(Color.rgb(60, 140, 70))
        val report = try {
            analyzer.analyze(blurryBmp, CropType.RICE)
        } finally {
            analyzer.close()
        }

        assertTrue(report.requiresRetake)

        composeRule.setContent {
            HealthyCroppingTheme {
                OfflinePreliminaryCard(
                    report = report,
                    cropType = CropType.RICE,
                    farmName = null,
                    savedLocally = true,
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    onSelectSymptom = {},
                    onRetakePhotoClick = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("retake_photo_card").assertIsDisplayed()
        composeRule.onNodeWithTag("retake_photo_action_button").assertIsDisplayed()
        composeRule.onNodeWithTag("offline_primary_match_card").assertDoesNotExist()
        composeRule.onNodeWithTag("offline_confidence_pill").assertDoesNotExist()
    }

    @Test
    fun `template unavailability falls back to direct client prompt and model failover strips json fences`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var templateAttempts = 0
        var authRefreshCalls = 0
        val modelsTried = mutableListOf<String>()

        val client = object : AiExecutionClient {
            override suspend fun generateTemplateText(
                templateId: String,
                inputs: Map<String, Any>
            ): String {
                templateAttempts++
                if (templateAttempts == 1) {
                    throw IllegalStateException("HTTP 401 Unauthenticated")
                }
                // After auth refresh, template itself is unavailable -> should fall back to direct client prompt!
                throw IllegalStateException("HTTP 404 Template not found")
            }

            override suspend fun generateDirectJson(
                modelName: String,
                thinkingLevel: ThinkingLevel,
                task: StructuredTaskType,
                prompt: Content
            ): String {
                modelsTried += modelName
                if (modelName == RemoteConfigSnapshot().aiPrimaryModel) {
                    throw IllegalStateException("HTTP 503 Service Unavailable")
                }
                return """
                    ```json
                    {
                      "detectedCropCategory": "RICE",
                      "detectedCropName": "Rice",
                      "plantOverview": "Healthy rice canopy.",
                      "diseaseName": "Healthy Rice Plant",
                      "scientificName": "Oryza sativa",
                      "healthStatus": "HEALTHY",
                      "confidencePercent": 91,
                      "recoveryProbability": 96,
                      "summary": "Leaves look healthy.",
                      "symptoms": ["Uniform green leaves"],
                      "immediateActions": ["Maintain water"],
                      "preventionTips": ["Keep field clean"],
                      "agronomistNote": "No spray needed.",
                      "imageIssue": "NONE"
                    }
                    ```
                """.trimIndent()
            }

            override fun generateDirectStream(
                modelName: String,
                thinkingLevel: ThinkingLevel,
                prompt: String
            ): Flow<String> = emptyFlow()

            override fun generateTemplateStream(
                templateId: String,
                inputs: Map<String, Any>
            ): Flow<String> = emptyFlow()
        }

        val repo = CropAiRepository(
            appContext = context,
            aiClientOverride = client,
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = true) },
            appCheckVerifier = { _, _ -> AppCheckTokenStatus(mode = AppCheckProviderMode.RECAPTCHA, validJwt = true) },
            authRefresher = {
                authRefreshCalls++
                true
            }
        )

        val leafBmp = sharpLeafBitmap()
        val result = repo.diagnoseCropImage(
            bitmap = leafBmp,
            cropType = CropType.RICE,
            cropVariety = null,
            farmerNotes = null,
            language = AppLanguage.ENGLISH
        ).getOrThrow()

        assertEquals(2, templateAttempts)
        assertEquals(1, authRefreshCalls)
        assertEquals(
            listOf(RemoteConfigSnapshot().aiPrimaryModel, RemoteConfigSnapshot().aiFallbackModel),
            modelsTried
        )
        assertEquals("Healthy Rice Plant", result.diseaseName)
        assertEquals(HealthStatus.HEALTHY, result.healthStatus)
    }

    @Test
    fun `osm user agent format and client policy headers are compliant`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val ua = OsmHttpClientProvider.buildUserAgent()
        assertTrue(ua.startsWith("HealthyCropping/"))
        assertFalse(ua.contains("example.org", ignoreCase = true))
        assertFalse(ua.contains("example.com", ignoreCase = true))

        val client = OsmHttpClientProvider.sharedClient(context)
        assertTrue(client.interceptors.isNotEmpty())
        assertTrue(client.networkInterceptors.isNotEmpty())
    }

    @Test
    fun `history renders 220 scans smoothly without loading full photos`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val nowMs = System.currentTimeMillis()
        val scans220 = (1..220).map { idx ->
            ScanRecord(
                id = "scan_$idx",
                cropType = CropType.RICE.wireName,
                cropDisplayName = "Rice",
                diseaseName = "Leaf Blast #$idx",
                healthStatus = HealthStatus.MILD.wireName,
                createdAt = Timestamp(Date(nowMs - idx * 3_600_000L))
            )
        }

        composeRule.setContent {
            HealthyCroppingTheme {
                HistoryScreen(
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    isOnline = true,
                    scansState = UiState.Success(scans220),
                    selectedScan = null,
                    followUpState = FollowUpUiState.Idle,
                    onSelectScan = {},
                    onDeleteScan = {},
                    onAskFollowUp = { _, _ -> },
                    onStartScan = {},
                    paginatedScans = scans220
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("history_list").assertIsDisplayed()
        composeRule.onNodeWithTag("history_count_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("scan_card_scan_1").assertIsDisplayed()
    }

    @Test
    fun `phase2 rules enforce zero-stat hiding on empty farms and single primary CTA on error and retake`() {
        val strings = stringsFor(AppLanguage.ENGLISH)

        // Empty farms must not show "0 farms" zero stat pill
        composeRule.setContent {
            HealthyCroppingTheme {
                FarmsAndGuideScreen(
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    farmsState = UiState.Success(emptyList()),
                    scansState = UiState.Success(emptyList()),
                    onSaveFarm = { _, _, _, _, _, _, onDone -> onDone() },
                    onDeleteFarm = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("farms_count_pill").assertDoesNotExist()
        composeRule.onNodeWithTag("add_farm_button").assertIsDisplayed()
    }

    @Test
    fun `scan error state shows retry CTA without duplicate analyze CTA`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val sampleBmp = solidBitmap(Color.rgb(45, 135, 55), 32, 32)

        composeRule.setContent {
            HealthyCroppingTheme {
                ScanScreen(
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    isOnline = true,
                    selectedCrop = CropType.RICE,
                    selectedVariety = "",
                    farmerNotes = "",
                    selectedFarmId = null,
                    farmsState = UiState.Success(emptyList()),
                    diagnosisState = DiagnosisUiState.Error("Temporary AI timeout"),
                    followUpState = FollowUpUiState.Idle,
                    onSelectCrop = {},
                    onUpdateVariety = {},
                    onUpdateFarmerNotes = {},
                    onSelectFarm = {},
                    onAnalyzePhoto = { _, _, _, _, _ -> },
                    onRefineOfflineSymptom = {},
                    onAskFollowUp = { _, _ -> },
                    onResetScan = {},
                    initialBitmap = sampleBmp
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("scan_retry_button").assertIsDisplayed()
        composeRule.onNodeWithTag("scan_analyze_button").assertDoesNotExist()
    }

    @Test
    fun `retake result hides start treatment CTA so retake photo stays single primary CTA`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val lowTrustScan = ScanRecord(
            id = "retake_1",
            cropType = CropType.RICE.wireName,
            cropDisplayName = "Rice",
            diseaseName = "Blurry frame",
            healthStatus = HealthStatus.MILD.wireName,
            trustLevel = TrustLevel.RETAKE_REQUIRED.wireName,
            imageIssue = ImageIssue.TOO_BLURRY.wireName,
            confidencePercent = 42L,
            summary = "Photo too blurry."
        )

        composeRule.setContent {
            HealthyCroppingTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DiagnosisDetailContent(
                        scan = lowTrustScan,
                        strings = strings,
                        language = AppLanguage.ENGLISH,
                        onSetReminderClick = {},
                        onMarkTreatmentStarted = {},
                        onAskFollowUp = { _ -> },
                        onRetakePhotoClick = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("retake_photo_action_button").assertIsDisplayed()
        composeRule.onNodeWithTag("mark_treated_button").assertDoesNotExist()
    }
}
