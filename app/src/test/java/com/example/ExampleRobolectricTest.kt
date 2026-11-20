package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CropType
import com.example.data.offline.OfflineCropAnalyzer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
}
