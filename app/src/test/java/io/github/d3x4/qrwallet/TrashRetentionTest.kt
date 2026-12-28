package io.github.d3x4.qrwallet

import io.github.d3x4.qrwallet.data.TrashRetention
import io.github.d3x4.qrwallet.data.WalletState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrashRetentionTest {

    @Test
    fun defaultRetentionIsFifteenDays() {
        assertEquals(TrashRetention.DAYS_15, WalletState().trashRetention)
        assertFalse(TrashRetention.entries.any { it.name == "FOREVER" })
    }

    @Test
    fun expirationMatchesRetentionWindow() {
        val now = 1_000L * TrashRetention.DAY_MS
        val days14Ago = now - 14L * TrashRetention.DAY_MS
        val days15Ago = now - 15L * TrashRetention.DAY_MS
        val days30Ago = now - 30L * TrashRetention.DAY_MS
        val days180Ago = now - 180L * TrashRetention.DAY_MS
        val days364Ago = now - 364L * TrashRetention.DAY_MS
        val days365Ago = now - 365L * TrashRetention.DAY_MS

        assertFalse(TrashRetention.DAYS_15.isExpired(days14Ago, now))
        assertTrue(TrashRetention.DAYS_15.isExpired(days15Ago, now))

        assertFalse(TrashRetention.DAYS_30.isExpired(days15Ago, now))
        assertTrue(TrashRetention.DAYS_30.isExpired(days30Ago, now))

        assertFalse(TrashRetention.MONTHS_6.isExpired(days30Ago, now))
        assertTrue(TrashRetention.MONTHS_6.isExpired(days180Ago, now))

        assertFalse(TrashRetention.YEAR_1.isExpired(days364Ago, now))
        assertTrue(TrashRetention.YEAR_1.isExpired(days365Ago, now))
    }

    @Test
    fun daysLeftRoundsUpPartialDays() {
        val now = 100L * TrashRetention.DAY_MS
        val justDeleted = now - 60_000L
        assertEquals(15, TrashRetention.DAYS_15.daysLeft(justDeleted, now))
        assertEquals(30, TrashRetention.DAYS_30.daysLeft(justDeleted, now))
        assertEquals(180, TrashRetention.MONTHS_6.daysLeft(justDeleted, now))
        assertEquals(365, TrashRetention.YEAR_1.daysLeft(justDeleted, now))
    }
}
