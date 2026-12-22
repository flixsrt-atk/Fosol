package com.example

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CareReminderEntity
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.local.NearbyAgroCacheEntity
import com.example.data.location.NearbyLocatorService
import com.example.data.model.CareReminder
import com.example.data.model.CropType
import com.example.data.model.HealthStatus
import com.example.data.model.NearbyPlace
import com.example.data.model.PlaceType
import com.example.data.model.ReminderStatus
import com.example.data.model.RepeatRule
import com.example.data.model.ScanRecord
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.notifications.ExactAlarmScheduler
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ColorSource
import com.example.data.repository.ThemeBrightnessMode
import com.example.data.repository.ThemePreset
import com.example.ui.components.AppNavigationDrawerSheet
import com.example.ui.components.DiagnosisDetailContent
import com.example.ui.components.ReminderBar
import com.example.ui.components.ReminderHubSheet
import com.example.ui.components.SetCareReminderDialog
import com.example.ui.components.ThemePickerDialog
import com.example.ui.components.defaultZoomForRadiusKm
import com.example.ui.components.formatRelativeDateTime
import com.example.ui.components.latLonToWorldNorm
import com.example.ui.components.localizeDigits
import com.example.ui.components.worldNormToLatLon
import com.example.ui.screens.FarmsAndGuideScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NearbyScreen
import com.example.ui.screens.NearbyViewMode
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.viewmodel.BeforeAfterUiState
import com.example.ui.viewmodel.NearbyPlacesUiState
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class FeatureUpgradeRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `overpass rich parser classifies all place types extracts phone and address and sorts by distance`() {
        val json = """
            {
              "elements": [
                {
                  "id": 101,
                  "lat": 23.8250,
                  "lon": 90.4250,
                  "tags": {
                    "name": "Bogura Krishi Office",
                    "office": "government",
                    "addr:street": "Sherpur Road",
                    "addr:city": "Bogura",
                    "phone": "+8801711000001"
                  }
                },
                {
                  "id": 102,
                  "center": { "lat": 23.8120, "lon": 90.4140 },
                  "tags": {
                    "name": "Green Seed House",
                    "shop": "seeds",
                    "addr:full": "Station Bazar, Bogura"
                  }
                },
                {
                  "id": 103,
                  "lat": 23.8180,
                  "lon": 90.4180,
                  "tags": {
                    "name": "Kisan Pesticide & Fertilizer",
                    "shop": "agrarian",
                    "contact:mobile": "01812345678"
                  }
                },
                {
                  "id": 104,
                  "lat": 23.8300,
                  "lon": 90.4300,
                  "tags": {
                    "name": "Shibganj Bazar",
                    "amenity": "marketplace"
                  }
                },
                {
                  "id": 105,
                  "lat": 23.8110,
                  "lon": 90.4110,
                  "tags": {
                    "name": "Unrelated Passport Office",
                    "office": "government"
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = NearbyLocatorService.parseOverpassRichResponse(
            jsonText = json,
            originLat = 23.8103,
            originLon = 90.4125,
            language = AppLanguage.ENGLISH
        )

        assertEquals(4, parsed.size)
        assertEquals(PlaceType.SEED, parsed[0].type)
        assertEquals("Station Bazar, Bogura", parsed[0].address)
        assertEquals(PlaceType.PESTICIDE, parsed[1].type)
        assertEquals("01812345678", parsed[1].phone)
        assertEquals(PlaceType.KRISHI_OFFICE, parsed[2].type)
        assertEquals("Sherpur Road, Bogura", parsed[2].address)
        assertEquals("+8801711000001", parsed[2].phone)
        assertEquals(PlaceType.MARKET, parsed[3].type)
        assertTrue(parsed.zipWithNext().all { (a, b) -> a.distanceMeters <= b.distanceMeters })
    }

    @Test
    fun `room v4 persists rich nearby cache flags and reminder queries including completed`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(
            context,
            HealthyCroppingDatabase::class.java
        ).allowMainThreadQueries().build()

        val places = listOf(
            NearbyPlace(
                id = "p1",
                name = "Padma Agro Store",
                type = PlaceType.PESTICIDE,
                latitude = 23.815,
                longitude = 90.415,
                distanceMeters = 650,
                address = "Main Road",
                phone = "01700000001"
            ),
            NearbyPlace(
                id = "p2",
                name = "Upazila Agriculture Office",
                type = PlaceType.KRISHI_OFFICE,
                latitude = 23.822,
                longitude = 90.422,
                distanceMeters = 1800,
                address = "Upazila Parishad",
                phone = null
            )
        )
        val encoded = NearbyLocatorService.encodeRichPlacesJson(places)
        db.nearbyAgroCacheDao().upsert(
            NearbyAgroCacheEntity(
                userId = "farmer_u1",
                locationLabel = "Bogura Sadar",
                latitude = 23.81,
                longitude = 90.41,
                placesJson = "[\"Padma Agro Store|23.81500,90.41500\"]",
                cachedAtEpochMs = 1_760_000_000_000L,
                richPlacesJson = encoded,
                isApproximateLocation = true
            )
        )

        val loadedNearby = db.nearbyAgroCacheDao().getLatest("farmer_u1")
        assertNotNull(loadedNearby)
        assertTrue(loadedNearby!!.isApproximateLocation)
        val decodedPlaces = loadedNearby.richPlacesList()
        assertEquals(2, decodedPlaces.size)
        assertEquals("01700000001", decodedPlaces[0].phone)
        assertEquals(PlaceType.KRISHI_OFFICE, decodedPlaces[1].type)

        val now = System.currentTimeMillis()
        val reminderDao = db.careReminderDao()
        val activeEntity = CareReminderEntity(
            id = "rem_active",
            userId = "farmer_u1",
            scanId = "scan_1",
            cropDisplayName = "Banana",
            diseaseName = "Mild Leaf Spot",
            imageThumbBase64 = null,
            triggerAtEpochMs = now + 3_600_000L,
            repeatRule = RepeatRule.EVERY_3_DAYS.wireName,
            customIntervalDays = null,
            note = "Apply fungicide",
            status = ReminderStatus.PENDING.wireName,
            completedAtEpochMs = null,
            updatedAtEpochMs = now,
            pendingCloudSync = false,
            existsOnCloud = false,
            isDeleted = false
        )
        val doneEntity = activeEntity.copy(
            id = "rem_done",
            status = ReminderStatus.DONE.wireName,
            completedAtEpochMs = now - 7_200_000L
        )
        reminderDao.upsert(activeEntity)
        reminderDao.upsert(doneEntity)

        val upcoming = reminderDao.observeUpcoming("farmer_u1").first()
        val all = reminderDao.observeAllForUser("farmer_u1").first()
        assertEquals(1, upcoming.size)
        assertEquals("rem_active", upcoming.first().id)
        assertEquals(2, all.size)

        val scheduler = ExactAlarmScheduler(context)
        scheduler.scheduleReminder(activeEntity)
        scheduler.cancelReminder(activeEntity.id)
        scheduler.rescheduleAllActive(reminderDao)

        db.close()
    }

    @Test
    fun `maps intent builders target place coordinates and turn by turn navigation`() {
        val place = NearbyPlace(
            id = "k1",
            name = "Krishi Office",
            type = PlaceType.KRISHI_OFFICE,
            latitude = 23.8103,
            longitude = 90.4125,
            distanceMeters = 900
        )
        val (placeIntent, placeFallback) = NearbyLocatorService.buildMapsPlaceIntent(place)
        assertEquals(Intent.ACTION_VIEW, placeIntent.action)
        assertTrue(placeFallback.toString().startsWith("geo:23.8103,90.4125?q="))

        val (navIntent, navFallback) = NearbyLocatorService.buildMapsNavigateIntent(place)
        assertEquals("google.navigation:q=23.8103,90.4125", navIntent.data.toString())
        assertTrue(navFallback.toString().contains("23.8103,90.4125"))

        val (nx, ny) = latLonToWorldNorm(23.8103, 90.4125)
        val (backLat, backLon) = worldNormToLatLon(nx, ny)
        assertEquals(23.8103, backLat, 0.0001)
        assertEquals(90.4125, backLon, 0.0001)
        assertEquals(14, defaultZoomForRadiusKm(3))
        assertEquals(13, defaultZoomForRadiusKm(5))
        assertEquals(12, defaultZoomForRadiusKm(10))
    }

    @Test
    fun `reminder bar displays no reminder and active reminder states and invokes callback`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var clickCount = 0
        var active by mutableStateOf<CareReminder?>(null)

        composeRule.setContent {
            HealthyCroppingTheme {
                ReminderBar(
                    scanId = "scan_42",
                    activeReminder = active,
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    onClick = { clickCount++ }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reminder_bar_scan_42").assertIsDisplayed()
        composeRule.onNodeWithText(strings.reminderBarNoReminder).assertIsDisplayed()
        composeRule.onNodeWithText(strings.reminderBarSetOrEdit).assertIsDisplayed()

        active = CareReminder(
            id = "r42",
            scanId = "scan_42",
            cropDisplayName = "Rice",
            diseaseName = "Leaf Blast",
            triggerAtEpochMs = System.currentTimeMillis() + 86_400_000L,
            repeatRule = RepeatRule.DAILY.wireName,
            status = ReminderStatus.PENDING.wireName
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reminder_bar_scan_42").performClick()
        assertEquals(1, clickCount)
    }

    @Test
    fun `reminder hub filters upcoming completed all and dispatches edit done delete`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val now = System.currentTimeMillis()
        val upcoming = CareReminder(
            id = "rem_up",
            scanId = "scan_1",
            cropDisplayName = "Banana",
            diseaseName = "Leaf Spot",
            triggerAtEpochMs = now + 7_200_000L,
            repeatRule = RepeatRule.WEEKLY.wireName,
            note = "Spray neem oil",
            status = ReminderStatus.PENDING.wireName
        )
        val completed = CareReminder(
            id = "rem_comp",
            scanId = "scan_2",
            cropDisplayName = "Wheat",
            diseaseName = "Rust",
            triggerAtEpochMs = now - 86_400_000L,
            completedAtEpochMs = now - 3_600_000L,
            status = ReminderStatus.DONE.wireName
        )
        var editedId: String? = null
        var doneId: String? = null
        var deletedId: String? = null

        composeRule.setContent {
            HealthyCroppingTheme {
                ReminderHubSheet(
                    allReminders = listOf(upcoming, completed),
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    onDismiss = {},
                    onAddReminder = {},
                    onEditReminder = { editedId = it.id },
                    onMarkDone = { doneId = it },
                    onDeleteReminder = { deletedId = it },
                    onOpenScan = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("reminder_hub_card_rem_up").assertIsDisplayed()
        composeRule.onNodeWithTag("reminder_hub_card_rem_comp").assertDoesNotExist()

        composeRule.onNodeWithTag("reminder_hub_filter_completed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reminder_hub_card_rem_comp").assertIsDisplayed()
        composeRule.onNodeWithTag("reminder_hub_card_rem_up").assertDoesNotExist()

        composeRule.onNodeWithTag("reminder_hub_filter_all").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reminder_hub_card_rem_up").assertIsDisplayed()
        composeRule.onNodeWithTag("reminder_hub_card_rem_comp").assertIsDisplayed()

        composeRule.onNodeWithTag("reminder_hub_edit_rem_up").performClick()
        composeRule.onNodeWithTag("reminder_hub_done_rem_up").performClick()
        composeRule.onNodeWithTag("reminder_hub_delete_rem_comp").performClick()
        assertEquals("rem_up", editedId)
        assertEquals("rem_up", doneId)
        assertEquals("rem_comp", deletedId)
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp-420dpi")
    fun `nearby screen filters places shows approximate notice and toggles map list views`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val places = listOf(
            NearbyPlace(
                id = "p_pest",
                name = "Krishi Pesticide Shop",
                type = PlaceType.PESTICIDE,
                latitude = 23.812,
                longitude = 90.413,
                distanceMeters = 450,
                address = "Bazar Road",
                phone = "01711111111"
            ),
            NearbyPlace(
                id = "p_office",
                name = "Upazila Krishi Office",
                type = PlaceType.KRISHI_OFFICE,
                latitude = 23.821,
                longitude = 90.422,
                distanceMeters = 1900
            )
        )
        var state by mutableStateOf(
            NearbyPlacesUiState(
                places = places,
                selectedTypeFilter = null,
                radiusKm = 5,
                userLatitude = 23.8103,
                userLongitude = 90.4125,
                locationLabel = "Bogura",
                isApproximateLocation = true,
                fromOfflineCache = true,
                hasLocationPermission = true
            )
        )
        var requestedRadius = 5

        composeRule.setContent {
            HealthyCroppingTheme {
                NearbyScreen(
                    uiState = state,
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    onRefresh = {},
                    onSelectTypeFilter = { filter -> state = state.copy(selectedTypeFilter = filter) },
                    onSelectRadiusKm = { km ->
                        requestedRadius = km
                        state = state.copy(radiusKm = km)
                    },
                    onSelectPlace = { p -> state = state.copy(selectedPlace = p) },
                    onPermissionResult = {},
                    onClose = {},
                    initialViewMode = NearbyViewMode.MAP,
                    autoRequestPermissionOnOpen = false
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nearby_approximate_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_offline_cache_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_free_map").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_zoom_in_button").performClick()
        composeRule.onNodeWithTag("nearby_zoom_out_button").performClick()
        composeRule.onNodeWithTag("nearby_recenter_button").performClick()
        composeRule.onNodeWithTag("nearby_open_google_maps_button").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_bottom_sheet").assertIsDisplayed()

        composeRule.onNodeWithTag("nearby_place_card_p_pest").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_place_view_maps_p_pest").assertIsDisplayed()

        composeRule.onNodeWithTag("nearby_filter_krishi_office").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nearby_place_card_p_office").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_place_card_p_pest").assertDoesNotExist()

        composeRule.onNodeWithTag("nearby_radius_10").performClick()
        composeRule.waitForIdle()
        assertEquals(10, requestedRadius)
    }

    @Test
    fun `alarm reminder setter supports edit mode presets and diagnosis map button`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val sampleScan = ScanRecord(
            id = "scan_b1",
            cropType = CropType.OTHER.wireName,
            cropDisplayName = "Banana",
            diseaseName = "Mild Leaf Spot",
            healthStatus = HealthStatus.MILD.wireName,
            confidencePercent = 84L,
            summary = "Monitor leaves closely"
        )
        val existing = CareReminder(
            id = "rem_existing",
            scanId = "scan_b1",
            cropDisplayName = "Banana",
            diseaseName = "Mild Leaf Spot",
            triggerAtEpochMs = System.currentTimeMillis() + 86_400_000L,
            repeatRule = RepeatRule.EVERY_3_DAYS.wireName,
            note = "Spray fungicide",
            status = ReminderStatus.PENDING.wireName
        )
        var savedNote: String? = null
        var savedRepeat: RepeatRule? = null

        composeRule.setContent {
            HealthyCroppingTheme {
                SetCareReminderDialog(
                    scan = sampleScan,
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    isOnline = true,
                    existingReminder = existing,
                    previousReminders = listOf(
                        existing.copy(
                            id = "rem_prev_1",
                            cropDisplayName = "Rice",
                            repeatRule = RepeatRule.DAILY.wireName
                        )
                    ),
                    onDismiss = {},
                    onConfirm = { _, repeat, _, note ->
                        savedRepeat = repeat
                        savedNote = note
                    }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("alarm_reminder_setter_sheet").assertIsDisplayed()
        composeRule.onNodeWithText(strings.reminderSetterEditHeader).assertIsDisplayed()
        composeRule.onNodeWithTag("reminder_preset_tomorrow").performScrollTo().performClick()
        composeRule.onNodeWithTag("reminder_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(RepeatRule.EVERY_3_DAYS, savedRepeat)
        assertEquals("Spray fungicide", savedNote)
    }

    @Test
    fun `diagnosis detail content renders reminder bar and view all on map action`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var openedFullMap = false
        var openedReminderBar = false
        val scan = ScanRecord(
            id = "scan_map",
            cropType = CropType.RICE.wireName,
            cropDisplayName = "Rice",
            diseaseName = "Leaf Blast",
            healthStatus = HealthStatus.MILD.wireName,
            confidencePercent = 79L,
            summary = "Check nearby stores"
        )

        composeRule.setContent {
            HealthyCroppingTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DiagnosisDetailContent(
                        scan = scan,
                        strings = strings,
                        language = AppLanguage.ENGLISH,
                        onReminderBarClick = { openedReminderBar = true },
                        onViewAllNearbyMapClick = { openedFullMap = true }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("reminder_bar_scan_map").performScrollTo().performClick()
        composeRule.onNodeWithTag("before_after_recovery_card").assertDoesNotExist()
        composeRule.onNodeWithTag("diagnosis_view_all_map_button").performScrollTo().performClick()
        assertTrue(openedReminderBar)
        assertTrue(openedFullMap)
    }

    @Test
    fun `top bar actions show reminder badge and drawer invokes navigation callbacks`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var openedNearby = false
        var openedReminders = false
        var openedTheme = false

        composeRule.setContent {
            HealthyCroppingTheme {
                Column {
                    MainTopBarActions(
                        isOnline = true,
                        pendingCount = 0,
                        isSyncingPending = false,
                        upcomingReminderCount = 4,
                        strings = strings,
                        compactStatus = false,
                        onSyncClick = {},
                        onOpenReminderHub = { openedReminders = true }
                    )
                    AppNavigationDrawerSheet(
                        userName = "Farmer",
                        userEmail = "farmer@example.com",
                        userPhotoUrl = null,
                        upcomingReminderCount = 4,
                        currentLanguage = AppLanguage.ENGLISH,
                        strings = strings,
                        onSelectLanguage = {},
                        onOpenNearby = { openedNearby = true },
                        onOpenReminderHub = { openedReminders = true },
                        onOpenThemeAndColour = { openedTheme = true },
                        onOpenLocalUnits = {},
                        onOpenTermsAndPrivacy = {},
                        onOpenPrivacyPolicy = {},
                        onOpenTermsOfUse = {},
                        onOpenAccountDeletion = {},
                        onOpenAbout = {},
                        onSignOutClick = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("top_bar_more_button").assertDoesNotExist()
        composeRule.onNodeWithTag("top_bar_nearby_button").assertDoesNotExist()
        composeRule.onNodeWithTag("theme_picker_button").assertDoesNotExist()
        composeRule.onNodeWithTag("top_bar_reminders_button").assertIsDisplayed()
        composeRule.onNodeWithTag("top_bar_reminders_badge", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("menu_item_nearby").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("menu_item_reminders").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("menu_reminders_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("menu_item_theme").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("menu_item_nearby").performScrollTo().performClick()
        assertTrue(openedNearby)

        composeRule.onNodeWithTag("menu_item_reminders").performScrollTo().performClick()
        assertTrue(openedReminders)

        composeRule.onNodeWithTag("menu_item_theme").performScrollTo().performClick()
        assertTrue(openedTheme)
    }

    @Test
    fun `home screen hides nearby card renders all upcoming reminders soonest first and localizes bangla digits`() {
        val baseMs = System.currentTimeMillis() + 3_600_000L
        val reminders = (0 until 7).map { idx ->
            CareReminder(
                id = "rem_$idx",
                scanId = "scan_$idx",
                cropDisplayName = "Crop$idx",
                diseaseName = "Disease$idx",
                triggerAtEpochMs = baseMs + (6 - idx) * 600_000L,
                repeatRule = if (idx == 6) RepeatRule.DAILY.wireName else RepeatRule.ONCE.wireName,
                status = ReminderStatus.PENDING.wireName
            )
        }
        val bnStrings = stringsFor(AppLanguage.BANGLA)
        val enStrings = stringsFor(AppLanguage.ENGLISH)
        var hubOpened = false

        val bnLabel = formatRelativeDateTime(baseMs, bnStrings, AppLanguage.BANGLA)
        assertTrue("Expected Bangla digits in $bnLabel", bnLabel.any { it in '০'..'৯' })
        assertEquals("১২:৩০", localizeDigits("12:30", AppLanguage.BANGLA))

        composeRule.setContent {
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
                    upcomingReminders = reminders,
                    onOpenReminderHub = { hubOpened = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_nearby_card").assertDoesNotExist()
        composeRule.onNodeWithTag("home_care_reminders_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("home_add_reminder_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(enStrings.homeRemindersAddBtn).assertIsDisplayed()
        composeRule.onNodeWithText("+ +").assertDoesNotExist()

        (0 until 7).forEach { idx ->
            composeRule.onNodeWithTag("reminder_row_rem_$idx").performScrollTo().assertIsDisplayed()
        }

        composeRule.onNodeWithTag("reminder_row_rem_6").performScrollTo().performClick()
        assertTrue(hubOpened)
    }

    @Test
    fun `farms and guide renders empty state then scan selector strip and before after card`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var startScanClicks = 0
        var lastSyncedScanId: String? = null
        val scan1 = ScanRecord(
            id = "scan_newest",
            cropType = CropType.RICE.wireName,
            cropDisplayName = "Rice",
            diseaseName = "Leaf Blast",
            healthStatus = HealthStatus.MILD.wireName,
            summary = "Newest scan"
        )
        val scan2 = ScanRecord(
            id = "scan_older",
            cropType = CropType.POTATO.wireName,
            cropDisplayName = "Potato",
            diseaseName = "Early Blight",
            healthStatus = HealthStatus.SEVERE.wireName,
            summary = "Older scan"
        )
        var currentScans by mutableStateOf<List<ScanRecord>>(emptyList())

        composeRule.setContent {
            HealthyCroppingTheme {
                FarmsAndGuideScreen(
                    strings = strings,
                    language = AppLanguage.ENGLISH,
                    farmsState = UiState.Success(emptyList()),
                    onSaveFarm = { _, _, _, _, _, _, onComplete -> onComplete() },
                    onDeleteFarm = {},
                    scansState = UiState.Success(currentScans),
                    beforeAfterState = BeforeAfterUiState(),
                    onSyncBeforeAfter = { s, _ -> lastSyncedScanId = s?.id },
                    onStartNewScan = { startScanClicks += 1 }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("farms_before_after_empty").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("farms_before_after_scan_cta").performScrollTo().performClick()
        assertEquals(1, startScanClicks)

        currentScans = listOf(scan1, scan2)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("before_after_farms_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("farms_before_after_scan_strip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("before_after_recovery_card").performScrollTo().assertIsDisplayed()
        assertEquals("scan_newest", lastSyncedScanId)

        composeRule.onNodeWithTag("farms_before_after_scan_scan_older").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("scan_older", lastSyncedScanId)
    }

    @Test
    fun `theme picker dialog shows 6 palettes selected state and handles wallpaper availability`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var pref by mutableStateOf(
            AppThemePreference(
                colorSource = ColorSource.Botanical,
                brightnessMode = ThemeBrightnessMode.FOLLOW_SYSTEM
            )
        )
        var fakeWallpaperSeed by mutableStateOf<Int?>(null)

        composeRule.setContent {
            HealthyCroppingTheme(themePreference = pref) {
                ThemePickerDialog(
                    currentPreference = pref,
                    strings = strings,
                    onSelectPreference = { pref = it },
                    onDismiss = {},
                    wallpaperSeedProvider = { fakeWallpaperSeed }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("theme_swatch_botanical").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("theme_swatch_ocean").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("theme_swatch_amber").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("theme_swatch_berry").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("theme_swatch_violet").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("theme_swatch_slate").performScrollTo().assertIsDisplayed()

        // More colour options starts OFF by default
        composeRule.onNodeWithTag("theme_mode_system_wallpaper").assertDoesNotExist()
        composeRule.onNodeWithTag("theme_swatch_ocean").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(ColorSource.Preset(ThemePreset.OCEAN), pref.colorSource)

        // Toggle More colour options ON to reveal extra colours, custom picker, wallpaper, and photo
        composeRule.onNodeWithTag("theme_more_colors_switch").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("theme_mode_system_wallpaper").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithText(strings.themeModeSystemWallpaperEmpty).assertIsDisplayed()
        composeRule.onNodeWithTag("theme_mode_system_wallpaper_color_dot").assertDoesNotExist()

        fakeWallpaperSeed = 0xFF1F6FB2.toInt()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_mode_system_wallpaper").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithTag("theme_mode_system_wallpaper_color_dot", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("theme_mode_system_wallpaper").performClick()
        composeRule.waitForIdle()
        assertEquals(ColorSource.SystemWallpaper, pref.colorSource)
    }
}
