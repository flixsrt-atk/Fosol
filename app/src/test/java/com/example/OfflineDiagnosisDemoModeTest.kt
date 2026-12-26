package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.example.data.firebase.AppCheckProviderMode
import com.example.data.firebase.AppCheckTokenStatus
import com.example.data.model.CropType
import com.example.data.model.FarmRecord
import com.example.data.model.ImageIssue
import com.example.data.model.ScanRecord
import com.example.data.model.TrustLevel
import com.example.data.offline.NetworkMonitor
import com.example.data.offline.OfflineCropAnalyzer
import com.example.data.offline.OfflineDiagnosisDemoMapper
import com.example.data.offline.PendingScanQueue
import com.example.data.repository.AiExecutionClient
import com.example.data.repository.CropAiRepository
import com.example.data.repository.FarmAndScanRepository
import com.example.data.repository.RemoteConfigRepository
import com.example.data.repository.RemoteConfigSnapshot
import com.example.data.repository.StructuredTaskType
import com.example.i18n.AppLanguage
import com.example.ui.viewmodel.DiagnosisUiState
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class, PublicPreviewAPI::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfflineDiagnosisDemoModeTest {

    private class AlwaysOnlineNetworkMonitor(context: Context) : NetworkMonitor(context) {
        private val flow = MutableStateFlow(true)
        override val isOnline: StateFlow<Boolean> = flow
        override fun refresh(): Boolean = true
    }

    private class CountingAiClient : AiExecutionClient {
        var jsonCalls = 0
        var templateCalls = 0

        override suspend fun generateDirectJson(
            modelName: String,
            thinkingLevel: ThinkingLevel,
            task: StructuredTaskType,
            prompt: Content
        ): String {
            jsonCalls++
            throw IllegalStateException("Should never call online AI in demo mode")
        }

        override fun generateDirectStream(
            modelName: String,
            thinkingLevel: ThinkingLevel,
            prompt: String
        ): Flow<String> = emptyFlow()

        override suspend fun generateTemplateText(
            templateId: String,
            inputs: Map<String, Any>
        ): String {
            templateCalls++
            throw IllegalStateException("Should never call online template AI in demo mode")
        }

        override fun generateTemplateStream(
            templateId: String,
            inputs: Map<String, Any>
        ): Flow<String> = emptyFlow()
    }

    private class FakeFarmRepo(context: Context) : FarmAndScanRepository(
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
            return Result.success(scan)
        }
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:123456789:android:abcdef123456")
                    .setApiKey("test-api-key-only-for-robolectric")
                    .setProjectId("test-project-id")
                    .build()
            )
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleLeafBitmap(): Bitmap =
        Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(92, 118, 48))
        }

    @Test
    fun `demo mapper produces complete bilingual ScanRecord with no retake gate`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val analyzer = OfflineCropAnalyzer(context)
        val report = analyzer.analyze(
            bitmap = sampleLeafBitmap(),
            cropType = CropType.RICE,
            alwaysGenerateResult = true
        )

        val bundle = OfflineDiagnosisDemoMapper.buildDemoScan(
            report = report,
            requestedCrop = CropType.RICE,
            cropVariety = "BRRI dhan29",
            farmerNotes = "brown spots",
            selectedFarm = null,
            language = AppLanguage.BANGLA,
            userId = "demo_user",
            photoHash = "abcd",
            thumbBase64 = null,
            parentScanId = null,
            scanId = "offline_demo_test"
        )

        assertEquals(ImageIssue.NONE, bundle.scan.imageIssueEnum())
        assertTrue(bundle.scan.trustLevelEnum() in listOf(TrustLevel.HIGH, TrustLevel.MEDIUM))
        assertTrue(bundle.scan.diseaseName.isNotBlank())
        assertTrue(bundle.scan.summary.isNotBlank())
        assertTrue(bundle.scan.symptoms.isNotEmpty())
        assertTrue(bundle.scan.immediateActions.isNotEmpty())
        assertTrue(bundle.scan.preventionTips.isNotEmpty())
        assertNotNull(bundle.scan.recoveryProbability)
        assertTrue(bundle.agronomistNote.isNotBlank())
        assertEquals(AppLanguage.ENGLISH, bundle.alternateLanguage)
        assertTrue(bundle.alternateTranslation.diseaseName.isNotBlank())
        assertTrue(bundle.alternateTranslation.immediateActions.isNotEmpty())
    }

    @Test
    fun `forceOfflineCropDiagnosisDemo bypasses online AI and Firestore save and emits Success directly`() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fakeClient = CountingAiClient()
        val aiRepo = CropAiRepository(
            appContext = context,
            aiClientOverride = fakeClient,
            remoteConfigProvider = { RemoteConfigSnapshot(aiUseTemplates = false) },
            appCheckVerifier = { _, _ -> AppCheckTokenStatus(validJwt = true, mode = AppCheckProviderMode.DEBUG_EMULATOR) },
            authRefresher = { false }
        )
        val fakeRepo = FakeFarmRepo(context)
        val vm = MainViewModel(
            repository = fakeRepo,
            aiRepository = aiRepo,
            networkMonitor = AlwaysOnlineNetworkMonitor(context),
            offlineAnalyzer = OfflineCropAnalyzer(context),
            pendingQueue = PendingScanQueue(context),
            currentUserId = "demo_user",
            remoteConfigRepository = RemoteConfigRepository(),
            forceOfflineCropDiagnosisDemo = true
        )

        vm.analyzeCropPhoto(
            bitmap = sampleLeafBitmap(),
            cropType = CropType.AUTO,
            cropVariety = null,
            farmerNotes = "leaf spot",
            selectedFarm = null,
            language = AppLanguage.BANGLA,
            bypassDuplicateCheck = true
        )

        withTimeout(5_000L) {
            while (vm.diagnosisState.value !is DiagnosisUiState.Success) {
                shadowOf(Looper.getMainLooper()).idle()
                delay(20L)
            }
        }

        val success = vm.diagnosisState.value as DiagnosisUiState.Success
        assertEquals(0, fakeClient.jsonCalls)
        assertEquals(0, fakeClient.templateCalls)
        assertEquals(0, fakeRepo.saveCalls)
        assertFalse(success.savedToHistory)
        assertNull(success.saveErrorMessage)
        assertEquals(ImageIssue.NONE, success.scan.imageIssueEnum())
        assertTrue(success.scan.diseaseName.isNotBlank())
        assertTrue(success.scan.immediateActions.isNotEmpty())
        assertTrue(success.scan.id.startsWith("offline_demo_"))
    }
}
