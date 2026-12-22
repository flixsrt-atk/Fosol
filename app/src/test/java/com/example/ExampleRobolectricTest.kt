package com.example

import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.toEntity
import com.example.data.location.NearbyLocatorService
import com.example.data.model.CropType
import com.example.data.offline.NetworkMonitor
import com.example.data.offline.OfflineCropAnalyzer
import com.example.data.offline.ScanImageCodec
import com.example.i18n.AppLanguage
import com.example.notifications.ScanNotificationHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("সুস্থ ফসল", appName)
    }

    @Test
    fun `offline analyzer strictly isolates rice wheat and other guides`() = runBlocking {
        val analyzer = OfflineCropAnalyzer()
        val sample = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        sample.eraseColor(Color.rgb(120, 65, 35)) // brown rust / lesion tones

        val riceReport = analyzer.analyze(sample, CropType.RICE)
        assertTrue(riceReport.matchedGuides.isNotEmpty())
        assertTrue(riceReport.matchedGuides.all { it.cropType == CropType.RICE })

        val wheatReport = analyzer.analyze(sample, CropType.WHEAT)
        assertTrue(wheatReport.matchedGuides.isNotEmpty())
        assertTrue(wheatReport.matchedGuides.all { it.cropType == CropType.WHEAT })

        val otherReport = analyzer.analyze(sample, CropType.OTHER)
        assertTrue(otherReport.matchedGuides.isNotEmpty())
        assertTrue(otherReport.matchedGuides.all { it.cropType == CropType.OTHER })

        val autoReport = analyzer.analyze(sample, CropType.AUTO)
        assertTrue(autoReport.matchedGuides.isEmpty())
    }

    @Test
    fun `offline analyzer ignores bright white glare and recognizes healthy green`() = runBlocking {
        val analyzer = OfflineCropAnalyzer()
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        for (y in 0 until 64) {
            for (x in 0 until 64) {
                val color = if (y < 20) Color.WHITE else Color.rgb(42, 148, 56)
                bitmap.setPixel(x, y, color)
            }
        }

        val report = analyzer.analyze(bitmap, CropType.RICE)
        assertTrue(report.looksHealthy)
        assertEquals(0, report.whiteMoldPct)
        assertTrue(report.greenHealthyPct >= 52)
    }

    @Test
    fun `network monitor accurately reflects offline and online transitions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val shadowCm = Shadows.shadowOf(cm)
        val activeNetwork = cm.activeNetwork!!

        val onlineCaps = ShadowNetworkCapabilities.newInstance()
        Shadows.shadowOf(onlineCaps).apply {
            addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED)
        }
        shadowCm.setNetworkCapabilities(activeNetwork, onlineCaps)

        val monitor = NetworkMonitor(context)
        assertTrue(monitor.isOnline.value)

        // Drop VALIDATED capability (e.g., Wi-Fi connected with no internet)
        val unvalidatedCaps = ShadowNetworkCapabilities.newInstance()
        Shadows.shadowOf(unvalidatedCaps).apply {
            addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED)
        }
        shadowCm.setNetworkCapabilities(activeNetwork, unvalidatedCaps)
        assertFalse(monitor.refresh())
        assertFalse(monitor.isOnline.value)

        // Recover validated capability and confirm onLost flips offline even before activeNetwork clears
        shadowCm.setNetworkCapabilities(activeNetwork, onlineCaps)
        assertTrue(monitor.refresh())
        assertTrue(monitor.isOnline.value)

        shadowCm.networkCallbacks.forEach { cb ->
            cb.onLost(activeNetwork)
        }
        assertFalse(monitor.isOnline.value)

        // Recover via onAvailable + onCapabilitiesChanged
        shadowCm.networkCallbacks.forEach { cb ->
            cb.onAvailable(activeNetwork)
            cb.onCapabilitiesChanged(activeNetwork, onlineCaps)
        }
        assertTrue(monitor.isOnline.value)

        monitor.unregister()
    }

    @Test
    fun `scan image codec compresses within Firestore limit and decodes cleanly`() {
        val largeBitmap = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888)
        largeBitmap.eraseColor(Color.rgb(55, 130, 62))

        val encoded = ScanImageCodec.encodeToBase64(largeBitmap)
        assertNotNull(encoded)
        assertTrue(encoded!!.isNotBlank())
        assertTrue("Encoded length ${encoded.length} should fit Firestore cap", encoded.length <= 140_000)

        val decoded = ScanImageCodec.decodeFromBase64(encoded)
        assertNotNull(decoded)
        assertTrue(decoded!!.width <= 420 && decoded.height <= 420)
    }

    @Test
    fun `nearby overpass parser sorts agro places by distance and ignores healthcare`() {
        val sampleJson = """
            {
              "elements": [
                {
                  "type": "node",
                  "lat": 24.8700,
                  "lon": 89.3800,
                  "tags": { "amenity": "hospital", "name": "Farther District Hospital" }
                },
                {
                  "type": "node",
                  "lat": 24.8510,
                  "lon": 89.3710,
                  "tags": { "amenity": "pharmacy", "name": "Shibganj Pharmacy" }
                },
                {
                  "type": "way",
                  "center": { "lat": 24.8550, "lon": 89.3750 },
                  "tags": { "shop": "agrarian", "name": "Krishi Bandhu Seeds & Pesticides" }
                },
                {
                  "type": "node",
                  "lat": 24.8520,
                  "lon": 89.3720,
                  "tags": { "office": "government", "name": "Upazila Agriculture Office" }
                }
              ]
            }
        """.trimIndent()

        val agro = NearbyLocatorService.parseOverpassResponse(
            jsonText = sampleJson,
            originLat = 24.8500,
            originLon = 89.3700,
            language = AppLanguage.ENGLISH
        )

        assertEquals(2, agro.size)
        assertTrue(agro[0].contains("Upazila Agriculture Office"))
        assertTrue(agro[1].contains("Krishi Bandhu Seeds & Pesticides"))

        val parsed = NearbyLocatorService.parseNearbyPlaceEntry(agro[0])
        assertFalse(parsed.displayText.contains("|"))
        assertNotNull(parsed.latitude)
        assertNotNull(parsed.longitude)
    }

    @Test
    fun `notification helper creates sync result and care reminder channels`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = ScanNotificationHelper(context)
        helper.ensureChannel(AppLanguage.BANGLA)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = nm.getNotificationChannel(ScanNotificationHelper.CHANNEL_ID)
        val reminderChannel = nm.getNotificationChannel(ScanNotificationHelper.REMINDER_CHANNEL_ID)
        assertNotNull(channel)
        assertNotNull(reminderChannel)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, reminderChannel.importance)
    }

    @Test
    fun `care reminder dao persists active reminders and marks synced`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.local.HealthyCroppingDatabase::class.java
        ).allowMainThreadQueries().build()
        val dao = db.careReminderDao()

        val futureMs = System.currentTimeMillis() + 3_600_000L
        val entity = com.example.data.local.CareReminderEntity(
            id = "rem_test_1",
            userId = "farmer_1",
            scanId = "scan_1",
            cropDisplayName = "Rice",
            diseaseName = "Rice Blast",
            imageThumbBase64 = null,
            triggerAtEpochMs = futureMs,
            repeatRule = com.example.data.model.RepeatRule.DAILY.wireName,
            customIntervalDays = null,
            note = "Spray fungicide",
            status = com.example.data.model.ReminderStatus.PENDING.wireName,
            completedAtEpochMs = null,
            updatedAtEpochMs = 1_750_000_000_000L,
            pendingCloudSync = true,
            existsOnCloud = false,
            isDeleted = false
        )
        dao.upsert(entity)
        val pending = dao.getPendingSync("farmer_1")
        assertEquals(1, pending.size)

        dao.markSynced("rem_test_1", 1_750_000_000_000L)
        val syncedEntity = dao.getById("rem_test_1")
        assertNotNull(syncedEntity)
        assertFalse(syncedEntity!!.pendingCloudSync)
        assertTrue(syncedEntity.existsOnCloud)

        val scheduler = com.example.notifications.ExactAlarmScheduler(context)
        scheduler.scheduleReminder(syncedEntity)
        scheduler.cancelReminder(syncedEntity.id)
        db.close()
    }

    @Test
    fun `crop ai repository separates app check and high demand errors from network offline errors`() {
        val repo = com.example.data.repository.CropAiRepository()
        assertFalse(repo.isLikelyNetworkError(IllegalStateException("Firebase App Check token is invalid.")))
        assertFalse(repo.isLikelyNetworkError(IllegalStateException("This model is currently experiencing high demand. 503")))
        assertTrue(repo.isLikelyNetworkError(java.net.UnknownHostException("Unable to resolve host")))
    }

    @Test
    fun `app check jwt validator rejects dummy error tokens and accepts real 3-part tokens`() {
        assertFalse(com.example.data.firebase.isValidAppCheckJwt(null))
        assertFalse(com.example.data.firebase.isValidAppCheckJwt(""))
        assertFalse(com.example.data.firebase.isValidAppCheckJwt("eyJlcnJvciI6IlVOS05PV05fRVJST1IifQ=="))
        assertFalse(com.example.data.firebase.isValidAppCheckJwt("header.payload"))
        assertTrue(com.example.data.firebase.isValidAppCheckJwt("eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjMifQ.signature"))
    }

    @Test
    fun `app check backoff detector flags retry manager and api rejection errors`() {
        assertTrue(com.example.data.firebase.isRetryManagerBackoffOrRejection("Too many attempts."))
        assertTrue(com.example.data.firebase.isRetryManagerBackoffOrRejection("Error returned from API. code: 403 body: App attestation failed."))
        assertTrue(com.example.data.firebase.isRetryManagerBackoffOrRejection("Error returned from API. code: 400"))
        assertFalse(com.example.data.firebase.isRetryManagerBackoffOrRejection("Timed out waiting for reCAPTCHA token"))
        assertFalse(com.example.data.firebase.isRetryManagerBackoffOrRejection(null))
    }

    @Test
    fun `disease knowledge catalog loads 28 plus entries from bundled json`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val entries = com.example.data.offline.DiseaseKnowledgeCatalog.loadEntries(context)
        assertTrue("Expected at least 28 disease guide entries, got ${entries.size}", entries.size >= 28)
        assertTrue(entries.any { it.cropType == CropType.RICE })
        assertTrue(entries.any { it.cropType == CropType.WHEAT })
        assertTrue(entries.any { it.cropType == CropType.VEGETABLES })
        assertTrue(entries.any { it.cropType == CropType.MANGO })
        assertTrue(entries.any { it.cropType == CropType.JUTE })
        assertTrue(entries.any { it.cropType == CropType.FLOWER })
        assertTrue(entries.any { it.cropType == CropType.OTHER })
    }

    @Test
    fun `offline analyzer returns single top disease enforces 45pct threshold and boosts via questionnaire`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val analyzer = OfflineCropAnalyzer(context)
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        for (y in 0 until 64) {
            for (x in 0 until 64) {
                // Dull olive-gray drooping foliage (no black lesions or bright yellow) -> < 45% confidence
                val color = if (x % 3 == 0) Color.rgb(74, 82, 62) else Color.rgb(88, 98, 72)
                bitmap.setPixel(x, y, color)
            }
        }

        val initial = analyzer.analyze(bitmap, CropType.CHILI)
        assertEquals(1, initial.matchedGuides.size)
        assertNotNull(initial.primaryMatch)
        assertNotNull(initial.primaryDiagnosis)
        val diag = initial.primaryDiagnosis!!
        assertTrue(diag.possibleCauseEn.isNotBlank())
        assertTrue(diag.possibleCauseBn.isNotBlank())
        assertTrue(diag.preventionTipsEn.isNotBlank())
        assertTrue(diag.alternativeDiseasesEn.size <= 2)
        assertTrue("Expected < 45% for ambiguous dull photo, got ${initial.confidencePercent}", initial.confidencePercent < 45)
        assertTrue(initial.needsQuestionnaire)
        assertTrue(initial.leafCurlScorePct >= 0)
        assertTrue(initial.wiltingRiskPct > 0)

        val answered = analyzer.rematchWithAnswers(
            initial,
            com.example.data.offline.OfflineSymptomAnswers(
                leafCurl = com.example.data.offline.SymptomAnswer.YES,
                wilting = com.example.data.offline.SymptomAnswer.YES,
                yellowing = com.example.data.offline.SymptomAnswer.YES
            )
        )
        assertEquals(1, answered.matchedGuides.size)
        assertTrue(answered.confidencePercent > initial.confidencePercent)
        assertTrue(answered.confidencePercent >= 45)
        assertFalse(answered.needsQuestionnaire)

        val autoSuggested = analyzer.analyze(bitmap, CropType.AUTO, farmerNotes = "rice blast")
        assertEquals(CropType.RICE, autoSuggested.detectedCategorySuggestion)
    }

    @Test
    fun `beforeAfterState defaults and guide possibleCause fallbacks are consistent`() {
        val state = com.example.ui.viewmodel.BeforeAfterUiState()
        assertEquals(null, state.originalImage)
        assertEquals(null, state.expectedAfterImage)
        assertEquals(null, state.actualAfterImage)
        assertEquals(null, state.recoveryProbability)
        assertFalse(state.isGeneratingExpected)
        assertFalse(state.isComparingActual)
        assertFalse(state.hasRemovedAfter)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val entries = com.example.data.offline.DiseaseKnowledgeCatalog.loadEntries(context)
        assertTrue(entries.all {
            it.resolvedPossibleCause(AppLanguage.ENGLISH).isNotBlank() &&
                it.resolvedPossibleCause(AppLanguage.BANGLA).isNotBlank() &&
                it.resolvedPrevention(AppLanguage.ENGLISH).isNotBlank() &&
                it.resolvedPrevention(AppLanguage.BANGLA).isNotBlank()
        })
    }

    @Test
    fun `room v2 caches enforce 200 scan cap and persist farms guides and nearby agro`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.local.HealthyCroppingDatabase::class.java
        ).allowMainThreadQueries().build()

        val scanDao = db.scanCacheDao()
        val sampleScans = (1..210).map { i ->
            com.example.data.local.ScanCacheEntity(
                id = "scan_$i",
                userId = "farmer_2",
                cropType = CropType.RICE.wireName,
                cropDisplayName = "Rice",
                diseaseName = "Leaf Spot $i",
                scientificName = "Magnaporthe oryzae",
                healthStatus = com.example.data.model.HealthStatus.MILD.wireName,
                confidencePercent = 80L,
                summary = "Summary $i",
                languageCode = "en",
                createdAtEpochMs = 1_750_000_000_000L + i,
                updatedAtEpochMs = 1_750_000_000_000L + i
            )
        }
        scanDao.replaceSyncedForUser("farmer_2", sampleScans)
        val cachedScans = scanDao.getSnapshot("farmer_2")
        assertEquals(200, cachedScans.size)

        val farmDao = db.farmCacheDao()
        farmDao.upsert(
            com.example.data.local.FarmCacheEntity(
                id = "farm_1",
                userId = "farmer_2",
                name = "North Plot",
                location = "Bogura",
                primaryCrop = CropType.RICE.wireName,
                plotCount = 2L,
                notes = "Aman rice",
                createdAtEpochMs = 1_750_000_000_000L,
                updatedAtEpochMs = 1_750_000_000_000L
            )
        )
        assertEquals(1, farmDao.getSnapshot("farmer_2").size)

        val guideDao = db.diseaseGuideDao()
        val entries = com.example.data.offline.DiseaseKnowledgeCatalog.loadEntries(context)
        guideDao.upsertAll(entries.map { it.toEntity() })
        assertTrue(guideDao.getAll().size >= 28)

        val nearbyDao = db.nearbyAgroCacheDao()
        nearbyDao.upsert(
            com.example.data.local.NearbyAgroCacheEntity(
                userId = "farmer_2",
                locationLabel = "Shibganj, Bogura",
                latitude = 24.85,
                longitude = 89.37,
                placesJson = com.example.data.offline.DiseaseKnowledgeCatalog.encodeStringArray(
                    listOf("Krishi Ghar (0.8 km)|24.85|89.37")
                ),
                cachedAtEpochMs = 1_750_000_000_000L
            )
        )
        val latestNearby = nearbyDao.getLatest("farmer_2")
        assertNotNull(latestNearby)
        assertEquals("Shibganj, Bogura", latestNearby!!.locationLabel)
        assertEquals(1, latestNearby.placesList().size)

        db.close()
    }

    @Test
    fun `app title stays in Bangla in both Bangla and English strings`() {
        assertEquals("সুস্থ ফসল", com.example.i18n.stringsFor(AppLanguage.BANGLA).appTitle)
        assertEquals("সুস্থ ফসল", com.example.i18n.stringsFor(AppLanguage.ENGLISH).appTitle)
    }

    @Test
    fun `language repository tracks initial login permissions prompt state once`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = com.example.data.repository.LanguageRepository(context)
        val initial = repo.initialPermissionsPromptedFlow.first()
        assertFalse(initial)
        repo.markInitialPermissionsPrompted()
        val updated = repo.initialPermissionsPromptedFlow.first()
        assertTrue(updated)
    }

    @Test
    fun `app icons modern vector pack exposes all primary navigation and crop vectors`() {
        val vectors = listOf(
            com.example.ui.theme.AppIcons.Home,
            com.example.ui.theme.AppIcons.HomeFilled,
            com.example.ui.theme.AppIcons.Camera,
            com.example.ui.theme.AppIcons.CameraFilled,
            com.example.ui.theme.AppIcons.History,
            com.example.ui.theme.AppIcons.HistoryFilled,
            com.example.ui.theme.AppIcons.Farms,
            com.example.ui.theme.AppIcons.FarmsFilled,
            com.example.ui.theme.AppIcons.Sprout,
            com.example.ui.theme.AppIcons.FocusScan,
            com.example.ui.theme.AppIcons.MapPin,
            com.example.ui.theme.AppIcons.AgroOffice,
            com.example.ui.theme.AppIcons.Bell,
            com.example.ui.theme.AppIcons.Compare,
            com.example.ui.theme.AppIcons.Mic,
            com.example.ui.theme.AppIcons.Palette
        )
        assertTrue(vectors.all { it.name.isNotBlank() && it.defaultWidth.value == 24f })
    }

    @Test
    fun `language repository persists custom wallpaper theme preference`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = com.example.data.repository.LanguageRepository(context)
        val initial = repo.themePreferenceFlow.first()
        assertEquals(com.example.data.repository.ColorSource.Botanical, initial.colorSource)

        val customBlue = Color.rgb(66, 126, 180)
        repo.setThemePreference(
            com.example.data.repository.AppThemePreference(
                colorSource = com.example.data.repository.ColorSource.Photo(customBlue),
                brightnessMode = com.example.data.repository.ThemeBrightnessMode.DARK
            )
        )
        val updated = repo.themePreferenceFlow.first()
        assertEquals(
            com.example.data.repository.ColorSource.Photo(customBlue),
            updated.colorSource
        )
        assertEquals(com.example.data.repository.ThemeBrightnessMode.DARK, updated.brightnessMode)

        repo.setThemePreference(
            com.example.data.repository.AppThemePreference(
                colorSource = com.example.data.repository.ColorSource.Preset(
                    com.example.data.repository.ThemePreset.OCEAN
                ),
                brightnessMode = com.example.data.repository.ThemeBrightnessMode.FOLLOW_SYSTEM
            )
        )
        val presetMode = repo.themePreferenceFlow.first()
        assertEquals(
            com.example.data.repository.ColorSource.Preset(
                com.example.data.repository.ThemePreset.OCEAN
            ),
            presetMode.colorSource
        )

        repo.setThemePreference(
            com.example.data.repository.AppThemePreference(
                colorSource = com.example.data.repository.ColorSource.SystemWallpaper,
                brightnessMode = com.example.data.repository.ThemeBrightnessMode.LIGHT
            )
        )
        val autoMode = repo.themePreferenceFlow.first()
        assertEquals(com.example.data.repository.ColorSource.SystemWallpaper, autoMode.colorSource)
        assertEquals(com.example.data.repository.ThemeBrightnessMode.LIGHT, autoMode.brightnessMode)
    }

    @Test
    fun `wallpaper color extractor derives crisp light and dark color schemes from bitmap`() {
        val bmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(52, 118, 178))

        val palette = com.example.ui.theme.extractDominantPaletteFromBitmap(bmp)
        assertTrue(palette.swatchesArgb.isNotEmpty())
        val lightScheme = com.example.ui.theme.buildLightColorSchemeFromSeed(palette.primaryArgb)
        val darkScheme = com.example.ui.theme.buildDarkColorSchemeFromSeed(palette.primaryArgb)

        fun lum(c: androidx.compose.ui.graphics.Color): Double =
            androidx.core.graphics.ColorUtils.calculateLuminance(
                android.graphics.Color.argb(
                    (c.alpha * 255f + 0.5f).toInt(),
                    (c.red * 255f + 0.5f).toInt(),
                    (c.green * 255f + 0.5f).toInt(),
                    (c.blue * 255f + 0.5f).toInt()
                )
            )

        val bgLum = lum(lightScheme.background)
        val surfaceLum = lum(lightScheme.surface)
        val darkBgLum = lum(darkScheme.background)
        val darkSurfaceLum = lum(darkScheme.surface)
        val darkOutlineLum = lum(darkScheme.outline)

        assertTrue("Expected crisp light background luminance, got $bgLum", bgLum > 0.85)
        assertTrue("Expected pure white card surface luminance, got $surfaceLum", surfaceLum > 0.95)
        assertTrue("Expected deep dark background luminance, got $darkBgLum", darkBgLum < 0.05)
        assertTrue("Expected lifted dark card surface luminance, got $darkSurfaceLum", darkSurfaceLum > darkBgLum)
        assertTrue("Expected crisp dark outline border luminance, got $darkOutlineLum", darkOutlineLum > darkSurfaceLum)
        assertTrue(lightScheme.primary != com.example.ui.theme.ForestEmerald)
        assertTrue(com.example.ui.theme.ReferenceDarkColorScheme.background != com.example.ui.theme.ReferenceLightColorScheme.background)
        assertEquals(com.example.ui.theme.OutlineLeaf, com.example.ui.theme.ReferenceLightColorScheme.outline)
        assertEquals(com.example.ui.theme.DarkOutline, com.example.ui.theme.ReferenceDarkColorScheme.outline)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFD0DFD2), com.example.ui.theme.ReferenceLightColorScheme.surfaceContainerHighest)
        assertEquals(com.example.ui.theme.ForestEmerald, com.example.ui.theme.ReferenceLightColorScheme.surfaceTint)
    }

    @Test
    fun `login screen preserves saved user theme preference without forcing botanical light`() {
        val customBlue = Color.rgb(66, 126, 180)
        val savedDarkCustom = com.example.data.repository.AppThemePreference(
            colorSource = com.example.data.repository.ColorSource.Photo(customBlue),
            brightnessMode = com.example.data.repository.ThemeBrightnessMode.DARK,
            followSystem = false
        )

        val onLogin = com.example.ui.theme.resolveEffectiveThemePreference(
            saved = savedDarkCustom,
            isLoginScreen = true
        )
        assertEquals(com.example.data.repository.ThemeBrightnessMode.DARK, onLogin.brightnessMode)
        assertEquals(com.example.data.repository.ColorSource.Photo(customBlue), onLogin.colorSource)
        assertEquals(false, onLogin.followSystem)

        val afterLogin = com.example.ui.theme.resolveEffectiveThemePreference(
            saved = savedDarkCustom,
            isLoginScreen = false
        )
        assertEquals(com.example.data.repository.ThemeBrightnessMode.DARK, afterLogin.brightnessMode)
        assertEquals(com.example.data.repository.ColorSource.Photo(customBlue), afterLogin.colorSource)
    }

    @Test
    fun `light and dark color schemes maintain crisp text contrast and deep hero gradients`() {
        val sampleSeeds = listOf(
            Color.rgb(79, 114, 56),
            Color.rgb(42, 125, 110),
            Color.rgb(52, 118, 178),
            Color.rgb(180, 120, 40),
            Color.rgb(168, 72, 64)
        )

        fun lum(c: androidx.compose.ui.graphics.Color): Double =
            androidx.core.graphics.ColorUtils.calculateLuminance(
                android.graphics.Color.argb(
                    (c.alpha * 255f + 0.5f).toInt(),
                    (c.red * 255f + 0.5f).toInt(),
                    (c.green * 255f + 0.5f).toInt(),
                    (c.blue * 255f + 0.5f).toInt()
                )
            )

        fun contrastRatio(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color): Double {
            val l1 = lum(a)
            val l2 = lum(b)
            val lighter = maxOf(l1, l2)
            val darker = minOf(l1, l2)
            return (lighter + 0.05) / (darker + 0.05)
        }

        val schemes = mutableListOf(
            com.example.ui.theme.ReferenceLightColorScheme to true,
            com.example.ui.theme.ReferenceDarkColorScheme to false
        )
        sampleSeeds.forEach { seed ->
            schemes += com.example.ui.theme.buildLightColorSchemeFromSeed(seed) to true
            schemes += com.example.ui.theme.buildDarkColorSchemeFromSeed(seed) to false
        }

        schemes.forEach { (scheme, isLight) ->
            if (isLight) {
                assertTrue("Expected crisp light background", lum(scheme.background) > 0.90)
                assertTrue("Expected dark text on light surface", lum(scheme.onSurface) < 0.03)
            } else {
                assertTrue("Expected deep dark background", lum(scheme.background) < 0.05)
                assertTrue("Expected bright white text on dark surface", lum(scheme.onSurface) > 0.85)
            }
            assertTrue(
                "Expected >= 4.5 contrast for onSurface vs surface",
                contrastRatio(scheme.onSurface, scheme.surface) >= 4.5
            )
            assertTrue(
                "Expected >= 4.5 contrast for onSurfaceVariant vs surface",
                contrastRatio(scheme.onSurfaceVariant, scheme.surface) >= 4.5
            )
            assertTrue(
                "Expected >= 4.5 contrast for onPrimaryContainer vs primaryContainer",
                contrastRatio(scheme.onPrimaryContainer, scheme.primaryContainer) >= 4.5
            )
            val heroStops = com.example.ui.theme.heroGradientColors(scheme.primary)
            heroStops.forEach { stop ->
                assertTrue(
                    "Expected >= 4.5 contrast for white text on hero gradient",
                    contrastRatio(androidx.compose.ui.graphics.Color.White, stop) >= 4.5
                )
            }
        }
    }
}



