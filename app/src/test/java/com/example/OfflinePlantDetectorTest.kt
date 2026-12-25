package com.example

import com.example.data.offline.OfflineLabelScore
import com.example.data.offline.OfflinePlantDecision
import com.example.data.offline.OfflinePlantDetector
import com.example.i18n.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflinePlantDetectorTest {

    @Test
    fun `accepts leaf held in hand as plant`() {
        val result = OfflinePlantDetector.classifyLabels(
            labels = listOf(
                OfflineLabelScore("Hand", 0.88f),
                OfflineLabelScore("Finger", 0.82f),
                OfflineLabelScore("Leaf", 0.71f),
                OfflineLabelScore("Plant", 0.65f)
            ),
            language = AppLanguage.ENGLISH,
            hsvIndicatesNoPlant = false
        )
        assertEquals(OfflinePlantDecision.DEFINITE_PLANT, result.decision)
        assertTrue(result.usedMlKit)
    }

    @Test
    fun `accepts raw fruit and vegetable even when food label is higher`() {
        val result = OfflinePlantDetector.classifyLabels(
            labels = listOf(
                OfflineLabelScore("Food", 0.90f),
                OfflineLabelScore("Tomato", 0.84f),
                OfflineLabelScore("Vegetable", 0.76f)
            ),
            language = AppLanguage.ENGLISH,
            hsvIndicatesNoPlant = false
        )
        assertEquals(OfflinePlantDecision.DEFINITE_PLANT, result.decision)
    }

    @Test
    fun `rejects selfie and translates label to bangla offline`() {
        val result = OfflinePlantDetector.classifyLabels(
            labels = listOf(
                OfflineLabelScore("Selfie", 0.91f),
                OfflineLabelScore("Person", 0.86f)
            ),
            language = AppLanguage.BANGLA,
            hsvIndicatesNoPlant = false
        )
        assertEquals(OfflinePlantDecision.DEFINITE_NOT_PLANT, result.decision)
        assertEquals("সেলফি", result.detectedObject)
    }

    @Test
    fun `rejects green clothing offline even when hsv sees green`() {
        val result = OfflinePlantDetector.classifyLabels(
            labels = listOf(
                OfflineLabelScore("Clothing", 0.89f),
                OfflineLabelScore("T-shirt", 0.84f)
            ),
            language = AppLanguage.ENGLISH,
            hsvIndicatesNoPlant = false
        )
        assertEquals(OfflinePlantDecision.DEFINITE_NOT_PLANT, result.decision)
        assertEquals("Clothing", result.detectedObject)
    }

    @Test
    fun `rejects empty wall or screenshot when hsv confirms no foliage`() {
        val result = OfflinePlantDetector.classifyLabels(
            labels = listOf(
                OfflineLabelScore("Screenshot", 0.48f)
            ),
            language = AppLanguage.BANGLA,
            hsvIndicatesNoPlant = true
        )
        assertEquals(OfflinePlantDecision.DEFINITE_NOT_PLANT, result.decision)
        assertEquals("স্ক্রিনশট", result.detectedObject)
    }

    @Test
    fun `keeps macro close-up leaf photo as uncertain instead of false reject`() {
        val result = OfflinePlantDetector.classifyLabels(
            labels = listOf(
                OfflineLabelScore("Macro photography", 0.72f),
                OfflineLabelScore("Close-up", 0.68f)
            ),
            language = AppLanguage.ENGLISH,
            hsvIndicatesNoPlant = false
        )
        assertEquals(OfflinePlantDecision.UNCERTAIN, result.decision)
    }
}
