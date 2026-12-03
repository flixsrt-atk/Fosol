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
import com.example.ui.components.DiagnosisDetailContent
import com.example.ui.components.ReminderBar
import com.example.ui.components.ReminderHubSheet
import com.example.ui.components.SetCareReminderDialog
import com.example.ui.components.defaultZoomForRadiusKm
import com.example.ui.components.latLonToWorldNorm
import com.example.ui.components.worldNormToLatLon
import com.example.ui.screens.NearbyScreen
import com.example.ui.screens.NearbyViewMode
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.viewmodel.NearbyPlacesUiState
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

        composeRule.onNodeWithTag("nearby_view_list_tab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nearby_place_card_p_pest").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_place_view_maps_p_pest").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_place_card_p_office").performScrollTo().assertIsDisplayed()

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
        composeRule.onNodeWithTag("diagnosis_view_all_map_button").performScrollTo().performClick()
        assertTrue(openedReminderBar)
        assertTrue(openedFullMap)
    }
}
