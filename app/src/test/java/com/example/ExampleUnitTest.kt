package com.example

import com.example.data.model.CareReminder
import com.example.data.model.ReminderStatus
import com.example.data.model.RepeatRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun repeatRule_nextOccurrence_computesFutureSteps() {
        val base = 1_700_000_000_000L
        assertNull(RepeatRule.ONCE.nextOccurrenceMs(base, null, nowMs = base))

        val dailyNext = RepeatRule.DAILY.nextOccurrenceMs(base, null, nowMs = base)
        assertEquals(base + 86_400_000L, dailyNext)

        val every3Next = RepeatRule.EVERY_3_DAYS.nextOccurrenceMs(base, null, nowMs = base)
        assertEquals(base + 3 * 86_400_000L, every3Next)

        // If device missed two cycles, nextOccurrenceMs jumps past nowMs
        val lateNow = base + 10 * 86_400_000L
        val customNext = RepeatRule.CUSTOM.nextOccurrenceMs(base, customDays = 4, nowMs = lateNow)
        assertNotNull(customNext)
        assertTrue(customNext!! > lateNow)
    }

    @Test
    fun careReminder_mapsEnforceImmutableFieldsAndBounds() {
        val reminder = CareReminder(
            id = "rem_123",
            userId = "uid_1",
            scanId = "scan_abc",
            cropDisplayName = "Rice",
            diseaseName = "Leaf Blast",
            triggerAtEpochMs = 1_800_000_000_000L,
            repeatRule = RepeatRule.CUSTOM.wireName,
            customIntervalDays = 120L, // out of bounds -> should clamp to 90
            status = ReminderStatus.PENDING.wireName,
            updatedAtEpochMs = 1_750_000_000_000L
        )
        val createMap = reminder.toCreateMap("uid_1")
        assertEquals("uid_1", createMap["userId"])
        assertEquals("scan_abc", createMap["scanId"])
        assertEquals(90L, createMap["customIntervalDays"])
        assertTrue(createMap.containsKey("createdAt"))

        val updateMap = reminder.toUpdateMap()
        assertFalse(updateMap.containsKey("userId"))
        assertFalse(updateMap.containsKey("scanId"))
        assertFalse(updateMap.containsKey("createdAt"))
        assertEquals(90L, updateMap["customIntervalDays"])
    }
}

