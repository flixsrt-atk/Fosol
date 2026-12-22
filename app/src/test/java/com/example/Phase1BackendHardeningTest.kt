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
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.firebase.AppCheckProviderMode
import com.example.data.firebase.AppCheckTokenStatus
import com.example.data.model.CandidateDisease
import com.example.data.model.CropType
import com.example.data.model.RecommendedProduct
import com.example.data.model.ScanRecord
import com.example.data.repository.AiExecutionClient
import com.example.data.repository.AuthExpiredException
import com.example.data.repository.CropAiRepository
import com.example.data.repository.RemoteConfigRepository
import com.example.data.repository.RemoteConfigSnapshot
import com.example.data.repository.StructuredTaskType
import com.example.data.repository.safeThinkingLevelForModel
import com.example.data.repository.sanitizePromptInput
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.components.BeforeAfterRecoveryCard
import com.example.ui.components.DiagnosisDetailContent
import com.example.ui.screens.ScanScreen
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.viewmodel.BeforeAfterUiState
import com.example.ui.viewmodel.DiagnosisUiState
import com.example.ui.viewmodel.FollowUpUiState
import com.example.ui.viewmodel.UiState
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ThinkingLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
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
class Phase1BackendHardeningTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeAiClient(
        var directJsonHandler: suspend (String, ThinkingLevel, StructuredTaskType, Content) -> String = { _, _, _, _ ->
            validDiagnosisJson()
        },
        var directStreamHandler: (String, ThinkingLevel, String) -> Flow<String> = { _, _, _ ->
            flow { emit("Consult Upazila DAE officer.") }
        },
        var templateTextHandler: suspend (String, Map<String, Any>) -> String = { _, _ ->
            validDiagnosisJson()
        },
        var templateStreamHandler: (String, Map<String, Any>) -> Flow<String> = { _, _ ->
            flow { emit("Template follow-up response.") }
        }
    ) : AiExecutionClient {
        val directJsonCalls = mutableListOf<Triple<String, ThinkingLevel, StructuredTaskType>>()
        val directStreamCalls = mutableListOf<Pair<String, ThinkingLevel>>()
        val templateTextCalls = mutableListOf<String>()
        val templateStreamCalls = mutableListOf<String>()

        override suspend fun generateDirectJson(
            modelName: String,
            thinkingLevel: ThinkingLevel,
            task: StructuredTaskType,
            prompt: Content
        ): String {
            directJsonCalls += Triple(modelName, thinkingLevel, task)
            return directJsonHandler(modelName, thinkingLevel, task, prompt)
        }

        override fun generateDirectStream(
            modelName: String,
            thinkingLevel: ThinkingLevel,
            prompt: String
        ): Flow<String> {
            directStreamCalls += modelName to thinkingLevel
            return directStreamHandler(modelName, thinkingLevel, prompt)
        }

        override suspend fun generateTemplateText(
            templateId: String,
            inputs: Map<String, Any>
        ): String {
            templateTextCalls += templateId
            return templateTextHandler(templateId, inputs)
        }

        override fun generateTemplateStream(
            templateId: String,
            inputs: Map<String, Any>
        ): Flow<String> {
            templateStreamCalls += templateId
            return templateStreamHandler(templateId, inputs)
        }
    }

    private fun sampleBitmap(): Bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
        eraseColor(Color.rgb(34, 139, 34))
    }

    private fun sampleScan(): ScanRecord = ScanRecord(
        id = "scan_p1_2",
        userId = "farmer_1",
        cropType = "RICE",
        cropDisplayName = "Rice",
        diseaseName = "Leaf Blast",
        scientificName = "Magnaporthe oryzae",
        healthStatus = "MILD",
        confidencePercent = 82L,
        recoveryProbability = 75L,
        summary = "Blast lesions observed on upper rice leaves.",
        symptoms = listOf("Spindle spots on leaves"),
        immediateActions = listOf("Drain stagnant water carefully"),
        preventionTips = listOf("Avoid excessive nitrogen")
    )

    @Test
    fun `safeThinkingLevelForModel enforces LOW on hydrogen and flash models and allows MINIMAL on flash-lite`() {
        assertEquals(ThinkingLevel.LOW, safeThinkingLevelForModel("gemini-4-hydrogen", ThinkingLevel.MINIMAL))
        assertEquals(ThinkingLevel.LOW, safeThinkingLevelForModel("gemini-3.8-flash", ThinkingLevel.MINIMAL))
        assertEquals(ThinkingLevel.LOW, safeThinkingLevelForModel("gemini-4-argon", ThinkingLevel.MINIMAL))
        assertEquals(ThinkingLevel.MINIMAL, safeThinkingLevelForModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL))
        assertEquals(ThinkingLevel.LOW, safeThinkingLevelForModel("gemini-3.5-flash-lite", ThinkingLevel.LOW))
    }

    @Test
    fun `remote config default primary and fallback models match hardened defaults`() {
        assertEquals("gemini-4-hydrogen", RemoteConfigRepository.DEFAULT_PRIMARY_MODEL)
        assertEquals("gemini-3.5-flash-lite", RemoteConfigRepository.DEFAULT_FALLBACK_MODEL)
    }

    @Test
    fun `prompt templates handle diagnosis comparison followup and translation when enabled`() = runBlocking {
        val fakeClient = FakeAiClient(
            templateTextHandler = { templateId, _ ->
                when (templateId) {
                    "crop_diagnosis_v2" -> validDiagnosisJson()
                    "before_after_comparison_v2" -> """{"recoveryProbability":84,"comparisonSummary":"Lesions dried up","observedDifferences":["Greener shoots"]}"""
                    "scan_translation_v2" -> """{"cropDisplayName":"ধান","cropVariety":"","plantOverview":"","diseaseName":"ব্লাস্ট","summary":"পাতায় দাগ কমেছে","symptoms":["মাকু আকৃতির দাগ"],"immediateActions":["সেচ নিয়ন্ত্রণ করুন"],"preventionTips":["সুষম সার দিন"],"nearbySummary":"","agronomistNote":"কৃষি অফিসে যোগাযোগ করুন","comparisonSummary":"","observedDifferences":[],"followUpQuestion":"","followUpAnswer":"","candidateDiseases":[{"name":"বাদামী দাগ","distinguishingHint":"ডিম্বাকৃতির বাদামী দাগ"}],"recommendedProducts":[{"title":"নিরাপদ অনুমোদিত ছত্রাকনাশক","doseGuide":"লেবেল অনুযায়ী","waitingPeriod":"১৪ দিন","protectiveGear":"গ্লাভস ও মাস্ক"}]}"""
                    else -> error("Unexpected template $templateId")
                }
            },
            templateStreamHandler = { templateId, _ ->
                assertEquals("agronomist_followup_v2", templateId)
                flow {
                    emit("Check ")
                    emit("Check with Upazila DAE officer.")
                }
            }
        )
        var nonForcedAppCheckCalls = 0
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = CropAiRepository(
            appContext = context,
            aiClientOverride = fakeClient,
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = true) },
            appCheckVerifier = { _, forceRefresh ->
                if (!forceRefresh) nonForcedAppCheckCalls++
                AppCheckTokenStatus(validJwt = true, mode = AppCheckProviderMode.DEBUG_EMULATOR)
            },
            authRefresher = { false }
        )

        val diag = repo.diagnoseCropImage(sampleBitmap(), CropType.RICE, null, null, AppLanguage.ENGLISH)
        assertTrue(diag.isSuccess)
        assertEquals(listOf("crop_diagnosis_v2"), fakeClient.templateTextCalls)
        assertTrue(fakeClient.directJsonCalls.isEmpty())
        assertEquals(0, nonForcedAppCheckCalls)

        val cmp = repo.compareBeforeAfterImages(sampleBitmap(), sampleBitmap(), sampleScan(), AppLanguage.ENGLISH)
        assertTrue(cmp.isSuccess)
        assertEquals(84, cmp.getOrThrow().recoveryProbability)

        val scanWithGrounds = sampleScan().copy(
            candidateDiseases = listOf(
                CandidateDisease(name = "Brown Spot", scientificName = "Bipolaris oryzae", confidencePercent = 40, distinguishingHint = "Oval brown spots").toWireString()
            ),
            recommendedProducts = listOf(
                RecommendedProduct(
                    id = "prod_1",
                    title = "Approved Fungicide",
                    activeIngredient = "Tricyclazole 75% WP",
                    doseGuide = "Follow label",
                    waitingPeriod = "14 days",
                    protectiveGear = "Gloves",
                    verificationRequired = false
                ).toWireString()
            )
        )
        val trans = repo.translateScanContent(scanWithGrounds, "Ask DAE", null, emptyList(), null, null, AppLanguage.BANGLA)
        assertTrue(trans.isSuccess)
        val translated = trans.getOrThrow()
        assertEquals("ব্লাস্ট", translated.diseaseName)
        assertEquals("বাদামী দাগ", translated.candidateDiseases.first().name)
        assertEquals("নিরাপদ অনুমোদিত ছত্রাকনাশক", translated.recommendedProducts.first().title)

        val chunks = repo.askAgronomistStream(sampleScan(), "What next?", AppLanguage.ENGLISH).toList()
        assertEquals(listOf("Check ", "Check with Upazila DAE officer."), chunks)
        assertEquals(listOf("agronomist_followup_v2"), fakeClient.templateStreamCalls)
        assertTrue(fakeClient.directStreamCalls.isEmpty())
        assertEquals(0, nonForcedAppCheckCalls)
    }

    @Test
    fun `sanitizePromptInput strips template delimiters newlines and caps length`() {
        val raw = "BRRI\n{{system}}\r\n<|override|> --- \"quoted\"   " + "a".repeat(200)
        val cleaned = sanitizePromptInput(raw, maxLength = 80)
        assertEquals(80, cleaned.length)
        assertFalse(cleaned.contains("{{"))
        assertFalse(cleaned.contains("}}"))
        assertFalse(cleaned.contains("<|"))
        assertFalse(cleaned.contains("|>"))
        assertFalse(cleaned.contains("---"))
        assertFalse(cleaned.contains("\n"))
        assertFalse(cleaned.contains("\""))
    }

    @Test
    fun `template failure falls back seamlessly to direct primary model`() = runBlocking {
        val fakeClient = FakeAiClient(
            templateTextHandler = { _, _ -> throw IllegalStateException("Template 404 not published") },
            directJsonHandler = { modelName, _, _, _ ->
                assertEquals("gemini-4-hydrogen", modelName)
                validDiagnosisJson()
            }
        )
        val repo = CropAiRepository(
            appContext = null,
            aiClientOverride = fakeClient,
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = true) },
            appCheckVerifier = { _, _ -> AppCheckTokenStatus(validJwt = true, mode = AppCheckProviderMode.DEBUG_EMULATOR) },
            authRefresher = { false }
        )

        val res = repo.diagnoseCropImage(sampleBitmap(), CropType.RICE, null, null, AppLanguage.ENGLISH)
        assertTrue(res.isSuccess)
        assertEquals(listOf("crop_diagnosis_v2"), fakeClient.templateTextCalls)
        assertEquals(listOf("gemini-4-hydrogen"), fakeClient.directJsonCalls.map { it.first })
    }

    @Test
    fun `http 400 and app check 403 errors do not fail over to fallback model`() = runBlocking {
        val client400 = FakeAiClient(
            directJsonHandler = { _, _, _, _ ->
                throw IllegalArgumentException("HTTP 400 Invalid argument: unsupported parameter")
            }
        )
        val repo400 = CropAiRepository(
            appContext = null,
            aiClientOverride = client400,
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = false) },
            appCheckVerifier = { _, _ -> AppCheckTokenStatus(validJwt = true, mode = AppCheckProviderMode.DEBUG_EMULATOR) },
            authRefresher = { false }
        )
        val res400 = repo400.diagnoseCropImage(sampleBitmap(), CropType.RICE, null, null, AppLanguage.ENGLISH)
        assertTrue(res400.isFailure)
        assertEquals(listOf("gemini-4-hydrogen"), client400.directJsonCalls.map { it.first })

        val context = ApplicationProvider.getApplicationContext<Context>()
        val client403 = FakeAiClient(
            directJsonHandler = { _, _, _, _ ->
                throw SecurityException("HTTP 403 App Check token rejected")
            }
        )
        var refreshCalls = 0
        val repo403 = CropAiRepository(
            appContext = context,
            aiClientOverride = client403,
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = false) },
            appCheckVerifier = { _, force ->
                if (force) refreshCalls++
                AppCheckTokenStatus(validJwt = true, mode = AppCheckProviderMode.DEBUG_EMULATOR)
            },
            authRefresher = { false }
        )
        val res403 = repo403.diagnoseCropImage(sampleBitmap(), CropType.RICE, null, null, AppLanguage.ENGLISH)
        assertTrue(res403.isFailure)
        assertEquals(1, refreshCalls)
        assertTrue(client403.directJsonCalls.all { it.first == "gemini-4-hydrogen" })
    }

    @Test
    fun `transient 429 or 503 error fails over from primary to fallback model`() = runBlocking {
        val fakeClient = FakeAiClient(
            directJsonHandler = { modelName, _, _, _ ->
                if (modelName == "gemini-4-hydrogen") {
                    throw RuntimeException("HTTP 503 Service Unavailable - high demand")
                }
                validDiagnosisJson()
            },
            directStreamHandler = { modelName, _, _ ->
                flow {
                    if (modelName == "gemini-4-hydrogen") {
                        throw RuntimeException("HTTP 429 Too many requests")
                    }
                    emit("Fallback agronomist reply")
                }
            }
        )
        val repo = CropAiRepository(
            appContext = null,
            aiClientOverride = fakeClient,
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = false) },
            appCheckVerifier = { _, _ -> AppCheckTokenStatus(validJwt = true, mode = AppCheckProviderMode.DEBUG_EMULATOR) },
            authRefresher = { false }
        )

        val diag = repo.diagnoseCropImage(sampleBitmap(), CropType.RICE, null, null, AppLanguage.ENGLISH)
        assertTrue(diag.isSuccess)
        assertEquals(
            listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite"),
            fakeClient.directJsonCalls.map { it.first }
        )

        val streamChunks = repo.askAgronomistStream(sampleScan(), "Spray?", AppLanguage.ENGLISH).toList()
        assertEquals(listOf("Fallback agronomist reply"), streamChunks)
        assertTrue(fakeClient.directStreamCalls.any { it.first == "gemini-3.5-flash-lite" })
    }

    @Test
    fun `auth 401 refreshes silently when possible or throws AuthExpiredException without model failover`() = runBlocking {
        // Case A: refresh fails -> throws AuthExpiredException, zero fallback calls
        val clientFail = FakeAiClient(
            directJsonHandler = { _, _, _, _ ->
                throw RuntimeException("HTTP 401 UNAUTHENTICATED: Invalid ID token")
            }
        )
        val repoFail = CropAiRepository(
            appContext = null,
            aiClientOverride = clientFail,
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = false) },
            appCheckVerifier = { _, _ -> AppCheckTokenStatus(validJwt = true, mode = AppCheckProviderMode.DEBUG_EMULATOR) },
            authRefresher = { false }
        )
        val failRes = repoFail.diagnoseCropImage(sampleBitmap(), CropType.RICE, null, null, AppLanguage.ENGLISH)
        assertTrue(failRes.isFailure)
        val err = failRes.exceptionOrNull()
        assertTrue(err is AuthExpiredException)
        assertTrue(CropAiRepository.isAuthExpiredError(err))
        assertEquals(listOf("gemini-4-hydrogen"), clientFail.directJsonCalls.map { it.first })

        // Case B: silent refresh succeeds -> retries primary model and succeeds
        var attempts = 0
        val clientRecover = FakeAiClient(
            directJsonHandler = { _, _, _, _ ->
                attempts++
                if (attempts == 1) {
                    throw RuntimeException("HTTP 401 UNAUTHENTICATED: token expired")
                }
                validDiagnosisJson()
            }
        )
        var refreshCalled = false
        val repoRecover = CropAiRepository(
            appContext = null,
            aiClientOverride = clientRecover,
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = false) },
            appCheckVerifier = { _, _ -> AppCheckTokenStatus(validJwt = true, mode = AppCheckProviderMode.DEBUG_EMULATOR) },
            authRefresher = {
                refreshCalled = true
                true
            }
        )
        val recoverRes = repoRecover.diagnoseCropImage(sampleBitmap(), CropType.RICE, null, null, AppLanguage.ENGLISH)
        assertTrue(refreshCalled)
        assertTrue(recoverRes.isSuccess)
        assertEquals(listOf("gemini-4-hydrogen", "gemini-4-hydrogen"), clientRecover.directJsonCalls.map { it.first })
    }

    @Test
    fun `reauth UI surfaces and triggers on ScanScreen error`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var scanReauthClicked = false

        composeRule.setContent {
            HealthyCroppingTheme {
                ScanScreen(
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    isOnline = true,
                    selectedCrop = CropType.RICE,
                    selectedVariety = "",
                    farmerNotes = "Spotted leaves",
                    selectedFarmId = null,
                    farmsState = UiState.Success(emptyList()),
                    diagnosisState = DiagnosisUiState.Error(
                        message = strings.authSessionExpiredDesc,
                        requiresReauth = true
                    ),
                    followUpState = FollowUpUiState.Idle,
                    onSelectCrop = {},
                    onUpdateVariety = {},
                    onUpdateFarmerNotes = {},
                    onSelectFarm = {},
                    onAnalyzePhoto = { _, _, _, _, _ -> },
                    onRefineOfflineSymptom = {},
                    onAskFollowUp = { _, _ -> },
                    onResetScan = {},
                    onReauthenticateClick = { scanReauthClicked = true }
                )
            }
        }
        composeRule.onNodeWithTag("reauth_action_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(scanReauthClicked)
        composeRule.onNodeWithText(strings.authSessionExpiredTitle).assertIsDisplayed()
    }

    @Test
    fun `reauth UI surfaces and triggers on DiagnosisDetailContent followup error`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var followUpReauthClicked = false

        composeRule.setContent {
            HealthyCroppingTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DiagnosisDetailContent(
                        scan = sampleScan(),
                        strings = strings,
                        language = AppLanguage.ENGLISH,
                        isOnline = true,
                        followUpState = FollowUpUiState.Error(
                            message = strings.authSessionExpiredDesc,
                            requiresReauth = true
                        ),
                        onAskFollowUp = {},
                        onReauthenticateClick = { followUpReauthClicked = true }
                    )
                }
            }
        }
        composeRule.onNodeWithTag("diagnosis_ask_agronomist_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("followup_reauth_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(followUpReauthClicked)
    }

    @Test
    fun `reauth UI surfaces and triggers on BeforeAfterRecoveryCard error`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var beforeAfterReauthClicked = false

        composeRule.setContent {
            HealthyCroppingTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    BeforeAfterRecoveryCard(
                        scan = sampleScan(),
                        followUpScan = null,
                        beforeAfterState = BeforeAfterUiState(
                            errorMessage = strings.authSessionExpiredDesc,
                            requiresReauth = true
                        ),
                        strings = strings,
                        onReauthenticateClick = { beforeAfterReauthClicked = true }
                    )
                }
            }
        }
        composeRule.onNodeWithTag("before_after_reauth_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(beforeAfterReauthClicked)
        assertFalse(strings.authReauthenticateBtn.isBlank())
    }

    companion object {
        private fun validDiagnosisJson(): String = """
            {
              "detectedCropCategory": "RICE",
              "detectedCropName": "Rice (ধান)",
              "plantOverview": "Major staple cereal crop grown in Bangladesh.",
              "diseaseName": "Rice Leaf Blast",
              "scientificName": "Magnaporthe oryzae",
              "detectedVariety": "BRRI dhan29",
              "healthStatus": "MILD",
              "confidencePercent": 86,
              "recoveryProbability": 78,
              "summary": "Characteristic spindle-shaped lesions observed on upper rice leaves.",
              "symptoms": ["Gray-center diamond spots", "Yellowish halo on leaf blades"],
              "immediateActions": ["Maintain balanced shallow irrigation"],
              "preventionTips": ["Avoid split over-application of urea"],
              "agronomistNote": "Consult the Upazila Agriculture Office for field confirmation.",
              "nearbySolutionsAdvisory": "Visit your nearest Upazila DAE office or licensed agro dealer.",
              "imageIssue": "NONE",
              "candidateDiseases": [],
              "recommendedProductQueries": ["rice blast"]
            }
        """.trimIndent()
    }
}
