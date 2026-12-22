package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.media.ExifInterface
import androidx.compose.foundation.layout.Box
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
import com.example.data.firebase.AiExecutionPath
import com.example.data.firebase.AppCheckProviderMode
import com.example.data.firebase.AppCheckTokenStatus
import com.example.data.firebase.ScanDiagnosticsTracker
import com.example.data.firebase.ScanImageSource
import com.example.data.model.CropType
import com.example.data.model.FarmRecord
import com.example.data.model.ScanRecord
import com.example.data.offline.NetworkMonitor
import com.example.data.offline.OfflineCropAnalyzer
import com.example.data.offline.PendingScanQueue
import com.example.data.offline.ScanImageCodec
import com.example.data.offline.ScanPhotoDecodeResult
import com.example.data.repository.AiExecutionClient
import com.example.data.repository.CropAiRepository
import com.example.data.repository.FarmAndScanRepository
import com.example.data.repository.RemoteConfigRepository
import com.example.data.repository.RemoteConfigSnapshot
import com.example.data.repository.StructuredTaskType
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.components.DiagnosisDetailContent
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.viewmodel.DiagnosisUiState
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.type.APINotConfiguredException
import android.os.Looper
import com.google.firebase.ai.type.Candidate
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ContentBlockedException
import com.google.firebase.ai.type.FinishReason
import com.google.firebase.ai.type.FirebaseAIException
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.InvalidAPIKeyException
import com.google.firebase.ai.type.InvalidLocationException
import com.google.firebase.ai.type.InvalidStateException
import com.google.firebase.ai.type.PermissionMissingException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.SerializationException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ServiceDisabledException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.UnsupportedUserLocationException
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class, PublicPreviewAPI::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class PartAIntermittentScanFixTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeAiClient(
        var directJsonHandler: suspend (String, ThinkingLevel, StructuredTaskType, Content) -> String = { _, _, _, _ ->
            validDiagnosisJson()
        }
    ) : AiExecutionClient {
        val directJsonCalls = mutableListOf<String>()

        override suspend fun generateDirectJson(
            modelName: String,
            thinkingLevel: ThinkingLevel,
            task: StructuredTaskType,
            prompt: Content
        ): String {
            directJsonCalls += modelName
            return directJsonHandler(modelName, thinkingLevel, task, prompt)
        }

        override fun generateDirectStream(
            modelName: String,
            thinkingLevel: ThinkingLevel,
            prompt: String
        ): Flow<String> = flow { emit("Consult Upazila DAE officer.") }

        override suspend fun generateTemplateText(
            templateId: String,
            inputs: Map<String, Any>
        ): String = validDiagnosisJson()

        override fun generateTemplateStream(
            templateId: String,
            inputs: Map<String, Any>
        ): Flow<String> = flow { emit("Consult Upazila DAE officer.") }
    }

    private class FakeNetworkMonitor(
        context: Context,
        var onlineOnRefresh: Boolean = true
    ) : NetworkMonitor(context) {
        private val flow = MutableStateFlow(false)
        override val isOnline: StateFlow<Boolean> = flow
        override fun refresh(): Boolean = onlineOnRefresh
    }

    private class FakeFarmAndScanRepository(
        context: Context,
        var nextSaveResultFactory: () -> Result<ScanRecord>
    ) : FarmAndScanRepository(
        db = FirebaseFirestore.getInstance(FirebaseApp.getInstance()),
        isOnlineProvider = { true },
        appContext = context
    ) {
        var saveCalls = 0

        override fun observeFarms(userId: String): Flow<List<FarmRecord>> = flowOf(emptyList())
        override fun observeScans(userId: String): Flow<List<ScanRecord>> = flowOf(emptyList())

        override suspend fun saveScan(
            userId: String,
            scan: ScanRecord,
            fullImageBase64: String?
        ): Result<ScanRecord> {
            saveCalls++
            return nextSaveResultFactory()
        }

        override suspend fun linkFollowUpScan(
            userId: String,
            parentScanId: String,
            followUpScanId: String
        ): Result<Unit> = Result.success(Unit)
    }

    @Before
    fun setUp() {
        ScanDiagnosticsTracker.clear()
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setProjectId("healthycropping-test")
                    .setApplicationId("1:123456789:android:abcdef123456")
                    .setApiKey("AIzaSyTestKeyForRobolectric12345678")
                    .build()
            )
        }
    }

    @After
    fun tearDown() {
        ScanDiagnosticsTracker.clear()
        runCatching { Dispatchers.resetMain() }
    }

    private fun sampleBitmap(width: Int = 160, height: Int = 160): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                // High-contrast alternating green/light leaf-vein texture so ImageQualityAnalyzer passes sharpness/exposure
                val isVein = (x + y) % 4 == 0
                pixels[y * width + x] = if (isVein) Color.rgb(185, 220, 145) else Color.rgb(38, 128, 48)
            }
        }
        bmp.setPixels(pixels, 0, width, 0, 0, width, height)
        return bmp
    }

    private fun <T : FirebaseAIException> aiEx(
        cls: Class<T>,
        message: String,
        cause: Throwable? = null
    ): T = cls.getDeclaredConstructor(String::class.java, Throwable::class.java)
        .newInstance(message, cause)

    private fun newRequestTimeout(message: String, cause: Throwable? = null): RequestTimeoutException =
        RequestTimeoutException::class.java
            .getDeclaredConstructor(String::class.java, Throwable::class.java, List::class.java)
            .newInstance(message, cause, emptyList<Content>())

    private fun newUnsupportedLocation(): UnsupportedUserLocationException =
        UnsupportedUserLocationException::class.java
            .getDeclaredConstructor()
            .newInstance()

    private fun newResponseStopped(): ResponseStoppedException {
        val candidate = Candidate::class.java
            .getDeclaredConstructor(
                Content::class.java,
                List::class.java,
                com.google.firebase.ai.type.CitationMetadata::class.java,
                FinishReason::class.java,
                String::class.java,
                com.google.firebase.ai.type.GroundingMetadata::class.java,
                com.google.firebase.ai.type.UrlContextMetadata::class.java
            )
            .newInstance(
                content { text("") },
                emptyList<com.google.firebase.ai.type.SafetyRating>(),
                null,
                FinishReason.SAFETY,
                "Stopped due to safety",
                null,
                null
            )
        val resp = GenerateContentResponse::class.java
            .getDeclaredConstructor(
                List::class.java,
                InferenceSource::class.java,
                com.google.firebase.ai.type.PromptFeedback::class.java,
                com.google.firebase.ai.type.UsageMetadata::class.java,
                String::class.java
            )
            .newInstance(listOf(candidate), InferenceSource.IN_CLOUD, null, null, null)
        return ResponseStoppedException::class.java
            .getDeclaredConstructor(GenerateContentResponse::class.java, Throwable::class.java)
            .newInstance(resp, null)
    }

    @Test
    fun `A2 unknown exception fails over inside same attempt and does not apply cooldown to next scan`() = runBlocking {
        var firstAttempt = true
        val fakeClient = FakeAiClient { modelName, _, _, _ ->
            if (firstAttempt && modelName == "gemini-4-hydrogen") {
                throw aiEx(UnknownException::class.java, "Something unexpected happened.", IOException("reset"))
            }
            validDiagnosisJson()
        }
        val repo = CropAiRepository(
            appContext = null,
            aiClientOverride = fakeClient,
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = false) },
            appCheckVerifier = { _, _ -> AppCheckTokenStatus(validJwt = true, mode = AppCheckProviderMode.DEBUG_EMULATOR) },
            authRefresher = { false }
        )

        val res1 = repo.diagnoseCropImage(
            bitmap = sampleBitmap(),
            cropType = CropType.RICE,
            cropVariety = null,
            farmerNotes = null,
            language = AppLanguage.BANGLA,
            imageSource = ScanImageSource.GALLERY,
            isOnlineHint = true
        )
        assertTrue(res1.isSuccess)
        assertEquals(listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite"), fakeClient.directJsonCalls)

        // Next user attempt must still try primary gemini-4-hydrogen first (no cross-attempt cooldown).
        firstAttempt = false
        val res2 = repo.diagnoseCropImage(
            bitmap = sampleBitmap(),
            cropType = CropType.RICE,
            cropVariety = null,
            farmerNotes = null,
            language = AppLanguage.BANGLA,
            imageSource = ScanImageSource.CAMERA,
            isOnlineHint = true
        )
        assertTrue(res2.isSuccess)
        assertEquals(
            listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite", "gemini-4-hydrogen"),
            fakeClient.directJsonCalls
        )
    }

    @Test
    fun `A6 transient double failure auto-retries once with fresh app check token and A1 records context`() = runBlocking {
        var tokenChecks = 0
        var aiCalls = 0
        val delays = mutableListOf<Long>()
        val fakeClient = FakeAiClient { modelName, _, _, _ ->
            aiCalls++
            if (aiCalls <= 2) {
                throw aiEx(
                    UnknownException::class.java,
                    "Something unexpected happened.",
                    IOException("TLS handshake abort on $modelName")
                )
            }
            validDiagnosisJson()
        }
        val repo = CropAiRepository(
            appContext = null,
            aiClientOverride = fakeClient,
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = false) },
            appCheckVerifier = { _, forceRefresh ->
                assertTrue("Auto-retry must request an uncached/fresh token", forceRefresh)
                tokenChecks++
                AppCheckTokenStatus(validJwt = true, mode = AppCheckProviderMode.RECAPTCHA)
            },
            authRefresher = { false },
            delayFn = { ms -> delays += ms }
        )

        // Pass 1 fails on both primary & fallback -> automatic retry mints fresh token & succeeds on primary.
        val recovered = repo.diagnoseCropImage(
            bitmap = sampleBitmap(),
            cropType = CropType.RICE,
            cropVariety = null,
            farmerNotes = null,
            language = AppLanguage.BANGLA,
            imageSource = ScanImageSource.CAMERA,
            isOnlineHint = true
        )
        assertTrue(recovered.isSuccess)
        assertEquals(1, tokenChecks)
        assertEquals(1, delays.size)
        assertEquals(
            listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite", "gemini-4-hydrogen"),
            fakeClient.directJsonCalls
        )

        // Now force all calls to fail so A1 diagnostics + Bangla localization are recorded.
        val alwaysFailRepo = CropAiRepository(
            appContext = null,
            aiClientOverride = FakeAiClient { _, _, _, _ ->
                throw aiEx(UnknownException::class.java, "Something unexpected happened.", IOException("Stream closed"))
            },
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = false) },
            appCheckVerifier = { _, _ ->
                AppCheckTokenStatus(validJwt = true, mode = AppCheckProviderMode.RECAPTCHA)
            },
            authRefresher = { false },
            delayFn = { _ -> }
        )
        val failed = alwaysFailRepo.diagnoseCropImage(
            bitmap = sampleBitmap(),
            cropType = CropType.RICE,
            cropVariety = null,
            farmerNotes = null,
            language = AppLanguage.BANGLA,
            imageSource = ScanImageSource.GALLERY,
            isOnlineHint = true
        )
        assertTrue(failed.isFailure)
        val msg = failed.exceptionOrNull()?.message.orEmpty()
        assertFalse(msg.contains("Something unexpected happened"))
        assertEquals(stringsFor(AppLanguage.BANGLA).aiErrorNetwork, msg)

        val record = ScanDiagnosticsTracker.lastError.value
        assertNotNull(record)
        assertTrue(record!!.online)
        assertEquals(ScanImageSource.GALLERY, record.source)
        assertEquals(AiExecutionPath.CLIENT, record.executionPath)
        assertEquals("gemini-3.5-flash-lite", record.modelUsed)
        assertTrue(record.limitedUseTokenUsed)
        assertTrue(record.imageSizeBytes > 0L)
        assertEquals(UnknownException::class.java.name, record.exceptionClass)
        assertTrue(record.causeChain.any { it.contains("IOException") && it.contains("Stream closed") })
    }

    @Test
    fun `A2 permanent AI errors never fail over to fallback or retry`() = runBlocking {
        val permanentErrors = listOf<FirebaseAIException>(
            aiEx(PermissionMissingException::class.java, "PERMISSION_DENIED"),
            aiEx(QuotaExceededException::class.java, "RESOURCE_EXHAUSTED"),
            aiEx(ContentBlockedException::class.java, "Safety block"),
            aiEx(PromptBlockedException::class.java, "Prompt blocked"),
            aiEx(InvalidAPIKeyException::class.java, "API key invalid"),
            newUnsupportedLocation()
        )
        for (err in permanentErrors) {
            var tokenCalls = 0
            val fakeClient = FakeAiClient { _, _, _, _ -> throw err }
            val repo = CropAiRepository(
                appContext = null,
                aiClientOverride = fakeClient,
                remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = false) },
                appCheckVerifier = { _, _ ->
                    tokenCalls++
                    AppCheckTokenStatus(validJwt = true, mode = AppCheckProviderMode.DEBUG_EMULATOR)
                },
                authRefresher = { false },
                delayFn = { _ -> }
            )
            val result = repo.diagnoseCropImage(
                bitmap = sampleBitmap(),
                cropType = CropType.RICE,
                cropVariety = null,
                farmerNotes = null,
                language = AppLanguage.BANGLA,
                imageSource = ScanImageSource.CAMERA,
                isOnlineHint = true
            )
            assertTrue("Expected failure for ${err.javaClass.simpleName}", result.isFailure)
            assertEquals(
                "Permanent error ${err.javaClass.simpleName} must not fail over or retry",
                listOf("gemini-4-hydrogen"),
                fakeClient.directJsonCalls
            )
            assertEquals(0, tokenCalls)
        }
    }

    @Test
    fun `SerializationException fails over to fallback in same attempt and retries once if both fail`() = runBlocking {
        // Case 1: primary throws SerializationException, fallback succeeds in same attempt
        val failoverClient = FakeAiClient { modelName, _, _, _ ->
            if (modelName == "gemini-4-hydrogen") {
                throw aiEx(SerializationException::class.java, "Bad schema json")
            }
            validDiagnosisJson()
        }
        val failoverRepo = CropAiRepository(
            appContext = null,
            aiClientOverride = failoverClient,
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = false) },
            appCheckVerifier = { _, _ ->
                AppCheckTokenStatus(validJwt = true, mode = AppCheckProviderMode.RECAPTCHA)
            },
            authRefresher = { false },
            delayFn = { _ -> }
        )
        val okRes = failoverRepo.diagnoseCropImage(
            bitmap = sampleBitmap(),
            cropType = CropType.RICE,
            cropVariety = null,
            farmerNotes = null,
            language = AppLanguage.ENGLISH,
            imageSource = ScanImageSource.CAMERA,
            isOnlineHint = true
        )
        assertTrue(okRes.isSuccess)
        assertEquals(
            listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite"),
            failoverClient.directJsonCalls
        )

        // Case 2: both models keep throwing SerializationException -> 1 retry pass (4 total calls), localized error
        val alwaysBadClient = FakeAiClient { _, _, _, _ ->
            throw aiEx(SerializationException::class.java, "Malformed JSON payload")
        }
        val alwaysBadRepo = CropAiRepository(
            appContext = null,
            aiClientOverride = alwaysBadClient,
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = false) },
            appCheckVerifier = { _, _ ->
                AppCheckTokenStatus(validJwt = true, mode = AppCheckProviderMode.RECAPTCHA)
            },
            authRefresher = { false },
            delayFn = { _ -> }
        )
        val failRes = alwaysBadRepo.diagnoseCropImage(
            bitmap = sampleBitmap(),
            cropType = CropType.RICE,
            cropVariety = null,
            farmerNotes = null,
            language = AppLanguage.ENGLISH,
            imageSource = ScanImageSource.GALLERY,
            isOnlineHint = true
        )
        assertTrue(failRes.isFailure)
        assertEquals(
            listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite", "gemini-4-hydrogen", "gemini-3.5-flash-lite"),
            alwaysBadClient.directJsonCalls
        )
        assertEquals(
            stringsFor(AppLanguage.ENGLISH).aiErrorInvalidResponse,
            failRes.exceptionOrNull()?.message
        )
    }

    @Test
    fun `A3 invalid limited-use App Check token does not poison future attempts`() = runBlocking {
        var checkCount = 0
        val fakeFailClient = FakeAiClient { _, _, _, _ ->
            throw aiEx(PermissionMissingException::class.java, "App Check token is invalid (403).")
        }
        val repo1 = CropAiRepository(
            appContext = null,
            aiClientOverride = fakeFailClient,
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = false) },
            appCheckVerifier = { _, forceRefresh ->
                assertTrue(forceRefresh)
                checkCount++
                AppCheckTokenStatus(
                    validJwt = false,
                    mode = AppCheckProviderMode.RECAPTCHA,
                    failureReason = "Attestation throttled"
                )
            },
            authRefresher = { false },
            delayFn = { _ -> }
        )
        val firstFail = repo1.diagnoseCropImage(sampleBitmap(), CropType.RICE, null, null, AppLanguage.ENGLISH)
        assertTrue(firstFail.isFailure)
        assertEquals(1, checkCount)

        // Attempt 2 starts clean without any latched invalid token status: even if 403 happens once,
        // fetching a fresh limited-use token recovers cleanly.
        var attempt2Calls = 0
        val fakeRecoverClient = FakeAiClient { _, _, _, _ ->
            attempt2Calls++
            if (attempt2Calls == 1) {
                throw aiEx(PermissionMissingException::class.java, "App Check token is invalid (403).")
            }
            validDiagnosisJson()
        }
        val repo2 = CropAiRepository(
            appContext = null,
            aiClientOverride = fakeRecoverClient,
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = false) },
            appCheckVerifier = { _, forceRefresh ->
                assertTrue(forceRefresh)
                checkCount++
                AppCheckTokenStatus(validJwt = true, mode = AppCheckProviderMode.RECAPTCHA)
            },
            authRefresher = { false },
            delayFn = { _ -> }
        )
        val secondRes = repo2.diagnoseCropImage(sampleBitmap(), CropType.RICE, null, null, AppLanguage.ENGLISH)
        assertTrue(secondRes.isSuccess)
        assertEquals(2, checkCount)
    }

    @Test
    fun `A6 all FirebaseAIException subtypes map to localized Bangla and English without raw SDK text`() {
        val repo = CropAiRepository(
            appContext = null,
            aiClientOverride = FakeAiClient(),
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = false) },
            appCheckVerifier = { _, _ -> AppCheckTokenStatus(validJwt = true, mode = AppCheckProviderMode.DEBUG_EMULATOR) },
            authRefresher = { false }
        )
        val cases = listOf<FirebaseAIException>(
            aiEx(UnknownException::class.java, "Something unexpected happened.", RuntimeException("boom")),
            aiEx(ServerException::class.java, "Internal error encountered"),
            newRequestTimeout("Timed out"),
            aiEx(QuotaExceededException::class.java, "Quota exceeded"),
            aiEx(ContentBlockedException::class.java, "Blocked content"),
            aiEx(PromptBlockedException::class.java, "Blocked prompt"),
            newResponseStopped(),
            aiEx(PermissionMissingException::class.java, "Permission denied"),
            aiEx(InvalidAPIKeyException::class.java, "Bad API key"),
            aiEx(APINotConfiguredException::class.java, "Not configured"),
            aiEx(ServiceDisabledException::class.java, "Service disabled"),
            newUnsupportedLocation(),
            aiEx(InvalidLocationException::class.java, "Bad location"),
            aiEx(SerializationException::class.java, "JSON parse failed"),
            aiEx(InvalidStateException::class.java, "Bad live state")
        )
        for (ex in cases) {
            val bn = repo.resolveUserFacingErrorMessage(ex, AppLanguage.BANGLA)
            val en = repo.resolveUserFacingErrorMessage(ex, AppLanguage.ENGLISH)
            assertTrue("Bangla empty for ${ex.javaClass.simpleName}", bn.isNotBlank())
            assertTrue("English empty for ${ex.javaClass.simpleName}", en.isNotBlank())
            assertFalse("Raw SDK text leaked in BN: $bn", bn.contains("Something unexpected happened"))
            assertFalse("Raw SDK text leaked in EN: $en", en.contains("Something unexpected happened"))
        }
    }

    @Test
    fun `A5 ScanImageCodec rotates EXIF 90deg image and downscales oversized gallery photo`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempFile = File(context.cacheDir, "exif_rotate_test.jpg")
        try {
            val largeBmp = sampleBitmap(width = 2400, height = 1600)
            FileOutputStream(tempFile).use { out ->
                largeBmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            ExifInterface(tempFile.absolutePath).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
                saveAttributes()
            }

            val res = ScanImageCodec.decodeScanBitmapFromFile(tempFile, maxDimPx = 1200)
            assertTrue(res is ScanPhotoDecodeResult.Success)
            val decoded = (res as ScanPhotoDecodeResult.Success).bitmap
            assertTrue(
                "Expected rotated portrait height > width, got ${decoded.width}x${decoded.height}",
                decoded.height > decoded.width
            )
            assertTrue(maxOf(decoded.width, decoded.height) <= 1200)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `A4 Firestore rules rejection keeps AI diagnosis visible with retry save button and recovers on retry`() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fakeClient = FakeAiClient()
        val aiRepo = CropAiRepository(
            appContext = context,
            aiClientOverride = fakeClient,
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = false) },
            appCheckVerifier = { _, _ -> AppCheckTokenStatus(validJwt = true, mode = AppCheckProviderMode.DEBUG_EMULATOR) },
            authRefresher = { false }
        )
        var shouldFailSave = true
        val fakeFarmRepo = FakeFarmAndScanRepository(context) {
            if (shouldFailSave) {
                Result.failure(
                    FirebaseFirestoreException(
                        "PERMISSION_DENIED: Missing or insufficient permissions.",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED
                    )
                )
            } else {
                Result.success(
                    ScanRecord(
                        id = "saved_retry_1",
                        userId = "farmer_a4",
                        cropType = CropType.RICE.wireName,
                        cropDisplayName = "ধান",
                        diseaseName = "Rice Blast",
                        scientificName = "Magnaporthe oryzae",
                        healthStatus = "MILD",
                        confidencePercent = 84L,
                        summary = "Lesions detected."
                    )
                )
            }
        }
        val viewModel = MainViewModel(
            repository = fakeFarmRepo,
            aiRepository = aiRepo,
            networkMonitor = FakeNetworkMonitor(context, onlineOnRefresh = true),
            offlineAnalyzer = OfflineCropAnalyzer(context),
            pendingQueue = PendingScanQueue(context),
            currentUserId = "farmer_a4",
            remoteConfigRepository = RemoteConfigRepository()
        )

        viewModel.analyzeCropPhoto(
            bitmap = sampleBitmap(),
            cropType = CropType.RICE,
            cropVariety = null,
            farmerNotes = null,
            selectedFarm = null,
            language = AppLanguage.BANGLA,
            bypassDuplicateCheck = true,
            imageSource = ScanImageSource.CAMERA
        )

        withTimeout(5_000L) {
            while (viewModel.diagnosisState.value !is DiagnosisUiState.Success) {
                shadowOf(Looper.getMainLooper()).idle()
                delay(20L)
            }
        }
        val afterFailState = viewModel.diagnosisState.value as DiagnosisUiState.Success
        assertFalse(afterFailState.savedToHistory)
        assertEquals(stringsFor(AppLanguage.BANGLA).scanSavePermissionDeniedDesc, afterFailState.saveErrorMessage)
        assertEquals("Rice Blast", afterFailState.scan.diseaseName)

        var retriedInUi = false
        composeRule.setContent {
            HealthyCroppingTheme {
                Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DiagnosisDetailContent(
                        scan = afterFailState.scan,
                        strings = stringsFor(AppLanguage.BANGLA),
                        language = AppLanguage.BANGLA,
                        savedBadgeVisible = afterFailState.savedToHistory,
                        saveErrorMessage = afterFailState.saveErrorMessage,
                        isRetryingSave = afterFailState.isRetryingSave,
                        onRetrySaveClick = { retriedInUi = true }
                    )
                }
            }
        }
        composeRule.onNodeWithTag("diagnosis_save_error_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Rice Blast").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("diagnosis_retry_save_button").performScrollTo().performClick()
        assertTrue(retriedInUi)

        shouldFailSave = false
        viewModel.retrySaveDiagnosis(AppLanguage.BANGLA)
        withTimeout(5_000L) {
            while (true) {
                shadowOf(Looper.getMainLooper()).idle()
                val cur = viewModel.diagnosisState.value as? DiagnosisUiState.Success
                if (cur != null && cur.savedToHistory && !cur.isRetryingSave) break
                delay(20L)
            }
        }
        val afterRetryState = viewModel.diagnosisState.value as DiagnosisUiState.Success
        assertTrue(afterRetryState.savedToHistory)
        assertEquals(null, afterRetryState.saveErrorMessage)
        assertEquals("saved_retry_1", afterRetryState.scan.id)
        assertEquals(2, fakeFarmRepo.saveCalls)
    }

    companion object {
        fun validDiagnosisJson(): String = """
            {
              "detectedCropCategory": "RICE",
              "detectedCropName": "Rice",
              "detectedVariety": "BRRI dhan29",
              "plantOverview": "Staple paddy crop.",
              "diseaseName": "Rice Blast",
              "scientificName": "Magnaporthe oryzae",
              "healthStatus": "MILD",
              "confidencePercent": 84,
              "recoveryProbability": 78,
              "imageIssue": "NONE",
              "summary": "Diamond shaped blast lesions on upper foliage.",
              "symptoms": ["Spindle spots"],
              "immediateActions": ["Drain excess water", "Consult local Upazila DAE officer"],
              "preventionTips": ["Balance nitrogen fertilizer"],
              "candidateDiseases": [],
              "recommendedProducts": [],
              "nearbySolutionsAdvisory": "Contact local Upazila Agriculture Office.",
              "agronomistNote": "Confirm dose with SAAO before spraying."
            }
        """.trimIndent()
    }
}
