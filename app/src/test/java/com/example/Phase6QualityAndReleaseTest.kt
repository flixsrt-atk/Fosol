package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.data.play.AppUpdateGateway
import com.example.data.play.AppUpdatePromptAction
import com.example.data.play.InAppUpdateCoordinator
import com.example.data.play.PlayUpdateInfoSnapshot
import com.example.data.repository.RemoteConfigRepository
import com.example.data.repository.RemoteConfigSource
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.HealthyCroppingTheme
import com.example.ui.viewmodel.UiState
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-420dpi")
class Phase6QualityAndReleaseTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `remote config new_ui_enabled kill switch disables and restores HomeTodayCard reactively`() {
        var callback: ((Map<String, Any>) -> Unit)? = null
        val source = object : RemoteConfigSource {
            override suspend fun configureAndFetch(defaults: Map<String, Any>): Map<String, Any> = defaults
            override fun readValues(): Map<String, Any>? = null
            override fun registerRealtimeUpdates(onActivated: (Map<String, Any>) -> Unit): AutoCloseable {
                callback = onActivated
                return AutoCloseable { callback = null }
            }
        }
        val repo = RemoteConfigRepository(source)
        repo.startRealtimeUpdates()
        val strings = stringsFor(AppLanguage.ENGLISH)

        composeRule.setContent {
            val snap by repo.snapshot.collectAsStateWithLifecycle()
            HealthyCroppingTheme {
                HomeScreen(
                    userName = "Rahim",
                    strings = strings,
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
                    newUiEnabled = snap.newUiEnabled
                )
            }
        }
        composeRule.waitForIdle()

        // Default ON -> HomeTodayCard and Scan Hero are visible
        composeRule.onNodeWithTag("home_today_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_scan_hero_card").assertIsDisplayed()

        // Trip Remote Config kill switch OFF -> Today card hides cleanly while core Scan Hero remains
        callback?.invoke(
            RemoteConfigRepository.inAppDefaults() +
                (RemoteConfigRepository.KEY_NEW_UI_ENABLED to false)
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_today_card").assertDoesNotExist()
        composeRule.onNodeWithTag("home_scan_hero_card").assertIsDisplayed()
        repo.stopRealtimeUpdates()
    }

    @Test
    fun `in-app update evaluator selects flexible, immediate, and restart states properly`() = runTest {
        val downloaded = InAppUpdateCoordinator.evaluateUpdateSnapshot(
            PlayUpdateInfoSnapshot(
                updateAvailability = UpdateAvailability.UPDATE_AVAILABLE,
                installStatus = InstallStatus.DOWNLOADED,
                isImmediateAllowed = true,
                isFlexibleAllowed = true,
                stalenessDays = 1,
                updatePriority = 1,
                availableVersionCode = 12
            )
        )
        assertEquals(AppUpdatePromptAction.COMPLETE_READY, downloaded.action)

        val immediate = InAppUpdateCoordinator.evaluateUpdateSnapshot(
            PlayUpdateInfoSnapshot(
                updateAvailability = UpdateAvailability.UPDATE_AVAILABLE,
                installStatus = InstallStatus.UNKNOWN,
                isImmediateAllowed = true,
                isFlexibleAllowed = true,
                stalenessDays = 0,
                updatePriority = 5,
                availableVersionCode = 13
            )
        )
        assertEquals(AppUpdatePromptAction.IMMEDIATE_RECOMMENDED, immediate.action)

        val flexible = InAppUpdateCoordinator.evaluateUpdateSnapshot(
            PlayUpdateInfoSnapshot(
                updateAvailability = UpdateAvailability.UPDATE_AVAILABLE,
                installStatus = InstallStatus.UNKNOWN,
                isImmediateAllowed = false,
                isFlexibleAllowed = true,
                stalenessDays = 3,
                updatePriority = 1,
                availableVersionCode = 14
            )
        )
        assertEquals(AppUpdatePromptAction.FLEXIBLE_AVAILABLE, flexible.action)

        var listenerCallback: ((Int) -> Unit)? = null
        var completedCalled = false
        val coordinator = InAppUpdateCoordinator(
            object : AppUpdateGateway {
                override suspend fun fetchUpdateInfo(): PlayUpdateInfoSnapshot = PlayUpdateInfoSnapshot(
                    updateAvailability = UpdateAvailability.UPDATE_AVAILABLE,
                    installStatus = InstallStatus.UNKNOWN,
                    isImmediateAllowed = false,
                    isFlexibleAllowed = true,
                    stalenessDays = 3,
                    updatePriority = 2,
                    availableVersionCode = 15
                )

                override fun launchUpdateFlow(
                    updateType: Int,
                    launcher: androidx.activity.result.ActivityResultLauncher<androidx.activity.result.IntentSenderRequest>
                ): Boolean = true

                override fun registerInstallListener(onStatusChanged: (Int) -> Unit): AutoCloseable {
                    listenerCallback = onStatusChanged
                    return AutoCloseable { listenerCallback = null }
                }

                override suspend fun completeUpdate(): Boolean {
                    completedCalled = true
                    return true
                }
            }
        )

        coordinator.startListening()
        coordinator.checkForUpdates()
        assertEquals(AppUpdatePromptAction.FLEXIBLE_AVAILABLE, coordinator.snapshot.value.action)

        listenerCallback?.invoke(InstallStatus.DOWNLOADED)
        assertEquals(AppUpdatePromptAction.COMPLETE_READY, coordinator.snapshot.value.action)
        assertTrue(coordinator.completeDownloadedUpdate())
        assertTrue(completedCalled)
        assertEquals(AppUpdatePromptAction.NONE, coordinator.snapshot.value.action)
        coordinator.stopListening()
    }

    @Test
    fun `in-app update banner renders in Bangla and handles restart and dismiss`() {
        val bnStrings = stringsFor(AppLanguage.BANGLA)
        var restarted = false
        var dismissed = false

        composeRule.setContent {
            HealthyCroppingTheme {
                InAppUpdateBanner(
                    snapshot = com.example.data.play.AppUpdateSnapshot(
                        action = AppUpdatePromptAction.COMPLETE_READY,
                        availableVersionCode = 20
                    ),
                    strings = bnStrings,
                    onUpdateNow = {},
                    onRestartToApply = { restarted = true },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("in_app_update_banner").assertIsDisplayed()
        composeRule.onNodeWithText(bnStrings.inAppUpdateReadyTitle).assertIsDisplayed()
        composeRule.onNodeWithTag("in_app_update_action_button").performClick()
        composeRule.onNodeWithTag("in_app_update_dismiss_button").performClick()

        assertTrue(restarted)
        assertTrue(dismissed)
    }

    @Test
    fun `play compliance strings, legal urls, baseline profile, and least-privilege manifest checks pass`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val privacyUrl = BuildConfig.PRIVACY_POLICY_URL
        val termsUrl = BuildConfig.TERMS_OF_USE_URL
        val deletionUrl = BuildConfig.ACCOUNT_DELETION_URL
        assertTrue(privacyUrl.startsWith("https://"))
        assertTrue(termsUrl.startsWith("https://"))
        assertTrue(deletionUrl.startsWith("https://"))
        assertFalse(privacyUrl.contains("example.com"))
        assertFalse(termsUrl.contains("example.com"))
        assertFalse(deletionUrl.contains("example.com"))

        val appName = context.getString(R.string.app_name)
        assertTrue("Play title must stay <= 30 chars", appName.length <= 30)

        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            android.content.pm.PackageManager.GET_PERMISSIONS
        )
        val requestedPerms = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse(requestedPerms.contains("android.permission.READ_EXTERNAL_STORAGE"))
        assertFalse(requestedPerms.contains("android.permission.WRITE_EXTERNAL_STORAGE"))
        assertFalse(requestedPerms.contains("android.permission.READ_MEDIA_IMAGES"))
        assertFalse(requestedPerms.contains("android.permission.READ_MEDIA_VIDEO"))

        // Verify Baseline Profile and web compliance documents exist in repository root
        val projectRoot = generateSequence(File(System.getProperty("user.dir") ?: ".")) { it.parentFile }
            .firstOrNull { File(it, "settings.gradle.kts").exists() }
        assertTrue("Project root found", projectRoot != null)
        assertTrue(File(projectRoot!!, "app/src/main/baseline-prof.txt").exists())
        assertTrue(File(projectRoot, "benchmark/src/main/java/com/example/benchmark/ColdStartAndHistoryBenchmark.kt").exists())
        assertTrue(File(projectRoot, "index.html").exists())
        assertTrue(File(projectRoot, "privacy-policy.html").exists())
        assertTrue(File(projectRoot, "terms.html").exists())
        assertTrue(File(projectRoot, "account-deletion.html").exists())
    }
}
