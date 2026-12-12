package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.data.model.NearbyPlace
import com.example.data.model.PlaceType
import com.example.data.repository.AppTextScale
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ColorSource
import com.example.data.repository.ThemeBrightnessMode
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.screens.NearbyScreen
import com.example.ui.screens.NearbyViewMode
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.viewmodel.NearbyPlacesUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class Phase2NearbyScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun samplePlaces() = listOf(
        NearbyPlace(
            id = "p1",
            name = "Krishi Agro Center",
            type = PlaceType.PESTICIDE,
            latitude = 23.812,
            longitude = 90.415,
            distanceMeters = 850,
            address = "Station Road, Bogura",
            phone = "01711000001"
        ),
        NearbyPlace(
            id = "p2",
            name = "Upazila Agriculture Office",
            type = PlaceType.KRISHI_OFFICE,
            latitude = 23.816,
            longitude = 90.420,
            distanceMeters = 1200,
            address = "Sadar Road, Bogura",
            phone = "01711000002",
            isFallbackReference = true
        )
    )

    @Test
    fun `phone portrait shows 48dp controls osm attribution and empty filter reset`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var state by mutableStateOf(
            NearbyPlacesUiState(
                places = samplePlaces(),
                selectedTypeFilter = null,
                radiusKm = 5,
                userLatitude = 23.8103,
                userLongitude = 90.4125,
                locationLabel = "Bogura",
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
                    onSelectTypeFilter = { f -> state = state.copy(selectedTypeFilter = f) },
                    onSelectRadiusKm = { km -> state = state.copy(radiusKm = km) },
                    onSelectPlace = { p -> state = state.copy(selectedPlace = p) },
                    onPermissionResult = {},
                    onClose = {},
                    initialViewMode = NearbyViewMode.MAP,
                    autoRequestPermissionOnOpen = false
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nearby_close_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("nearby_refresh_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("nearby_bottom_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_zoom_in_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("nearby_zoom_out_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("nearby_recenter_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("nearby_osm_attribution").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_osm_report_issue").assertIsDisplayed()

        // Bottom sheet displays list card directly and filters reset cleanly
        composeRule.onNodeWithTag("nearby_place_card_p1").assertIsDisplayed()

        composeRule.onNodeWithTag("nearby_filter_market").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nearby_empty_filter_state").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_clear_filters_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        assertNull(state.selectedTypeFilter)
        assertEquals(15, state.radiusKm)
        composeRule.onNodeWithTag("nearby_place_card_p1").assertIsDisplayed()
    }

    @Test
    fun `bangla dark extra large renders permission card rationale localized digits and 48dp selected sheet actions`() {
        val strings = stringsFor(AppLanguage.BANGLA)
        val places = samplePlaces()
        var state by mutableStateOf(
            NearbyPlacesUiState(
                places = places,
                selectedTypeFilter = null,
                radiusKm = 15,
                userLatitude = 23.8103,
                userLongitude = 90.4125,
                locationLabel = "বগুড়া",
                fromOfflineCache = true,
                usingFallbackOffices = true,
                hasLocationPermission = false,
                selectedPlace = places[1]
            )
        )

        composeRule.setContent {
            HealthyCroppingTheme(
                themePreference = AppThemePreference(
                    colorSource = ColorSource.Botanical,
                    brightnessMode = ThemeBrightnessMode.DARK,
                    textScale = AppTextScale.EXTRA_LARGE
                )
            ) {
                NearbyScreen(
                    uiState = state,
                    strings = strings,
                    language = AppLanguage.BANGLA,
                    onRefresh = {},
                    onSelectTypeFilter = { f -> state = state.copy(selectedTypeFilter = f) },
                    onSelectRadiusKm = { km -> state = state.copy(radiusKm = km) },
                    onSelectPlace = { p -> state = state.copy(selectedPlace = p) },
                    onPermissionResult = {},
                    onClose = {},
                    initialViewMode = NearbyViewMode.MAP,
                    autoRequestPermissionOnOpen = false
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nearby_permission_card").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_allow_location_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("nearby_radius_15").assertTextContains("১৫ কিমি")
        composeRule.onNodeWithTag("nearby_selected_place_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_selected_place_close").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("nearby_marker_navigate_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("nearby_marker_view_maps_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("nearby_marker_call_button").assertHeightIsAtLeast(48.dp)

        // Tapping Allow Location shows contextual rationale dialog before launching OS prompt
        composeRule.onNodeWithTag("nearby_allow_location_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nearby_location_rationale_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("location_rationale_dismiss_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nearby_location_rationale_dialog").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w960dp-h720dp-320dpi")
    fun `expanded tablet displays map and places list side by side`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        var state by mutableStateOf(
            NearbyPlacesUiState(
                places = samplePlaces(),
                selectedTypeFilter = null,
                radiusKm = 10,
                userLatitude = 23.8103,
                userLongitude = 90.4125,
                locationLabel = "Bogura",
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
                    onSelectTypeFilter = { f -> state = state.copy(selectedTypeFilter = f) },
                    onSelectRadiusKm = { km -> state = state.copy(radiusKm = km) },
                    onSelectPlace = { p -> state = state.copy(selectedPlace = p) },
                    onPermissionResult = {},
                    onClose = {},
                    autoRequestPermissionOnOpen = false
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nearby_view_map_tab").assertDoesNotExist()
        composeRule.onNodeWithTag("nearby_view_list_tab").assertDoesNotExist()
        composeRule.onNodeWithTag("nearby_free_map").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_expanded_list_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_place_card_p1").assertIsDisplayed()

        // Selecting a place in the right list highlights it on the map without hiding the list pane
        composeRule.onNodeWithTag("nearby_place_card_p1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nearby_selected_place_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("nearby_expanded_list_pane").assertIsDisplayed()
    }
}
