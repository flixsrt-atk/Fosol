package com.example

import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import com.example.data.location.NearbyLocatorService
import com.example.data.model.CropType
import com.example.data.offline.NetworkMonitor
import com.example.data.offline.OfflineCropAnalyzer
import com.example.data.offline.ScanImageCodec
import com.example.i18n.AppLanguage
import com.example.notifications.ScanNotificationHelper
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
}
