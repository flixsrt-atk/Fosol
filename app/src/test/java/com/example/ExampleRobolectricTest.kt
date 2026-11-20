package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CropType
import com.example.data.offline.NetworkMonitor
import com.example.data.offline.OfflineCropAnalyzer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
