package com.example

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.analytics.AnalyticsEvents
import com.example.analytics.AnalyticsSink
import com.example.data.local.CareReminderEntity
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.local.NearbyAgroCacheEntity
import com.example.data.local.toCacheEntity
import com.example.data.local.toEntity
import com.example.data.location.LocationPrivacy
import com.example.data.model.AgronomyGuideCatalog
import com.example.data.model.CropType
import com.example.data.model.FarmRecord
import com.example.data.model.FeedbackReason
import com.example.data.model.HealthStatus
import com.example.data.model.ReminderStatus
import com.example.data.model.RepeatRule
import com.example.data.model.ScanRecord
import com.example.data.repository.RemoteConfigRepository
import com.example.data.repository.RemoteConfigSource
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.i18n.stringsFor
import com.example.notifications.ReminderAlarmReceiver
import com.example.ui.components.buildAppNavTabs
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class Phase4ReleaseHardeningTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun tearDown() {
        AnalyticsEvents.setSinkForTesting(null)
    }

    @Test
    fun `remote config parseSnapshot clamps trust and blur bounds and enforces https endpoints`() {
        val clamped = RemoteConfigRepository.parseSnapshot(
            mapOf(
                RemoteConfigRepository.KEY_TRUST_MEDIUM_MIN to 2L,
                RemoteConfigRepository.KEY_TRUST_HIGH_MIN to 4L,
                RemoteConfigRepository.KEY_TRUST_CANDIDATE_GAP_MIN to 100L,
                RemoteConfigRepository.KEY_BLUR_MIN to 0.001,
                RemoteConfigRepository.KEY_DAILY_SCAN_SOFT_CAP to 1L,
                RemoteConfigRepository.KEY_TILE_URL_TEMPLATE to "http://insecure.example/{z}/{x}/{y}.png",
                RemoteConfigRepository.KEY_OVERPASS_ENDPOINTS to
                    "[\"http://insecure.overpass/api\",\"https://safe.overpass.example/api\"]",
                RemoteConfigRepository.KEY_WEATHER_ALERTS_ENABLED to false
            )
        )

        assertEquals(10, clamped.trustMediumMin)
        assertEquals(15, clamped.trustHighMin)
        assertEquals(50, clamped.trustCandidateGapMin)
        assertEquals(0.05, clamped.blurMin, 0.0001)
        assertEquals(5, clamped.dailyScanSoftCap)
        assertEquals(RemoteConfigRepository.DEFAULT_TILE_URL_TEMPLATE, clamped.tileUrlTemplate)
        assertEquals(listOf("https://safe.overpass.example/api"), clamped.overpassEndpoints)
        assertFalse(clamped.weatherAlertsEnabled)

        val valid = RemoteConfigRepository.parseSnapshot(
            mapOf(
                RemoteConfigRepository.KEY_TRUST_MEDIUM_MIN to 55L,
                RemoteConfigRepository.KEY_TRUST_HIGH_MIN to 82L,
                RemoteConfigRepository.KEY_BLUR_MIN to 0.35,
                RemoteConfigRepository.KEY_TILE_URL_TEMPLATE to "https://tiles.example.org/{z}/{x}/{y}.png"
            )
        )
        assertEquals(55, valid.trustMediumMin)
        assertEquals(82, valid.trustHighMin)
        assertEquals(0.35, valid.blurMin, 0.0001)
        assertEquals("https://tiles.example.org/{z}/{x}/{y}.png", valid.tileUrlTemplate)
    }

    @Test
    fun `remote config realtime update reactively updates HomeScreen weather risk dialog`() {
        var realtimeCallback: ((Map<String, Any>) -> Unit)? = null
        val fakeSource = object : RemoteConfigSource {
            override suspend fun configureAndFetch(defaults: Map<String, Any>): Map<String, Any> = defaults
            override fun readValues(): Map<String, Any>? = null
            override fun registerRealtimeUpdates(onActivated: (Map<String, Any>) -> Unit): AutoCloseable {
                realtimeCallback = onActivated
                return AutoCloseable { realtimeCallback = null }
            }
        }
        val repo = RemoteConfigRepository(fakeSource)
        repo.startRealtimeUpdates()

        val enStrings = stringsFor(AppLanguage.ENGLISH)

        composeRule.setContent {
            val snapshot by repo.snapshot.collectAsStateWithLifecycle()
            HealthyCroppingTheme {
                HomeScreen(
                    userName = "Rahim",
                    strings = enStrings,
                    language = AppLanguage.ENGLISH,
                    farmsState = UiState.Success(emptyList()),
                    scansState = UiState.Success(emptyList()),
                    isOnline = true,
                    pendingCount = 0,
                    isSyncingPending = false,
                    onSyncPending = {},
                    onStartScan = {},
                    onOpenHistory = {},
                    onSelectScan = {},
                    weatherAlertsEnabled = snapshot.weatherAlertsEnabled
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_weather_risk_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(enStrings.weatherRiskStatusOn).assertIsDisplayed()
        composeRule.onNodeWithTag("weather_risk_dialog_close_button").performClick()
        composeRule.waitForIdle()

        realtimeCallback?.invoke(
            RemoteConfigRepository.inAppDefaults() +
                (RemoteConfigRepository.KEY_WEATHER_ALERTS_ENABLED to false)
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_weather_risk_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(enStrings.weatherRiskStatusOff).assertIsDisplayed()
        repo.stopRealtimeUpdates()
    }

    @Test
    fun `play policy manifest permissions and metadata satisfy compliance rules`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager
        val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()

        val prohibitedPermissions = setOf(
            "android.permission.READ_EXTERNAL_STORAGE",
            "android.permission.WRITE_EXTERNAL_STORAGE",
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_VIDEO",
            "android.permission.READ_MEDIA_AUDIO",
            "android.permission.ACCESS_BACKGROUND_LOCATION",
            "android.permission.REQUEST_INSTALL_PACKAGES",
            "android.permission.QUERY_ALL_PACKAGES",
            "android.permission.SYSTEM_ALERT_WINDOW"
        )
        prohibitedPermissions.forEach { forbidden ->
            assertFalse(
                "Manifest must not request Play-restricted permission $forbidden",
                requested.contains(forbidden)
            )
        }

        val appTitle = context.getString(R.string.app_name)
        assertTrue(appTitle.isNotBlank())
        assertTrue("App name '$appTitle' must be <= 30 characters", appTitle.length <= 30)

        val alarmReceiverInfo = pm.getReceiverInfo(
            ComponentName(context, ReminderAlarmReceiver::class.java),
            0
        )
        assertFalse("Internal ReminderAlarmReceiver must not be exported", alarmReceiverInfo.exported)
    }

    @Test
    fun `all UiStrings properties and navigation tabs are populated in Bangla and English`() {
        val stringGetters = UiStrings::class.java.declaredMethods
            .filter { it.parameterCount == 0 && it.returnType == String::class.java }

        assertTrue("Expected UiStrings methods", stringGetters.size > 100)

        listOf(AppLanguage.BANGLA, AppLanguage.ENGLISH).forEach { lang ->
            val strings = stringsFor(lang)
            stringGetters.forEach { method ->
                val value = method.invoke(strings) as String
                assertTrue(
                    "UiStrings.${method.name} is blank for ${lang.code}",
                    value.isNotBlank()
                )
            }
            val tabs = buildAppNavTabs(strings)
            assertEquals(4, tabs.size)
            tabs.forEach { tab ->
                assertTrue("NavTab label blank for ${tab.tag}", tab.label.isNotBlank())
                assertTrue("NavTab a11y blank for ${tab.tag}", tab.accessibilityLabel.isNotBlank())
            }
        }
    }

    @Test
    fun `privacy invariants coarsen coordinates omit nulls and sanitize crashlytics errors`() = runTest {
        val rawLat = 24.847391
        val rawLon = 89.371284
        val scan = ScanRecord(
            id = "scan_priv_1",
            userId = "farmer_uid_123",
            cropType = CropType.RICE.wireName,
            cropDisplayName = "ধান",
            latitude = rawLat,
            longitude = rawLon,
            diseaseName = "ধানের ব্লাস্ট",
            healthStatus = HealthStatus.MILD.wireName,
            confidencePercent = 88,
            summary = "পাতায় দাগ।",
            cropVariety = null,
            farmId = null
        )

        val wire = scan.toCreateMap("farmer_uid_123")
        val (expectedLat, expectedLon) = LocationPrivacy.coarsenLatLon(rawLat, rawLon)
        assertEquals(expectedLat, wire["latitude"])
        assertEquals(expectedLon, wire["longitude"])
        assertNotEquals(rawLat, wire["latitude"])
        assertNotEquals(rawLon, wire["longitude"])
        assertFalse("Null fields must not be written to Firestore map", wire.containsKey("cropVariety"))
        assertFalse("Null fields must not be written to Firestore map", wire.containsKey("farmId"))

        var recordedCategory: String? = null
        var recordedExceptionClass: String? = null
        AnalyticsEvents.setSinkForTesting(object : AnalyticsSink {
            override fun logEvent(name: String, params: Map<String, Any>) = Unit
            override fun setCustomKey(key: String, value: String) = Unit
            override fun recordNonFatal(category: String, throwable: Throwable) {
                recordedCategory = category
                recordedExceptionClass = throwable.javaClass.simpleName
            }
        })

        val timeoutErr = runCatching {
            withTimeout(1L) {
                kotlinx.coroutines.delay(500L)
            }
        }.exceptionOrNull()
        assertEquals("timeout", AnalyticsEvents.categorizeError(timeoutErr))
        assertEquals("network", AnalyticsEvents.categorizeError(IOException("dns lookup failed")))
        assertEquals("app_check", AnalyticsEvents.categorizeError(RuntimeException("AppCheck attestation rejected")))
        assertEquals("auth", AnalyticsEvents.categorizeError(RuntimeException("HTTP 401 unauthenticated")))
        assertEquals("quota", AnalyticsEvents.categorizeError(RuntimeException("HTTP 429 RESOURCE_EXHAUSTED")))
        assertEquals("server_busy", AnalyticsEvents.categorizeError(RuntimeException("503 service unavailable")))

        AnalyticsEvents.logScanFailed(
            reason = "Network",
            throwable = IOException("socket reset")
        )
        assertEquals("network", recordedCategory)
        assertEquals("IOException", recordedExceptionClass)
    }

    @Test
    fun `room v6 database supports round-trip operations across all five DAOs`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HealthyCroppingDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val farm = FarmRecord(
                id = "farm_r1",
                userId = "u_p4",
                name = "উত্তর জমি",
                location = "বগুড়া",
                primaryCrop = CropType.RICE.wireName,
                plotCount = 2L
            )
            db.farmCacheDao().upsert(farm.toCacheEntity(fallbackCreatedAtMs = 1_700_000_000_000L))
            assertEquals("উত্তর জমি", db.farmCacheDao().getSnapshot("u_p4").single().name)

            val scan = ScanRecord(
                id = "scan_r1",
                userId = "u_p4",
                cropType = CropType.RICE.wireName,
                cropDisplayName = "ধান",
                diseaseName = "ধানের ব্লাস্ট",
                scientificName = "Pyricularia oryzae",
                healthStatus = HealthStatus.MILD.wireName,
                confidencePercent = 82L,
                summary = "সারাংশ"
            )
            db.scanCacheDao().upsert(scan.toCacheEntity(fallbackCreatedAtMs = 1_700_000_001_000L))
            db.scanCacheDao().markTreatmentStarted("scan_r1", 1_700_000_002_000L)
            db.scanCacheDao().saveFeedback(
                scanId = "scan_r1",
                helpful = true,
                reason = FeedbackReason.UNCLEAR_STEPS.wireName,
                feedbackAtMs = 1_700_000_003_000L
            )
            val storedScan = db.scanCacheDao().getSnapshot("u_p4").single()
            assertEquals(1_700_000_002_000L, storedScan.treatmentStartedAtEpochMs)
            assertEquals(true, storedScan.feedbackHelpful)

            val reminder = CareReminderEntity(
                id = "rem_r1",
                userId = "u_p4",
                scanId = "scan_r1",
                cropDisplayName = "ধান",
                diseaseName = "ধানের ব্লাস্ট",
                triggerAtEpochMs = 1_700_100_000_000L,
                repeatRule = RepeatRule.EVERY_3_DAYS.wireName,
                status = ReminderStatus.PENDING.wireName,
                updatedAtEpochMs = 1_700_000_004_000L
            )
            db.careReminderDao().upsert(reminder)
            assertEquals(1, db.careReminderDao().getPendingSync("u_p4").size)
            db.careReminderDao().markSynced("rem_r1", 1_700_000_004_000L)
            assertEquals(0, db.careReminderDao().getPendingSync("u_p4").size)

            val guideEntities = AgronomyGuideCatalog.entries.take(3).map { it.toEntity() }
            db.diseaseGuideDao().upsertAll(guideEntities)
            assertEquals(3, db.diseaseGuideDao().getAll().size)

            db.nearbyAgroCacheDao().upsert(
                NearbyAgroCacheEntity(
                    userId = "u_p4",
                    locationLabel = "Bogura",
                    latitude = 24.84,
                    longitude = 89.37,
                    placesJson = "[\"Bogura Krishi Office\"]",
                    cachedAtEpochMs = 1_700_000_005_000L
                )
            )
            val cachedNearby = db.nearbyAgroCacheDao().getLatest("u_p4")
            assertNotNull(cachedNearby)
            assertEquals(listOf("Bogura Krishi Office"), cachedNearby!!.placesList())
        } finally {
            db.close()
        }
    }
}
