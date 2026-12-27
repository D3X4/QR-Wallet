package io.github.d3x4.qrwallet

import io.github.d3x4.qrwallet.data.UpdateFrequency
import io.github.d3x4.qrwallet.update.AppVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTest {

    @Test
    fun comparesSemanticVersionsCorrectly() {
        assertTrue(AppVersion.isNewer("v1.2.0", "1.1.0"))
        assertTrue(AppVersion.isNewer("1.10.0", "1.9.0"))
        assertTrue(AppVersion.isNewer("v2.0.0", "1.9.9"))
        assertTrue(AppVersion.isNewer("1.2.0", "1.2.0-beta"))

        assertFalse(AppVersion.isNewer("v1.1.0", "1.1.0"))
        assertFalse(AppVersion.isNewer("1.0.9", "1.1.0"))
        assertFalse(AppVersion.isNewer("invalid", "1.1.0"))
        assertEquals("1.2.0", AppVersion.normalize(" v1.2.0 "))
    }

    @Test
    fun updateFrequencySchedulesRespectIntervals() {
        val day = 24L * 60L * 60L * 1000L
        val now = 100L * day

        assertTrue(UpdateFrequency.DAILY.isDue(0L, now))
        assertFalse(UpdateFrequency.DAILY.isDue(now - day / 2, now))
        assertTrue(UpdateFrequency.DAILY.isDue(now - day, now))

        assertFalse(UpdateFrequency.WEEKLY.isDue(now - 6L * day, now))
        assertTrue(UpdateFrequency.WEEKLY.isDue(now - 7L * day, now))

        assertFalse(UpdateFrequency.MONTHLY.isDue(now - 29L * day, now))
        assertTrue(UpdateFrequency.MONTHLY.isDue(now - 30L * day, now))

        assertFalse(UpdateFrequency.MANUAL.isDue(0L, now))
    }
}
