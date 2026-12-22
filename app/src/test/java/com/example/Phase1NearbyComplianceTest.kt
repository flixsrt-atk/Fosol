package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.local.NearbyAgroCacheEntity
import com.example.data.location.FallbackDaeOfficeCatalog
import com.example.data.location.NearbyLocatorService
import com.example.data.location.OsmHttpClientProvider
import com.example.data.location.UpazilaAgriOfficeCatalog
import com.example.data.model.NearbyPlace
import com.example.data.model.PlaceType
import com.example.data.offline.DiseaseKnowledgeCatalog
import com.example.data.repository.RemoteConfigRepository
import com.example.data.repository.RemoteConfigSnapshot
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.components.buildOsmTileUrl
import com.example.ui.screens.NearbyScreen
import com.example.ui.screens.NearbyViewMode
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.viewmodel.NearbyPlacesUiState
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class Phase1NearbyComplianceTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `osm user agent shared client 7-day cache policy and tile template helpers enforce policy`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val ua = NearbyLocatorService.buildOsmUserAgent()
        assertTrue(ua.startsWith("HealthyCropping/${BuildConfig.VERSION_NAME}"))
        assertTrue(ua.contains(BuildConfig.OSM_CONTACT_EMAIL))
        assertFalse(ua.contains("okhttp"))

        val referer = NearbyLocatorService.buildOsmReferer()
        assertEquals("https://${BuildConfig.APPLICATION_ID}", referer)

        val shared1 = OsmHttpClientProvider.sharedClient(context)
        val shared2 = OsmHttpClientProvider.sharedClient(context)
        assertTrue(shared1 === shared2)
        assertTrue((shared1.cache?.maxSize() ?: 0L) > 0L)
        assertTrue(OsmHttpClientProvider.defaultFallbackCacheControlHeader().contains("max-age=604800"))

        assertEquals(
            "https://tiles.example.org/13/6123/3456.png",
            buildOsmTileUrl("https://tiles.example.org/{z}/{x}/{y}.png", 13, 6123, 3456)
        )
        // Non-HTTPS custom URLs fall back cleanly to HTTPS OSM default
        assertEquals(
            "https://tile.openstreetmap.org/12/100/200.png",
            buildOsmTileUrl("http://insecure.example.org/{z}/{x}/{y}.png", 12, 100, 200)
        )

        // Category-filtered Overpass QL respects selected categories and short timeout
        val marketOnlyQuery = NearbyLocatorService.buildOverpassQuery(
            lat = 24.85,
            lon = 89.38,
            radiusMeters = 5_000,
            categories = setOf(PlaceType.MARKET)
        )
        assertTrue(marketOnlyQuery.contains("[timeout:8]"))
        assertTrue(marketOnlyQuery.contains("marketplace"))
        assertFalse(marketOnlyQuery.contains("agrarian"))
        assertFalse(marketOnlyQuery.contains("agricultural"))

        val samplePlace = NearbyPlace(
            id = "test_place",
            name = "Bogura Agro Store",
            type = PlaceType.PESTICIDE,
            latitude = 24.8470,
            longitude = 89.3780,
            distanceMeters = 450
        )
        val (placePrimary, placeGeo) = NearbyLocatorService.buildMapsPlaceIntent(samplePlace)
        assertEquals("com.google.android.apps.maps", placePrimary.`package`)
        assertTrue(placeGeo.toString().startsWith("geo:24.847,89.378?q=24.847,89.378("))
        assertEquals(
            "https://www.google.com/maps/search/?api=1&query=24.847,89.378",
            NearbyLocatorService.buildMapsPlaceWebUri(samplePlace).toString()
        )
        assertEquals(
            "https://www.google.com/maps/dir/?api=1&destination=24.847,89.378",
            NearbyLocatorService.buildMapsNavigateWebUri(samplePlace).toString()
        )
    }

    @Test
    fun `overpass uses remote config mirrors handles 429 backoff and respects nominatim rate limit`() = runBlocking {
        NearbyLocatorService.resetNominatimRateLimiterForTest()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val seenUrls = mutableListOf<String>()
        val seenUserAgents = mutableListOf<String>()
        val nominatimCalls = AtomicInteger(0)
        val fakeClock = AtomicLong(10_000L)
        val recordedSleeps = mutableListOf<Long>()

        val fakeClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val url = req.url.toString()
                seenUrls += url
                seenUserAgents += req.header("User-Agent").orEmpty()

                when {
                    url.startsWith("https://nominatim.openstreetmap.org/search") -> {
                        nominatimCalls.incrementAndGet()
                        val body = if (url.contains("Bogura")) {
                            """[{"lat":"24.8465","lon":"89.3776"}]"""
                        } else {
                            """[{"lat":"23.7592","lon":"90.3845"}]"""
                        }
                        Response.Builder()
                            .request(req)
                            .protocol(Protocol.HTTP_1_1)
                            .code(200)
                            .message("OK")
                            .body(body.toResponseBody("application/json".toMediaType()))
                            .build()
                    }
                    url.startsWith("https://nominatim.openstreetmap.org/reverse") -> {
                        nominatimCalls.incrementAndGet()
                        Response.Builder()
                            .request(req)
                            .protocol(Protocol.HTTP_1_1)
                            .code(200)
                            .message("OK")
                            .body("""{"address":{"town":"Bogura"}}""".toResponseBody("application/json".toMediaType()))
                            .build()
                    }
                    url == "https://mirror1.example.org/api/interpreter" -> {
                        Response.Builder()
                            .request(req)
                            .protocol(Protocol.HTTP_1_1)
                            .code(429)
                            .header("Retry-After", "1")
                            .message("Too Many Requests")
                            .body("rate limited".toResponseBody("text/plain".toMediaType()))
                            .build()
                    }
                    url == "https://mirror2.example.org/api/interpreter" -> {
                        val payload = """
                            {
                              "elements": [
                                {
                                  "id": 701,
                                  "lat": 24.8470,
                                  "lon": 89.3780,
                                  "tags": { "name": "Karatoa Agro Shop", "shop": "agrarian" }
                                }
                              ]
                            }
                        """.trimIndent()
                        Response.Builder()
                            .request(req)
                            .protocol(Protocol.HTTP_1_1)
                            .code(200)
                            .message("OK")
                            .body(payload.toResponseBody("application/json".toMediaType()))
                            .build()
                    }
                    else -> error("Unexpected URL $url")
                }
            }
            .build()

        val db = Room.inMemoryDatabaseBuilder(context, HealthyCroppingDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        val service = NearbyLocatorService(
            context = context,
            httpClient = fakeClient,
            nearbyAgroCacheDao = db.nearbyAgroCacheDao(),
            remoteConfigProvider = {
                RemoteConfigSnapshot(
                    overpassEndpoints = listOf(
                        "https://mirror1.example.org/api/interpreter",
                        "https://mirror2.example.org/api/interpreter"
                    )
                )
            },
            nominatimMinIntervalMs = 1_100L,
            clockMs = { fakeClock.get() },
            sleepFn = { ms ->
                recordedSleeps += ms
                fakeClock.addAndGet(ms)
            }
        )

        val result1 = service.searchNearbyPlaces(
            radiusMeters = 5_000,
            farmLocationHint = "Bogura",
            language = AppLanguage.ENGLISH,
            userId = "u_osm_1",
            forceRefresh = true
        )
        assertTrue(result1.places.any { it.name == "Karatoa Agro Shop" })
        // Since bundled upazila catalog has no verified:true entries, unverified placeholder offices are NOT injected
        assertFalse(result1.places.any { it.type == PlaceType.KRISHI_OFFICE })
        assertFalse(result1.usingFallbackOffices)
        assertTrue(seenUrls.contains("https://mirror1.example.org/api/interpreter"))
        assertTrue(seenUrls.contains("https://mirror2.example.org/api/interpreter"))
        assertTrue(seenUserAgents.all { it == NearbyLocatorService.buildOsmUserAgent() })
        // Backoff sleep fired on 429 from mirror1 + Nominatim spacing >= 1100ms when forward & reverse ran
        assertTrue(recordedSleeps.any { it >= 1_000L })

        // Repeat with same farm hint & forceRefresh = false: fresh TTL Room cache skips Overpass completely
        val urlsBeforeCachedCall = seenUrls.size
        val cachedResult = service.searchNearbyPlaces(
            radiusMeters = 5_000,
            farmLocationHint = "Bogura",
            language = AppLanguage.ENGLISH,
            userId = "u_osm_1",
            forceRefresh = false
        )
        assertEquals(result1.places.size, cachedResult.places.size)
        assertEquals(urlsBeforeCachedCall, seenUrls.size)

        db.close()
    }

    @Test
    fun `upazila agri offices catalog excludes unverified placeholders accepts verified entries and migrates v6 cache cleanly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val upazilaEntries = UpazilaAgriOfficeCatalog.loadEntries(context)
        assertTrue(upazilaEntries.all { it.verified && !it.phone.isNullOrBlank() })

        val sampleJson = """
            [
              {
                "name": "Placeholder Upazila Office",
                "upazila": "Test",
                "district": "Dhaka",
                "lat": 23.75,
                "lon": 90.38,
                "phone": null,
                "source": "DAE Directory",
                "verified": false
              },
              {
                "name": "Bogura Sadar Upazila Agriculture Office",
                "upazila": "Bogura Sadar",
                "district": "Bogura",
                "lat": 24.8465,
                "lon": 89.3776,
                "phone": "+8801711000000",
                "source": "DAE Directory",
                "verified": true
              }
            ]
        """.trimIndent()
        val parsedVerified = UpazilaAgriOfficeCatalog.parseJson(sampleJson)
        assertEquals(1, parsedVerified.size)
        assertEquals("Bogura Sadar Upazila Agriculture Office", parsedVerified.first().name)
        assertEquals("+8801711000000", parsedVerified.first().phone)

        val dbName = "phase1_migration_6_7_test.db"
        context.deleteDatabase(dbName)
        val helper = object : SQLiteOpenHelper(context, dbName, null, 6) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `care_reminders` (
                        `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `scanId` TEXT NOT NULL,
                        `cropDisplayName` TEXT NOT NULL, `diseaseName` TEXT NOT NULL,
                        `imageThumbBase64` TEXT, `triggerAtEpochMs` INTEGER NOT NULL,
                        `repeatRule` TEXT NOT NULL, `customIntervalDays` INTEGER, `note` TEXT,
                        `status` TEXT NOT NULL, `completedAtEpochMs` INTEGER,
                        `updatedAtEpochMs` INTEGER NOT NULL, `pendingCloudSync` INTEGER NOT NULL,
                        `existsOnCloud` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `scans_cache` (
                        `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `cropType` TEXT NOT NULL,
                        `cropDisplayName` TEXT NOT NULL, `cropVariety` TEXT, `plantOverview` TEXT,
                        `farmerNotes` TEXT, `farmId` TEXT, `farmName` TEXT, `imageBase64` TEXT,
                        `locationLabel` TEXT, `latitude` REAL, `longitude` REAL,
                        `nearbySummary` TEXT, `nearbyAgroPlacesJson` TEXT NOT NULL,
                        `diseaseName` TEXT NOT NULL, `scientificName` TEXT NOT NULL,
                        `healthStatus` TEXT NOT NULL, `confidencePercent` INTEGER NOT NULL,
                        `summary` TEXT NOT NULL, `symptomsJson` TEXT NOT NULL,
                        `immediateActionsJson` TEXT NOT NULL, `preventionTipsJson` TEXT NOT NULL,
                        `languageCode` TEXT NOT NULL, `treatmentStartedAtEpochMs` INTEGER,
                        `parentScanId` TEXT, `lastFollowUpScanId` TEXT, `recoveryProbability` INTEGER,
                        `createdAtEpochMs` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL,
                        `isPendingEnrichment` INTEGER NOT NULL, `localImagePath` TEXT,
                        `imageIssue` TEXT NOT NULL DEFAULT 'NONE',
                        `candidateDiseasesJson` TEXT NOT NULL DEFAULT '[]',
                        `recommendedProductsJson` TEXT NOT NULL DEFAULT '[]',
                        `trustLevel` TEXT NOT NULL DEFAULT 'MEDIUM',
                        `feedbackHelpful` INTEGER, `feedbackReason` TEXT, `feedbackAtEpochMs` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_scans_cache_userId_createdAtEpochMs` ON `scans_cache` (`userId`, `createdAtEpochMs`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `farms_cache` (
                        `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `name` TEXT NOT NULL,
                        `location` TEXT NOT NULL, `primaryCrop` TEXT NOT NULL,
                        `plotCount` INTEGER NOT NULL, `notes` TEXT NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_farms_cache_userId_createdAtEpochMs` ON `farms_cache` (`userId`, `createdAtEpochMs`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `disease_guides` (
                        `id` TEXT NOT NULL, `cropType` TEXT NOT NULL, `severity` TEXT NOT NULL,
                        `visualProfile` TEXT NOT NULL, `titleBn` TEXT NOT NULL, `titleEn` TEXT NOT NULL,
                        `scientificName` TEXT NOT NULL, `cropLabelBn` TEXT NOT NULL, `cropLabelEn` TEXT NOT NULL,
                        `symptomsBn` TEXT NOT NULL, `symptomsEn` TEXT NOT NULL,
                        `controlBn` TEXT NOT NULL, `controlEn` TEXT NOT NULL,
                        `possibleCauseBn` TEXT NOT NULL, `possibleCauseEn` TEXT NOT NULL,
                        `preventionBn` TEXT NOT NULL, `preventionEn` TEXT NOT NULL,
                        `subCropKey` TEXT NOT NULL, `subCropLabelBn` TEXT NOT NULL, `subCropLabelEn` TEXT NOT NULL,
                        `immediateActionsBnJson` TEXT NOT NULL, `immediateActionsEnJson` TEXT NOT NULL,
                        `keywordsJson` TEXT NOT NULL, `wiltingBias` REAL NOT NULL, `curlBias` REAL NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `nearby_agro_cache` (
                        `userId` TEXT NOT NULL, `locationLabel` TEXT, `latitude` REAL,
                        `longitude` REAL, `placesJson` TEXT NOT NULL,
                        `cachedAtEpochMs` INTEGER NOT NULL, `richPlacesJson` TEXT NOT NULL,
                        `isApproximateLocation` INTEGER NOT NULL,
                        PRIMARY KEY(`userId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `nearby_agro_cache` (
                        `userId`, `locationLabel`, `latitude`, `longitude`, `placesJson`,
                        `cachedAtEpochMs`, `richPlacesJson`, `isApproximateLocation`
                    ) VALUES (
                        'farmer_v6', 'Bogura', 24.8473, 89.3712, '[]', 1700000000000, '[]', 0
                    )
                    """.trimIndent()
                )
            }
            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        helper.writableDatabase.close()
        helper.close()

        val roomDb = Room.databaseBuilder(context, HealthyCroppingDatabase::class.java, dbName)
            .addMigrations(
                HealthyCroppingDatabase.MIGRATION_4_5,
                HealthyCroppingDatabase.MIGRATION_5_6,
                HealthyCroppingDatabase.MIGRATION_6_7,
                HealthyCroppingDatabase.MIGRATION_7_8,
                HealthyCroppingDatabase.MIGRATION_8_9,
                HealthyCroppingDatabase.MIGRATION_9_10
            )
            .allowMainThreadQueries()
            .build()

        try {
            val migrated = roomDb.nearbyAgroCacheDao().getLatest("farmer_v6")
            requireNotNull(migrated)
            assertEquals("farmer_v6", migrated.userId)
            assertEquals("Bogura", migrated.locationLabel)
            assertEquals("legacy", migrated.latBucket)
            assertEquals("legacy", migrated.lonBucket)
            assertEquals("farmer_v6|legacy", migrated.cacheKey)
            assertEquals(5000, migrated.radiusMeters)
            assertEquals("ALL", migrated.categoriesKey)
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `fallback dae office catalog excludes unverified placeholders accepts verified json and signals directory fallback offline`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val entries = FallbackDaeOfficeCatalog.loadEntries(context)
        // Bundled fallback catalog must never surface unverified entries or null phones
        assertTrue(entries.all { it.verified && !it.phone.isNullOrBlank() })

        val sampleJson = """
            [
              {
                "id": "dae_ref_bogura",
                "divisionBn": "বগুড়া",
                "divisionEn": "Bogura",
                "nameBn": "বগুড়া কৃষি অফিস",
                "nameEn": "Bogura DAE Reference",
                "addressBn": "বগুড়া সদর",
                "addressEn": "Bogura Sadar",
                "latitude": 24.85,
                "longitude": 89.37,
                "phone": "+8801712000000",
                "verified": true
              },
              {
                "id": "dae_unverified_todo",
                "divisionBn": "ঢাকা",
                "divisionEn": "Dhaka",
                "nameBn": "TODO Office",
                "nameEn": "Placeholder DAE Office",
                "addressBn": "TODO",
                "addressEn": "Placeholder address",
                "latitude": 23.75,
                "longitude": 90.38,
                "phone": null,
                "verified": false
              }
            ]
        """.trimIndent()
        val parsed = FallbackDaeOfficeCatalog.parseJson(sampleJson)
        assertEquals(1, parsed.size)
        assertEquals("dae_ref_bogura", parsed.first().id)

        val nearestFromParsed = parsed.map {
            it.toNearbyPlace(distanceMeters = 500, language = AppLanguage.ENGLISH)
        }
        assertTrue(nearestFromParsed.first().isFallbackReference)
        assertEquals("+8801712000000", nearestFromParsed.first().phone)

        // JSON round-trip preserves isFallbackReference for verified places
        val json = NearbyLocatorService.encodeRichPlacesJson(nearestFromParsed)
        val decoded = NearbyLocatorService.decodeRichPlacesJson(json)
        assertEquals(1, decoded.size)
        assertTrue(decoded.first().isFallbackReference)

        // When Overpass fails & Room cache is empty, NearbyLocatorService signals usingFallbackOffices=true without placeholder rows
        val failingClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(503)
                    .message("Unavailable")
                    .body("".toResponseBody("text/plain".toMediaType()))
                    .build()
            }
            .build()
        val db = Room.inMemoryDatabaseBuilder(context, HealthyCroppingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val offlineService = NearbyLocatorService(
            context = context,
            httpClient = failingClient,
            nearbyAgroCacheDao = db.nearbyAgroCacheDao()
        )
        val offlineResult = offlineService.searchNearbyPlaces(
            radiusMeters = 5_000,
            farmLocationHint = null,
            language = AppLanguage.ENGLISH,
            userId = "u_empty_cache",
            forceRefresh = true
        )
        assertTrue(offlineResult.usingFallbackOffices)
        assertTrue(offlineResult.places.all { !it.phone.isNullOrBlank() && !it.address.orEmpty().contains("Placeholder", ignoreCase = true) })
        db.close()
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp-420dpi")
    fun `nearby screen shows always visible attribution and fallback office notice`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val fallbackPlace = NearbyPlace(
            id = "dae_ref_dhaka",
            name = "Dhaka Regional DAE Reference",
            type = PlaceType.KRISHI_OFFICE,
            latitude = 23.7592,
            longitude = 90.3845,
            distanceMeters = 1200,
            address = "TODO: Verify exact Khamarbari / Dhaka DAE office address",
            phone = null,
            isFallbackReference = true
        )
        var state by mutableStateOf(
            NearbyPlacesUiState(
                places = listOf(fallbackPlace),
                userLatitude = 23.76,
                userLongitude = 90.38,
                locationLabel = "Dhaka",
                fromOfflineCache = true,
                usingFallbackOffices = true,
                hasLocationPermission = true
            )
        )

        composeRule.setContent {
            HealthyCroppingTheme {
                NearbyScreen(
                    uiState = state,
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    onRefresh = {},
                    onSelectTypeFilter = { filter -> state = state.copy(selectedTypeFilter = filter) },
                    onSelectRadiusKm = {},
                    onSelectPlace = { p -> state = state.copy(selectedPlace = p) },
                    onPermissionResult = {},
                    onClose = {},
                    initialViewMode = NearbyViewMode.MAP,
                    autoRequestPermissionOnOpen = false
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nearby_fallback_directory_banner").assertIsDisplayed()
        // OSM attribution is visible before selecting a pin
        composeRule.onNodeWithTag("nearby_osm_attribution").assertIsDisplayed()

        // Verify bottom-sheet list card fallback badge before selecting a pin
        composeRule.onNodeWithTag("nearby_place_card_dae_ref_dhaka").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_fallback_badge_dae_ref_dhaka", useUnmergedTree = true)
            .assertIsDisplayed()

        // Selecting a fallback place keeps OSM attribution visible and surfaces selected detail in sheet
        state = state.copy(selectedPlace = fallbackPlace)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nearby_selected_place_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_selected_fallback_badge_dae_ref_dhaka").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_osm_attribution").assertIsDisplayed()
    }
}
